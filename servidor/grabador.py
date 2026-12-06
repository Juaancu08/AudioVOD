#!/usr/bin/env python3
"""Grabador de audio de directos de Twitch.

Vigila uno o varios canales y, cuando emiten, guarda SOLO el audio del directo
en trozos .aac junto con la marca de tiempo interna de cada trozo. Esa marca es
la misma que usa después el VOD, así que la extensión puede colocar cada trozo
en el segundo exacto del VOD.

Solo necesita Python 3.8+ y el programa `streamlink` (que se encarga de pedir a
Twitch la dirección de la emisión).

Uso:
    python3 grabador.py --config config.json
    python3 grabador.py --canal nombre --carpeta datos --servir 8787   (pruebas en el PC)
"""
import argparse
import functools
import http.server
import json
import logging
import math
import os
import re
import shutil
import signal
import struct
import subprocess
import threading
import time
import urllib.error
import urllib.request
from calendar import timegm
from pathlib import Path
from urllib.parse import urljoin

CLIENT_ID = "kimne78kx3ncx6brgo4mv6wki5h1ko"  # identificador público de la web de Twitch
UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"
FRECUENCIAS = [96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000, 7350]
PARAR = threading.Event()
SIN_ESPACIO = threading.Event()   # el disco está casi lleno: no se guarda audio hasta que haya sitio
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


def iso_a_unix(s):
    m = re.match(r"(\d{4})-(\d\d)-(\d\d)T(\d\d):(\d\d):(\d\d)(\.\d+)?", s.strip())
    if not m:
        return None
    base = timegm(tuple(int(x) for x in m.groups()[:6]) + (0, 0, 0))
    return base + (float(m.group(7)) if m.group(7) else 0.0)


def unix_a_nombre(t):
    return time.strftime("%Y%m%dT%H%M%SZ", time.gmtime(t))


# ---------------------------------------------------------------- lista HLS

def parse_lista(txt, url):
    r = {"seq": 0, "elapsed": None, "fin": False, "segs": []}
    anuncios = []
    mapa = pdt = None
    dur = 0.0
    titulo = ""
    rel = 0.0
    for l in txt.splitlines():
        l = l.strip()
        if not l:
            continue
        if l.startswith("#EXT-X-MEDIA-SEQUENCE:"):
            r["seq"] = int(l.split(":", 1)[1])
        elif l.startswith("#EXT-X-TWITCH-ELAPSED-SECS:"):
            r["elapsed"] = float(l.split(":", 1)[1])
        elif l.startswith("#EXT-X-ENDLIST"):
            r["fin"] = True
        elif l.startswith("#EXT-X-MAP:"):
            m = re.search(r'URI="([^"]+)"', l)
            mapa = urljoin(url, m.group(1)) if m else None
        elif l.startswith("#EXT-X-PROGRAM-DATE-TIME:"):
            pdt = iso_a_unix(l.split(":", 1)[1])
        elif l.startswith("#EXT-X-DATERANGE:") and "stitched-ad" in l:
            ini = re.search(r'START-DATE="([^"]+)"', l)
            d = re.search(r"[,:]DURATION=([\d.]+)", l)
            if ini and iso_a_unix(ini.group(1)) is not None:
                t0 = iso_a_unix(ini.group(1))
                anuncios.append((t0, t0 + (float(d.group(1)) if d else 30.0)))
        elif l.startswith("#EXTINF:"):
            partes = l[8:].split(",", 1)
            dur = float(partes[0])
            titulo = partes[1] if len(partes) > 1 else ""
        elif not l.startswith("#"):
            r["segs"].append({"seq": r["seq"] + len(r["segs"]), "dur": dur, "titulo": titulo,
                              "uri": urljoin(url, l), "pdt": pdt, "mapa": mapa, "rel": rel})
            rel += dur
            if pdt is not None:
                pdt += dur
            titulo = ""
    for s in r["segs"]:
        s["anuncio"] = s["titulo"].startswith("Amazon") or (
            s["pdt"] is not None and any(a - 0.5 <= s["pdt"] < b for a, b in anuncios))
    return r


