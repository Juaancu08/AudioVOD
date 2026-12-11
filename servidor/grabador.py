#!/usr/bin/env python3
"""Grabador de audio de directos de Twitch.

Vigila uno o varios canales y, cuando emiten, guarda SOLO el audio del directo
en trozos .aac junto con la marca de tiempo interna de cada trozo. Esa marca es
la misma que usa después el VOD, así que la extensión puede colocar cada trozo
en el segundo exacto del VOD.

Solo necesita Python 3.8+ y el programa `streamlink` (que se encarga de pedir a
Twitch la dirección de la emisión). La lectura de los formatos está en `formatos.py`
y la escritura a disco en `disco.py`.

Uso:
    python3 grabador.py --config config.json
    python3 grabador.py --canal nombre --carpeta datos      (pruebas en el PC; se sirve con tools/puerta_local.py)
    python3 grabador.py --version
"""
import argparse
import contextlib
import json
import logging
import math
import os
import shutil
import signal
import subprocess
import tempfile
import threading
import time
import urllib.error
import urllib.request
from pathlib import Path

from disco import escribir_atomico
from formatos import audio_de_trozo, desenrollar, info_init, iso_a_unix, parse_lista

# Sube con cada cambio del grabador: la enseñan el registro y `estado.json`, y la comprueba `actualizar.sh`.
VERSION = "2.2.0"

CLIENT_ID = "kimne78kx3ncx6brgo4mv6wki5h1ko"  # identificador público de la web de Twitch
UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"
PARAR = threading.Event()
SIN_ESPACIO = threading.Event()   # el disco está casi lleno: no se guarda audio hasta que haya sitio
SIN_GRABAR_AVISO = 150            # s en directo sin grabarse antes de dar el error
HORAS_REPASO_VOD = 72             # horas durante las que se sigue buscando el VOD de una grabación y rellenando
RELLENO_MAX = 1800                # s de audio que se rellenan con el VOD como mucho en cada intento
RELLENO_DESVIO = 5                # s de diferencia entre la marca de un trozo del VOD y donde debería ir: no se usa
RELLENO_SIN_EXITO = {}            # carpeta -> (intentos seguidos sin poner nada, cuándo el último)
RELLENANDO = {}                   # carpeta -> candado: un solo relleno a la vez por carpeta, sea cual sea el objeto
RELLENANDO_LOCK = threading.Lock()
LISTA_FALLOS = 3                  # fallos seguidos de la lista del directo antes de pedir otra dirección…
LISTA_SIN_RESPUESTA = 20          # …o s sin lista
log = logging.getLogger("grabador")


# ---------------------------------------------------------------- red

def http_get(url, timeout=15, intentos=3):
    ultimo = None
    for i in range(intentos):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": UA})
            with urllib.request.urlopen(req, timeout=timeout) as r:
                return r.read()
        except urllib.error.HTTPError as e:
            ultimo = e
            if e.code in (403, 404, 410):
                break
        except Exception as e:  # cortes de red, tiempos de espera...
            ultimo = e
        if PARAR.wait(0.5 * (i + 1)):
            break
    raise ultimo


def gql(query, variables):
    cuerpo = json.dumps({"query": query, "variables": variables}).encode()
    req = urllib.request.Request("https://gql.twitch.tv/gql", data=cuerpo, headers={
        "Client-ID": CLIENT_ID, "Content-Type": "application/json", "User-Agent": UA})
    with urllib.request.urlopen(req, timeout=15) as r:
        d = json.loads(r.read())
    if d.get("errors") or "data" not in d:
        raise RuntimeError("Twitch respondió con error: %s" % str(d.get("errors"))[:200])
    return d["data"]


@contextlib.contextmanager
def conf_sesion(token):
    """Archivo de configuración temporal de streamlink con la sesión de Twitch, para pasarlo con --config (None sin
    sesión). La sesión no va en la orden, que la enseñaría a cualquier programa del equipo (ps, el Administrador de
    tareas). Se borra al salir, también si algo falla. Lo usa también herramientas/vod_1440.py."""
    if not token:
        yield None
        return
    fd, conf = tempfile.mkstemp(prefix="streamlink-", suffix=".conf")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            f.write("twitch-api-header=Authorization=OAuth %s\n" % token)
        yield conf
    finally:
        os.unlink(conf)


def unix_a_nombre(t):
    return time.strftime("%Y%m%dT%H%M%SZ", time.gmtime(t))


# ---------------------------------------------------------------- disco

def tamano(carpeta):
    """Lo que ocupa una carpeta, en bytes."""
    return sum(f.stat().st_size for f in Path(carpeta).rglob("*") if f.is_file())


def leer_info(carpeta):
    return json.loads((carpeta / "info.json").read_text("utf-8"))


def huecos(info):
    """Tramos sin audio [desde, hasta) en marcas: del principio del VOD al primer trozo (si el ancla es exacta y no es
    la continuación de otra grabación, R10) y entre trozos. Lo que falta al final, si sigue el directo, todavía no es
    un hueco."""
    dt = info.get("dt")
    if not dt or not info["trozos"]:
        return []
    salida = []
    fin = info["ancla"] if info.get("ancla_exacta") and info.get("ancla") is not None and not info.get("sigue_a") \
        else None
    for _, m, n in sorted(info["trozos"], key=lambda t: t[1]):
        if fin is not None and m - fin > 1.5 * dt:
            salida.append((fin, m))
        fin = m + n * dt if fin is None else max(fin, m + n * dt)
    return salida


