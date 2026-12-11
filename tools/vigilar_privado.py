"""Busca datos privados en lo que va a git o entraría con el próximo commit. Lo lanza tools/check.ps1.

El repositorio es público: no pueden entrar la dirección del servidor, su IP ni su dominio, el usuario SSH, claves,
tokens, rutas de este PC, correos ni el nombre de este equipo (CLAUDE.md, «Reglas fijas»). Se mira:

  - cada archivo que git sigue o que entraría con «git add .» (los no ignorados), tal como está en el disco;
  - y lo ya preparado con «git add» cuando en el disco ha cambiado después, que es lo que entraría en el commit.

Los datos concretos (dirección, IP, dominio viejo, usuario SSH) se leen de privado/, que no va a git. Sin privado/, el
resultado es un error, salvo con --sin-privado (un clon nuevo, otro PC): entonces solo se buscan los patrones.

Nunca se enseña el dato encontrado, solo el archivo y el motivo.

    python tools/vigilar_privado.py [--sin-privado]

Sale con 0 si no hay nada, 1 si encuentra algo y 2 si no puede mirar (falta privado/, git falla).
"""
import argparse
import os
import re
import subprocess
import sys
from pathlib import Path
from urllib.parse import urlparse


class FaltaPrivado(Exception):
    """No se pueden leer de privado/ los datos que hay que vigilar."""


# Patrones que no dependen de privado/. Se buscan en los archivos de texto (no en imágenes ni binarios).
PATRONES = [
    ("clave privada", rb"-----BEGIN [A-Z ]*PRIVATE KEY-----"),
    ("clave SSH", rb"\b(?:ssh-(?:ed25519|rsa|dss)|ecdsa-sha2-nistp\d+) AAAA[0-9A-Za-z+/]{20,}"),
    ("token", rb"\b(?:gh[pousr]_[A-Za-z0-9]{36}|github_pat_[A-Za-z0-9_]{20,}|AIza[0-9A-Za-z_-]{35}|AKIA[0-9A-Z]{16}"
              rb"|xox[baprs]-[A-Za-z0-9-]{10,})"),
    # Un valor con letras y números tras «token», «password», «clave»…: las constantes de Xtra son solo palabras
    ("token", rb"(?i)(?:token|secret|password|passwd|contrase(?:n|\xc3\xb1)a|clave|api[_-]?key)[\"']?\s*[:=]\s*[\"']?"
              rb"(?=[A-Za-z0-9_./+=-]*[0-9])(?=[A-Za-z0-9_./+=-]*[A-Za-z])[A-Za-z0-9_./+=-]{20,}"),
    ("token", rb"(?i)token=[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"),   # el de DuckDNS
    ("ruta de un PC", rb"(?i)\b[a-z]:(?:\\\\|\\|/)+users(?:\\\\|\\|/)+(?!tu_usuario\b|public\b|default\b)"
                      rb"[^\\/\s\"'`<>*%$]+"),
    # (partido en dos para que este archivo no salte a sí mismo)
    ("ruta de un PC", rb"(?i)/c/users/" + rb"(?!tu_usuario\b|public\b)[^/\s\"'`<>*%$()]+"),
]
CORREO = re.compile(rb"\b([A-Za-z0-9._%+-]+)@((?:[a-z0-9-]+\.)+[a-z]{2,24})\b")
# Los correos que sí pueden estar: los anónimos de GitHub y los de ejemplo
CORREOS_BIEN = re.compile(rb"(?:^|\.)(?:noreply\.github\.com|example\.(?:com|org|net))$")
# «this@Clase.metodo» de Kotlin no es un correo, y los «noreply@» no son de nadie
NO_ES_CORREO = {b"this", b"noreply", b"no-reply"}

# Direcciones que salen en PRIVADO.md pero no son de nadie
IP_COMUNES = re.compile(r"^(?:127\.|0\.|10\.0\.2\.|255\.|1\.1\.1\.1$|8\.8\.)")


def _git(raiz, *orden):
    """Salida de git; un fallo de git es un error, nunca «no hay nada»."""
    return subprocess.run(["git", *orden], cwd=raiz, capture_output=True, check=True).stdout


