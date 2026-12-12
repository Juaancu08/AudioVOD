"""Fabrica en el PC una grabación de prueba con un hueco, sin tocar el servidor de verdad.

Toma un VOD público de Twitch, baja su pista de solo audio de los primeros minutos y la guarda en trozos con el propio
grabador (`servidor/grabador.py`: mismas marcas de tiempo, ancla exacta, info.json e indice.json). Después quita un
trozo del medio, que deja un hueco.

    python tools/grabacion_con_hueco.py --vod <id> --carpeta <carpeta> [--minutos 6] [--quitar 3]

Para oírla, la carpeta se sirve con la puerta de pruebas (`tools/puerta_local.py`), que hace en el PC lo mismo que el
servidor (ver docs/HERRAMIENTAS.md).
"""
import argparse
import sys
import time
import urllib.parse
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "servidor"))
import formatos as F  # noqa: E402
import canal as cn  # noqa: E402
import grabaciones as gs  # noqa: E402
import red as rd  # noqa: E402


def lista_solo_audio(vod):
    t = rd.gql('query($id:ID!){videoPlaybackAccessToken(id:$id,params:{platform:"web",playerBackend:"mediaplayer",'
              'playerType:"site"}){value signature}}', {"id": vod})["videoPlaybackAccessToken"]
    url = "https://usher.ttvnw.net/vod/%s.m3u8?%s" % (vod, urllib.parse.urlencode(
        {"nauth": t["value"], "nauthsig": t["signature"], "allow_source": "true", "allow_audio_only": "true"}))
    maestra = rd.http_get(url).decode()
    lineas = maestra.splitlines()
    for i, l in enumerate(lineas):
        if l.startswith("#EXT-X-STREAM-INF:") and 'VIDEO="audio_only"' in l:
            return urllib.parse.urljoin(url, lineas[i + 1].strip())
    raise SystemExit("Ese VOD no tiene pista de solo audio")


def fabricar(vod, raiz, minutos, quitar):
    raiz.mkdir(parents=True, exist_ok=True)
    url = lista_solo_audio(vod)
    lista = F.parse_lista(rd.http_get(url).decode("utf-8", "replace"), url)
    indice = gs.Indice(raiz)
    grab = gs.Grabacion(raiz, "prueba", time.time() - 86400, 30, indice)
    if grab.info["trozos"]:
        raise SystemExit("Ya hay una grabación de prueba en %s: usa una carpeta vacía" % grab.carpeta)
    inits = {}
    ancla = None
    for s in lista["segs"]:
        if s["rel"] >= minutos * 60:
            break
        m, dt, tramas, _ = F.audio_de_trozo(rd.http_get(s["uri"], timeout=60), cn.Canal.inicio_de(s, inits))
        if ancla is None:
            ancla = m   # como resolver_vod(): la marca del primer audio del VOD
        grab.info["dt"] = dt
        grab.anadir(m, tramas)
    grab.cerrar_trozo()
    trozos = grab.info["trozos"]
    if not 0 < quitar < len(trozos) - 1:
        raise SystemExit("Solo hay %d trozos: no se puede quitar el %d del medio" % (len(trozos), quitar))
    nombre, marca, n = trozos.pop(quitar)
    (grab.carpeta / nombre).unlink()
    grab.info.update(vod_id=vod, ancla=round(ancla, 5), ancla_exacta=True)
    grab.terminar()
    hueco = (marca - ancla, marca - ancla + n * grab.info["dt"])
    print("Grabación de prueba en %s: %d trozos, hueco del segundo %.2f al %.2f del VOD"
          % (grab.carpeta, len(trozos), hueco[0], hueco[1]), flush=True)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--vod", required=True, help="id de un VOD público de Twitch")
    ap.add_argument("--carpeta", required=True, help="carpeta vacía donde dejar la grabación")
    ap.add_argument("--minutos", type=float, default=6, help="minutos del principio del VOD que se graban")
    ap.add_argument("--quitar", type=int, default=3, help="número del trozo que se quita (0 es el primero)")
    a = ap.parse_args()
    raiz = Path(a.carpeta).resolve()
    if (raiz / "indice.json").exists():
        raise SystemExit("Ya hay una grabación en %s: usa una carpeta vacía" % raiz)
    fabricar(a.vod, raiz, a.minutos, a.quitar)


if __name__ == "__main__":
    main()