# ---------------------------------------------------------------- fMP4

def cajas(b, ini=0, fin=None):
    fin = len(b) if fin is None else fin
    p = ini
    while p + 8 <= fin:
        tam, tipo = struct.unpack(">I4s", b[p:p + 8])
        cab = 8
        if tam == 1:
            tam = struct.unpack(">Q", b[p + 8:p + 16])[0]
            cab = 16
        elif tam == 0:
            tam = fin - p
        if tam < cab:
            return
        yield tipo, p + cab, min(p + tam, fin), p
        p += tam


def buscar(b, ruta, ini=0, fin=None):
    for t, a, z, _ in cajas(b, ini, fin):
        if t == ruta[0]:
            if len(ruta) == 1:
                return a, z
            r = buscar(b, ruta[1:], a, z)
            if r:
                return r
    return None


def _descriptor(b, q):
    etiqueta = b[q]
    q += 1
    n = 0
    for _ in range(4):
        c = b[q]
        q += 1
        n = (n << 7) | (c & 0x7F)
        if not c & 0x80:
            break
    return etiqueta, q, n


def info_init(init):
    """Lee del trozo de inicio fMP4: (escala de tiempo, perfil ADTS, índice de frecuencia, canales, Hz)."""
    moov = buscar(init, [b"moov"])
    if not moov:
        raise ValueError("trozo de inicio sin moov")
    for t, ta, tz, _ in cajas(init, *moov):
        if t != b"trak":
            continue
        hd = buscar(init, [b"mdia", b"hdlr"], ta, tz)
        if not hd or init[hd[0] + 8:hd[0] + 12] != b"soun":
            continue
        md = buscar(init, [b"mdia", b"mdhd"], ta, tz)
        v = init[md[0]]
        escala = struct.unpack(">I", init[md[0] + (20 if v == 1 else 12):md[0] + (24 if v == 1 else 16)])[0]
        sd = buscar(init, [b"mdia", b"minf", b"stbl", b"stsd"], ta, tz)
        p = sd[0] + 8
        tam = struct.unpack(">I", init[p:p + 4])[0]
        es = buscar(init, [b"esds"], p + 36, p + tam)
        if not es:
            raise ValueError("pista de audio sin esds (¿no es AAC?)")
        q = es[0] + 4
        _, q, _ = _descriptor(init, q)          # ES_Descriptor
        q += 2
        fl = init[q]
        q += 1
        if fl & 0x80:
            q += 2
        if fl & 0x40:
            q += 1 + init[q]
        if fl & 0x20:
            q += 2
        _, q, _ = _descriptor(init, q)          # DecoderConfigDescriptor
        q += 13
        _, q, n = _descriptor(init, q)          # AudioSpecificConfig
        asc = bytes(init[q:q + n]).ljust(8, b"\0")
        bits = int.from_bytes(asc[:8], "big")
        pos = [64]

        def leer(k):
            pos[0] -= k
            return (bits >> pos[0]) & ((1 << k) - 1)

        aot = leer(5)
        if aot == 31:
            aot = 32 + leer(6)
        fi = leer(4)
        if fi == 15:
            raise ValueError("frecuencia de audio no estándar")
        ch = leer(4)
        if aot in (5, 29):  # HE-AAC declarado: el núcleo sigue siendo AAC-LC
            aot = 2
        if not 1 <= aot <= 4 or not 1 <= ch <= 7:
            raise ValueError("formato de audio no soportado (tipo %d, canales %d)" % (aot, ch))
        return escala, aot - 1, fi, ch, FRECUENCIAS[fi]
    raise ValueError("trozo de inicio sin pista de audio")


