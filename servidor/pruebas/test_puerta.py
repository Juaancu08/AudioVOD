"""Pruebas de la puerta (`servidor/puerta.py`): entrar con la sesión de Twitch, el permiso de cada aparato y quitarlo.

Sin red: la respuesta de Twitch (validate) se finge.

    python -m unittest discover -s servidor/pruebas
"""
import json
import logging
import shutil
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
from pathlib import Path

import muestras  # noqa: F401  (pone servidor/ en sys.path)
import puerta as P

logging.disable(logging.ERROR)

YO = {"user_id": "111", "login": "yo", "client_id": "kimne78kx3ncx6brgo4mv6wki5h1ko"}
HERMANO = {"user_id": "222", "login": "hermano", "client_id": "ue6666qo983tsx6so1t0vnawi233wa"}
OTRO = {"user_id": "999", "login": "otro", "client_id": "kimne78kx3ncx6brgo4mv6wki5h1ko"}
SESIONES = {"ses-yo": YO, "ses-hermano": HERMANO, "ses-otro": OTRO}


def twitch_falso(sesion):
    """Lo que diría validate: los datos de la cuenta, o None si Twitch no acepta la sesión."""
    return SESIONES.get(sesion)


class Base(unittest.TestCase):
    def setUp(self):
        self.dir = Path(tempfile.mkdtemp())
        (self.dir / "cuentas.json").write_text(json.dumps({"cuentas": {"111": "yo", "222": "hermano"}}), "utf-8")
        self.reloj = [1000.0]
        self.puerta = P.Puerta(self.dir / "cuentas.json", self.dir / "aparatos.json", validar=twitch_falso,
                               reloj=lambda: self.reloj[0])

    def tearDown(self):
        shutil.rmtree(self.dir, ignore_errors=True)

    def entrar(self, sesion="ses-yo", **aparato):
        aparato = {"tipo": "movil", "nombre": "Pixel 8", **aparato}
        return self.puerta.entrar(sesion, aparato)


class Entrar(Base):
    def test_una_cuenta_admitida_recibe_un_permiso(self):
        r = self.entrar()
        self.assertTrue(r["permiso"])
        self.assertEqual(r["cuenta"], "yo")
        self.assertEqual(self.puerta.comprobar(r["permiso"])["id"], r["id"])

    def test_una_cuenta_no_admitida_no_entra(self):
        with self.assertRaises(P.SinAcceso):
            self.entrar("ses-otro")
        self.assertEqual(self.puerta.lista(None), [])

    def test_una_sesion_que_twitch_no_acepta_no_entra(self):
        with self.assertRaises(P.SesionMala):
            self.entrar("ses-caducada")

    def test_admite_por_numero_de_cuenta_no_por_nombre(self):
        # Si alguien se cambia el nombre a «yo», sigue sin ser la cuenta 111
        SESIONES["ses-impostor"] = {"user_id": "333", "login": "yo", "client_id": YO["client_id"]}
        try:
            with self.assertRaises(P.SinAcceso):
                self.entrar("ses-impostor")
        finally:
            del SESIONES["ses-impostor"]

    def test_la_sesion_de_twitch_no_se_guarda(self):
        self.entrar()
        guardado = (self.dir / "aparatos.json").read_text("utf-8")
        self.assertNotIn("ses-yo", guardado)

    def test_el_permiso_no_se_guarda_tal_cual(self):
        r = self.entrar()
        guardado = (self.dir / "aparatos.json").read_text("utf-8")
        self.assertNotIn(r["permiso"], guardado)

    def test_volver_a_entrar_con_su_id_no_duplica_el_aparato(self):
        r1 = self.entrar()
        r2 = self.entrar(id=r1["id"])
        self.assertEqual(r1["id"], r2["id"])
        self.assertEqual(len(self.puerta.lista(None)), 1)
        self.assertIsNone(self.puerta.comprobar(r1["permiso"]))   # el permiso viejo ya no vale
        self.assertIsNotNone(self.puerta.comprobar(r2["permiso"]))

    def test_el_id_de_otra_cuenta_no_se_puede_quedar(self):
        h = self.entrar("ses-hermano")
        r = self.entrar(id=h["id"])
        self.assertNotEqual(r["id"], h["id"])
        self.assertIsNotNone(self.puerta.comprobar(h["permiso"]))

    def test_una_sesion_de_otra_app_de_twitch_no_entra(self):
        # Un token que la cuenta dio a otra web o app es válido en Twitch, pero no sirve para entrar aquí
        SESIONES["ses-otra-app"] = {"user_id": "111", "login": "yo", "client_id": "otraapp"}
        try:
            with self.assertRaises(P.SesionMala):
                self.entrar("ses-otra-app")
        finally:
            del SESIONES["ses-otra-app"]

    def test_la_sesion_no_sale_en_el_registro(self):
        logging.disable(logging.NOTSET)
        try:
            with self.assertLogs("puerta", level="DEBUG") as reg:
                self.entrar()
                with self.assertRaises(P.SinAcceso):
                    self.entrar("ses-otro")
                self.puerta.validar = lambda s: (_ for _ in ()).throw(OSError("fallo de red con " + s))
                with self.assertRaises(OSError):
                    self.entrar()
                logging.getLogger("puerta").debug("fin")
        finally:
            logging.disable(logging.ERROR)
        self.assertNotIn("ses-", "\n".join(reg.output))

    def test_si_no_se_puede_guardar_no_se_da_el_permiso(self):
        r1 = self.entrar()
        self.puerta.guardar = lambda: (_ for _ in ()).throw(OSError("disco lleno"))
        with self.assertRaises(P.NoGuardado):
            self.entrar(id=r1["id"])
        self.assertIsNotNone(self.puerta.comprobar(r1["permiso"]))   # el de antes sigue valiendo
        self.assertEqual(len(self.puerta.lista(None)), 1)

    def test_nombre_y_tipo_se_limpian(self):
        r = self.entrar(tipo="nevera", nombre="x" * 500)
        a = self.puerta.lista(r["id"])[0]
        self.assertEqual(a["tipo"], "otro")
        self.assertLessEqual(len(a["nombre"]), 60)

    def test_la_lista_de_cuentas_se_relee_al_cambiar(self):
        with self.assertRaises(P.SinAcceso):
            self.entrar("ses-otro")
        (self.dir / "cuentas.json").write_text(json.dumps({"cuentas": {"999": "otro"}}), "utf-8")
        self.assertEqual(self.entrar("ses-otro")["cuenta"], "otro")


