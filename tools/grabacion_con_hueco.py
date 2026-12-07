"""Fabrica en el PC una grabación de prueba con un hueco y la sirve, sin tocar el servidor de verdad.

Toma un VOD público de Twitch, baja su pista de solo audio de los primeros minutos y la guarda en trozos con el propio
grabador (`servidor/grabador.py`: mismas marcas de tiempo, ancla exacta, info.json e indice.json). Después quita un
trozo del medio, que deja un hueco, y sirve la carpeta en http://127.0.0.1:<puerto>/ apuntando cada archivo que se pide.

    python tools/grabacion_con_hueco.py --vod <id> --carpeta <carpeta> [--minutos 6] [--quitar 3] [--servir 8787]

La tele y el móvil virtuales la ven en http://10.0.2.2:<puerto> (con una copia de la app que admita http, ver
docs/HERRAMIENTAS.md); la extensión, en http://localhost:<puerto>.
"""
import argparse
import functools
import http.server
import json
import sys
import time
import urllib.parse
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "servidor"))
import grabador as g  # noqa: E402


def lista_solo_audio(vod):
    t = g.gql('query($id:ID!){videoPlaybackAccessToken(id:$id,params:{platform:"web",playerBackend:"mediaplayer",'
              'playerType:"site"}){value signature}}', {"id": vod})["videoPlaybackAccessToken"]
    url = "https://usher.ttvnw.net/vod/%s.m3u8?%s" % (vod, urllib.parse.urlencode(
        {"nauth": t["value"], "nauthsig": t["signature"], "allow_source": "true", "allow_audio_only": "true"}))
    maestra = g.http_get(url).decode()
    lineas = maestra.splitlines()
    for i, l in enumerate(lineas):
        if l.startswith("#EXT-X-STREAM-INF:") and 'VIDEO="audio_only"' in l:
            return urllib.parse.urljoin(url, lineas[i + 1].strip())
    raise SystemExit("Ese VOD no tiene pista de solo audio")


def fabricar(vod, raiz, minutos, quitar):
    raiz.mkdir(parents=True, exist_ok=True)
    url = lista_solo_audio(vod)
    lista = g.parse_lista(g.http_get(url).decode("utf-8", "replace"), url)
    indice = g.Indice(raiz)
    grab = g.Grabacion(raiz, "prueba", time.time() - 86400, 30, indice)
    if grab.info["trozos"]:
        raise SystemExit("Ya hay una grabación de prueba en %s: usa una carpeta vacía" % grab.carpeta)
    inits = {}
    ancla = None
    for s in lista["segs"]:
        if s["rel"] >= minutos * 60:
            break
        datos = g.http_get(s["uri"], timeout=60)
        if s["mapa"]:
            ii = inits.get(s["mapa"]) or inits.setdefault(s["mapa"], g.info_init(g.http_get(s["mapa"])))
            escala, perfil, fi, ch, hz = ii
            primera, durt, crudas = g.muestras_fmp4(datos)
            m = primera / escala
            dt = (durt / escala) if durt else 1024.0 / hz
            tramas = [g.cab_adts(perfil, fi, ch, len(x)) + x for x in crudas]
        else:
            m, hz, tramas = g.tramas_ts(datos)
            dt = 1024.0 / hz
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


class Apuntador(g.Manejador):
    def log_message(self, formato, *args):
        print(time.strftime("%H:%M:%S"), self.command, self.path, args[1] if len(args) > 1 else "", flush=True)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--vod", required=True, help="id de un VOD público de Twitch")
    ap.add_argument("--carpeta", required=True, help="carpeta vacía donde dejar la grabación")
    ap.add_argument("--minutos", type=float, default=6, help="minutos del principio del VOD que se graban")
    ap.add_argument("--quitar", type=int, default=3, help="número del trozo que se quita (0 es el primero)")
    ap.add_argument("--servir", type=int, metavar="PUERTO", help="sirve la carpeta y apunta lo que se pide")
    a = ap.parse_args()
    raiz = Path(a.carpeta).resolve()
    if not (raiz / "indice.json").exists():
        fabricar(a.vod, raiz, a.minutos, a.quitar)
    if a.servir:
        srv = http.server.ThreadingHTTPServer(("127.0.0.1", a.servir), functools.partial(Apuntador, directory=str(raiz)))
        print("Sirviendo en http://127.0.0.1:%d/" % a.servir, flush=True)
        srv.serve_forever()


if __name__ == "__main__":
    main()
