"""Dice si Twitch acepta una sesión (validate) y de qué cuenta es. Para la parte 2b del lote «Extensión y seguir
por donde ibas»: comprobar que el servidor podrá reconocer la sesión de la tele, el móvil y Chrome.

La sesión no se escribe en ningún archivo ni en pantalla: se pide con getpass (no se ve al pegarla), se manda solo a
Twitch (id.twitch.tv) y se olvida al acabar. Solo se enseña si la acepta, la cuenta, de qué cliente es y cuánto le
queda.

Uso: python herramientas/probar_sesion_twitch.py y pegar la sesión (por ejemplo, la cookie auth-token de Chrome).
"""
import getpass
import json
import re
import sys
import urllib.error
import urllib.request

CLIENTES = {
    "kimne78kx3ncx6brgo4mv6wki5h1ko": "la web de Twitch (Chrome)",
    "ue6666qo983tsx6so1t0vnawi233wa": "la app de Twitch para tele (la que usa Reswitch en la tele y el móvil)",
    "kd1unb4b3q4t58fwlpcbzcbnm76a8fp": "la app de Twitch para Android",
}


def validar(sesion):
    pedido = urllib.request.Request(
        "https://id.twitch.tv/oauth2/validate", headers={"Authorization": "OAuth " + sesion}
    )
    try:
        with urllib.request.urlopen(pedido, timeout=15) as r:
            return r.status, json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode("utf-8"))
        except ValueError:
            return e.code, {}


def limpiar(texto):
    texto = texto.strip().strip('"').strip()
    texto = re.sub(r"^(OAuth|Bearer)\s+", "", texto, flags=re.I)
    return texto


def main():
    print("Pega la sesión de Twitch y pulsa Intro (no se verá al pegarla).")
    print("En Chrome: en twitch.tv, F12 > Aplicación > Cookies > https://www.twitch.tv > auth-token > su valor.")
    sesion = limpiar(getpass.getpass("Sesión: "))
    if not sesion:
        sys.exit("No has pegado nada.")
    codigo, datos = validar(sesion)
    sesion = None
    if codigo != 200:
        print("Twitch NO la acepta (respuesta %s: %s)." % (codigo, datos.get("message", "sin detalle")))
        sys.exit(1)
    cliente = datos.get("client_id", "")
    print("Twitch la acepta.")
    print("  Cuenta:   %s (número %s)" % (datos.get("login"), datos.get("user_id")))
    print("  Cliente:  %s" % CLIENTES.get(cliente, "otro (%s)" % cliente))
    caduca = datos.get("expires_in")
    if caduca:
        print("  Caduca:   en %d días y %d horas" % (caduca // 86400, caduca % 86400 // 3600))
    else:
        print("  Caduca:   no lo dice (no caduca por tiempo)")


if __name__ == "__main__":
    main()
