"""El check encuentra lo privado antes de que entre en el repositorio, que es público (R21 de docs/REVISION.md).

Cada prueba monta un repositorio de git de mentira con un dato privado falso y comprueba que `tools/vigilar_privado.py`
lo encuentra (o que no da un aviso falso). Los datos falsos se escriben a trozos para que este archivo no los lleve
enteros: si no, el propio check los encontraría aquí.
"""
import os
import shutil
import stat
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import vigilar_privado as V  # noqa: E402

# Datos privados de mentira (direcciones de documentación, nada real)
HOST = "mi-servidor-" + "falso.example.net"
IP = "203.0.113." + "77"
IP_CASA = "198.51.100." + "23"
DUCK = "casa-" + "falsa.duckdns.org"
USUARIO_SSH = "usuariossh" + "falso"
PRIVADO_MD = """# Datos

- Servidor, IP `%s`, dominio `%s`.
- Entrar: `ssh -i ~/.ssh/clave %s@%s`.
- La tele, en `%s`.
""" % (IP, DUCK, USUARIO_SSH, IP, IP_CASA)


def borrar(carpeta):
    """Borra la carpeta de prueba (git deja sus objetos de solo lectura en Windows)."""
    for f in Path(carpeta).rglob("*"):
        if f.is_file():
            os.chmod(f, stat.S_IWRITE)
    shutil.rmtree(carpeta, ignore_errors=True)


def git(carpeta, *orden):
    subprocess.run(["git", *orden], cwd=carpeta, check=True, capture_output=True)


class Repositorio(unittest.TestCase):
    def setUp(self):
        self.dir = Path(tempfile.mkdtemp(prefix="vigilar-"))
        self.addCleanup(borrar, self.dir)
        git(self.dir, "init", "-q")
        git(self.dir, "config", "user.email", "x@users.noreply.github.com")
        git(self.dir, "config", "user.name", "x")
        git(self.dir, "config", "core.autocrlf", "false")
        (self.dir / ".gitignore").write_text("privado/\nignorado.txt\n")
        (self.dir / "privado").mkdir()
        (self.dir / "privado" / "servidor.txt").write_text("https://%s\n" % HOST)
        (self.dir / "privado" / "PRIVADO.md").write_text(PRIVADO_MD)
        (self.dir / "limpio.txt").write_text("nada que ver aquí\n")
        git(self.dir, "add", ".")
        git(self.dir, "commit", "-q", "-m", "inicio")
        # El nombre de este equipo no se mira en estas pruebas (no está en los archivos de mentira)
        parche = mock.patch.dict(os.environ, {"COMPUTERNAME": "EQUIPO" + "DEPRUEBA"})
        parche.start()
        self.addCleanup(parche.stop)

    def escribir(self, nombre, texto, modo="w"):
        ruta = self.dir / nombre
        ruta.parent.mkdir(parents=True, exist_ok=True)
        if isinstance(texto, bytes):
            ruta.write_bytes(texto)
        else:
            ruta.write_text(texto, encoding="utf-8", newline="")
        return ruta

    def hallazgos(self, **kw):
        return V.buscar(self.dir, **kw)

    def motivos(self, archivo, **kw):
        return {m for r, m in self.hallazgos(**kw) if r == archivo}


