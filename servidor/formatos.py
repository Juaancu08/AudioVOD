"""Lectura de los formatos de Twitch para el grabador: listas HLS, trozos fMP4 y MPEG-TS.

Sin red ni disco: solo bytes y texto. Lo usan `grabador.py` y sus pruebas (`pruebas/`).
"""
import re
import struct
from calendar import timegm
from urllib.parse import urljoin

FRECUENCIAS = [96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000, 7350]


def iso_a_unix(s):
    m = re.match(r"(\d{4})-(\d\d)-(\d\d)T(\d\d):(\d\d):(\d\d)(\.\d+)?", s.strip())
    if not m:
        return None
    base = timegm(tuple(int(x) for x in m.groups()[:6]) + (0, 0, 0))
    return base + (float(m.group(7)) if m.group(7) else 0.0)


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
    """Devuelve (marca inicial en ticks, duración de trama en ticks o None, [tramas AAC crudas], bits de la marca: 32
    con `tfdt` de versión 0, que da la vuelta, o 64)."""
    tramas = []
    primera = durt = None
    bits = 64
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
            primera, bits = base, (64 if v == 1 else 32)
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
    return primera, durt, tramas, bits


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


VUELTA_TS = 2 ** 33 / 90000   # s: la marca de MPEG-TS es de 33 bits y da la vuelta a las 26,5 h


def audio_de_trozo(datos, ii):
    """Audio de un trozo de Twitch: (marca de la primera trama en s, duración de trama en s, [tramas ADTS], cada
    cuántos s da la vuelta la marca o None si no la da). La marca va tal cual viene: `desenrollar` la pone en su vuelta.

    `ii` es lo que da `info_init()` del trozo de inicio si el trozo es fMP4, o None si es MPEG-TS. Sin audio: (None,
    None, [], None).
    """
    if ii is not None:
        escala, perfil, fi, ch, hz = ii
        primera, durt, crudas, bits = muestras_fmp4(datos)
        if not crudas:
            return None, None, [], None
        return primera / escala, (durt / escala) if durt else 1024.0 / hz, \
            [cab_adts(perfil, fi, ch, len(x)) + x for x in crudas], (2 ** 32 / escala) if bits == 32 else None
    m, hz, tramas = tramas_ts(datos)
    if not tramas or m is None:
        return None, None, [], None
    return m, 1024.0 / hz, tramas, VUELTA_TS


def desenrollar(m, cerca_de, vuelta):
    """La marca `m`, que da la vuelta cada `vuelta` s, en la vuelta que la deja más cerca de `cerca_de` (donde debería
    caer: lo ya grabado o lo que dice la lista). Así lo grabado tras un maratón de más de 25 h sigue en línea recta y
    «marca − ancla» es su segundo del VOD. Sin referencia o sin vuelta, tal cual."""
    if m is None or cerca_de is None or not vuelta:
        return m
    return m + round((cerca_de - m) / vuelta) * vuelta


def primera_marca(datos, init):
    """Marca interna (s) de la primera trama de audio de un trozo, sea fMP4 o TS (la usa `herramientas/vod_1440.py`)."""
    return audio_de_trozo(datos, None if init is None else info_init(init))[0]
