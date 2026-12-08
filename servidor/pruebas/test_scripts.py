"""Pruebas de lo que hacen sin systemd los scripts del servidor (`comun.sh`) y de `cloudflare_dns.py`.

Lo de systemd y Caddy (reiniciar, recargar) no se puede probar aquí: lo comprueba `actualizar.sh` en el servidor, con
vuelta atrás si algo falla.
"""
import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
import unittest
from pathlib import Path

SERVIDOR = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(SERVIDOR))
import cloudflare_dns as cf  # noqa: E402

BASH = shutil.which("bash")

# El Caddyfile que escribía instalar.sh hasta la 2.0.0, como está hoy en el servidor
CADDY_VIEJO = """# audio-vod: sirve las grabaciones solo a quien conozca la clave
{
	servers {
		protocols h1 h2
	}
}

viejo.duckdns.org {
	handle_path /abc/* {
		root * /datos
		file_server
	}
	handle {
		respond 404
	}
}
"""


@unittest.skipUnless(BASH, "sin bash")
class Comun(unittest.TestCase):
    def setUp(self):
        self.dir = Path(tempfile.mkdtemp(prefix="comun-"))
        self.addCleanup(shutil.rmtree, self.dir, True)
        (self.dir / "etc").mkdir()
        (self.dir / "bin").mkdir()
        (self.dir / "datos").mkdir()
        # En Windows, «python3» es un atajo a la tienda: uno que llama a este Python
        py = self.dir / "bin" / "python3"
        py.write_text('#!/bin/sh\nexec "%s" "$@"\n' % Path(sys.executable).as_posix(), newline="\n")
        py.chmod(0o755)
        (self.dir / "etc" / "clave").write_text("0123abcd\n")
        (self.dir / "etc" / "config.json").write_text(json.dumps({"carpeta": (self.dir / "datos").as_posix()}))

    def bash(self, orden):
        d = self.dir.as_posix()
        entorno = dict(os.environ, ETC=d + "/etc", CADDYFILE=d + "/Caddyfile", APP=d + "/app")
        # En Windows la ruta lleva «C:», que en PATH partiría en dos: se pasa a /c/… con cygpath
        guion = ('B="%s/bin"; command -v cygpath >/dev/null && B="$(cygpath -u "$B")"; export PATH="$B:$PATH"; '
                 'source "%s/comun.sh"; %s') % (d, SERVIDOR.as_posix(), orden)
        return subprocess.run([BASH, "-c", guion], capture_output=True, text=True, env=entorno)

    def test_saca_el_dominio_del_caddyfile_viejo(self):
        (self.dir / "Caddyfile").write_text(CADDY_VIEJO, newline="\n")
        r = self.bash("dominios")
        self.assertEqual(r.stdout.split(), ["viejo.duckdns.org"], r.stderr)
        self.assertEqual((self.dir / "etc" / "dominios").read_text().split(), ["viejo.duckdns.org"])

    def test_el_caddyfile_que_trae_caddy_no_da_dominios(self):
        (self.dir / "Caddyfile").write_text(":80 {\n\troot * /usr/share/caddy\n\tfile_server\n}\n", newline="\n")
        self.assertEqual(self.bash("anadir_dominio nuevo.org; dominios").stdout.split(), ["nuevo.org"])

    def test_sin_dominios_poner_caddy_no_toca_nada(self):
        (self.dir / "Caddyfile").write_text(CADDY_VIEJO.replace("audio-vod", "otro"), newline="\n")
        r = self.bash("poner_caddy")
        self.assertNotEqual(r.returncode, 0)
        self.assertEqual((self.dir / "Caddyfile").read_text(), CADDY_VIEJO.replace("audio-vod", "otro"))

    def test_anadir_dominio_sin_repetir(self):
        (self.dir / "Caddyfile").write_text(CADDY_VIEJO, newline="\n")
        r = self.bash("anadir_dominio nuevo.org; anadir_dominio nuevo.org; dominios")
        self.assertEqual(r.stdout.split(), ["viejo.duckdns.org", "nuevo.org"], r.stderr)

    def test_caddyfile_con_los_dos_dominios_y_la_cache(self):
        (self.dir / "etc" / "dominios").write_text("viejo.duckdns.org\nnuevo.org\n")
        r = self.bash("caddyfile")
        self.assertEqual(r.returncode, 0, r.stderr)
        c = r.stdout
        self.assertIn("viejo.duckdns.org, nuevo.org {", c)
        self.assertIn("handle_path /0123abcd/* {", c)
        self.assertIn("root * %s" % (self.dir / "datos").as_posix(), c)
        self.assertIn('header @trozos Cache-Control "public, max-age=31536000, immutable"', c)
        self.assertIn('header @listas Cache-Control "no-cache"', c)
        self.assertIn("respond 404", c)
        self.assertNotIn("browse", c)

    def test_caddyfile_con_la_puerta(self):
        (self.dir / "etc" / "dominios").write_text("nuevo.org\n")
        c = self.bash("caddyfile").stdout
        # Entrar y la lista de aparatos van a la puerta, que solo escucha en 127.0.0.1
        self.assertIn("handle /entrar {\n\t\treverse_proxy 127.0.0.1:8090", c)
        self.assertIn("handle /aparatos* {\n\t\treverse_proxy 127.0.0.1:8090", c)
        # Las grabaciones con permiso: la puerta lo comprueba antes de servir cada archivo
        audio = c[c.index("handle_path /audio/* {"):]
        audio = audio[:audio.index("\n\t}\n")]
        self.assertIn("forward_auth 127.0.0.1:8090 {\n\t\t\t\turi /permiso", audio)
        # En «route», la puerta va antes que las cabeceras de caché: un 401 no sale como guardable un año
        self.assertIn("route {", audio)
        self.assertLess(audio.index("forward_auth"), audio.index("header @trozos"))
        self.assertIn("root * %s" % (self.dir / "datos").as_posix(), audio)
        self.assertIn('Cache-Control "private, max-age=31536000, immutable"', audio)
        self.assertNotIn("Access-Control-Allow-Origin", audio)   # S9: sin CORS abierto a cualquier web

    def test_cuentas_admitidas(self):
        r = self.bash("poner_cuenta 111 yo; poner_cuenta 222 hermano; poner_cuenta 111 yo2; quitar_cuenta 222")
        self.assertEqual(r.returncode, 0, r.stderr)
        d = json.loads((self.dir / "etc" / "cuentas.json").read_text())
        self.assertEqual(d, {"cuentas": {"111": "yo2"}})
        self.assertNotEqual(self.bash("poner_cuenta abc yo").returncode, 0)   # el número, no el nombre

    def test_sin_dominios_no_escribe_nada(self):
        r = self.bash("caddyfile")
        self.assertNotEqual(r.returncode, 0)

    def test_hay_directo(self):
        indice = self.dir / "datos" / "indice.json"
        self.assertEqual(self.bash("hay_directo").returncode, 1)
        indice.write_text(json.dumps({"grabaciones": [{"en_directo": False}]}))
        self.assertEqual(self.bash("hay_directo").returncode, 1)
        indice.write_text(json.dumps({"grabaciones": [{"en_directo": False}, {"en_directo": True}]}))
        self.assertEqual(self.bash("hay_directo").returncode, 0)
        r = self.bash("negarse_si_hay_directo; echo sigue")
        self.assertEqual(r.returncode, 2)
        self.assertNotIn("sigue", r.stdout)
        r = self.bash("AUNQUE_HAYA_DIRECTO=1 negarse_si_hay_directo; echo sigue")
        self.assertEqual(r.returncode, 0)
        self.assertIn("sigue", r.stdout)

    def test_hay_directo_por_el_estado_del_grabador(self):
        estado = self.dir / "datos" / "estado.json"
        canales = {"canal": {"en_directo": True, "grabando": False}}
        estado.write_text(json.dumps({"latido": time.time(), "canales": canales}))
        self.assertEqual(self.bash("hay_directo").returncode, 0)
        estado.write_text(json.dumps({"latido": time.time() - 600, "canales": canales}))   # grabador parado
        self.assertEqual(self.bash("hay_directo").returncode, 1)

    def test_si_no_se_puede_saber_dice_que_hay_directo(self):
        (self.dir / "datos" / "indice.json").write_text("{roto")
        self.assertEqual(self.bash("hay_directo").returncode, 0)