def muestras_fmp4(seg):
    """Devuelve (marca inicial en ticks, duración de trama en ticks o None, [tramas AAC crudas])."""
    tramas = []
    primera = durt = None
    for t, a, z, p0 in cajas(seg):
        if t != b"moof":
            continue
        traf = buscar(seg, [b"traf"], a, z)
        if not traf:
            continue
        ta, tz = traf
        tfhd = buscar(seg, [b"tfhd"], ta, tz)
        fl = struct.unpack(">I", seg[tfhd[0]:tfhd[0] + 4])[0] & 0xFFFFFF
        q = tfhd[0] + 8
        if fl & 1:
            q += 8
        if fl & 2:
            q += 4
        ddur = dtam = None
        if fl & 8:
            ddur = struct.unpack(">I", seg[q:q + 4])[0]
            q += 4
        if fl & 0x10:
            dtam = struct.unpack(">I", seg[q:q + 4])[0]
            q += 4
        tfdt = buscar(seg, [b"tfdt"], ta, tz)
        trun = buscar(seg, [b"trun"], ta, tz)
        if not tfdt or not trun:
            continue
        v = seg[tfdt[0]]
        base = struct.unpack(">Q", seg[tfdt[0] + 4:tfdt[0] + 12])[0] if v == 1 else \
            struct.unpack(">I", seg[tfdt[0] + 4:tfdt[0] + 8])[0]
        if primera is None:
            primera = base
        q = trun[0]
        tf = struct.unpack(">I", seg[q:q + 4])[0] & 0xFFFFFF
        n = struct.unpack(">I", seg[q + 4:q + 8])[0]
        q += 8
        desp = 0
        if tf & 1:
            desp = struct.unpack(">i", seg[q:q + 4])[0]
            q += 4
        if tf & 4:
            q += 4
        pos = p0 + desp
        for _ in range(n):
            dur, tam = ddur, dtam
            if tf & 0x100:
                dur = struct.unpack(">I", seg[q:q + 4])[0]
                q += 4
            if tf & 0x200:
                tam = struct.unpack(">I", seg[q:q + 4])[0]
                q += 4
            if tf & 0x400:
                q += 4
            if tf & 0x800:
                q += 4
            if tam is None or pos + tam > len(seg):
                raise ValueError("trozo fMP4 truncado o con formato inesperado")
            if durt is None:
                durt = dur
            tramas.append(bytes(seg[pos:pos + tam]))
            pos += tam
    return primera, durt, tramas


def cab_adts(perfil, fi, ch, n):
    largo = n + 7
    return bytes([0xFF, 0xF1, (perfil << 6) | (fi << 2) | (ch >> 2), ((ch & 3) << 6) | (largo >> 11),
                  (largo >> 3) & 0xFF, ((largo & 7) << 5) | 0x1F, 0xFC])


# ---------------------------------------------------------------- MPEG-TS

def tramas_ts(data):
    """Saca el audio de un .ts: (marca de la primera trama en s, Hz, [tramas ADTS])."""
    pid_audio = None
    pts0 = None
    es = bytearray()
    for i in range(0, len(data) - 187, 188):
        if data[i] != 0x47:
            continue
        pusi = data[i + 1] & 0x40
        pid = ((data[i + 1] & 0x1F) << 8) | data[i + 2]
        afc = (data[i + 3] >> 4) & 3
        off = i + 4
        if afc & 2:
            off += 1 + data[off]
        if not (afc & 1) or off >= i + 188:
            continue
        fin = i + 188
        if pusi:
            if data[off:off + 3] != b"\x00\x00\x01" or not 0xC0 <= data[off + 3] <= 0xDF:
                continue
            if pid_audio is None:
                pid_audio = pid
            if pid != pid_audio:
                continue
            if pts0 is None and data[off + 7] & 0x80:
                b = data[off + 9:off + 14]
                pts0 = (((b[0] >> 1) & 7) << 30 | b[1] << 22 | (b[2] >> 1) << 15 | b[3] << 7 | b[4] >> 1) / 90000.0
            es += data[off + 9 + data[off + 8]:fin]
        elif pid == pid_audio:
            es += data[off:fin]
    tramas = []
    hz = None
    q = 0
    while q + 7 <= len(es):
        if es[q] != 0xFF or (es[q + 1] & 0xF6) != 0xF0:
            q += 1
            continue
        largo = ((es[q + 3] & 3) << 11) | (es[q + 4] << 3) | (es[q + 5] >> 5)
        if largo < 7 or q + largo > len(es):
            break
        if hz is None:
            hz = FRECUENCIAS[min((es[q + 2] >> 2) & 15, 12)]
        tramas.append(bytes(es[q:q + largo]))
        q += largo
    return pts0, hz, tramas


