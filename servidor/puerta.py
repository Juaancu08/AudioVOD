#!/usr/bin/env python3
"""La puerta del servidor: cada aparato entra con la sesión de Twitch que ya tiene y recibe un permiso propio.

- `POST /entrar` con `{"twitch": sesión, "aparato": {"tipo", "nombre", "id"?}}`: la sesión se comprueba con Twitch
  (validate), solo entran las cuentas de `/etc/audio-vod/cuentas.json` (por su número, no por su nombre) y se descarta
  sin guardarla ni escribirla en el registro. Devuelve `{"permiso", "id", "cuenta"}`. Con el `id` que ya tenía, el
  aparato no se duplica: se le da un permiso nuevo y el viejo deja de valer.
- `GET /permiso` con `Authorization: Bearer <permiso>`: 200 o 401. Lo pregunta Caddy (`forward_auth`) antes de servir
  cada grabación.
- `GET /aparatos` y `DELETE /aparatos/<id>`, con permiso: la lista de aparatos de las dos cuentas y quitar uno.

Los permisos se guardan como su huella (sha256) en `aparatos.json`, fuera de la carpeta que sirve Caddy. Escucha solo
en 127.0.0.1: desde fuera se llega a través de Caddy. Las rutas y el puerto los pone `comun.sh` (servicio
`audio-vod-puerta`). Sin dependencias: solo Python 3.

`cuentas.json` (lo pone `actualizar.sh --cuenta`; se relee solo al cambiar): `{"cuentas": {"<número>": "<nombre>"}}`.
"""
import argparse
import hashlib
import hmac
import json
import logging
import os
import re
import secrets
import tempfile
import threading
import time
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

VERSION = "1.0.0"
VALIDATE = "https://id.twitch.tv/oauth2/validate"
TIPOS = ("movil", "tele", "pc")
# Solo las sesiones de las apps de Twitch que usan nuestros aparatos: la web (la extensión, con la de Chrome) y la de
# tele (la app de la tele y el móvil). Un token que una cuenta dio a otra web o app no sirve para entrar.
CLIENTES = {"kimne78kx3ncx6brgo4mv6wki5h1ko", "ue6666qo983tsx6so1t0vnawi233wa"}
MAX_CUERPO = 8192
USO_CADA = 60          # el último uso de un aparato se escribe a disco como mucho una vez por minuto

log = logging.getLogger("puerta")


class SesionMala(Exception):
    """Twitch no acepta la sesión."""


class SinAcceso(Exception):
    """La sesión es buena, pero la cuenta no es una de las admitidas."""


class NoGuardado(Exception):
    """No se pudo escribir aparatos.json: no se da el permiso."""


def validar_twitch(sesion):
    """Los datos de la cuenta según Twitch, o None si no acepta la sesión. La sesión no sale de aquí."""
    req = urllib.request.Request(VALIDATE, headers={"Authorization": "OAuth " + sesion})
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            return json.loads(r.read())
    except urllib.error.HTTPError as e:
        if e.code in (400, 401):
            return None
        raise


def huella(permiso):
    return hashlib.sha256(permiso.encode()).hexdigest()


def escribir_atomico(ruta, texto):
    ruta = Path(ruta)
    fd, tmp = tempfile.mkstemp(dir=ruta.parent, prefix=".aparatos-")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            f.write(texto)
            f.flush()
            os.fsync(f.fileno())
        os.chmod(tmp, 0o600)
        os.replace(tmp, ruta)
    except BaseException:
        try:
            os.unlink(tmp)
        except OSError:
            pass
        raise


class Limitador:
    """Como mucho `intentos` llamadas por dirección IP en `segundos`."""

    def __init__(self, intentos=10, segundos=600, reloj=time.time):
        self.intentos, self.segundos, self.reloj = intentos, segundos, reloj
        self.vistos = {}
        self.cerrojo = threading.Lock()

    def dejar(self, ip):
        ahora = self.reloj()
        with self.cerrojo:
            for k in [k for k, v in self.vistos.items() if not v or v[-1] <= ahora - self.segundos]:
                del self.vistos[k]
            v = [t for t in self.vistos.get(ip, []) if t > ahora - self.segundos]
            if len(v) >= self.intentos:
                self.vistos[ip] = v
                return False
            v.append(ahora)
            self.vistos[ip] = v
            return True