class ApiFalsa:
    def __init__(self, registros):
        self.registros = registros
        self.llamadas = []

    def llamar(self, metodo, ruta, cuerpo=None):
        self.llamadas.append((metodo, ruta, cuerpo))
        return self.registros if metodo == "GET" else {}


class Cloudflare(unittest.TestCase):
    def test_ip_de_la_traza(self):
        self.assertEqual(cf.ip_publica(lambda _: "fl=1\nh=1.1.1.1\nip=203.0.113.7\nts=1\n"), "203.0.113.7")

    def test_crea_el_registro_si_no_hay(self):
        api = ApiFalsa([])
        self.assertEqual(cf.poner(api, "midominio.org", "203.0.113.7"), "creado")
        metodo, ruta, cuerpo = api.llamadas[-1]
        self.assertEqual((metodo, ruta), ("POST", "/dns_records"))
        self.assertEqual((cuerpo["content"], cuerpo["proxied"]), ("203.0.113.7", False))

    def test_no_escribe_si_ya_esta_bien(self):
        api = ApiFalsa([{"id": "r1", "content": "203.0.113.7", "proxied": False}])
        self.assertEqual(cf.poner(api, "midominio.org", "203.0.113.7"), "igual")
        self.assertEqual(len(api.llamadas), 1)

    def test_cambia_la_ip(self):
        api = ApiFalsa([{"id": "r1", "content": "198.51.100.1", "proxied": False}])
        self.assertEqual(cf.poner(api, "midominio.org", "203.0.113.7"), "cambiado")
        self.assertEqual(api.llamadas[-1][:2], ("PATCH", "/dns_records/r1"))

    def test_si_lo_encuentra_en_naranja_lo_pasa_a_solo_dns(self):
        # El proxy de Cloudflare (la nube naranja) lo bloquean en España durante el fútbol: siempre solo DNS
        api = ApiFalsa([{"id": "r1", "content": "203.0.113.7", "proxied": True}])
        self.assertEqual(cf.poner(api, "midominio.org", "203.0.113.7"), "cambiado")
        metodo, ruta, cuerpo = api.llamadas[-1]
        self.assertEqual((metodo, ruta), ("PATCH", "/dns_records/r1"))
        self.assertIs(cuerpo["proxied"], False)

    def test_sin_configuracion_no_hace_nada(self):
        cf.CONFIG = Path(tempfile.gettempdir()) / "no-existe-cloudflare.json"
        self.assertEqual(cf.main(), 0)


if __name__ == "__main__":
    unittest.main()
