"""El actualizador de la extensión (extension/actualizar.ps1, R26 de docs/REVISION.md).

Con Chrome abierto, una extensión descomprimida lee del disco lo que abre después (su ventana): por eso la versión nueva
se deja al lado y solo se pone en la carpeta con Chrome cerrado. La tarea de Windows ejecuta una copia fija del
actualizador, no la que llega con cada versión. Se lanza el PowerShell de verdad (el de Windows, como la tarea) sobre
carpetas de prueba, sin red y sin crear la tarea (-SinTarea). «Chrome abierto» es un proceso que existe (este mismo
Python); «cerrado», uno que no.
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

RAIZ = Path(__file__).resolve().parents[2]
SCRIPT = RAIZ / "extension" / "actualizar.ps1"
ABIERTO = Path(sys.executable).stem          # un proceso que existe: este mismo
CERRADO = "no-hay-ningun-navegador-asi"
SIN_RED = "http://127.0.0.1:9/"              # nada escucha ahí: falla enseguida


@unittest.skipUnless(os.name == "nt", "PowerShell de Windows")
class Actualizar(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp(prefix="reswitch-act-"))
        self.casa = self.tmp / "AudioVOD"
        self.destino = self.casa / "extension"
        self.pendiente = self.casa / "extension-nueva"
        self.fija = self.casa / "actualizar.ps1"
        self.mirada = self.casa / "ultima-busqueda.txt"

    def tearDown(self):
        shutil.rmtree(self.tmp, ignore_errors=True)

    def version(self, numero, extra="x"):
        """Una versión de la extensión descomprimida: manifiesto, un archivo y el actualizador."""
        d = self.tmp / ("v" + numero)
        d.mkdir()
        (d / "manifest.json").write_text(json.dumps({"version": numero}), encoding="utf-8")
        (d / "fondo.js").write_text("// " + numero + extra, encoding="utf-8")
        shutil.copy(SCRIPT, d / "actualizar.ps1")
        return d

    def lanzar(self, *args, script=SCRIPT, navegador=CERRADO):
        r = subprocess.run(["powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", str(script),
                            "-Destino", str(self.destino), "-Navegador", navegador, "-SinTarea",
                            "-Api", SIN_RED, "-Web", SIN_RED, "-Paquete", SIN_RED, *args],
                           capture_output=True, text=True, timeout=120)
        return r

    def en_carpeta(self):
        m = self.destino / "manifest.json"
        return json.loads(m.read_text(encoding="utf-8-sig"))["version"] if m.exists() else None

    def mirado_ahora(self):
        self.casa.mkdir(parents=True, exist_ok=True)
        self.mirada.write_text("ahora", encoding="utf-8")

    def test_la_primera_copia_se_pone_aunque_chrome_este_abierto(self):
        r = self.lanzar("-Desde", str(self.version("0.1.0")), navegador=ABIERTO)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertEqual(self.en_carpeta(), "0.1.0")
        self.assertFalse(self.pendiente.exists())

    def test_con_chrome_abierto_la_nueva_queda_al_lado_y_con_chrome_cerrado_se_pone(self):
        self.lanzar("-Desde", str(self.version("0.1.0")))
        r = self.lanzar("-Desde", str(self.version("0.2.0")), navegador=ABIERTO)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertEqual(self.en_carpeta(), "0.1.0", "con Chrome abierto no se toca la carpeta")
        self.assertEqual((self.destino / "fondo.js").read_text(encoding="utf-8"), "// 0.1.0x")
        aviso = json.loads((self.destino / "pendiente.json").read_text(encoding="utf-8-sig"))
        self.assertEqual(aviso["version"], "0.2.0", "la ventana lee el número de la que está lista")
        self.assertTrue((self.pendiente / "manifest.json").exists())

        # Otra pasada, aún con Chrome abierto: nada cambia.
        self.mirado_ahora()
        self.lanzar(navegador=ABIERTO)
        self.assertEqual(self.en_carpeta(), "0.1.0")

        # Con Chrome cerrado se pone, sin mirar en GitHub (ya se miró hace poco) y sin dejar nada al lado.
        r = self.lanzar()
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertEqual(self.en_carpeta(), "0.2.0")
        self.assertEqual((self.destino / "fondo.js").read_text(encoding="utf-8"), "// 0.2.0x")
        self.assertFalse((self.destino / "pendiente.json").exists())
        self.assertFalse(self.pendiente.exists())

    def test_github_se_mira_como_mucho_una_vez_por_hora(self):
        self.lanzar("-Desde", str(self.version("0.1.0")))
        r = self.lanzar()
        self.assertNotEqual(r.returncode, 0, "sin red, mirar en GitHub falla")
        self.assertTrue(self.mirada.exists())
        r = self.lanzar()
        self.assertEqual(r.returncode, 0, "la segunda pasada no vuelve a mirar: " + r.stdout + r.stderr)
        # Hace más de una hora: vuelve a mirar.
        viejo = time.time() - 2 * 3600
        os.utime(self.mirada, (viejo, viejo))
        self.assertNotEqual(self.lanzar().returncode, 0)

    def test_al_instalar_deja_la_copia_fija(self):
        r = self.lanzar("-Desde", str(self.version("0.1.0")), "-Instalar")
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertEqual(self.fija.read_bytes(), SCRIPT.read_bytes())

    def test_lanzado_desde_dentro_de_la_carpeta_pasa_a_la_copia_fija(self):
        # La tarea vieja ejecutaba el actualizador que llega con cada versión, dentro de la carpeta.
        self.lanzar("-Desde", str(self.version("0.1.0")))
        self.mirado_ahora()
        r = self.lanzar(script=self.destino / "actualizar.ps1")
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertEqual(self.fija.read_bytes(), SCRIPT.read_bytes())

    def test_la_copia_fija_no_se_cambia_con_una_version_nueva(self):
        self.lanzar("-Desde", str(self.version("0.1.0")), "-Instalar")
        nueva = self.version("0.2.0")
        (nueva / "actualizar.ps1").write_text("# otro actualizador\n", encoding="utf-8")
        self.lanzar("-Desde", str(nueva), script=self.fija)
        self.assertEqual(self.en_carpeta(), "0.2.0")
        self.assertEqual(self.fija.read_bytes(), SCRIPT.read_bytes(), "la tarea sigue ejecutando la copia fija")


if __name__ == "__main__":
    unittest.main()