class Permisos(Base):
    def test_un_permiso_inventado_no_vale(self):
        self.entrar()
        self.assertIsNone(self.puerta.comprobar("inventado"))
        self.assertIsNone(self.puerta.comprobar(""))

    def test_quitar_un_aparato_le_corta_el_acceso(self):
        r = self.entrar()
        self.assertTrue(self.puerta.quitar(r["id"]))
        self.assertIsNone(self.puerta.comprobar(r["permiso"]))
        self.assertFalse(self.puerta.quitar(r["id"]))

    def test_cada_hermano_ve_y_quita_los_del_otro(self):
        yo = self.entrar()
        h = self.entrar("ses-hermano", tipo="pc", nombre="Chrome · Windows")
        lista = self.puerta.lista(yo["id"])
        self.assertEqual({a["cuenta"] for a in lista}, {"yo", "hermano"})
        self.assertEqual([a["este"] for a in lista if a["id"] == yo["id"]], [True])
        self.assertTrue(self.puerta.quitar(h["id"]))

    def test_si_se_quita_la_cuenta_sus_permisos_dejan_de_valer(self):
        h = self.entrar("ses-hermano")
        (self.dir / "cuentas.json").write_text(json.dumps({"cuentas": {"111": "yo"}}), "utf-8")
        self.assertIsNone(self.puerta.comprobar(h["permiso"]))

    def test_cuentas_rotas_siguen_con_la_ultima_lista_buena(self):
        r = self.entrar()
        (self.dir / "cuentas.json").write_text("{roto", "utf-8")
        self.assertIsNotNone(self.puerta.comprobar(r["permiso"]))

    def test_los_aparatos_de_una_cuenta_quitada_no_se_enseñan(self):
        self.entrar()
        self.entrar("ses-hermano")
        (self.dir / "cuentas.json").write_text(json.dumps({"cuentas": {"111": "yo"}}), "utf-8")
        self.assertEqual([a["cuenta"] for a in self.puerta.lista(None)], ["yo"])

    def test_se_apunta_el_ultimo_uso(self):
        r = self.entrar()
        self.reloj[0] = 5000.0
        self.puerta.comprobar(r["permiso"])
        self.assertEqual(self.puerta.lista(r["id"])[0]["uso"], 5000)
        # y se escribe a disco (como mucho una vez por minuto)
        guardado = json.loads((self.dir / "aparatos.json").read_text("utf-8"))
        self.assertEqual(guardado["aparatos"][0]["uso"], 5000)
        self.reloj[0] = 5010.0
        self.puerta.comprobar(r["permiso"])
        guardado = json.loads((self.dir / "aparatos.json").read_text("utf-8"))
        self.assertEqual(guardado["aparatos"][0]["uso"], 5000)

    def test_los_aparatos_sobreviven_a_un_reinicio(self):
        r = self.entrar()
        otra = P.Puerta(self.dir / "cuentas.json", self.dir / "aparatos.json", validar=twitch_falso)
        self.assertIsNotNone(otra.comprobar(r["permiso"]))


class Limite(Base):
    def test_muchos_intentos_seguidos_se_frenan(self):
        lim = P.Limitador(intentos=3, segundos=60, reloj=lambda: self.reloj[0])
        self.assertTrue(all(lim.dejar("1.2.3.4") for _ in range(3)))
        self.assertFalse(lim.dejar("1.2.3.4"))
        self.assertTrue(lim.dejar("5.6.7.8"))
        self.reloj[0] += 61
        self.assertTrue(lim.dejar("1.2.3.4"))