def terminos_privados(raiz, sin_privado=False):
    """[(motivo, bytes en minúsculas)] que no pueden estar en git."""
    raiz = Path(raiz)
    terminos = []
    servidor = raiz / "privado" / "servidor.txt"
    privado = raiz / "privado" / "PRIVADO.md"
    if not servidor.exists() and not privado.exists():
        if not sin_privado:
            raise FaltaPrivado("no está privado/ (servidor.txt y PRIVADO.md): sin él no se vigila ninguna dirección. "
                               "En otro equipo, lanza el check con -SinPrivado.")
    if servidor.exists():
        host = urlparse(servidor.read_text(encoding="utf-8").strip()).hostname
        if not host or "." not in host:
            raise FaltaPrivado("privado/servidor.txt no es https://dominio")
        terminos.append(host)
    if privado.exists():
        texto = privado.read_text(encoding="utf-8")
        ips = [ip for ip in re.findall(r"(?<![\d.])(?:\d{1,3}\.){3}\d{1,3}(?![\d.])", texto)
               if all(int(p) < 256 for p in ip.split(".")) and not IP_COMUNES.match(ip)]
        usuarios = re.findall(r"\bssh\b[^`\n]*?\s([a-z_][a-z0-9_.-]*)@", texto)
        if not ips or not usuarios:
            # Si cambia la forma de PRIVADO.md, se dice: no se deja de vigilar sin avisar
            raise FaltaPrivado("en privado/PRIVADO.md ya no se encuentra %s (¿ha cambiado su forma?)"
                               % ("la IP del servidor" if not ips else "el usuario SSH («ssh … usuario@ip»)"))
        terminos += ips + usuarios + re.findall(r"[a-z0-9-]+\.duckdns\.org", texto)
    vistos = []
    for t in terminos:
        t = t.lower().encode()
        if t not in vistos:
            vistos.append(t)
    return [("dato de privado/", t) for t in vistos]


def _busca_termino(termino):
    """Un dato de privado/ como palabra entera: «1.2.3.4» no salta en «1.2.3.45»."""
    return re.compile(rb"(?<![A-Za-z0-9_.-])" + re.escape(termino) + rb"(?![A-Za-z0-9_-]|\.[0-9])")


def archivos(raiz):
    """[(ruta, bytes)]: lo que entraría en el próximo commit, del disco y de lo preparado."""
    raiz = Path(raiz)
    nombres = [n.decode("utf-8", "surrogateescape")
               for n in _git(raiz, "ls-files", "-z", "--cached", "--others", "--exclude-standard").split(b"\0") if n]
    for nombre in dict.fromkeys(nombres):
        ruta = raiz / nombre
        if ruta.is_file():
            yield nombre, ruta.read_bytes()
    # Lo preparado que en el disco ya es distinto: lo preparado es lo que entraría
    cambiados = [n.decode("utf-8", "surrogateescape")
                 for n in _git(raiz, "diff", "--name-only", "-z", "--no-renames").split(b"\0") if n]
    for nombre in cambiados:
        try:
            yield nombre, _git(raiz, "show", ":" + nombre)
        except subprocess.CalledProcessError:
            pass   # borrado de lo preparado


def buscar(raiz, sin_privado=False):
    """[(archivo, motivo)] ordenados, sin el dato."""
    terminos = [(m, _busca_termino(t)) for m, t in terminos_privados(raiz, sin_privado)]
    equipo = os.environ.get("COMPUTERNAME", "").strip().lower().encode()
    if len(equipo) >= 3:
        terminos.append(("nombre de este equipo", _busca_termino(equipo)))
    patrones = [(m, re.compile(p)) for m, p in PATRONES]
    hallados = set()
    for nombre, datos in archivos(raiz):
        bajo = datos.lower()
        for motivo, patron in terminos:
            if patron.search(bajo):
                hallados.add((nombre, motivo))
        if b"\0" in datos[:8000]:
            continue   # binario: solo los datos de privado/
        for motivo, patron in patrones:
            if patron.search(datos):
                hallados.add((nombre, motivo))
        for local, dominio in CORREO.findall(datos):
            if local.lower() not in NO_ES_CORREO and not CORREOS_BIEN.search(dominio.lower()):
                hallados.add((nombre, "correo"))
    return sorted(hallados)


def main():
    ap = argparse.ArgumentParser(description="Busca datos privados en lo que va a git.")
    ap.add_argument("--sin-privado", action="store_true", help="sin privado/: solo los patrones (otro equipo)")
    a = ap.parse_args()
    raiz = Path(__file__).resolve().parent.parent
    try:
        hallados = buscar(raiz, a.sin_privado)
    except FaltaPrivado as e:
        print("   " + str(e))
        return 2
    except subprocess.CalledProcessError as e:
        print("   git falló (%s): no se ha podido mirar" % " ".join(e.cmd[1:2]))
        return 2
    for nombre, motivo in hallados:
        print("   %s: %s" % (nombre, motivo))
    if not hallados:
        print("   nada privado (%s)" % ("solo los patrones, sin privado/" if a.sin_privado else "con privado/"))
    return 1 if hallados else 0


if __name__ == "__main__":
    sys.exit(main())