class Indice:
    """indice.json: la lista de grabaciones que consulta la extensión."""

    def __init__(self, raiz):
        self.raiz = raiz
        self.lock = threading.Lock()
        self.datos = {}
        # Lo escrito a medias en un apagado brusco (nadie escribe aún): fuera, para que no ocupe ni cuente
        for tmp in list(raiz.glob(".*.tmp")) + list(raiz.glob("*/*/.*.tmp")):
            try:
                tmp.unlink()
            except OSError:
                pass
        for f in sorted(raiz.glob("*/*/info.json")):
            try:
                info = json.loads(f.read_text("utf-8"))
                resumen = self._resumen(info, f.parent.name)
            except Exception as e:
                log.warning("No se pudo leer %s: %s", f, e)
                continue
            if info.get("en_directo"):  # quedó a medias en un apagado
                info["en_directo"] = resumen["en_directo"] = False
                try:
                    escribir_atomico(f, json.dumps(info, separators=(",", ":")).encode())
                except OSError as e:   # disco lleno: cuenta igual como terminada, para que se pueda borrar
                    log.error("No se pudo cerrar %s: %s", f, e)
            self.datos[f.parent.parent.name + "/" + f.parent.name] = resumen
        # Con el disco lleno no se puede escribir, pero hay que arrancar: el bucle principal es el que hace sitio (R11)
        try:
            self._escribir()
        except OSError as e:
            log.error("No se pudo escribir indice.json al arrancar (%s); sigo para hacer sitio", e)

    @staticmethod
    def _resumen(info, carpeta):
        r = {"canal": info["canal"], "carpeta": carpeta, "inicio": info["inicio"],
             "vod_id": info.get("vod_id"), "en_directo": bool(info.get("en_directo"))}
        if info.get("sigue_a"):   # otra parte de la misma emisión (R10): no se publica (ver _escribir)
            r["sigue_a"] = info["sigue_a"]
        if info.get("rellenos"):   # segundos de audio puestos desde el VOD en curso (S11)
            r["rellenado_s"] = round(sum(n for nombre, _, n in info["trozos"] if nombre in info["rellenos"])
                                     * (info.get("dt") or 0))
        return r

    def _escribir(self):
        # Solo la primera parte de cada emisión: las siguientes (otro formato del audio, R10) se guardan, se limpian y
        # se repasan, pero la app y la extensión aún no saben ponerlas (Audio, 20) y saldrían repetidas. La primera
        # cuenta como en directo mientras se grabe cualquiera de sus partes.
        vivas = {(g["canal"], g["sigue_a"]) for g in self.datos.values() if g.get("sigue_a") and g["en_directo"]}
        lista = [dict(g, en_directo=g["en_directo"] or (g["canal"], g["carpeta"]) in vivas)
                 for g in sorted(self.datos.values(), key=lambda g: (-g["inicio"], g["carpeta"])) if not g.get("sigue_a")]
        escribir_atomico(self.raiz / "indice.json",
                         json.dumps({"v": 1, "grabaciones": lista}, separators=(",", ":")).encode())

    def actualizar(self, grab):
        with self.lock:
            self.datos[grab.clave] = self._resumen(grab.info, grab.carpeta.name)
            self._escribir()

    def por_repasar(self, ahora=None):
        """Grabaciones terminadas de las últimas horas a las que les falta el VOD o su ancla exacta, o con huecos."""
        ahora = time.time() if ahora is None else ahora
        with self.lock:
            candidatas = [(clave, g) for clave, g in self.datos.items()
                          if not g["en_directo"] and ahora - g["inicio"] < HORAS_REPASO_VOD * 3600]
        salida = []
        for clave, g in candidatas:
            try:
                info = leer_info(self.raiz / clave)
            except Exception:
                continue
            # Recién terminada: de ella se encarga todavía su canal
            falta = not info.get("vod_id") or not info.get("ancla_exacta") or huecos(info)
            if falta and ahora - info.get("actualizado", 0) > 600:
                salida.append((g["canal"], self.raiz / clave))
        return salida

    def _borrar(self, clave, motivo, *args):
        shutil.rmtree(self.raiz / clave, ignore_errors=True)
        del self.datos[clave]
        RELLENANDO.pop(str(self.raiz / clave), None)
        RELLENO_SIN_EXITO.pop(str(self.raiz / clave), None)
        log.info(motivo, clave, *args)

    def limpiar(self, maximo):
        """Guarda las `maximo` grabaciones más recientes entre todos los canales (las en curso cuentan, pero nunca se
        borran): lo demás, fuera. Con 0, no borra nada. Solo escribe el índice si ha borrado algo (con el disco lleno,
        escribir fallaría)."""
        if maximo <= 0:
            return
        with self.lock:
            orden = sorted(self.datos.items(), key=lambda par: -par[1]["inicio"])
            sobran = len(orden) - maximo
            borradas = 0
            for clave, g in reversed(orden):
                if sobran <= 0:
                    break
                if not g["en_directo"]:
                    self._borrar(clave, "Borrada la grabación más antigua %s (se guardan las %d más recientes)",
                                 maximo)
                    sobran -= 1
                    borradas += 1
            if borradas:
                self._escribir()

    def liberar(self, pct_maximo):
        """Si el disco está lleno al `pct_maximo` % o más, borra las grabaciones terminadas más antiguas hasta bajar
        de ahí. Devuelve los GB libres."""
        def medir():
            u = shutil.disk_usage(self.raiz)
            return u.free / 2**30, 100 * (u.total - u.free) / u.total, u.total

        libre, usado, total = medir()
        if usado < pct_maximo:
            return libre
        with self.lock:
            # Si ni borrando todas las terminadas se bajaría de ahí, el disco lo llena otra cosa: no se borra ninguna
            sobra = (usado - pct_maximo) / 100 * total
            if sum(tamano(self.raiz / c) for c, g in self.datos.items() if not g["en_directo"]) <= sobra:
                log.error("Disco al %d %% y las grabaciones no bastan para bajar del %d %%: lo llena otra cosa; "
                          "no se borra ninguna.", round(usado), pct_maximo)
                return libre
            for clave, g in sorted(self.datos.items(), key=lambda par: par[1]["inicio"]):
                if usado < pct_maximo:
                    break
                if g["en_directo"]:
                    continue
                self._borrar(clave, "Disco al %d %%: borrada la grabación más antigua %s", round(usado))
                libre, usado, _ = medir()
            self._escribir()
        return libre


def mismo_dt(a, b):
    return a is None or b is None or abs(a - b) <= 1e-6