def primera_marca(datos, init):
    """Marca interna (s) de la primera trama de audio de un trozo, sea fMP4 o TS."""
    if init is not None:
        escala = info_init(init)[0]
        primera, _, _ = muestras_fmp4(datos)
        return None if primera is None else primera / escala
    return tramas_ts(datos)[0]


# ---------------------------------------------------------------- disco

def escribir_atomico(ruta, datos):
    tmp = ruta.with_name(ruta.name + ".tmp")
    with open(tmp, "wb") as f:
        f.write(datos)
    os.replace(tmp, ruta)


class Indice:
    """indice.json: la lista de grabaciones que consulta la extensión."""

    def __init__(self, raiz):
        self.raiz = raiz
        self.lock = threading.Lock()
        self.datos = {}
        for f in sorted(raiz.glob("*/*/info.json")):
            try:
                info = json.loads(f.read_text("utf-8"))
                if info.get("en_directo"):  # quedó a medias en un apagado
                    info["en_directo"] = False
                    escribir_atomico(f, json.dumps(info, separators=(",", ":")).encode())
                self.datos[f.parent.parent.name + "/" + f.parent.name] = self._resumen(info, f.parent.name)
            except Exception as e:
                log.warning("No se pudo leer %s: %s", f, e)
        self._escribir()

    @staticmethod
    def _resumen(info, carpeta):
        return {"canal": info["canal"], "carpeta": carpeta, "inicio": info["inicio"],
                "vod_id": info.get("vod_id"), "en_directo": bool(info.get("en_directo"))}

    def _escribir(self):
        lista = sorted(self.datos.values(), key=lambda g: -g["inicio"])
        escribir_atomico(self.raiz / "indice.json",
                         json.dumps({"v": 1, "grabaciones": lista}, separators=(",", ":")).encode())

    def actualizar(self, grab):
        with self.lock:
            self.datos[grab.clave] = self._resumen(grab.info, grab.carpeta.name)
            self._escribir()

    def limpiar(self, dias):
        if dias <= 0:
            return
        limite = time.time() - dias * 86400
        with self.lock:
            for clave, g in list(self.datos.items()):
                if g["inicio"] < limite and not g["en_directo"]:
                    shutil.rmtree(self.raiz / clave, ignore_errors=True)
                    del self.datos[clave]
                    log.info("Borrada la grabación antigua %s", clave)
            self._escribir()

    def liberar(self, gb_minimos):
        """Si queda poco disco, borra las grabaciones terminadas más antiguas. Devuelve los GB libres."""
        libre = shutil.disk_usage(self.raiz).free / 2**30
        if libre >= gb_minimos:
            return libre
        with self.lock:
            for clave, g in sorted(self.datos.items(), key=lambda par: par[1]["inicio"]):
                if libre >= gb_minimos:
                    break
                if g["en_directo"]:
                    continue
                shutil.rmtree(self.raiz / clave, ignore_errors=True)
                del self.datos[clave]
                libre = shutil.disk_usage(self.raiz).free / 2**30
                log.warning("Poco espacio en disco: borrada la grabación más antigua %s (quedan %.1f GB libres)",
                            clave, libre)
            self._escribir()
        return libre