class LoQueSeEncuentra(Repositorio):
    def comprobar(self, texto, motivo):
        self.escribir("nuevo.txt", texto)
        self.assertIn(motivo, self.motivos("nuevo.txt"), texto)

    def test_limpio(self):
        self.assertEqual(self.hallazgos(), [])

    def test_direccion_del_servidor(self):
        self.comprobar("const S = 'https://%s/audio'\n" % HOST.upper(), "dato de privado/")

    def test_ip_del_servidor(self):
        self.comprobar("entra en %s:443\n" % IP, "dato de privado/")

    def test_ip_de_casa(self):
        self.comprobar("adb connect %s\n" % IP_CASA, "dato de privado/")

    def test_ip_que_solo_empieza_igual_no(self):
        self.escribir("nuevo.txt", "versión %s5\n" % IP)
        self.assertEqual(self.motivos("nuevo.txt"), set())

    def test_dominio_viejo(self):
        self.comprobar("curl https://%s\n" % DUCK, "dato de privado/")

    def test_usuario_ssh(self):
        self.comprobar("ssh %s@servidor\n" % USUARIO_SSH, "dato de privado/")

    def test_nombre_del_equipo(self):
        self.comprobar("hecho en %s\n" % os.environ["COMPUTERNAME"].lower(), "nombre de este equipo")

    def test_clave_privada(self):
        self.comprobar("-----BEGIN OPENSSH " + "PRIVATE KEY-----\nAAAA\n", "clave privada")

    def test_clave_ssh_publica(self):
        self.comprobar("ssh-ed25519 " + "AAAAC3NzaC1lZDI1NTE5AAAAIFalsaFalsaFalsaFalsa yo@pc\n", "clave SSH")

    def test_token_de_github(self):
        self.comprobar("t = 'ghp_" + "a" * 36 + "'\n", "token")

    def test_token_asignado(self):
        self.comprobar('{"oauth_token": "' + "abc123def456ghi789jkl0" + '"}\n', "token")

    def test_token_de_duckdns(self):
        self.comprobar("curl 'https://www.duckdns.org/update?domains=x&to" + "ken=12345678-1234-1234-1234-123456789abc'\n",
                       "token")

    def test_ruta_de_este_pc(self):
        self.comprobar("C:\\Users\\" + "alguien\\Documents\\x\n", "ruta de un PC")

    def test_ruta_de_este_pc_con_barras(self):
        self.comprobar("cd /c/Users/" + "alguien/x\n", "ruta de un PC")

    def test_correo(self):
        self.comprobar("escribe a persona.falsa@" + "gmail.com\n", "correo")

    def test_lo_preparado_con_git_add(self):
        # Preparado con «git add» y luego cambiado en el disco: entraría lo preparado, que es lo que hay que mirar
        self.escribir("nuevo.txt", "ssh %s@x\n" % USUARIO_SSH)
        git(self.dir, "add", "nuevo.txt")
        self.escribir("nuevo.txt", "limpio\n")
        self.assertIn("dato de privado/", self.motivos("nuevo.txt"))

    def test_lo_ya_en_git(self):
        self.escribir("viejo.txt", "IP %s\n" % IP)
        git(self.dir, "add", "viejo.txt")
        git(self.dir, "commit", "-q", "-m", "x")
        self.assertIn("dato de privado/", self.motivos("viejo.txt"))

    def test_dentro_de_un_binario(self):
        self.comprobar(b"\x89PNG\x00\x00" + HOST.encode() + b"\x00", "dato de privado/")

    def test_no_dice_el_dato(self):
        # Lo que enseña el check no lleva el valor, solo el archivo y el motivo
        self.escribir("nuevo.txt", "%s %s\n" % (HOST, USUARIO_SSH))
        texto = repr(self.hallazgos())
        for secreto in (HOST, USUARIO_SSH, IP):
            self.assertNotIn(secreto, texto)


class LoQueNoEsPrivado(Repositorio):
    def no_salta(self, texto):
        self.escribir("nuevo.kt", texto)
        self.assertEqual(self.motivos("nuevo.kt"), set(), texto)

    def test_ignorado_por_git(self):
        self.escribir("ignorado.txt", "ssh %s@x\n" % USUARIO_SSH)
        self.assertEqual(self.hallazgos(), [])

    def test_ruta_de_ejemplo(self):
        self.no_salta("sdk.dir=C:/Users/TU_USUARIO/AppData/Local/Android/Sdk\n")

    def test_kotlin_this(self):
        self.no_salta("this@LoginActivity.getAlertDialogBuilder(); this@apply.cancel()\n")

    def test_correo_anonimo_de_github(self):
        self.no_salta("Co-Authored-By: x <12345+x@users.noreply.github.com>")
        self.no_salta("Co-Authored-By: Claude <noreply@anthropic.com>")

    def test_correo_de_ejemplo(self):
        self.no_salta("tu@example.com\n")

    def test_constantes_de_xtra(self):
        self.no_salta('const val PROXY_PLAYBACK_ACCESS_TOKEN = "proxy_playback_access_token"\n')

    def test_direcciones_de_documentacion(self):
        self.no_salta("127.0.0.1 10.0.2.2 mi-audio.duckdns.org\n")


class SinPrivado(Repositorio):
    def test_sin_privado_da_error(self):
        shutil.rmtree(self.dir / "privado")
        with self.assertRaises(V.FaltaPrivado):
            self.hallazgos()

    def test_sin_privado_si_se_pide(self):
        shutil.rmtree(self.dir / "privado")
        self.escribir("nuevo.txt", "-----BEGIN RSA " + "PRIVATE KEY-----\n")
        self.assertEqual(self.motivos("nuevo.txt", sin_privado=True), {"clave privada"})

    def test_privado_md_sin_ip_ni_usuario(self):
        # Si cambia la forma de PRIVADO.md y ya no se saca la IP o el usuario SSH, se dice: no se deja de vigilar callado
        self.escribir("privado/PRIVADO.md", "# Datos\n\nNada con el formato de siempre.\n")
        with self.assertRaises(V.FaltaPrivado):
            self.hallazgos()

    def test_servidor_txt_raro(self):
        self.escribir("privado/servidor.txt", "no es una dirección\n")
        with self.assertRaises(V.FaltaPrivado):
            self.hallazgos()


class GitRoto(Repositorio):
    def test_un_fallo_de_git_no_es_nada_encontrado(self):
        (self.dir / ".git").rename(self.dir / "git-roto")
        with self.assertRaises(subprocess.CalledProcessError):
            self.hallazgos()


if __name__ == "__main__":
    unittest.main()
