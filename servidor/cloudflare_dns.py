#!/usr/bin/env python3
"""Mantiene el registro del dominio propio en Cloudflare apuntando a la IP de este servidor.

Lo lanza cada 5 minutos el temporizador `audio-vod-dns` (lo pone `instalar.sh`). Lee
`/etc/audio-vod/cloudflare.json` (solo root):

    {"token": "...", "zona_id": "...", "nombre": "midominio.org"}

El token lo crea el usuario en Cloudflare, limitado a esa zona y a editar DNS, y lo pone con
`sudo bash actualizar.sh --cloudflare`, que lo pide sin enseñarlo. Si no hay archivo, no hace nada.
Solo escribe en el registro cuando cambia algo. Sin dependencias: solo Python 3.
"""
import json
import sys
import urllib.parse
import urllib.request
from pathlib import Path

CONFIG = Path("/etc/audio-vod/cloudflare.json")
API = "https://api.cloudflare.com/client/v4"
# La IP pública la dice la propia Cloudflare: no hace falta preguntar a nadie más
TRAZA = "https://1.1.1.1/cdn-cgi/trace"


def ip_publica(pedir=None):
    pedir = pedir or (lambda url: urllib.request.urlopen(url, timeout=15).read().decode())
    for linea in pedir(TRAZA).splitlines():
        if linea.startswith("ip="):
            return linea[3:].strip()
    raise RuntimeError("Cloudflare no dijo la IP pública")


class Api:
    def __init__(self, token, zona_id):
        self.token = token
        self.zona = zona_id

    def llamar(self, metodo, ruta, cuerpo=None):
        req = urllib.request.Request(
            "%s/zones/%s%s" % (API, self.zona, ruta), method=metodo,
            data=None if cuerpo is None else json.dumps(cuerpo).encode(),
            headers={"Authorization": "Bearer " + self.token, "Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=20) as r:
            d = json.loads(r.read())
        if not d.get("success"):
            raise RuntimeError("Cloudflare respondió con error: %s" % d.get("errors"))
        return d["result"]


def poner(api, nombre, ip):
    """Deja el registro A de `nombre` con `ip`. Devuelve qué hizo: «igual», «creado» o «cambiado»."""
    registros = api.llamar("GET", "/dns_records?" + urllib.parse.urlencode({"type": "A", "name": nombre}))
    # Siempre «solo DNS» (nube gris), también si alguien lo pasó a naranja: en España bloquean las IP del proxy de
    # Cloudflare durante el fútbol, y con el registro directo al servidor eso no nos afecta
    cuerpo = {"type": "A", "name": nombre, "content": ip, "ttl": 120, "proxied": False}
    if not registros:
        api.llamar("POST", "/dns_records", cuerpo)
        return "creado"
    r = registros[0]
    if r["content"] == ip and r.get("proxied") is False:
        return "igual"
    api.llamar("PATCH", "/dns_records/%s" % r["id"], cuerpo)
    return "cambiado"


def main():
    if not CONFIG.exists():
        return 0
    cfg = json.loads(CONFIG.read_text("utf-8"))
    ip = ip_publica()
    hecho = poner(Api(cfg["token"], cfg["zona_id"]), cfg["nombre"], ip)
    if hecho != "igual":
        print("Registro %s de %s: %s" % (hecho, cfg["nombre"], ip))
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as e:  # el registro de systemd lo guarda; el token nunca sale en el mensaje
        print("No se pudo poner al día el registro en Cloudflare: %s" % e, file=sys.stderr)
        sys.exit(1)