class Grabacion:
    def __init__(self, raiz, canal, inicio, seg_trozo, indice, dt=None):
        """La grabación de esta emisión: la que ya existe (tras un corte o un reinicio) con el mismo formato de audio
        (`dt`), o una nueva. Si la emisión ya tiene una grabación con otro formato (R10: cambió a mitad, también si el
        grabador se reinició entre medias), la nueva es otra parte de ella: su misma hora, su VOD y su ancla."""
        self._preparar(indice, seg_trozo)
        base = raiz / canal
        base.mkdir(parents=True, exist_ok=True)
        self.carpeta = primera = None
        for d in sorted(base.iterdir()):  # ¿ya existe una grabación de esta misma emisión y este formato?
            try:
                info = leer_info(d)
            except Exception:
                continue
            if abs(info["inicio"] - inicio) >= 120:
                continue
            if mismo_dt(info.get("dt"), dt):
                self.carpeta, self.info = d, info
                break
            if primera is None and not info.get("sigue_a"):
                primera = (d, info)
        if self.carpeta is None and primera is not None:
            inicio = primera[1]["inicio"]
        if self.carpeta is None:
            nombre = unix_a_nombre(inicio)
            for k in range(1, 100):   # la primera parte se llama por su hora; las siguientes, «-2», «-3»…
                self.carpeta = base / (nombre if k == 1 else "%s-%d" % (nombre, k))
                try:
                    leer_info(self.carpeta)   # es de otra parte (otro formato): la siguiente
                except Exception:
                    break
            self.carpeta.mkdir(parents=True, exist_ok=True)
            roto = self.carpeta / "info.json"
            if roto.exists():  # no se pudo leer: se aparta en vez de pisarlo, por si hay que rescatarlo a mano
                aparte = roto.with_name("info.json.roto-%d" % time.time())
                roto.rename(aparte)
                log.error("[%s] %s no se podía leer; queda aparte como %s", canal, roto, aparte.name)
            self.info = {"v": 1, "canal": canal, "inicio": round(inicio, 3), "vod_id": None,
                         "ancla": None, "ancla_exacta": False, "dt": dt, "trozos": []}
            if primera is not None:
                for k in ("vod_id", "ancla", "ancla_exacta"):
                    self.info[k] = primera[1].get(k)
                self.info["sigue_a"] = primera[0].name
        self.info["en_directo"] = True
        self.clave = canal + "/" + self.carpeta.name
        self.guardar()

    def _preparar(self, indice, seg_trozo):
        self.lock = threading.RLock()
        self.indice = indice
        self.seg_trozo = seg_trozo
        self.buf = bytearray()
        self.buf_m = 0.0
        self.buf_n = 0
        self.ultimo_intento_vod = 0.0

    @classmethod
    def abrir(cls, carpeta, indice):
        """Una grabación ya terminada, para completar su VOD sin tocar su audio."""
        g = cls.__new__(cls)
        g._preparar(indice, 0)
        g.carpeta = carpeta
        g.info = leer_info(carpeta)
        g.clave = carpeta.parent.name + "/" + carpeta.name
        return g

    def fin(self):
        """Marca interna hasta la que ya hay audio guardado (o en memoria)."""
        if self.buf_n:
            return self.buf_m + self.buf_n * self.info["dt"]
        if self.info["trozos"]:
            _, m, n = self.info["trozos"][-1]
            return m + n * self.info["dt"]
        return -1e18

    def huecos(self):
        with self.lock:
            return huecos(self.info)

    def rellenar(self, a, b, m0, dt, tramas):
        """Pone en el hueco [a, b) (marcas) las tramas que caben de un trozo del VOD que empieza en m0, sin pisar nada
        de lo grabado. Devuelve cuántas tramas ha puesto."""
        with self.lock:
            if self.info["dt"] is None or abs(dt - self.info["dt"]) > 1e-6:
                return 0
            ocupado = [(m, m + n * dt) for _, m, n in self.info["trozos"]]
            dentro = [i for i in range(len(tramas))
                      if m0 + i * dt >= a - dt / 2 and m0 + (i + 1) * dt <= b + dt / 2
                      and not any(m0 + i * dt < z - dt / 2 and m0 + (i + 1) * dt > x + dt / 2 for x, z in ocupado)]
            if not dentro:
                return 0
            i0 = dentro[0]
            dentro = [i for i in dentro if i - i0 == dentro.index(i)]   # solo lo seguido desde la primera
            m = m0 + i0 * dt
            nombre = "%011d.aac" % int(round(m * 1000))
            if any(t[0] == nombre for t in self.info["trozos"]):
                return 0
            # Si el archivo existe pero no está en la lista (se paró a medias), se escribe otra vez: un trozo grabado
            # no puede llamarse así, porque ese tramo cuenta como ocupado
            if not (self.carpeta / "info.json").exists():   # la grabación se borró (limpieza) mientras tanto
                return 0
            escribir_atomico(self.carpeta / nombre, b"".join(tramas[i] for i in dentro))
            self.info["trozos"].append([nombre, round(m, 5), len(dentro)])
            self.info["trozos"].sort(key=lambda t: t[1])
            self.info.setdefault("rellenos", []).append(nombre)
            self.guardar()
            return len(dentro)

    def anadir(self, m, tramas):
        with self.lock:
            dt = self.info["dt"]
            fin = self.fin()
            if m < fin - dt / 2:  # ya lo teníamos (reconexión): saltar lo repetido
                k = int(math.ceil((fin - m) / dt - 0.5))
                if k >= len(tramas):
                    return
                tramas = tramas[k:]
                m += k * dt
            if self.buf_n and abs(m - fin) > 0.02:
                self.cerrar_trozo()
            if not self.buf_n:
                self.buf_m = m
            for t in tramas:
                self.buf += t
            self.buf_n += len(tramas)
            if self.buf_n * dt >= self.seg_trozo:
                self.cerrar_trozo()

    def cerrar_trozo(self):
        with self.lock:
            if not self.buf_n:
                return
            nombre = "%011d.aac" % int(round(self.buf_m * 1000))
            escribir_atomico(self.carpeta / nombre, bytes(self.buf))
            self.info["trozos"].append([nombre, round(self.buf_m, 5), self.buf_n])
            self.buf = bytearray()
            self.buf_n = 0
            self.guardar()

    def guardar(self):
        with self.lock:
            self.info["actualizado"] = int(time.time())
            escribir_atomico(self.carpeta / "info.json", json.dumps(self.info, separators=(",", ":")).encode())
        self.indice.actualizar(self)

    def terminar(self):
        with self.lock:
            self.cerrar_trozo()
            self.info["en_directo"] = False
            self.guardar()


