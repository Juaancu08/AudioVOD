"""Una puerta de pruebas en el PC: lo mismo que el servidor con Caddy y `puerta.py`, sin tocar el servidor de verdad.

Sirve una carpeta de grabaciones (la de `tools/grabacion_con_hueco.py`, por ejemplo) bajo `/audio/…`, solo con permiso
(`Authorization: Bearer <permiso>`), y la puerta de verdad (`servidor/puerta.py`) en `/entrar` y `/aparatos`. Así se
prueban la extensión y la app entrando con Twitch.

    python tools/puerta_local.py --carpeta <grabaciones> [--puerto 8787] [--twitch-de-verdad --cuenta <número>]

Sin `--twitch-de-verdad`, Twitch se finge: la sesión `prueba-yo` es una cuenta admitida, `prueba-hermano` otra y
`prueba-otro` una cuenta sin acceso; cualquier otra, una sesión que Twitch no acepta. En Chrome de pruebas, la cookie
`auth-token` de twitch.tv puesta a mano con uno de esos valores.

Con `--twitch-de-verdad`, la sesión se comprueba con Twitch (validate) y solo entra la cuenta `--cuenta` (su número,
el que dice `herramientas/probar_sesion_twitch.py`). La sesión no se guarda ni se escribe en ningún sitio, como en el
servidor. Los aparatos y las cuentas de la prueba van a una carpeta temporal que se borra al cerrar.
"""
import argparse
import json
import logging
import mimetypes
import shutil
import sys
import tempfile
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "servidor"))
import puerta as P  # noqa: E402

WEB = "kimne78kx3ncx6brgo4mv6wki5h1ko"
FINGIDAS = {
    "prueba-yo": {"user_id": "1", "login": "yo_de_prueba", "client_id": WEB},
    "prueba-hermano": {"user_id": "2", "login": "hermano_de_prueba", "client_id": WEB},
    "prueba-otro": {"user_id": "3", "login": "otro_de_prueba", "client_id": WEB},
}


def twitch_fingido(sesion):
    return FINGIDAS.get(sesion)


class Manejador(P.Manejador):
    """La puerta de verdad y, delante, lo que hace Caddy con `/audio/…`."""
    carpeta = None

    def log_message(self, formato, *args):   # lo que se pide, sin cabeceras (llevan el permiso)
        print(time.strftime("%H:%M:%S"), self.command, self.path.split("?")[0], args[1] if len(args) > 1 else "",
              flush=True)

    def do_GET(self):
        ruta = self.path.split("?")[0]
        if not ruta.startswith("/audio/"):
            return super().do_GET()
        if not self.puerta.comprobar(self.permiso()):
            return self.responder(401)
        relativa = ruta[len("/audio/"):]
        archivo = (self.carpeta / relativa).resolve()
        if ".." in relativa.split("/") or self.carpeta not in archivo.parents or not archivo.is_file():
            return self.responder(404)
        datos = archivo.read_bytes()
        self.send_response(200)
        self.send_header("Content-Type", mimetypes.guess_type(archivo.name)[0] or "application/octet-stream")
        self.send_header("Content-Length", str(len(datos)))
        self.send_header("Cache-Control", "no-cache" if archivo.suffix == ".json" else "private, max-age=31536000")
        self.end_headers()
        self.wfile.write(datos)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--carpeta", required=True, help="carpeta con indice.json y las grabaciones")
    ap.add_argument("--puerto", type=int, default=8787)
    ap.add_argument("--twitch-de-verdad", action="store_true", help="comprobar la sesión con Twitch")
    ap.add_argument("--cuenta", help="con --twitch-de-verdad: el número de la cuenta de Twitch que puede entrar")
    a = ap.parse_args()
    if a.twitch_de_verdad and not a.cuenta:
        ap.error("con --twitch-de-verdad hace falta --cuenta")
    logging.basicConfig(level=logging.INFO, format="%(levelname)s %(message)s")
    temporal = Path(tempfile.mkdtemp(prefix="puerta-"))
    try:
        cuentas = {a.cuenta: "admitida"} if a.twitch_de_verdad else {"1": "yo_de_prueba", "2": "hermano_de_prueba"}
        (temporal / "cuentas.json").write_text(json.dumps({"cuentas": cuentas}), "utf-8")
        puerta = P.Puerta(temporal / "cuentas.json", temporal / "aparatos.json",
                          validar=P.validar_twitch if a.twitch_de_verdad else twitch_fingido)
        manejador = type("ManejadorLocal", (Manejador,), {"puerta": puerta, "carpeta": Path(a.carpeta).resolve()})
        srv = P.ThreadingHTTPServer(("127.0.0.1", a.puerto), manejador)
        print("Puerta de pruebas en http://127.0.0.1:%d (Twitch %s)" % (a.puerto,
              "de verdad" if a.twitch_de_verdad else "fingido"), flush=True)
        srv.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        shutil.rmtree(temporal, ignore_errors=True)


if __name__ == "__main__":
    main()