class Grabacion:
    def __init__(self, raiz, canal, inicio, seg_trozo, indice):
        self.lock = threading.RLock()
        self.indice = indice
        self.seg_trozo = seg_trozo
        self.buf = bytearray()
        self.buf_m = 0.0
        self.buf_n = 0
        self.ultimo_intento_vod = 0.0
        base = raiz / canal
        base.mkdir(parents=True, exist_ok=True)
        self.carpeta = None
        for d in base.iterdir():  # ¿ya existe una grabación de esta misma emisión?
            try:
                info = json.loads((d / "info.json").read_text("utf-8"))
                if abs(info["inicio"] - inicio) < 120:
                    self.carpeta, self.info = d, info
                    break
            except Exception:
                continue
        if self.carpeta is None:
            self.carpeta = base / unix_a_nombre(inicio)
            self.carpeta.mkdir(parents=True, exist_ok=True)
            self.info = {"v": 1, "canal": canal, "inicio": round(inicio, 3), "vod_id": None,
                         "ancla": None, "ancla_exacta": False, "dt": None, "trozos": []}
        self.info["en_directo"] = True
        self.clave = canal + "/" + self.carpeta.name
        self.guardar()

    def fin(self):
        """Marca interna hasta la que ya hay audio guardado (o en memoria)."""
        if self.buf_n:
            return self.buf_m + self.buf_n * self.info["dt"]
        if self.info["trozos"]:
            _, m, n = self.info["trozos"][-1]
            return m + n * self.info["dt"]
        return -1e18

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

    # --- Twitch

    def streamlink(self, url):
        orden = [self.cfg["streamlink"], "--stream-url"]
        if self.cfg.get("oauth_token"):
            orden.append("--twitch-api-header=Authorization=OAuth " + self.cfg["oauth_token"])
        orden += [url, "audio_only"]
        try:
            r = subprocess.run(orden, capture_output=True, text=True, timeout=90)
        except FileNotFoundError:
            log.error("No encuentro el programa '%s'. Instálalo o pon su ruta en la configuración.",
                      self.cfg["streamlink"])
            return None
        except subprocess.TimeoutExpired:
            return None
        salida = r.stdout.strip().splitlines()
        if r.returncode != 0 or not salida or not salida[-1].startswith("http"):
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

    def resolver_vod(self, grab):
        """Busca el VOD de esta emisión y lee su primer trozo para fijar el desfase exacto."""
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
                with grab.lock:
                    grab.info["vod_id"] = mejor[1]
                    grab.guardar()
                log.info("[%s] Esta emisión es el VOD %s", self.nombre, mejor[1])
            if not grab.info.get("ancla_exacta"):
                url = self.streamlink("https://www.twitch.tv/videos/%s" % grab.info["vod_id"])
                if not url:
                    return
                lista = parse_lista(http_get(url).decode("utf-8", "replace"), url)
                if not lista["segs"]:
                    return
                s0 = lista["segs"][0]
                init = http_get(s0["mapa"]) if s0["mapa"] else None
                marca = primera_marca(http_get(s0["uri"], timeout=60), init)
                if marca is None:
                    return
                with grab.lock:
                    antes = grab.info.get("ancla")
                    grab.info["ancla"] = round(marca, 5)
                    grab.info["ancla_exacta"] = True
                    grab.guardar()
                log.info("[%s] Desfase exacto leído del VOD: %.4f s (estimado antes: %s)", self.nombre, marca,
                         "%.4f s" % antes if antes is not None else "ninguno")
        except Exception as e:
            log.debug("[%s] Aún no se pudo resolver el VOD: %s", self.nombre, e)

    # --- grabación

    def aviso(self, texto, *args):
        if time.time() - self.ultimo_aviso > 60:
            self.ultimo_aviso = time.time()
            log.warning("[%s] " + texto, self.nombre, *args)

    def procesar(self, s, lista, pdt0, emision):
        if SIN_ESPACIO.is_set():
            self.aviso("Disco casi lleno: no se guarda audio hasta que haya espacio libre.")
            return
        datos = http_get(s["uri"])
        if s["mapa"]:
            ii = self.inits.get(s["mapa"])
            if ii is None:
                if len(self.inits) > 8:
                    self.inits.clear()
                ii = self.inits[s["mapa"]] = info_init(http_get(s["mapa"]))
            escala, perfil, fi, ch, hz = ii
            primera, durt, crudas = muestras_fmp4(datos)
            if not crudas:
                return
            m = primera / escala
            dt = (durt / escala) if durt else 1024.0 / hz
            tramas = [cab_adts(perfil, fi, ch, len(x)) + x for x in crudas]
        else:
            m, hz, tramas = tramas_ts(datos)
            if not tramas or m is None:
                return
            dt = 1024.0 / hz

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
            self.grab = Grabacion(self.raiz, self.nombre, inicio, self.cfg["segundos_por_trozo"], self.indice)
            log.info("[%s] Grabando en %s", self.nombre, self.grab.carpeta)
        g = self.grab
        with g.lock:
            if g.info["dt"] is None:
                g.info["dt"] = dt
            elif abs(g.info["dt"] - dt) > 1e-6:
                self.aviso("El formato de audio cambió a mitad de emisión; se descarta ese tramo.")
                return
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

        if (not g.info.get("vod_id") or not g.info.get("ancla_exacta")) and time.time() - g.ultimo_intento_vod > 120:
            g.ultimo_intento_vod = time.time()
            threading.Thread(target=self.resolver_vod, args=(g,), daemon=True).start()

    def sesion(self, url, emision):
        ultimo = -1
        fallos = 0
        while not PARAR.is_set():
            try:
                txt = http_get(url, intentos=1).decode("utf-8", "replace")
                fallos = 0
            except Exception as e:
                fallos += 1
                if fallos >= 8:
                    log.info("[%s] La lista dejó de responder (%s).", self.nombre, e)
                    return
                PARAR.wait(2)
                continue
            lista = parse_lista(txt, url)
            pdt0 = lista["segs"][0]["pdt"] if lista["segs"] else None
            for s in lista["segs"]:
                if s["seq"] <= ultimo:
                    continue
                if ultimo >= 0 and s["seq"] > ultimo + 1:
                    self.aviso("Se perdieron %d trozos (red lenta o corte).", s["seq"] - ultimo - 1)
                ultimo = s["seq"]
                if s["anuncio"]:
                    continue
                try:
                    self.procesar(s, lista, pdt0, emision)
                except Exception as e:
                    self.aviso("No se pudo guardar un trozo: %s", e)
                if PARAR.is_set():
                    return
            if lista["fin"]:
                return
            PARAR.wait(2)

    def bucle(self):
        espera = self.cfg["segundos_entre_comprobaciones"]
        ultimo_streamlink = 0.0
        while not PARAR.is_set():
            em = self.emision()
            if em is None or (em is False and time.time() - ultimo_streamlink < 180):
                PARAR.wait(espera)
                continue
            ultimo_streamlink = time.time()
            url = self.streamlink("https://www.twitch.tv/" + self.nombre)
            if not url:
                PARAR.wait(espera)
                continue
            log.info("[%s] En directo. Empiezo a grabar el audio.", self.nombre)
            self.grab = None
            self.inits.clear()
            try:
                self.sesion(url, em or None)
            except Exception:
                log.exception("[%s] Error inesperado grabando", self.nombre)
            if self.grab is not None:
                g = self.grab
                g.terminar()
                self.resolver_vod(g)
                with g.lock:
                    dur = sum(n for _, _, n in g.info["trozos"]) * (g.info["dt"] or 0)
                log.info("[%s] Fin de la sesión. Audio guardado: %.1f min.", self.nombre, dur / 60)
            PARAR.wait(5)


