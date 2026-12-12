"""Las grabaciones en disco: el índice que leen la app y la extensión (`Indice`, `indice.json`), cada grabación con su
`info.json` y sus trozos (`Grabacion`) y sus huecos. Lo que se rellena con el VOD lleva aquí su estado por carpeta
(`RELLENANDO`, `RELLENO_SIN_EXITO`), que comparten el índice al borrar y `canal.py` al rellenar.
"""
import json
import logging
import math
import shutil
import threading
import time
from pathlib import Path

from disco import escribir_atomico

HORAS_REPASO_VOD = 72             # horas durante las que se sigue buscando el VOD de una grabación y rellenando
RELLENO_SIN_EXITO = {}            # carpeta -> (intentos seguidos sin poner nada, cuándo el último)
RELLENANDO = {}                   # carpeta -> candado: un solo relleno a la vez por carpeta, sea cual sea el objeto
RELLENANDO_LOCK = threading.Lock()
log = logging.getLogger("grabador")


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
