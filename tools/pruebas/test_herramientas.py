"""Las herramientas en Python arrancan y no ponen la sesión de Twitch a la vista (R21 y R27 de docs/REVISION.md).

El check antes solo miraba la sintaxis: `herramientas/vod_1440.py` estuvo rota desde el grabador 2.0.0 sin que nada lo
dijera. Aquí se importa cada archivo de verdad, sin ejecutar su `main`.
"""
import importlib.util
import os
import subprocess
import sys
import unittest
from pathlib import Path
from unittest import mock

RAIZ = Path(__file__).resolve().parents[2]
CARPETAS = ("servidor", "tools", "herramientas")
sys.path.insert(0, str(RAIZ / "servidor"))
sys.path.insert(0, str(RAIZ / "herramientas"))


def archivos_python():
    """Los .py de las herramientas y el servidor que van a git (sin las pruebas, que ya se lanzan solas)."""
    r = subprocess.run(["git", "ls-files", "--", *("%s/*.py" % c for c in CARPETAS)], cwd=RAIZ,
                       capture_output=True, text=True, check=True)
    return [RAIZ / f for f in r.stdout.split() if "/pruebas/" not in f]


def importar(ruta):
    spec = importlib.util.spec_from_file_location("herramienta_" + ruta.stem, ruta)
    modulo = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(modulo)
    return modulo


class Arrancan(unittest.TestCase):
    def test_hay_herramientas(self):
        nombres = {p.name for p in archivos_python()}
        self.assertTrue({"vod_1440.py", "puerta_local.py", "grabador.py"} <= nombres, nombres)

    def test_cada_una_se_importa(self):
        for ruta in archivos_python():
            with self.subTest(ruta.relative_to(RAIZ).as_posix()):
                importar(ruta)

    def test_vod_1440_ayuda(self):
        # Lo que hace descargar_1440.cmd, sin preguntar nada: tiene que llegar a enseñar la ayuda
        r = subprocess.run([sys.executable, str(RAIZ / "herramientas" / "vod_1440.py"), "--help"],
                           capture_output=True, text=True, encoding="utf-8", env={**os.environ, "PYTHONIOENCODING": "utf-8"})
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn("--vod", r.stdout)


class SesionDeTwitch(unittest.TestCase):
    """La sesión va en un archivo de configuración temporal de streamlink, como en el grabador, y no en la orden, donde
    la ve cualquier programa del PC (Administrador de tareas → «Línea de comandos»)."""

    SESION = "sesionfalsa" + "0123456789abcdefghij"

    def setUp(self):
        self.vod = importar(RAIZ / "herramientas" / "vod_1440.py")
        self.vista = {}

        def correr(orden, **kw):
            self.vista["orden"] = list(orden)
            if "--config" in orden:
                conf = orden[orden.index("--config") + 1]
                self.vista["conf"] = conf
                self.vista["dentro"] = Path(conf).read_text(encoding="utf-8")
            return subprocess.CompletedProcess(orden, 0, b"", b"")

        parche = mock.patch.object(self.vod.subprocess, "run", side_effect=correr)
        parche.start()
        self.addCleanup(parche.stop)

    def test_no_va_en_la_orden(self):
        self.vod.streamlink(["--json", "https://www.twitch.tv/videos/1"], self.SESION)
        self.assertNotIn(self.SESION, " ".join(self.vista["orden"]))
        self.assertIn("twitch-api-header=Authorization=OAuth " + self.SESION, self.vista["dentro"])

    def test_el_archivo_se_borra(self):
        self.vod.streamlink(["--json", "x"], self.SESION)
        self.assertFalse(os.path.exists(self.vista["conf"]))

    def test_el_archivo_se_borra_si_falla(self):
        creados = []
        grabador = sys.modules["grabador"]   # conf_sesion, la misma del grabador
        mkstemp = grabador.tempfile.mkstemp

        def apuntar(*a, **kw):
            creados.append(mkstemp(*a, **kw))
            return creados[-1]

        self.vod.subprocess.run.side_effect = OSError("no arranca")
        with mock.patch.object(grabador.tempfile, "mkstemp", side_effect=apuntar):
            with self.assertRaises(OSError):
                self.vod.streamlink(["x"], self.SESION)
        self.assertEqual(len(creados), 1)
        self.assertFalse(os.path.exists(creados[0][1]))

    def test_sin_sesion_no_hay_archivo(self):
        self.vod.streamlink(["x"], None)
        self.assertNotIn("--config", self.vista["orden"])


if __name__ == "__main__":
    unittest.main()