# ---------------------------------------------------------------- servidor de pruebas

class Manejador(http.server.SimpleHTTPRequestHandler):
    def end_headers(self):
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Cache-Control", "no-cache")
        super().end_headers()

    def log_message(self, *a):
        pass


def servir(raiz, puerto):
    srv = http.server.ThreadingHTTPServer(("127.0.0.1", puerto), functools.partial(Manejador, directory=str(raiz)))
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    log.info("Sirviendo las grabaciones en http://localhost:%d/ (solo para pruebas en este equipo)", puerto)


# ---------------------------------------------------------------- principal

def main():
    ap = argparse.ArgumentParser(description="Graba el audio de directos de Twitch para recuperarlo en el VOD.")
    ap.add_argument("--config", help="archivo de configuración JSON")
    ap.add_argument("--canal", action="append", help="canal a vigilar (se puede repetir)")
    ap.add_argument("--carpeta", help="carpeta donde guardar las grabaciones")
    ap.add_argument("--streamlink", help="ruta del programa streamlink")
    ap.add_argument("--servir", type=int, metavar="PUERTO", help="sirve las grabaciones en localhost (pruebas)")
    ap.add_argument("--detalle", action="store_true", help="registro más detallado")
    a = ap.parse_args()

    cfg = {"canales": [], "carpeta": "datos", "dias_retencion": 30, "segundos_por_trozo": 30,
           "segundos_entre_comprobaciones": 45, "streamlink": "streamlink", "oauth_token": "",
           "gb_libres_minimos": 3}
    if a.config:
        cfg.update(json.loads(Path(a.config).read_text("utf-8")))
    if a.canal:
        cfg["canales"] = a.canal
    if a.carpeta:
        cfg["carpeta"] = a.carpeta
    if a.streamlink:
        cfg["streamlink"] = a.streamlink
    logging.basicConfig(level=logging.DEBUG if a.detalle else logging.INFO,
                        format="%(asctime)s %(levelname)s %(message)s", datefmt="%Y-%m-%d %H:%M:%S")
    if not cfg["canales"]:
        ap.error("Indica al menos un canal (en la configuración o con --canal).")

    raiz = Path(cfg["carpeta"]).resolve()
    raiz.mkdir(parents=True, exist_ok=True)
    indice = Indice(raiz)

    def parar(*_):
        PARAR.set()
    signal.signal(signal.SIGINT, parar)
    signal.signal(signal.SIGTERM, parar)

    if a.servir:
        servir(raiz, a.servir)
    hilos = []
    for nombre in cfg["canales"]:
        h = threading.Thread(target=Canal(nombre, cfg, raiz, indice).bucle, name=nombre)
        h.start()
        hilos.append(h)
    log.info("Vigilando: %s. Grabaciones en %s", ", ".join(cfg["canales"]), raiz)

    ultima_limpieza = ultimo_espacio = 0.0
    while not PARAR.is_set():
        if time.time() - ultima_limpieza > 3600:
            ultima_limpieza = time.time()
            indice.limpiar(cfg["dias_retencion"])
        if time.time() - ultimo_espacio > 60:
            ultimo_espacio = time.time()
            try:
                libre = indice.liberar(cfg["gb_libres_minimos"])
                if libre < 0.5 and not SIN_ESPACIO.is_set():
                    log.error("Disco casi lleno (%.2f GB libres) y no queda nada antiguo que borrar.", libre)
                    SIN_ESPACIO.set()
                elif libre >= 1 and SIN_ESPACIO.is_set():
                    log.info("Vuelve a haber espacio (%.1f GB libres): se reanuda la grabación.", libre)
                    SIN_ESPACIO.clear()
            except Exception as e:
                log.warning("No se pudo comprobar el espacio en disco: %s", e)
        PARAR.wait(1)
    for h in hilos:
        h.join(timeout=20)
    log.info("Grabador detenido.")


if __name__ == "__main__":
    main()