# ---------------------------------------------------------------- canal

class Canal:
    def __init__(self, nombre, cfg, raiz, indice):
        self.nombre = nombre.lower().strip()
        self.cfg = cfg
        self.raiz = raiz
        self.indice = indice
        self.grab = None
        self.inits = {}
        self.ultimo_aviso = 0.0
        self.retirado = threading.Event()   # quitado de la configuración: acaba lo que graba y para
        self.ultimo_streamlink = 0.0
        self.avisado_sin_grabar = False
        # Lo que enseña estado.json de este canal
        self.estado = {"en_directo": False, "grabando": False, "ultimo_audio": None, "cortes": 0,
                       "sin_grabar_desde": None, "ultimo_error": None}

    # --- avisos

    def aviso(self, texto, *args):
        """Aviso repetible: como mucho uno por minuto en el registro; el último queda en estado.json."""
        self._anotar(texto % args if args else texto)
        if time.time() - self.ultimo_aviso > 60:
            self.ultimo_aviso = time.time()
            log.warning("[%s] " + texto, self.nombre, *args)

    def _anotar(self, texto):
        self.estado["ultimo_error"] = {"t": int(time.time()), "texto": texto[:300]}

    # --- Twitch

    def streamlink(self, url, anotar=True):
        """Dirección del directo o del VOD, o None. Si falla, el motivo queda anotado en el estado del canal (salvo con
        anotar=False: lo del VOD, que no dice nada de si el directo se graba)."""
        avisar = self.aviso if anotar else (lambda texto, *a: log.debug("[%s] " + texto, self.nombre, *a))
        orden = [self.cfg["streamlink"], "--stream-url"]
        try:
            # La sesión de Twitch va en un archivo propio y no en la orden (conf_sesion)
            with conf_sesion(self.cfg.get("oauth_token")) as conf:
                if conf:
                    orden += ["--config", conf]
                r = subprocess.run(orden + [url, "audio_only"], capture_output=True, text=True, timeout=90)
        except FileNotFoundError:
            log.error("No encuentro el programa '%s'. Instálalo o pon su ruta en la configuración.",
                      self.cfg["streamlink"])
            self._anotar("No está streamlink")
            return None
        except subprocess.TimeoutExpired:
            avisar("streamlink no contestó en 90 s (%s).", url)
            return None
        except OSError as e:   # sin sitio para el archivo temporal, sin memoria para lanzarlo…
            avisar("No se pudo lanzar streamlink: %s", e)
            return None
        salida = r.stdout.strip().splitlines()
        if r.returncode != 0 or not salida or not salida[-1].startswith("http"):
            motivo = ((r.stderr or "") + "\n" + (r.stdout or "")).strip().splitlines()
            avisar("streamlink falló (%s): %s", url, motivo[-1] if motivo else "código %d" % r.returncode)
            return None
        return salida[-1]

    def emision(self):
        """Datos de la emisión en curso, None si no emite, o False si no se pudo preguntar."""
        try:
            u = gql("query($l:String!){user(login:$l){stream{id createdAt}}}", {"l": self.nombre})["user"]
            if u is None:
                log.error("[%s] Ese canal no existe en Twitch.", self.nombre)
                return None
            return u["stream"]
        except Exception as e:
            log.debug("[%s] No se pudo consultar el estado: %s", self.nombre, e)
            return False

    def viva(self, grab):
        """La grabación en la que hay que escribir: si el canal ha vuelto a abrir la misma carpeta (la misma emisión,
        tras un corte), la suya; si no, `grab`. Así dos objetos no se pisan info.json."""
        actual = self.grab
        return actual if actual is not None and actual is not grab and actual.carpeta == grab.carpeta else grab

    def resolver_vod(self, grab):
        """Busca el VOD de esta emisión y lee su primer trozo para fijar el desfase exacto."""
        grab = self.viva(grab)   # si el canal volvió a abrir la carpeta, se lee y se escribe en la suya
        try:
            if not grab.info.get("vod_id"):
                u = gql("query($l:String!){user(login:$l){videos(first:8,type:ARCHIVE)"
                        "{edges{node{id recordedAt createdAt}}}}}", {"l": self.nombre})["user"]
                mejor = None
                for e in u["videos"]["edges"]:
                    t = iso_a_unix(e["node"].get("recordedAt") or e["node"].get("createdAt") or "")
                    if t is not None and abs(t - grab.info["inicio"]) < 300:
                        if mejor is None or abs(t - grab.info["inicio"]) < mejor[0]:
                            mejor = (abs(t - grab.info["inicio"]), e["node"]["id"])
                if not mejor:
                    return
                grab = self.viva(grab)
                with grab.lock:
                    grab.info["vod_id"] = mejor[1]
                    grab.guardar()
                log.info("[%s] Esta emisión es el VOD %s", self.nombre, mejor[1])
            if not grab.info.get("ancla_exacta"):
                url = self.streamlink("https://www.twitch.tv/videos/%s" % grab.info["vod_id"], anotar=False)
                if not url:
                    return
                lista = parse_lista(http_get(url).decode("utf-8", "replace"), url)
                if not lista["segs"]:
                    return
                s0 = lista["segs"][0]
                marca, _, _, vuelta = audio_de_trozo(http_get(s0["uri"], timeout=60), self.inicio_de(s0, {}))
                if marca is None:
                    return
                g = self.viva(grab)
                with g.lock:
                    antes = g.info.get("ancla")
                    # Si lo grabado empezó pasada la vuelta de la marca (R9), el ancla estimada va en esa vuelta: la
                    # exacta se pone en la misma, para que «marca − ancla» siga siendo el segundo del VOD
                    marca = desenrollar(marca, antes, vuelta)
                    g.info["ancla"] = round(marca, 5)
                    g.info["ancla_exacta"] = True
                    g.guardar()
                log.info("[%s] Desfase exacto leído del VOD: %.4f s (estimado antes: %s)", self.nombre, marca,
                         "%.4f s" % antes if antes is not None else "ninguno")
        except Exception as e:
            log.debug("[%s] Aún no se pudo resolver el VOD: %s", self.nombre, e)

    def resolver_vod_aparte(self, grab):
        threading.Thread(target=self.resolver_vod, args=(grab,), daemon=True).start()

    def completar(self, grab):
        """El VOD y su ancla, y después los huecos rellenados con el VOD."""
        self.resolver_vod(grab)
        self.rellenar(grab)

    def completar_aparte(self, grab):
        threading.Thread(target=self.completar, args=(grab,), daemon=True).start()

    # --- relleno de huecos con el VOD en curso (S11)

    def rellenar(self, grab, limite=RELLENO_MAX):
        """Rellena los huecos de la grabación con el audio del VOD, que Twitch genera mientras dura el directo y no
        silencia hasta que lo procesa al acabar. Las marcas de tiempo del VOD son las mismas que las del directo (el
        audio va recodificado, pero trama a trama en el mismo sitio). Lo silenciado (-muted) no se usa nunca."""
        grab = self.viva(grab)
        clave = str(grab.carpeta)
        with RELLENANDO_LOCK:   # el candado es de la carpeta: el canal y el repaso pueden tener cada uno su objeto
            candado = RELLENANDO.setdefault(clave, threading.Lock())
        if SIN_ESPACIO.is_set() or not candado.acquire(blocking=False):
            return
        fallos, ultimo = RELLENO_SIN_EXITO.get(clave, (0, 0.0))
        if time.time() - ultimo < min(120 * 2 ** fallos, 6 * 3600):   # tras intentos sin nada, cada vez más espera
            candado.release()
            return
        puestas = 0
        try:
            with grab.lock:
                huecos = grab.huecos()
                vod, ancla, dt = grab.info.get("vod_id"), grab.info.get("ancla"), grab.info.get("dt")
            if not huecos or not vod or not grab.info.get("ancla_exacta") or dt is None:
                return
            url = self.streamlink("https://www.twitch.tv/videos/%s" % vod, anotar=False)
            if not url:
                return
            lista = parse_lista(http_get(url).decode("utf-8", "replace"), url)
            inits = {}
            bajado = 0.0
            # Lo más reciente primero: es lo que suele faltar tras un reinicio, y lo primero que Twitch silenciará
            for a, b in reversed(huecos):
                for s in reversed(lista["segs"]):
                    t0 = s["rel"] + ancla
                    margen = s["dur"] + 1
                    if t0 + s["dur"] <= a - margen or t0 >= b + margen or "muted" in s["uri"].rsplit("/", 1)[-1]:
                        continue
                    m0, dt_vod, tramas, vuelta = audio_de_trozo(http_get(s["uri"], timeout=60),
                                                                self.inicio_de(s, inits))
                    m0 = desenrollar(m0, t0, vuelta)   # el VOD de un maratón también da la vuelta (R9)
                    bajado += s["dur"]
                    if tramas and abs(m0 - t0) > RELLENO_DESVIO:
                        # Otra línea de tiempo (una reconexión, Twitch renumerando): mejor un hueco que audio fuera de
                        # su sitio
                        log.warning("[%s] El VOD no cuadra con la grabación en %.0f s (%.1f s de diferencia); ese "
                                    "trozo no se usa", self.nombre, t0 - ancla, m0 - t0)
                    elif tramas:
                        puestas += self.viva(grab).rellenar(a, b, m0, dt_vod, tramas)
                    # Tope de lo puesto y de lo bajado: si no cabe nada, no se baja el VOD entero cada vez
                    if puestas * dt >= limite or bajado >= 2 * limite or PARAR.is_set() or SIN_ESPACIO.is_set():
                        break
                if puestas * dt >= limite or bajado >= 2 * limite or PARAR.is_set() or SIN_ESPACIO.is_set():
                    break
            if puestas:
                log.info("[%s] Hueco rellenado con el VOD en curso: %.0f s de audio", self.nombre, puestas * dt)
        except Exception as e:   # no es un fallo de la grabación: no va al estado del canal
            log.warning("[%s] No se pudo rellenar un hueco con el VOD: %s", self.nombre, e)
        finally:
            RELLENO_SIN_EXITO[clave] = (0, 0.0) if puestas else (fallos + 1, time.time())
            candado.release()

    def rellenar_aparte(self, grab):
        threading.Thread(target=self.rellenar, args=(grab,), daemon=True).start()

    @staticmethod
    def inicio_de(s, inits):
        """Lo que dice el trozo de inicio fMP4 de un trozo (guardado en `inits`), o None si es MPEG-TS."""
        if not s["mapa"]:
            return None
        if s["mapa"] not in inits:
            if len(inits) > 8:
                inits.clear()
            inits[s["mapa"]] = info_init(http_get(s["mapa"]))
        return inits[s["mapa"]]

    # --- grabación

    def procesar(self, s, lista, pdt0, emision):
        if SIN_ESPACIO.is_set():
            self.aviso("Disco casi lleno: no se guarda audio hasta que haya espacio libre.")
            return
        m, dt, tramas, vuelta = audio_de_trozo(http_get(s["uri"]), self.inicio_de(s, self.inits))
        if not tramas:
            return

        t_lista = None
        if lista["elapsed"] is not None:
            t_lista = lista["elapsed"] + ((s["pdt"] - pdt0) if s["pdt"] is not None and pdt0 is not None else s["rel"])

        if self.grab is None:
            if t_lista is not None and s["pdt"] is not None:
                inicio = s["pdt"] - t_lista
            elif emision and iso_a_unix(emision.get("createdAt") or ""):
                inicio = iso_a_unix(emision["createdAt"])
            else:
                inicio = time.time()
            self.grab = Grabacion(self.raiz, self.nombre, inicio, self.cfg["segundos_por_trozo"], self.indice, dt)
            log.info("[%s] Grabando en %s", self.nombre, self.grab.carpeta)
        elif not mismo_dt(self.grab.info["dt"], dt):
            self.otra_parte(dt)
        g = self.grab
        with g.lock:
            if g.info["dt"] is None:
                g.info["dt"] = dt
            # La marca da la vuelta a las 25-26 h (R9): se pone en la vuelta de donde debería caer (por la lista; si
            # no, por la hora del trozo, que vale aunque haya habido un corte largo; si no, tras lo ya grabado)
            if g.info["ancla"] is not None and t_lista is not None:
                m = desenrollar(m, g.info["ancla"] + t_lista, vuelta)
            elif g.info["ancla"] is not None and s["pdt"] is not None:
                m = desenrollar(m, g.info["ancla"] + (s["pdt"] - g.info["inicio"]), vuelta)
            elif g.buf_n or g.info["trozos"]:
                m = desenrollar(m, g.fin(), vuelta)
            if g.info["ancla"] is None:
                if t_lista is not None:
                    g.info["ancla"] = round(m - t_lista, 5)
                elif s["pdt"] is not None:
                    g.info["ancla"] = round(m - (s["pdt"] - g.info["inicio"]), 5)
            ancla = g.info["ancla"]
        if ancla is not None and t_lista is not None:
            desv = (m - ancla) - t_lista
            if abs(desv) > 30:
                self.aviso("Trozo con una línea de tiempo distinta (%.0f s de diferencia); se descarta.", desv)
                return
            if abs(desv) > 1:
                self.aviso("Las marcas de tiempo se desvían %.2f s de lo esperado.", desv)
        g.anadir(m, tramas)
        self.estado["ultimo_audio"] = int(time.time())

        if time.time() - g.ultimo_intento_vod > 120:
            if not g.info.get("vod_id") or not g.info.get("ancla_exacta"):
                g.ultimo_intento_vod = time.time()
                self.resolver_vod_aparte(g)
            elif g.huecos():
                g.ultimo_intento_vod = time.time()
                self.rellenar_aparte(g)

    def otra_parte(self, dt):
        """El formato del audio cambió a mitad de emisión (R10): la grabación de antes se cierra y lo que llega sigue en
        otra de la misma emisión (o en la de ese formato, si ya la hubo), con el mismo VOD y la misma ancla."""
        antes = self.grab
        log.error("[%s] El formato del audio cambió a mitad de emisión (%.6f -> %.6f s por trama): sigo grabando en "
                  "una grabación aparte.", self.nombre, antes.info["dt"], dt)
        self._anotar("El formato del audio cambió a mitad de emisión: sigue en una grabación aparte")
        antes.terminar()   # guardada: la nueva parte lee de ella su VOD y su ancla
        self.grab = Grabacion(self.raiz, self.nombre, antes.info["inicio"], self.cfg["segundos_por_trozo"],
                              self.indice, dt)
        log.info("[%s] Grabando en %s", self.nombre, self.grab.carpeta)

    def sesion(self, url, emision):
        """Graba desde la lista del directo. Devuelve por qué acabó: fin, caducada, sin_respuesta o parada."""
        ultimo = -1
        fallos = 0
        ultima_lista = time.time()
        while not PARAR.is_set():
            try:
                txt = http_get(url, intentos=1).decode("utf-8", "replace")
                fallos = 0
                ultima_lista = time.time()
            except Exception as e:
                if isinstance(e, urllib.error.HTTPError) and e.code in (403, 404, 410):
                    # La dirección caducó: se pide otra en el acto en vez de esperar ocho fallos
                    log.info("[%s] La dirección del directo caducó (%d); pido otra.", self.nombre, e.code)
                    return "caducada"
                fallos += 1
                # Con fallos o sin respuesta, otra dirección pronto: cada segundo de espera es audio que no se graba
                if fallos >= LISTA_FALLOS or time.time() - ultima_lista > LISTA_SIN_RESPUESTA:
                    log.info("[%s] La lista dejó de responder (%s).", self.nombre, e)
                    return "sin_respuesta"
                PARAR.wait(2)
                continue
            lista = parse_lista(txt, url)
            pdt0 = lista["segs"][0]["pdt"] if lista["segs"] else None
            for s in lista["segs"]:
                if s["seq"] <= ultimo:
                    continue
                if ultimo >= 0 and s["seq"] > ultimo + 1:
                    self.estado["cortes"] += 1
                    self.aviso("Se perdieron %d trozos (red lenta o corte).", s["seq"] - ultimo - 1)
                ultimo = s["seq"]
                if s["anuncio"]:
                    continue
                try:
                    self.procesar(s, lista, pdt0, emision)
                except Exception as e:
                    self.aviso("No se pudo guardar un trozo: %s", e)
                if PARAR.is_set():
                    return "parada"
            if lista["fin"]:
                return "fin"
            PARAR.wait(2)
        return "parada"

    def bucle(self):
        self.ultimo_streamlink = 0.0
        while not PARAR.is_set() and not self.retirado.is_set():
            try:
                self.vuelta()
            except Exception:   # nada debe dejar el canal sin vigilar: se anota y se sigue
                log.exception("[%s] Error inesperado vigilando el canal", self.nombre)
                PARAR.wait(self.cfg["segundos_entre_comprobaciones"])

    def vuelta(self):
        """Una vuelta de vigilancia: si emite, graba hasta que acabe la sesión."""
        espera = self.cfg["segundos_entre_comprobaciones"]
        em = self.emision()
        if em is not False:
            self.estado["en_directo"] = bool(em)
        if em is None:   # seguro que no emite (un fallo al preguntar no cuenta)
            self.estado["sin_grabar_desde"] = None
        if em is None or (em is False and time.time() - self.ultimo_streamlink < 180):
            PARAR.wait(espera)
            return
        self.ultimo_streamlink = time.time()
        url = self.streamlink("https://www.twitch.tv/" + self.nombre)
        if not url:
            if em:  # en directo y sin grabarse: se reintenta pronto y, si sigue, es un error
                if self.estado["sin_grabar_desde"] is None:
                    self.estado["sin_grabar_desde"] = int(time.time())
                    self.avisado_sin_grabar = False
                desde = self.estado["sin_grabar_desde"]
                if time.time() - desde >= SIN_GRABAR_AVISO and not self.avisado_sin_grabar:
                    self.avisado_sin_grabar = True   # una vez por episodio, no cada 15 s
                    log.error("[%s] Lleva %d min en directo sin grabarse: %s", self.nombre,
                              (time.time() - desde) // 60, (self.estado["ultimo_error"] or {}).get("texto"))
                PARAR.wait(min(espera, 15))
            else:
                PARAR.wait(espera)
            return
        self.estado["sin_grabar_desde"] = None
        log.info("[%s] En directo. Empiezo a grabar el audio.", self.nombre)
        self.grab = None
        self.inits.clear()
        self.estado["grabando"] = True
        motivo = "error"
        try:
            motivo = self.sesion(url, em or None)
        except Exception:
            log.exception("[%s] Error inesperado grabando", self.nombre)
        self.estado["grabando"] = False
        if self.grab is not None:
            g = self.grab
            g.terminar()
            # Buscar el VOD lleva hasta un minuto: aparte, para no dejar un hueco si el directo sigue, y nunca
            # al apagar (lo hará el repaso al volver).
            if not PARAR.is_set():
                self.completar_aparte(g)
            with g.lock:
                dur = sum(n for _, _, n in g.info["trozos"]) * (g.info["dt"] or 0)
            log.info("[%s] Fin de la sesión (%s). Audio guardado: %.1f min.", self.nombre, motivo, dur / 60)
        PARAR.wait(1 if motivo == "caducada" else 5)


# ---------------------------------------------------------------- configuración y estado

DEFECTO = {"canales": [], "carpeta": "datos", "grabaciones_maximas": 180, "disco_maximo_pct": 90,
           "segundos_por_trozo": 30, "segundos_entre_comprobaciones": 45, "streamlink": "streamlink",
           "oauth_token": ""}
VIEJAS = ("dias_retencion", "gb_libres_minimos")   # opciones de antes de 2c (borrar por días): ya no valen
NUEVAS = ("grabaciones_maximas", "disco_maximo_pct")


def leer_config(ruta):
    cfg = dict(DEFECTO)
    cfg.update(json.loads(Path(ruta).read_text("utf-8")))
    for v in VIEJAS:
        cfg.pop(v, None)
    cfg["canales"] = sorted({c.lower().strip() for c in cfg["canales"] if c.strip()})
    return cfg


def migrar_config(ruta):
    """Quita de `config.json` las opciones viejas y pone las nuevas con su valor de fábrica, sin tocar lo demás ni su
    dueño y permisos (lleva la sesión de Twitch). Devuelve si cambió algo. Lo usa `actualizar.sh`."""
    ruta = Path(ruta)
    datos = json.loads(ruta.read_text("utf-8"))
    nuevo = {k: v for k, v in datos.items() if k not in VIEJAS}
    for k in NUEVAS:
        nuevo.setdefault(k, DEFECTO[k])
    if nuevo == datos:
        return False
    st = ruta.stat()
    # Con los permisos y el dueño del bueno desde antes de cambiarlo: lleva la sesión de Twitch
    escribir_atomico(ruta, (json.dumps(nuevo, indent=2, ensure_ascii=False) + "\n").encode("utf-8"),
                     modo=st.st_mode & 0o7777, dueno=(st.st_uid, st.st_gid))
    return True


class Vigilante:
    """Los canales en marcha: arranca los que se añaden a la configuración y retira los que se quitan."""

    def __init__(self, cfg, raiz, indice, arrancar=True):
        self.cfg = cfg
        self.raiz = raiz
        self.indice = indice
        self.arrancar = arrancar   # False en las pruebas: los canales no salen a Twitch
        self.canales = {}
        self.hilos = {}

    def poner(self, nombres):
        nombres = {n.lower().strip() for n in nombres}
        # Los retirados que ya acabaron se olvidan (si vuelven a estar en la lista, se arrancan de nuevo abajo)
        for n in [n for n, h in self.hilos.items() if self.canales[n].retirado.is_set() and not self._vivo(h)]:
            del self.canales[n], self.hilos[n]
        for n in sorted(set(self.canales)):
            c = self.canales[n]
            if n not in nombres and not c.retirado.is_set():
                c.retirado.set()
                log.info("Canal %s quitado de la configuración: termina lo que graba y deja de vigilarlo", n)
            elif n in nombres and c.retirado.is_set():
                c.retirado.clear()   # vuelto a poner antes de que acabara
        for n in sorted(nombres - set(self.canales)):
            self.canales[n] = Canal(n, self.cfg, self.raiz, self.indice)
            self._arrancar(n)
            log.info("Vigilando el canal %s", n)
        for n, h in list(self.hilos.items()):   # un hilo que se murió sin estar retirado vuelve a arrancar
            if self.arrancar and not h.is_alive() and not self.canales[n].retirado.is_set():
                log.error("El canal %s había dejado de vigilarse; vuelvo a arrancarlo", n)
                self._arrancar(n)

    def _arrancar(self, n):
        h = self.hilos[n] = threading.Thread(target=self.canales[n].bucle, name=n)
        if self.arrancar:
            h.start()

    def _vivo(self, h):
        return h.is_alive() if self.arrancar else False

    def canal(self, nombre):
        """El canal en marcha, o uno de paso (para buscar el VOD de un canal ya quitado)."""
        return self.canales.get(nombre) or Canal(nombre, self.cfg, self.raiz, self.indice)

    def repasar(self):
        """Las grabaciones de las últimas horas sin VOD, sin ancla exacta o con huecos lo vuelven a intentar."""
        for nombre, carpeta in self.indice.por_repasar():
            if PARAR.is_set():
                return
            try:
                self.canal(nombre).completar(Grabacion.abrir(carpeta, self.indice))
            except Exception as e:
                log.debug("No se pudo repasar %s: %s", carpeta, e)

    def esperar(self, timeout):
        for h in list(self.hilos.values()):
            if h.is_alive():
                h.join(timeout=timeout)


def estado(vigilante, libre, arranque, ahora=None):
    """Lo que enseña estado.json: cómo está el grabador, para la app y la extensión."""
    ahora = int(time.time() if ahora is None else ahora)
    return {"v": 1, "version": VERSION, "latido": ahora, "arranque": int(arranque),
            "gb_libres": None if libre is None else round(libre, 1), "sin_espacio": SIN_ESPACIO.is_set(),
            "canales": {n: dict(c.estado) for n, c in sorted(vigilante.canales.items())}}


# ---------------------------------------------------------------- principal

def main():
    ap = argparse.ArgumentParser(description="Graba el audio de directos de Twitch para recuperarlo en el VOD.")
    ap.add_argument("--config", help="archivo de configuración JSON (se relee solo cada minuto)")
    ap.add_argument("--canal", action="append", help="canal a vigilar (se puede repetir)")
    ap.add_argument("--carpeta", help="carpeta donde guardar las grabaciones")
    ap.add_argument("--streamlink", help="ruta del programa streamlink")
    ap.add_argument("--detalle", action="store_true", help="registro más detallado")
    ap.add_argument("--version", action="store_true", help="dice la versión y sale")
    ap.add_argument("--migrar-config", metavar="RUTA", help="pone al día config.json (lo usa actualizar.sh) y sale")
    a = ap.parse_args()
    if a.version:
        print(VERSION)
        return
    if a.migrar_config:
        print("cambiada" if migrar_config(a.migrar_config) else "al día")
        return

    cfg = leer_config(a.config) if a.config else dict(DEFECTO)
    if a.canal:
        cfg["canales"] = a.canal
    if a.carpeta:
        cfg["carpeta"] = a.carpeta
    if a.streamlink:
        cfg["streamlink"] = a.streamlink
    raiz = Path(cfg["carpeta"]).resolve()

    logging.basicConfig(level=logging.DEBUG if a.detalle else logging.INFO,
                        format="%(asctime)s %(levelname)s %(message)s", datefmt="%Y-%m-%d %H:%M:%S")
    if not cfg["canales"]:
        if not a.config:
            ap.error("Indica al menos un canal (en la configuración o con --canal).")
        # Sin canales en config.json se sigue: se relee cada minuto, y la limpieza y estado.json siguen en marcha
        # (salir haría que systemd lo relanzara cada 10 s para siempre)
        log.warning("No hay canales en %s: espero a que se añada alguno.", a.config)

    raiz.mkdir(parents=True, exist_ok=True)
    indice = Indice(raiz)
    log.info("Grabador %s", VERSION)

    def parar(*_):
        PARAR.set()
    signal.signal(signal.SIGINT, parar)
    signal.signal(signal.SIGTERM, parar)

    vigilante = Vigilante(cfg, raiz, indice)
    vigilante.poner(cfg["canales"])
    log.info("Grabaciones en %s", raiz)

    arranque = time.time()
    ultima_limpieza = ultimo_espacio = ultima_config = ultimo_estado = 0.0
    ultimo_repaso = time.time() - 11 * 60   # el primero, al minuto de arrancar
    repaso = None
    libre = None
    while not PARAR.is_set():
        ahora = time.time()
        # Primero el espacio: con el disco lleno es lo único que hace sitio (R11)
        if ahora - ultimo_espacio > 60:
            ultimo_espacio = ahora
            try:
                libre = indice.liberar(cfg["disco_maximo_pct"])
                if libre < 0.5 and not SIN_ESPACIO.is_set():
                    log.error("Disco casi lleno (%.2f GB libres) y no queda nada antiguo que borrar.", libre)
                    SIN_ESPACIO.set()
                elif libre >= 1 and SIN_ESPACIO.is_set():
                    log.info("Vuelve a haber espacio (%.1f GB libres): se reanuda la grabación.", libre)
                    SIN_ESPACIO.clear()
            except Exception as e:
                log.warning("No se pudo comprobar el espacio en disco: %s", e)
        if ahora - ultima_limpieza > 3600:
            ultima_limpieza = ahora
            try:
                indice.limpiar(cfg["grabaciones_maximas"])
            except Exception as e:   # nada aquí puede tumbar el grabador
                log.warning("No se pudo limpiar las grabaciones antiguas: %s", e)
        if a.config and ahora - ultima_config > 60:   # cambiar canales u opciones sin reiniciar
            ultima_config = ahora
            try:
                nueva = leer_config(a.config)
                if nueva["carpeta"] != cfg["carpeta"]:
                    log.warning("Cambiar la carpeta de las grabaciones necesita reiniciar el grabador.")
                nueva["carpeta"] = cfg["carpeta"]
                for opcion in ("canales", "streamlink"):   # lo dado en la orden manda
                    if getattr(a, "canal" if opcion == "canales" else opcion):
                        nueva[opcion] = cfg[opcion]
                cfg.update(nueva)   # el mismo diccionario que leen los canales
            except Exception as e:
                log.warning("No se pudo leer la configuración (%s); sigo con la de antes.", e)
            vigilante.poner(cfg["canales"])
        if ahora - ultimo_repaso > 12 * 60 and (repaso is None or not repaso.is_alive()):
            ultimo_repaso = ahora
            repaso = threading.Thread(target=vigilante.repasar, daemon=True)
            repaso.start()
        if ahora - ultimo_estado > 30:
            ultimo_estado = ahora
            try:
                escribir_atomico(raiz / "estado.json", json.dumps(
                    estado(vigilante, libre, arranque), separators=(",", ":")).encode())
            except Exception as e:
                log.warning("No se pudo escribir estado.json: %s", e)
        PARAR.wait(1)
    vigilante.esperar(20)
    log.info("Grabador detenido.")


if __name__ == "__main__":
    main()