class Http(Base):
    """La puerta por HTTP, como la verán Caddy, la app y la extensión."""

    def setUp(self):
        super().setUp()
        self.servidor = P.servidor(self.puerta, "127.0.0.1", 0)
        self.url = "http://127.0.0.1:%d" % self.servidor.server_address[1]
        threading.Thread(target=self.servidor.serve_forever, daemon=True).start()

    def tearDown(self):
        self.servidor.shutdown()
        self.servidor.server_close()
        super().tearDown()

    def pedir(self, metodo, ruta, cuerpo=None, permiso=None, cabeceras=None):
        cab = dict(cabeceras or {})
        if permiso:
            cab["Authorization"] = "Bearer " + permiso
        if cuerpo is not None:
            cab["Content-Type"] = "application/json"
        req = urllib.request.Request(self.url + ruta, method=metodo, headers=cab,
                                     data=None if cuerpo is None else json.dumps(cuerpo).encode())
        try:
            with urllib.request.urlopen(req, timeout=5) as r:
                texto = r.read().decode()
                return r.status, (json.loads(texto) if texto else None)
        except urllib.error.HTTPError as e:
            texto = e.read().decode()
            return e.code, (json.loads(texto) if texto else None)

    def test_entrar_y_usar_el_permiso(self):
        c, r = self.pedir("POST", "/entrar", {"twitch": "ses-yo", "aparato": {"tipo": "tele", "nombre": "Chromecast"}})
        self.assertEqual(c, 200)
        self.assertEqual(self.pedir("GET", "/permiso", permiso=r["permiso"])[0], 200)
        self.assertEqual(self.pedir("GET", "/permiso", permiso="malo")[0], 401)
        self.assertEqual(self.pedir("GET", "/permiso")[0], 401)

    def test_respuestas_de_entrar(self):
        self.assertEqual(self.pedir("POST", "/entrar", {"twitch": "ses-otro", "aparato": {}})[0], 403)
        self.assertEqual(self.pedir("POST", "/entrar", {"twitch": "nada", "aparato": {}})[0], 401)
        self.assertEqual(self.pedir("POST", "/entrar", {"aparato": {}})[0], 400)

    def test_lista_y_quitar(self):
        _, yo = self.pedir("POST", "/entrar", {"twitch": "ses-yo", "aparato": {"tipo": "movil", "nombre": "A"}})
        _, h = self.pedir("POST", "/entrar", {"twitch": "ses-hermano", "aparato": {"tipo": "pc", "nombre": "B"}})
        self.assertEqual(self.pedir("GET", "/aparatos")[0], 401)
        c, lista = self.pedir("GET", "/aparatos", permiso=yo["permiso"])
        self.assertEqual(c, 200)
        self.assertEqual(len(lista["aparatos"]), 2)
        self.assertNotIn("hash", json.dumps(lista))
        self.assertEqual(self.pedir("DELETE", "/aparatos/" + h["id"], permiso=yo["permiso"])[0], 204)
        self.assertEqual(self.pedir("GET", "/permiso", permiso=h["permiso"])[0], 401)
        self.assertEqual(self.pedir("DELETE", "/aparatos/" + h["id"], permiso=yo["permiso"])[0], 404)

    def test_entrar_se_frena_tras_muchos_intentos(self):
        self.puerta.limitador = P.Limitador(intentos=2, segundos=60)
        for _ in range(2):
            self.pedir("POST", "/entrar", {"twitch": "nada", "aparato": {}})
        self.assertEqual(self.pedir("POST", "/entrar", {"twitch": "ses-yo", "aparato": {}})[0], 429)

    def test_la_ip_la_dice_caddy(self):
        self.puerta.limitador = P.Limitador(intentos=1, segundos=60)
        self.pedir("POST", "/entrar", {"twitch": "nada", "aparato": {}}, cabeceras={"X-Forwarded-For": "1.1.1.1"})
        c, _ = self.pedir("POST", "/entrar", {"twitch": "ses-yo", "aparato": {}},
                          cabeceras={"X-Forwarded-For": "2.2.2.2"})
        self.assertEqual(c, 200)

    def test_un_cuerpo_enorme_se_rechaza(self):
        c, _ = self.pedir("POST", "/entrar", {"twitch": "x" * 20000, "aparato": {}})
        self.assertEqual(c, 413)

    def test_un_largo_que_no_es_un_numero_es_400(self):
        for largo in ("abc", "-5"):
            c, _ = self.pedir("POST", "/entrar", None, cabeceras={"Content-Length": largo})
            self.assertEqual(c, 400, largo)

    def test_si_twitch_falla_es_502(self):
        self.puerta.validar = lambda s: (_ for _ in ()).throw(OSError("sin red"))
        self.assertEqual(self.pedir("POST", "/entrar", {"twitch": "ses-yo", "aparato": {}})[0], 502)

    def test_lo_desconocido_es_404(self):
        self.assertEqual(self.pedir("GET", "/otra")[0], 404)


if __name__ == "__main__":
    unittest.main()
