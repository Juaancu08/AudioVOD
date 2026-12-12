#!/usr/bin/env python3
"""Grabador de audio de directos de Twitch.

Vigila uno o varios canales y, cuando emiten, guarda SOLO el audio del directo
en trozos .aac junto con la marca de tiempo interna de cada trozo. Esa marca es
la misma que usa después el VOD, así que la extensión puede colocar cada trozo
en el segundo exacto del VOD.

Solo necesita Python 3.8+ y el programa `streamlink` (que se encarga de pedir a
Twitch la dirección de la emisión). Aquí, la configuración, los canales en marcha y el bucle
principal; cada canal, en `canal.py`; las grabaciones y el índice, en `grabaciones.py`; lo que se pide
a Twitch, en `red.py`; la lectura de los formatos, en `formatos.py`, y la escritura a disco, en `disco.py`.

Uso:
    python3 grabador.py --config config.json
    python3 grabador.py --canal nombre --carpeta datos      (pruebas en el PC; se sirve con tools/puerta_local.py)
    python3 grabador.py --version
"""
import argparse
import json
import logging
import signal
import threading
import time
from pathlib import Path

from canal import SIN_ESPACIO, Canal
from disco import escribir_atomico
from grabaciones import Grabacion, Indice
from red import PARAR


# Sube con cada cambio del grabador: la enseñan el registro y `estado.json`, y la comprueba `actualizar.sh`.
VERSION = "2.2.1"
log = logging.getLogger("grabador")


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
