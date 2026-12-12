"""Lo que el grabador pide por la red a Twitch (`http_get`, `gql`) y la sesión de streamlink (`conf_sesion`), con la
orden de parar (`PARAR`), que corta también las esperas entre reintentos. Lo usan `canal.py`, `grabador.py`
(`PARAR`), herramientas/vod_1440.py y tools/grabacion_con_hueco.py.
"""
import contextlib
import json
import os
import tempfile
import threading
import urllib.error
import urllib.request

CLIENT_ID = "kimne78kx3ncx6brgo4mv6wki5h1ko"  # identificador público de la web de Twitch
UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"
PARAR = threading.Event()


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
