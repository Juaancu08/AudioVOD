"""Descarga un VOD de Twitch en su mejor calidad (1440p si la hay) y le pone el audio completo de otro vídeo.

La calidad 1440p solo se ofrece con sesión iniciada, así que pide tu clave de sesión de Twitch.
Esa clave se usa únicamente para pedir el vídeo a Twitch desde este equipo: no se guarda ni se envía a otro sitio.

Uso normal: doble clic en descargar_1440.cmd y responder a las preguntas.
"""
import argparse
import getpass
import glob
import json
import os
import re
import shutil
import struct
import subprocess
import sys
import time

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, "..", "servidor"))
from formatos import buscar, cajas, parse_lista, primera_marca  # noqa: E402
from grabador import conf_sesion, gql, http_get  # noqa: E402

SL = os.path.join(AQUI, ".venv", "Scripts", "streamlink.exe")
DESCARGAS = os.path.join(os.path.expanduser("~"), "Downloads")


def a_segundos(texto):
    partes = [float(x) for x in texto.strip().split(":")]
    return sum(v * 60 ** i for i, v in enumerate(reversed(partes)))


def a_hms(s):
    s = int(round(s))
    return "%d:%02d:%02d" % (s // 3600, s % 3600 // 60, s % 60)


def preguntar(texto, defecto=""):
    r = input(texto + (" [%s]" % defecto if defecto else "") + ": ").strip().strip('"')
    return r or defecto


def ffmpeg():
    """El ffmpeg que trae imageio-ffmpeg (está en el .venv de descargar_1440.cmd)."""
    import imageio_ffmpeg
    return imageio_ffmpeg.get_ffmpeg_exe()


def streamlink(args, sesion, **kw):
    """Lanza streamlink. La sesión va en un archivo temporal, como en el grabador (conf_sesion), y no en la orden."""
    with conf_sesion(sesion) as conf:
        orden = [SL] + (["--config", conf] if conf else [])
        return subprocess.run(orden + ["--twitch-supported-codecs", "h264,h265,av1"] + args, **kw)


def inicio_del_archivo(ruta):
    """Marca interna (s) con la que empieza un MP4 fragmentado, o None si no lo es."""
    with open(ruta, "rb") as f:
        b = f.read(32 * 2 ** 20)
    moov = buscar(b, [b"moov"])
    if not moov:
        return None
    escalas = {}
    for t, a, z, _ in cajas(b, *moov):
        if t != b"trak":
            continue
        tk = buscar(b, [b"tkhd"], a, z)
        v = b[tk[0]]
        pista = struct.unpack(">I", b[tk[0] + (20 if v == 1 else 12):tk[0] + (24 if v == 1 else 16)])[0]
        md = buscar(b, [b"mdia", b"mdhd"], a, z)
        v = b[md[0]]
        escalas[pista] = struct.unpack(">I", b[md[0] + (20 if v == 1 else 12):md[0] + (24 if v == 1 else 16)])[0]
    inicios = {}
    for t, a, z, _ in cajas(b):
        if t != b"moof":
            continue
        for t2, ta, tz, _ in cajas(b, a, z):
            if t2 != b"traf":
                continue
            h = buscar(b, [b"tfhd"], ta, tz)
            d = buscar(b, [b"tfdt"], ta, tz)
            if not h or not d:
                continue
            pista = struct.unpack(">I", b[h[0] + 4:h[0] + 8])[0]
            v = b[d[0]]
            base = struct.unpack(">Q", b[d[0] + 4:d[0] + 12])[0] if v == 1 else struct.unpack(">I", b[d[0] + 4:d[0] + 8])[0]
            if pista in escalas and pista not in inicios:
                inicios[pista] = base / escalas[pista]
        if len(inicios) == len(escalas):
            break
    return min(inicios.values()) if inicios else None


def ancla_del_vod(vod):
    """Marca interna con la que empieza el VOD (se lee de su primer trozo; no necesita sesión)."""
    r = streamlink(["--stream-url", "https://www.twitch.tv/videos/" + vod, "audio_only"], None, capture_output=True)
    url = r.stdout.decode("utf-8", "replace").strip().splitlines()[-1]
    lista = parse_lista(http_get(url).decode("utf-8", "replace"), url)
    s0 = lista["segs"][0]
    return primera_marca(http_get(s0["uri"], timeout=60), http_get(s0["mapa"]) if s0["mapa"] else None)


def main():
    ap = argparse.ArgumentParser(description="Descarga un VOD de Twitch a la mejor calidad y le pone el audio completo.")
    ap.add_argument("--vod", help="número o dirección del VOD")
    ap.add_argument("--audio", help="vídeo que tiene el audio completo")
    ap.add_argument("--desde", help="punto de inicio, h:mm:ss (por defecto, el principio)")
    ap.add_argument("--duracion", help="descargar solo este tiempo, h:mm:ss (para pruebas)")
    ap.add_argument("--salida", help="archivo de salida")
    ap.add_argument("--sin-sesion", action="store_true", help="no pedir la clave de sesión (máximo 1080p)")
    ap.add_argument("--no-servir", action="store_true", help="no ofrecer servirlo a la tele al terminar")
    a = ap.parse_args()

    print("=== VOD de Twitch a máxima calidad con audio completo ===\n")
    vod = a.vod or preguntar("Pega la dirección o el número del VOD")
    m = re.search(r"(\d{6,})", vod)
    if not m:
        sys.exit("No reconozco ese VOD.")
    vod = m.group(1)
    try:
        info = gql("query($i:ID!){video(id:$i){lengthSeconds title owner{login}}}", {"i": vod})["video"]
    except Exception:
        info = None
    total = info["lengthSeconds"] if info else None
    if info:
        print("VOD %s · %s · %s" % (vod, info["owner"]["login"], a_hms(total)))

    audio = a.audio
    if not audio:
        candidatos = sorted(glob.glob(os.path.join(DESCARGAS, "twitch_*.mp4")), key=os.path.getmtime, reverse=True)
        candidatos = [c for c in candidatos if "audio-completo" not in c]
        sugerido = candidatos[0] if candidatos else ""
        if sugerido:
            print("Vídeo con el audio completo encontrado en Descargas:\n   " + os.path.basename(sugerido))
        audio = preguntar("Pulsa Intro para usarlo, o pega la ruta de otro", sugerido)
    if not os.path.isfile(audio):
        sys.exit("No encuentro el vídeo con el audio: " + audio)

    desde = a.desde if a.desde is not None else preguntar("¿Desde qué punto lo quieres? (h:mm:ss, Intro = desde el principio)", "0")
    desde_s = a_segundos(desde)

    sesion = None
    if not a.sin_sesion:
        print("\nPara la calidad 1440p hace falta tu clave de sesión de Twitch (la cookie «auth-token»).")
        print("Cómo copiarla: en Chrome, con twitch.tv abierto y tu sesión iniciada, pulsa F12, pestaña «Application»,")
        print("«Cookies» → https://www.twitch.tv, fila «auth-token», doble clic en su valor y Ctrl+C.")
        sesion = getpass.getpass("Pégala aquí y pulsa Intro (no se verá al pegarla): ").strip().strip('"')
        if not re.fullmatch(r"[a-z0-9]{20,60}", sesion):
            print("Aviso: eso no tiene el aspecto habitual de la clave (unas 30 letras y números en minúscula).")

    print("\nConsultando las calidades disponibles…")
    r = streamlink(["--json", "https://www.twitch.tv/videos/" + vod], sesion, capture_output=True)
    try:
        datos = json.loads(r.stdout.decode("utf-8", "replace"))
        calidades = [k for k in datos["streams"] if re.match(r"\d+p", k)]
    except Exception:
        calidades = []
    if not calidades:
        sys.exit("Twitch no devolvió calidades. Si pegaste la clave, puede estar mal copiada o caducada.")
    calidades.sort(key=lambda k: (int(re.match(r"(\d+)p(\d*)", k).group(1)), int(re.match(r"(\d+)p(\d*)", k).group(2) or 0)))
    mejor = calidades[-1]
    print("Calidades: %s  →  se descarga %s" % (", ".join(calidades), mejor))
    if int(re.match(r"(\d+)p", mejor).group(1)) <= 1080 and sesion:
        print("Aviso: con tu sesión Twitch tampoco ofrece más de 1080p para este VOD.")

    salida = a.salida or os.path.join(DESCARGAS, "twitch_%s_%s_audio-completo.mp4" % (vod, mejor))
    temporal = salida + ".video.tmp"
    restante = (total - desde_s) if total else None
    if a.duracion:
        restante = a_segundos(a.duracion)
    if restante:
        print("Se van a descargar %s de vídeo. Puede tardar un buen rato; no cierres esta ventana." % a_hms(restante))

    orden = ["--force", "--progress", "force", "--stream-segment-threads", "4", "-o", temporal]
    if desde_s > 0:
        orden += ["--hls-start-offset", a_hms(desde_s)]
    if a.duracion:
        orden += ["--stream-segmented-duration", a.duracion]
    t0 = time.time()
    r = streamlink(orden + ["https://www.twitch.tv/videos/" + vod, mejor], sesion)
    if r.returncode != 0 or not os.path.isfile(temporal) or os.path.getsize(temporal) < 100000:
        sys.exit("\nLa descarga falló.")
    print("\nDescargado: %.1f GB en %.0f min." % (os.path.getsize(temporal) / 2 ** 30, (time.time() - t0) / 60))

    # ¿En qué segundo exacto del VOD empieza lo descargado? Ahí hay que empezar a tomar el audio.
    inicio = desde_s
    try:
        marca = inicio_del_archivo(temporal)
        if marca is not None:
            real = marca - ancla_del_vod(vod)
            if abs(real - desde_s) < 30:
                inicio = max(0.0, real)
            print("El vídeo descargado empieza en %s (%.3f s del VOD)." % (a_hms(inicio), inicio))
    except Exception as e:
        print("No se pudo afinar el punto de inicio (%s); se usa %s." % (e, a_hms(desde_s)))

    exe = ffmpeg()
    sonda = subprocess.run([exe, "-hide_banner", "-i", temporal], capture_output=True).stderr.decode("utf-8", "replace")
    codec = (re.search(r"Video: (\w+)", sonda) or [None, "?"])[1]
    tam = (re.search(r"Video: .*? (\d{3,5}x\d{3,5})", sonda) or [None, "?"])[1]
    print("Vídeo: %s %s. Uniendo con el audio completo…" % (codec, tam))
    orden = [exe, "-hide_banner", "-loglevel", "warning", "-stats", "-y", "-i", temporal]
    if inicio > 0.001:
        orden += ["-ss", "%.3f" % inicio]
    orden += ["-i", audio, "-map", "0:v:0", "-map", "1:a:0", "-c", "copy", "-shortest"]
    if codec == "hevc":
        orden += ["-tag:v", "hvc1"]
    orden += [salida]
    if subprocess.run(orden).returncode != 0:
        sys.exit("No se pudo unir el vídeo con el audio. El vídeo descargado queda en:\n" + temporal)
    os.remove(temporal)
    print("\nListo: %s (%.1f GB)" % (salida, os.path.getsize(salida) / 2 ** 30))

    if not a.no_servir and shutil.which("node"):
        if preguntar("\n¿Lo sirvo ahora para verlo en la tele? (s/n)", "s").lower().startswith("s"):
            print("Abre en la tele, con VLC, la dirección que aparece abajo. Para parar, cierra esta ventana.\n")
            subprocess.run(["node", os.path.join(AQUI, "servir_video.js"), salida])


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        print("\nCancelado.")
