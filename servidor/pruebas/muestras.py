"""Trozos de muestra para las pruebas del grabador, fabricados aquí mismo (sin audio de nadie).

- `ts(marca, tramas)`: un trozo MPEG-TS con una pista de audio cuyo PES empieza en `marca` segundos.
- `init_fmp4()` y `seg_fmp4(marca_ticks, tramas)`: el trozo de inicio y un trozo fMP4 de solo audio AAC-LC a 48 kHz.
- `adts(n)`: tramas AAC con su cabecera ADTS (contenido falso, longitud correcta).
"""
import struct
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import formatos as F  # noqa: E402

HZ = 48000
DT = 1024 / HZ


def crudas(n, tam=20):
    """n tramas AAC sin cabecera, cada una distinta (para ver cuál se guarda)."""
    return [bytes([i % 256]) * tam for i in range(n)]


def adts(n, tam=20):
    return [F.cab_adts(1, 3, 2, len(x)) + x for x in crudas(n, tam)]


# ---------------------------------------------------------------- MPEG-TS

def _pts(segundos):
    p = int(round(segundos * 90000))
    return bytes([0x21 | ((p >> 29) & 0x0E), (p >> 22) & 0xFF, ((p >> 14) & 0xFE) | 1, (p >> 7) & 0xFF,
                  ((p << 1) & 0xFE) | 1])


def _paquete(pid, inicio, carga, cc):
    cab = bytes([0x47, (0x40 if inicio else 0) | (pid >> 8), pid & 0xFF])
    hueco = 184 - len(carga)
    if hueco == 0:
        return cab + bytes([0x10 | cc]) + carga
    # Relleno con campo de adaptación
    campo = bytes([hueco - 1]) + (bytes([0]) + b"\xff" * (hueco - 2) if hueco > 1 else b"")
    return cab + bytes([0x30 | cc]) + campo + carga


def ts(marca, tramas, pid=0x101, con_video=True):
    es = b"".join(tramas)
    pes = b"\x00\x00\x01\xc0" + struct.pack(">H", 0) + b"\x80\x80\x05" + _pts(marca) + es
    salida = b""
    if con_video:  # un paquete de vídeo antes, que el lector debe ignorar
        video = b"\x00\x00\x01\xe0\x00\x00\x80\x80\x05" + _pts(marca) + b"\x00" * 50
        salida += _paquete(0x100, True, video, 0)
    cc = 0
    for i in range(0, len(pes), 184):
        salida += _paquete(pid, i == 0, pes[i:i + 184], cc)
        cc = (cc + 1) & 15
    return salida


# ---------------------------------------------------------------- fMP4

def caja(tipo, *partes):
    cuerpo = b"".join(partes)
    return struct.pack(">I", 8 + len(cuerpo)) + tipo + cuerpo


def completa(tipo, version, flags, *partes):
    return caja(tipo, struct.pack(">I", (version << 24) | flags), *partes)


def _descriptor(etiqueta, cuerpo):
    return bytes([etiqueta, len(cuerpo)]) + cuerpo


def init_fmp4(escala=HZ):
    asc = bytes([0x11, 0x90])  # AAC-LC, 48 kHz, estéreo
    esds = completa(b"esds", 0, 0, _descriptor(3, b"\x00\x01\x00" + _descriptor(
        4, b"\x40\x15" + b"\x00" * 11 + _descriptor(5, asc))))
    mp4a = caja(b"mp4a", b"\x00" * 6 + b"\x00\x01" + b"\x00" * 8 + b"\x00\x02\x00\x10" + b"\x00" * 4 +
                struct.pack(">I", HZ << 16), esds)
    stsd = completa(b"stsd", 0, 0, struct.pack(">I", 1), mp4a)
    mdhd = completa(b"mdhd", 0, 0, b"\x00" * 8 + struct.pack(">II", escala, 0) + b"\x00" * 4)
    hdlr = completa(b"hdlr", 0, 0, b"\x00" * 4 + b"soun" + b"\x00" * 13)
    vide = caja(b"trak", caja(b"mdia", completa(b"hdlr", 0, 0, b"\x00" * 4 + b"vide" + b"\x00" * 13)))
    soun = caja(b"trak", caja(b"mdia", mdhd, hdlr, caja(b"minf", caja(b"stbl", stsd))))
    return caja(b"ftyp", b"iso6") + caja(b"moov", completa(b"mvhd", 0, 0, b"\x00" * 96), vide, soun)


def seg_fmp4(marca_ticks, tramas, dur=1024, tfdt_v=1):
    """`tfdt_v=0` guarda la marca en 32 bits, que dan la vuelta (a 48 kHz, a las 24,8 h)."""
    def moof(desp):
        tfhd = completa(b"tfhd", 0, 0x020008, struct.pack(">II", 1, dur))
        tfdt = completa(b"tfdt", 1, 0, struct.pack(">Q", marca_ticks)) if tfdt_v == 1 else \
            completa(b"tfdt", 0, 0, struct.pack(">I", marca_ticks & 0xFFFFFFFF))
        trun = completa(b"trun", 0, 0x000201, struct.pack(">Ii", len(tramas), desp),
                        *[struct.pack(">I", len(t)) for t in tramas])
        return caja(b"moof", completa(b"mfhd", 0, 0, struct.pack(">I", 1)), caja(b"traf", tfhd, tfdt, trun))
    largo = len(moof(0))
    return caja(b"styp", b"msdh") + moof(largo + 8) + caja(b"mdat", *tramas)
