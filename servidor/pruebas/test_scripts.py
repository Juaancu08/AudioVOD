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

    def bash(self, orden, **mas):
        d = self.dir.as_posix()
        entorno = dict(os.environ, ETC=d + "/etc", CADDYFILE=d + "/Caddyfile", APP=d + "/app")
        entorno.update(mas)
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
        # Mientras haya clave, la dirección vieja sigue sirviendo (los aparatos de antes), después de /audio/
        self.assertIn("handle_path /0123abcd/* {", c)
        self.assertLess(c.index("handle_path /audio/*"), c.index("handle_path /0123abcd/*"))
        self.assertLess(c.index("handle_path /0123abcd/*"), c.index("respond 404"))
        self.assertIn("root * %s" % (self.dir / "datos").as_posix(), c)
        self.assertIn('header @trozos Cache-Control "private, max-age=31536000, immutable"', c)
        self.assertIn('header @listas Cache-Control "no-cache"', c)
        self.assertIn("respond 404", c)
        self.assertNotIn("browse", c)

    def test_sin_clave_no_queda_nada_viejo(self):
        # Tras --quitar-lo-viejo: ni la dirección con la clave, ni CORS abierto, ni caché pública (S9)
        (self.dir / "etc" / "dominios").write_text("nuevo.org\n")
        (self.dir / "etc" / "clave").unlink()
        r = self.bash("caddyfile")
        self.assertEqual(r.returncode, 0, r.stderr)
        c = r.stdout
        self.assertNotIn("0123abcd", c)
        self.assertNotIn("Access-Control-Allow-Origin", c)
        self.assertNotIn("public", c)
        self.assertIn("handle_path /audio/* {", c)
        self.assertIn("respond 404", c)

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

    def falso_caddy(self, version):
        caddy = self.dir / "bin" / "caddy"
        caddy.write_text('#!/bin/sh\necho "%s"\n' % version, newline="\n")
        caddy.chmod(0o755)

    def test_caddy_2_5_o_mas(self):
        for version, bien in (("v2.6.2 h1:abc=", True), ("v2.5.0", True), ("v2.10.1 h1:x", True),
                              ("v2.4.6 h1:abc=", False), ("", False)):
            self.falso_caddy(version)
            self.assertEqual(self.bash("caddy_al_dia").returncode == 0, bien, version)

    def test_poner_caddy_con_caddy_viejo_no_toca_nada(self):
        (self.dir / "etc" / "dominios").write_text("nuevo.org\n")
        (self.dir / "Caddyfile").write_text(CADDY_VIEJO, newline="\n")
        self.falso_caddy("v2.4.6 h1:abc=")
        r = self.bash("poner_caddy")
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("2.5", r.stderr)
        self.assertEqual((self.dir / "Caddyfile").read_text(), CADDY_VIEJO)

    def cabeceras(self, codigo, texto):
        return subprocess.run([BASH, "-c", 'B="%s/bin"; command -v cygpath >/dev/null && B="$(cygpath -u "$B")"; '
                               'export PATH="$B:$PATH"; source "%s/comun.sh"; cabeceras_bien %s'
                               % (self.dir.as_posix(), SERVIDOR.as_posix(), codigo)],
                              input=texto, capture_output=True, text=True, encoding="utf-8",
                              env=dict(os.environ, PYTHONIOENCODING="utf-8"))

    def test_cabeceras_del_audio_sin_permiso(self):
        # Lo que da la puerta por Caddy: 401 con no-store
        r = self.cabeceras(401, "HTTP/2 401 \r\ncache-control: no-store\r\ncontent-length: 0\r\n\r\n")
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertEqual(self.cabeceras(404, "HTTP/2 404 \r\nserver: x\r\n").returncode, 0)
        # Si dejara pasar o saliera guardable, falla y dice por qué
        r = self.cabeceras(401, "HTTP/2 200 \r\ncache-control: no-cache\r\n")
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("da 200 y no 401", r.stdout)
        r = self.cabeceras(401, "HTTP/2 401 \r\nCache-Control: private, max-age=31536000, immutable\r\n")
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("caché", r.stdout)
        self.assertNotEqual(self.cabeceras(401, "curl: (7) Failed to connect").returncode, 0)

    def test_cuentas_admitidas(self):
        r = self.bash("poner_cuenta 111 yo; poner_cuenta 222 hermano; poner_cuenta 111 yo2; quitar_cuenta 222")
        self.assertEqual(r.returncode, 0, r.stderr)
        d = json.loads((self.dir / "etc" / "cuentas.json").read_text())
        self.assertEqual(d, {"cuentas": {"111": "yo2"}})
        self.assertNotEqual(self.bash("poner_cuenta abc yo").returncode, 0)   # el número, no el nombre

    @unittest.skipIf(os.name == "nt", "los permisos de Linux")
    def test_cuentas_nunca_sin_permisos(self):
        # Los permisos van puestos antes de cambiar el archivo (R30): nunca hay un instante en que la puerta no pueda
        # leerlo o en que lo pueda leer cualquiera
        r = self.bash("poner_cuenta 111 yo")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertEqual((self.dir / "etc" / "cuentas.json").stat().st_mode & 0o777, 0o640)
        self.assertEqual([p.name for p in (self.dir / "etc").iterdir() if p.name.endswith(".tmp")], [])

    def falso(self, nombre, guion):
        f = self.dir / "bin" / nombre
        f.write_text("#!/bin/sh\n" + guion + "\n", newline="\n")
        f.chmod(0o755)

    def test_volver_deshace_lo_que_trajo_la_actualizacion(self):
        # La actualización trajo la puerta: volver la para y quita su servicio (las cuentas, que pone el usuario, se
        # quedan), y volver otra vez la repone activada, para que arranque sola tras un reinicio. systemctl y
        # journalctl son de mentira: nada sale de la carpeta de la prueba.
        d = self.dir
        app, sysd = d / "app", d / "systemd"
        for c in (app / "anterior", app / "venv" / "bin", sysd):
            c.mkdir(parents=True)
        self.falso("systemctl", 'echo "$@" >> "%s/systemctl.log"' % d.as_posix())
        self.falso("journalctl", 'echo "Grabador 2.1.0 Grabador 2.2.0"')
        py = app / "venv" / "bin" / "python"
        py.write_text('#!/bin/sh\nexec "%s" "$@"\n' % Path(sys.executable).as_posix(), newline="\n")
        py.chmod(0o755)
        (app / "grabador.py").write_text('print("2.2.0")\n')
        (app / "anterior" / "grabador.py").write_text('print("2.1.0")\n')
        (app / "anterior" / "config.json").write_text((d / "etc" / "config.json").read_text())
        (app / "anterior" / "audio-vod.service").write_text("antes\n")
        (app / "anterior" / "no-habia").write_text("audio-vod-puerta.service\ncuentas.json\n", newline="\n")
        (sysd / "audio-vod.service").write_text("ahora\n")
        (sysd / "audio-vod-puerta.service").write_text("la puerta\n")
        (d / "etc" / "cuentas.json").write_text('{"cuentas": {"111": "yo"}}')
        # Las rutas, como las ve bash: «C:» partiría en dos la lista de AJENOS («ruta:nombre»)
        def ruta(x):
            x = x.as_posix()
            return subprocess.run([BASH, "-c", 'cygpath -u "$1" 2>/dev/null || echo "$1"', "_", x],
                                  capture_output=True, text=True).stdout.strip() or x
        entorno = dict(SYSTEMD=ruta(sysd), ETC=ruta(d / "etc"), APP=ruta(app), CADDYFILE=ruta(d / "Caddyfile"),
                       ESPERA_ARRANQUE="0")

        r = self.bash("volver_sin_preguntar", **entorno)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertTrue((d / "etc" / "cuentas.json").exists(), r.stdout + r.stderr)
        self.assertFalse((sysd / "audio-vod-puerta.service").exists())
        self.assertIn("disable --now audio-vod-puerta", (d / "systemctl.log").read_text())
        self.assertEqual((sysd / "audio-vod.service").read_text(), "antes\n")
        self.assertEqual((app / "grabador.py").read_text(), 'print("2.1.0")\n')

        r = self.bash("volver_sin_preguntar", **entorno)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertEqual((d / "etc" / "cuentas.json").read_text(), '{"cuentas": {"111": "yo"}}')
        self.assertEqual((sysd / "audio-vod-puerta.service").read_text(), "la puerta\n")
        self.assertEqual((sysd / "audio-vod.service").read_text(), "ahora\n")
        self.assertEqual((app / "grabador.py").read_text(), 'print("2.2.0")\n')
        registro = (d / "systemctl.log").read_text().splitlines()
        self.assertIn("enable audio-vod-puerta", registro)
        self.assertGreater(registro.index("restart audio-vod-puerta"), registro.index("enable audio-vod-puerta"))

    def test_quitar_un_dominio(self):
        (self.dir / "etc" / "dominios").write_text("uno.org\ndos.org\n", newline="\n")
        r = self.bash("quitar_dominio uno.org; quitar_dominio nada.org")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertEqual((self.dir / "etc" / "dominios").read_text().split(), ["dos.org"])
        self.assertEqual([p.name for p in (self.dir / "etc").iterdir() if p.name.endswith(".tmp")], [])

    def test_red_sin_enfriarse_entre_trozos(self):
        # Sin esto, tras unos segundos sin pedir nada la conexión vuelve a empezar despacio: un trozo de audio pasa de
        # 0,12-0,2 s a 0,52 s (medido el 2026-12-09). Un «sysctl» de mentira apunta qué se pide.
        sysctl = self.dir / "bin" / "sysctl"
        sysctl.write_text('#!/bin/sh\necho "$@" >> "%s/sysctl.log"\n' % self.dir.as_posix(), newline="\n")
        sysctl.chmod(0o755)
        conf = self.dir / "etc" / "90-audio-vod.conf"
        r = self.bash('RED="%s"; poner_red; poner_red' % conf.as_posix())
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertEqual(conf.read_text().strip().splitlines()[-1], "net.ipv4.tcp_slow_start_after_idle = 0")
        self.assertIn("-p", (self.dir / "sysctl.log").read_text())
        r = self.bash('RED="%s"; quitar_red' % conf.as_posix())
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertFalse(conf.exists())
        self.assertIn("net.ipv4.tcp_slow_start_after_idle=1", (self.dir / "sysctl.log").read_text())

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