class Puerta:
    def __init__(self, cuentas, aparatos, validar=validar_twitch, reloj=time.time):
        self.ruta_cuentas = Path(cuentas)
        self.ruta_aparatos = Path(aparatos)
        self.validar = validar
        self.reloj = reloj
        self.limitador = Limitador(reloj=reloj)
        self.cerrojo = threading.RLock()
        self._cuentas, self._marca_cuentas = {}, None
        self.aparatos = []
        if self.ruta_aparatos.exists():
            self.aparatos = json.loads(self.ruta_aparatos.read_text("utf-8")).get("aparatos", [])
        self._escrito = {a["id"]: a.get("uso", 0) for a in self.aparatos}

    # ---------- cuentas admitidas ----------

    def cuentas(self):
        """Las cuentas admitidas. Si cuentas.json no se puede leer, se sigue con la última lista buena (avisando una
        vez por cada versión rota del archivo); si no existe, no se admite a nadie."""
        try:
            st = self.ruta_cuentas.stat()
        except FileNotFoundError:
            self._cuentas, self._marca_cuentas = {}, None
            return {}
        except OSError as e:
            log.error("cuentas.json no se puede mirar (%s): sigo con la última lista buena", e)
            return self._cuentas
        # Fecha, tamaño e inodo: dos cambios en el mismo instante del reloj del disco también se notan
        marca = (st.st_mtime_ns, st.st_size, st.st_ino)
        with self.cerrojo:
            if marca != self._marca_cuentas:
                self._marca_cuentas = marca
                try:
                    d = json.loads(self.ruta_cuentas.read_text("utf-8")).get("cuentas", {})
                    self._cuentas = {str(k): str(v) for k, v in d.items()}
                except (OSError, ValueError, AttributeError) as e:
                    log.error("cuentas.json no se puede leer (%s): sigo con la última lista buena", e)
            return self._cuentas

    # ---------- aparatos ----------

    def guardar(self):
        escribir_atomico(self.ruta_aparatos, json.dumps({"v": 1, "aparatos": self.aparatos}, ensure_ascii=False,
                                                        indent=1))
        self._escrito = {a["id"]: a.get("uso", 0) for a in self.aparatos}

    def entrar(self, sesion, aparato):
        datos = self.validar(sesion) if sesion else None
        sesion = None
        if not datos or not datos.get("user_id"):
            raise SesionMala()
        if datos.get("client_id") not in CLIENTES:
            log.warning("Entrada rechazada: sesión de otra app de Twitch (%s)", datos.get("client_id"))
            raise SesionMala()
        numero = str(datos["user_id"])
        cuentas = self.cuentas()
        if numero not in cuentas:
            log.warning("Entrada rechazada: la cuenta %s no está admitida", datos.get("login"))
            raise SinAcceso(datos.get("login") or "")
        cuenta = datos.get("login") or cuentas[numero]
        tipo = aparato.get("tipo") if aparato.get("tipo") in TIPOS else "otro"
        nombre = re.sub(r"[\x00-\x1f\x7f]", "", str(aparato.get("nombre") or "")).strip()[:60] or "Sin nombre"
        permiso = secrets.token_urlsafe(32)
        ahora = int(self.reloj())
        with self.cerrojo:
            antes = [dict(a) for a in self.aparatos]
            previo = next((a for a in self.aparatos
                           if a["id"] == aparato.get("id") and a["cuenta_id"] == numero), None)
            if previo:
                previo.update(hash=huella(permiso), tipo=tipo, nombre=nombre, cuenta=cuenta, uso=ahora)
                ident = previo["id"]
            else:
                ident = secrets.token_hex(8)
                self.aparatos.append({"id": ident, "cuenta_id": numero, "cuenta": cuenta, "tipo": tipo,
                                      "nombre": nombre, "alta": ahora, "uso": ahora, "hash": huella(permiso)})
            try:
                self.guardar()
            except OSError as e:   # lo de memoria vuelve a ser lo del disco: el permiso nuevo no se da
                self.aparatos = antes
                log.error("No se pudo guardar el aparato nuevo: %s", e)
                raise NoGuardado() from None
        log.info("Entra %s (%s) de %s", nombre, tipo, cuenta)
        return {"permiso": permiso, "id": ident, "cuenta": cuenta}

    def comprobar(self, permiso):
        """El aparato de ese permiso, o None. Apunta su último uso."""
        if not permiso:
            return None
        h = huella(permiso)
        cuentas = self.cuentas()
        with self.cerrojo:
            a = next((a for a in self.aparatos if hmac.compare_digest(a["hash"], h)), None)
            if not a or a["cuenta_id"] not in cuentas:
                return None
            a["uso"] = int(self.reloj())
            if a["uso"] - self._escrito.get(a["id"], 0) >= USO_CADA:
                try:
                    self.guardar()
                except OSError as e:
                    log.warning("No se pudo apuntar el último uso: %s", e)
            return a

    def quitar(self, ident):
        with self.cerrojo:
            antes = self.aparatos
            self.aparatos = [a for a in self.aparatos if a["id"] != ident]
            if len(self.aparatos) == len(antes):
                return False
            try:
                self.guardar()
            except OSError:
                self.aparatos = antes
                raise
        log.info("Aparato %s quitado", ident)
        return True

    def lista(self, este):
        """Los aparatos de las cuentas admitidas (los de una cuenta quitada ya no tienen acceso y no se enseñan)."""
        cuentas = self.cuentas()
        with self.cerrojo:
            return [{"id": a["id"], "cuenta": a["cuenta"], "tipo": a["tipo"], "nombre": a["nombre"],
                     "alta": a["alta"], "uso": a["uso"], "este": a["id"] == este}
                    for a in sorted(self.aparatos, key=lambda a: -a["uso"]) if a["cuenta_id"] in cuentas]


class Manejador(BaseHTTPRequestHandler):
    server_version = "puerta"
    sys_version = ""
    puerta = None

    def log_message(self, formato, *args):   # nada de cuerpos ni cabeceras en el registro
        log.debug("%s %s", self.command, self.path.split("?")[0])

    def responder(self, codigo, datos=None):
        cuerpo = b"" if datos is None else json.dumps(datos, ensure_ascii=False).encode()
        self.send_response(codigo)
        self.send_header("Cache-Control", "no-store")
        if datos is not None:
            self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(cuerpo)))
        self.end_headers()
        self.wfile.write(cuerpo)

    def permiso(self):
        cab = self.headers.get("Authorization", "")
        return cab[7:].strip() if cab.startswith("Bearer ") else ""

    def ip(self):
        # Caddy pone la del aparato en X-Forwarded-For; la puerta solo escucha en 127.0.0.1
        return (self.headers.get("X-Forwarded-For") or self.client_address[0]).split(",")[0].strip()

    def do_GET(self):
        ruta = self.path.split("?")[0]
        if ruta == "/permiso":
            return self.responder(200 if self.puerta.comprobar(self.permiso()) else 401)
        if ruta == "/aparatos":
            a = self.puerta.comprobar(self.permiso())
            if not a:
                return self.responder(401)
            return self.responder(200, {"aparatos": self.puerta.lista(a["id"])})
        self.responder(404)

    def do_DELETE(self):
        ruta = self.path.split("?")[0]
        if not ruta.startswith("/aparatos/"):
            return self.responder(404)
        if not self.puerta.comprobar(self.permiso()):
            return self.responder(401)
        try:
            hecho = self.puerta.quitar(ruta[len("/aparatos/"):])
        except OSError as e:
            log.error("No se pudo quitar el aparato: %s", e)
            return self.responder(500, {"error": "el servidor no pudo guardar el cambio"})
        self.responder(204 if hecho else 404)

    def do_POST(self):
        if self.path.split("?")[0] != "/entrar":
            return self.responder(404)
        try:
            largo = int(self.headers.get("Content-Length") or 0)
        except ValueError:
            largo = -1
        if largo < 0:
            return self.responder(400)
        if largo > MAX_CUERPO:
            return self.responder(413)
        if not self.puerta.limitador.dejar(self.ip()):
            return self.responder(429, {"error": "demasiados intentos"})
        try:
            d = json.loads(self.rfile.read(largo) or b"{}")
            sesion = d.get("twitch")
            aparato = d.get("aparato") if isinstance(d.get("aparato"), dict) else {}
        except (ValueError, AttributeError):
            return self.responder(400)
        if not isinstance(sesion, str) or not sesion:
            return self.responder(400)
        try:
            return self.responder(200, self.puerta.entrar(sesion, aparato))
        except SesionMala:
            return self.responder(401, {"error": "Twitch no acepta la sesión"})
        except SinAcceso:
            return self.responder(403, {"error": "esta cuenta no tiene acceso"})
        except NoGuardado:
            return self.responder(500, {"error": "el servidor no pudo guardar el aparato"})
        except Exception as e:   # sin la sesión en el mensaje
            log.error("No se pudo comprobar la sesión con Twitch: %s", type(e).__name__)
            return self.responder(502, {"error": "no se pudo comprobar con Twitch"})


def servidor(puerta, host, puerto):
    manejador = type("ManejadorPuerta", (Manejador,), {"puerta": puerta})
    return ThreadingHTTPServer((host, puerto), manejador)


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--version", action="store_true")
    # Las rutas y el puerto los pone solo comun.sh (el servicio audio-vod-puerta): sin valores aquí que se desajusten
    ap.add_argument("--cuentas")
    ap.add_argument("--aparatos")
    ap.add_argument("--puerto", type=int)
    a = ap.parse_args()
    if a.version:
        print(VERSION)
        return
    if not (a.cuentas and a.aparatos and a.puerto):
        ap.error("faltan --cuentas, --aparatos y --puerto")
    logging.basicConfig(level=logging.INFO, format="%(levelname)s %(message)s")
    s = servidor(Puerta(a.cuentas, a.aparatos), "127.0.0.1", a.puerto)
    log.info("Puerta %s escuchando en 127.0.0.1:%d", VERSION, a.puerto)
    s.serve_forever()


if __name__ == "__main__":
    main()
