"""Lo que el grabador aguanta sin perder audio (lote «El grabador», `docs/REVISION.md` R9, R10, R11 y R30).

- R9: un maratón de más de 25 h, cuando la marca de tiempo del audio da la vuelta (33 bits en TS, 32 en fMP4 con
  `tfdt` de versión 0).
- R10: un cambio de formato del audio a mitad de emisión.
- R11: arrancar con el disco lleno.
- R30: los detalles del grabador y la puerta.

Todo en local, con trozos de muestra (`muestras.py`) y sin salir a Twitch.
"""
import errno
import json
import os
import signal
import subprocess
import sys
import tempfile
import threading
import time
import unittest
from pathlib import Path
from unittest import mock

import muestras as M
from muestras import F
import disco
import canal as cn
import grabaciones as gs
import grabador as g
import red as rd
import puerta as P

SERVIDOR = Path(__file__).resolve().parent.parent
VUELTA_TS = 2 ** 33 / 90000           # 26,5 h
VUELTA_FMP4_V0 = 2 ** 32 / 48000      # 24,8 h a 48 kHz
ANCLA = 63.0
N = 94                                 # tramas por trozo de muestra: 2 s
PDT0 = 1_800_000_000.0


def adts_44(n, tam=20):
    """Tramas a 44,1 kHz (el emisor cambia la frecuencia en OBS)."""
    return [F.cab_adts(1, 4, 2, len(x)) + x for x in M.crudas(n, tam)]


class ConCarpeta(unittest.TestCase):
    def setUp(self):
        self.raiz = Path(tempfile.mkdtemp(prefix="aguante-"))
        self.addCleanup(lambda: __import__("shutil").rmtree(self.raiz, True))
        gs.RELLENO_SIN_EXITO.clear()

    def canal(self, indice=None):
        return cn.Canal("canal", dict(g.DEFECTO, segundos_por_trozo=30), self.raiz, indice or gs.Indice(self.raiz))

    def directo(self, canal, trozos, elapsed=True, init=None):
        """Le da al canal los trozos del directo [(segundo de la emisión, bytes)], como `sesion`, sin red."""
        red = {"https://directo.ejemplo/init.mp4": init} if init else {}
        with mock.patch.object(cn, "http_get", side_effect=lambda url, **_: red[url]), \
                mock.patch.object(canal, "resolver_vod_aparte"), mock.patch.object(canal, "rellenar_aparte"):
            for k, (t, datos) in enumerate(trozos):
                uri = "https://directo.ejemplo/%d" % k
                red[uri] = datos
                s = {"uri": uri, "pdt": PDT0 + t, "rel": 0.0, "seq": k, "anuncio": False,
                     "mapa": "https://directo.ejemplo/init.mp4" if init else None}
                lista = {"elapsed": t if elapsed else None}
                canal.procesar(s, lista, s["pdt"], {"createdAt": "2027-01-15T08:00:00Z"})

    @staticmethod
    def tramas(grab):
        with grab.lock:
            return sum(n for _, _, n in grab.info["trozos"]) + grab.buf_n

    def leer(self, ruta):
        return json.loads((self.raiz / ruta).read_text("utf-8"))


class Maraton(ConCarpeta):
    """R9: tras unas 25 h la marca da la vuelta; el grabador la «desenrolla» y sigue guardando en su sitio."""

    def seguidos(self, desde, k, hacer):
        return [(desde + i * N * M.DT, hacer(ANCLA + desde + i * N * M.DT)) for i in range(k)]

    def comprobar_seguido(self, canal, desde, k):
        gr = canal.grab
        self.assertEqual(self.tramas(gr), k * N, "se descartó audio tras la vuelta de la marca")
        self.assertAlmostEqual(gr.fin(), ANCLA + desde + k * N * M.DT, places=2)
        # Lo guardado va en línea recta: la app y la extensión colocan cada trozo con «marca − ancla»
        marcas = [m for _, m, _ in gr.info["trozos"]]
        self.assertEqual(marcas, sorted(marcas))

    def test_ts_con_el_tiempo_de_la_lista(self):
        canal = self.canal()
        desde = VUELTA_TS - ANCLA - 5 * N * M.DT     # la vuelta cae en el sexto de diez trozos
        self.directo(canal, self.seguidos(desde, 10, lambda m: M.ts(m, M.adts(N))))
        self.comprobar_seguido(canal, desde, 10)
        self.assertGreater(canal.grab.fin(), VUELTA_TS)

    def test_ts_sin_el_tiempo_de_la_lista(self):
        canal = self.canal()
        desde = VUELTA_TS - ANCLA - 3 * N * M.DT
        self.directo(canal, self.seguidos(desde, 8, lambda m: M.ts(m, M.adts(N))), elapsed=False)
        self.comprobar_seguido(canal, desde, 8)

    def test_fmp4_con_la_marca_de_32_bits(self):
        canal = self.canal()
        desde = VUELTA_FMP4_V0 - ANCLA - 4 * N * M.DT
        self.directo(canal, self.seguidos(desde, 8, lambda m: M.seg_fmp4(round(m * 48000), M.crudas(N), tfdt_v=0)),
                     init=M.init_fmp4())
        self.comprobar_seguido(canal, desde, 8)
        self.assertGreater(canal.grab.fin(), VUELTA_FMP4_V0)

    def test_al_reconectar_tras_la_vuelta_sigue_en_la_misma_grabacion(self):
        canal = self.canal()
        desde = VUELTA_TS - ANCLA - 2 * N * M.DT
        trozos = self.seguidos(desde, 6, lambda m: M.ts(m, M.adts(N)))
        self.directo(canal, trozos[:4])
        canal.grab.terminar()
        canal.grab = None          # corte de red: la sesión nueva vuelve a abrir la misma carpeta
        self.directo(canal, trozos[3:])   # el cuarto llega repetido
        self.comprobar_seguido(canal, desde, 6)

    def test_el_relleno_con_el_vod_tras_la_vuelta(self):
        # Un hueco que cruza la vuelta se rellena con el VOD, cuyas marcas también la dan
        indice = gs.Indice(self.raiz)
        gr = gs.Grabacion(self.raiz, "canal", PDT0, 1000.0, indice)
        gr.info.update(dt=M.DT, vod_id="99", ancla=ANCLA, ancla_exacta=True)
        antes = VUELTA_TS - ANCLA - 3 * N * M.DT     # el VOD: un trozo largo hasta aquí y seis de 2 s
        gr.anadir(ANCLA, M.adts(1))                  # lo grabado: el principio y lo de después del hueco
        gr.cerrar_trozo()
        gr.anadir(ANCLA + antes + 6 * N * M.DT, M.adts(N))
        gr.cerrar_trozo()
        hueco = gr.huecos()[-1]
        lista = ["#EXTM3U", "#EXTINF:%.6f," % antes, "largo.ts"]
        red = {"https://vod.ejemplo/largo.ts": M.ts(ANCLA, M.adts(2, tam=33))}
        for i in range(6):
            lista += ["#EXTINF:%.6f," % (N * M.DT), "%d.ts" % i]
            red["https://vod.ejemplo/%d.ts" % i] = M.ts(ANCLA + antes + i * N * M.DT, M.adts(N, tam=33))
        red["https://vod.ejemplo/index.m3u8"] = "\n".join(lista).encode()
        canal = self.canal(indice)
        with mock.patch.object(canal, "streamlink", return_value="https://vod.ejemplo/index.m3u8"), \
                mock.patch.object(cn, "http_get", side_effect=lambda url, **_: red[url]):
            canal.rellenar(gr)
        self.assertLess(hueco[0], VUELTA_TS)
        self.assertGreater(hueco[1], VUELTA_TS)
        self.assertLess(ANCLA + antes, VUELTA_TS)
        # Lo del VOD de después de la vuelta, puesto: lo que falta acaba donde empieza lo que el VOD trae
        self.assertTrue(all(b <= ANCLA + antes + 1e-3 for _, b in gr.huecos()), gr.huecos())

    def test_el_ancla_exacta_cuadra_con_lo_grabado_tras_la_vuelta(self):
        # El grabador arrancó ya pasadas las 26,5 h: lo grabado tiene la marca dada la vuelta y el ancla estimada, la
        # misma vuelta. El ancla exacta (el primer trozo del VOD, 63 s) se pone en esa misma vuelta.
        canal = self.canal()
        t = VUELTA_TS + 1000
        self.directo(canal, [(t, M.ts(ANCLA + t, M.adts(N)))])
        gr = canal.grab
        gr.info["vod_id"] = "99"
        red = {"https://vod.ejemplo/index.m3u8": b"#EXTM3U\n#EXTINF:2.0,\n0.ts\n",
               "https://vod.ejemplo/0.ts": M.ts(ANCLA, M.adts(N))}
        with mock.patch.object(canal, "streamlink", return_value="https://vod.ejemplo/index.m3u8"), \
                mock.patch.object(cn, "http_get", side_effect=lambda url, **_: red[url]):
            canal.resolver_vod(gr)
        self.assertTrue(gr.info["ancla_exacta"])
        _, m, _ = gr.info["trozos"][0] if gr.info["trozos"] else (None, gr.buf_m, None)
        self.assertAlmostEqual(m - gr.info["ancla"], t, places=2)   # el trozo, en su segundo del VOD


class CambioDeFormato(ConCarpeta):
    """R10: con otro formato, el grabador sigue en una grabación aparte de la misma emisión."""

    def test_sigue_guardando_en_una_grabacion_aparte(self):
        canal = self.canal()
        dt44 = 1024 / 44100
        t1 = N * M.DT
        self.directo(canal, [(0.0, M.ts(ANCLA, M.adts(N))), (t1, M.ts(ANCLA + t1, M.adts(N)))])
        primera = canal.grab
        primera.info.update(vod_id="99", ancla_exacta=True)
        self.directo(canal, [(2 * t1, M.ts(ANCLA + 2 * t1, adts_44(N))),
                             (2 * t1 + N * dt44, M.ts(ANCLA + 2 * t1 + N * dt44, adts_44(N)))])
        segunda = canal.grab
        self.assertIsNot(segunda, primera)
        self.assertNotEqual(segunda.carpeta, primera.carpeta)
        self.assertEqual(self.tramas(primera), 2 * N)
        self.assertEqual(self.tramas(segunda), 2 * N, "se descartó lo que vino con el formato nuevo")
        self.assertAlmostEqual(segunda.info["dt"], dt44)
        info1 = self.leer(primera.clave + "/info.json")
        self.assertFalse(info1["en_directo"])
        self.assertAlmostEqual(info1["dt"], M.DT)
        # La segunda es de la misma emisión: el mismo VOD y la misma ancla, y su principio no es un hueco
        self.assertEqual(segunda.info["sigue_a"], primera.carpeta.name)
        self.assertEqual((segunda.info["vod_id"], segunda.info["ancla"], segunda.info["ancla_exacta"]),
                         ("99", primera.info["ancla"], True))
        segunda.cerrar_trozo()
        self.assertEqual(segunda.huecos(), [])
        # En el índice, solo la primera (la app y la extensión aún no ponen la segunda: Audio 20; saldría repetida), en
        # directo mientras se graba la segunda; la segunda sigue contando para limpiar y repasar
        indice = self.leer("indice.json")["grabaciones"]
        self.assertEqual([(x["carpeta"], x["en_directo"]) for x in indice], [(primera.carpeta.name, True)])
        self.assertNotIn("sigue_a", indice[0])
        self.assertIn(segunda.clave, gs.Indice(self.raiz).datos)
        segunda.terminar()
        self.assertFalse(self.leer("indice.json")["grabaciones"][0]["en_directo"])

    def test_tras_reiniciar_el_grabador_la_parte_nueva_sigue_a_la_primera(self):
        # El formato cambió con el grabador parado: el canal nuevo no sabe nada de la primera parte
        canal = self.canal()
        self.directo(canal, [(0.0, M.ts(ANCLA, M.adts(N)))])
        primera = canal.grab
        primera.info.update(vod_id="99", ancla_exacta=True)
        primera.terminar()
        otro = self.canal()                 # el grabador, reiniciado
        t = 3600.0                          # vuelve una hora después, con otra hora de inicio estimada
        with mock.patch.object(g.time, "time", return_value=PDT0 + t):
            self.directo(otro, [(t, M.ts(ANCLA + t, adts_44(N)))], elapsed=False)
        segunda = otro.grab
        self.assertNotEqual(segunda.carpeta, primera.carpeta)
        self.assertEqual(segunda.info["sigue_a"], primera.carpeta.name)
        self.assertEqual(segunda.info["inicio"], primera.info["inicio"])
        self.assertEqual((segunda.info["vod_id"], segunda.info["ancla"]), ("99", ANCLA))
        self.assertEqual([x["carpeta"] for x in self.leer("indice.json")["grabaciones"]], [primera.carpeta.name])

    def test_al_reconectar_vuelve_a_la_grabacion_de_su_formato(self):
        canal = self.canal()
        dt44 = 1024 / 44100
        self.directo(canal, [(0.0, M.ts(ANCLA, M.adts(N))), (N * M.DT, M.ts(ANCLA + N * M.DT, adts_44(N)))])
        segunda = canal.grab
        segunda.terminar()
        canal.grab = None
        t = N * M.DT + N * dt44
        self.directo(canal, [(t, M.ts(ANCLA + t, adts_44(N)))])
        self.assertEqual(canal.grab.carpeta, segunda.carpeta)
        self.assertEqual(len(list((self.raiz / "canal").iterdir())), 2)


class DiscoLleno(ConCarpeta):
    """R11: con el disco lleno, el grabador arranca igual para llegar a hacer sitio."""

    def test_arranca_aunque_no_pueda_escribir_y_despues_libera(self):
        indice = gs.Indice(self.raiz)
        vieja = gs.Grabacion(self.raiz, "canal", 1_700_000_000.0, 1.0, indice, M.DT)
        vieja.anadir(100.0, M.adts(5))
        vieja.cerrar_trozo()     # apagado en directo: al arrancar se cierra
        nueva = gs.Grabacion(self.raiz, "canal", 1_700_100_000.0, 1.0, indice)
        nueva.terminar()
        lleno = OSError(errno.ENOSPC, "No space left on device")
        with mock.patch.object(gs, "escribir_atomico", side_effect=lleno):
            indice = gs.Indice(self.raiz)      # antes: OSError y systemd lo relanzaba cada 10 s
        self.assertEqual(sorted(indice.datos), sorted([vieja.clave, nueva.clave]))
        self.assertFalse(indice.datos[vieja.clave]["en_directo"])   # se puede borrar: no está en curso
        libres = iter([1, 30])
        uso = lambda _: mock.Mock(total=100 * 2**30, free=next(libres) * 2**30)  # noqa: E731
        with mock.patch.object(gs.shutil, "disk_usage", side_effect=uso), \
                mock.patch.object(gs, "tamano", return_value=40 * 2**30):
            self.assertEqual(indice.liberar(90), 30)
        self.assertFalse(vieja.carpeta.exists())
        self.assertTrue(nueva.carpeta.exists())

    def test_el_bucle_principal_hace_sitio_aunque_no_pueda_escribir(self):
        # El grabador entero (main) con el disco lleno: lo primero que hace es liberar, y limpiar no lo tumba
        indice = gs.Indice(self.raiz)
        vieja = gs.Grabacion(self.raiz, "canal", 1_700_000_000.0, 1.0, indice, M.DT)
        vieja.terminar()
        nueva = gs.Grabacion(self.raiz, "canal", 1_700_100_000.0, 1.0, indice, M.DT)
        nueva.terminar()
        cfg = self.raiz / "config.json"
        cfg.write_text(json.dumps({"canales": [], "carpeta": str(self.raiz)}))
        for s in (signal.SIGINT, signal.SIGTERM):
            self.addCleanup(signal.signal, s, signal.getsignal(s))
        self.addCleanup(rd.PARAR.clear)
        self.addCleanup(cn.SIN_ESPACIO.clear)
        libres = iter([1] + [30] * 10)
        uso = lambda _: mock.Mock(total=100 * 2**30, free=next(libres) * 2**30)  # noqa: E731
        # El índice (grabaciones.py) y estado.json (grabador.py) escriben cada uno con su escribir_atomico
        with mock.patch.object(gs, "escribir_atomico", side_effect=OSError(errno.ENOSPC, "lleno")), \
                mock.patch.object(g, "escribir_atomico", side_effect=OSError(errno.ENOSPC, "lleno")), \
                mock.patch.object(gs.shutil, "disk_usage", side_effect=uso), \
                mock.patch.object(gs, "tamano", return_value=40 * 2**30), \
                mock.patch.object(rd.PARAR, "wait", side_effect=lambda *_: rd.PARAR.set()), \
                mock.patch.object(sys, "argv", ["grabador.py", "--config", str(cfg)]):
            g.main()   # una vuelta del bucle y para
        self.assertFalse(vieja.carpeta.exists())
        self.assertTrue(nueva.carpeta.exists())

    def test_limpiar_sin_nada_que_borrar_no_escribe(self):
        indice = gs.Indice(self.raiz)
        gs.Grabacion(self.raiz, "canal", 1_700_000_000.0, 1.0, indice, M.DT).terminar()
        with mock.patch.object(gs, "escribir_atomico", side_effect=OSError(errno.ENOSPC, "lleno")):
            indice.limpiar(180)

    def test_los_restos_de_un_apagado_brusco_se_borran_al_arrancar(self):
        indice = gs.Indice(self.raiz)
        gr = gs.Grabacion(self.raiz, "canal", 1_700_000_000.0, 1.0, indice, M.DT)
        resto = gr.carpeta / ".info.json.123.456.tmp"
        resto.write_bytes(b"a medias")
        gs.Indice(self.raiz)
        self.assertFalse(resto.exists())
        self.assertTrue((gr.carpeta / "info.json").exists())

    def test_lo_escrito_a_medias_no_se_queda(self):
        ruta = self.raiz / "trozo.aac"
        with mock.patch.object(disco.os, "fsync", side_effect=OSError(errno.ENOSPC, "lleno")):
            with self.assertRaises(OSError):
                disco.escribir_atomico(ruta, b"audio")
        self.assertEqual(list(self.raiz.iterdir()), [])


class Detalles(ConCarpeta):
    """R30."""

    def test_sin_canales_sigue_vigilando_la_configuracion(self):
        datos = self.raiz / "datos"
        cfg = self.raiz / "config.json"
        cfg.write_text(json.dumps({"canales": [], "carpeta": str(datos)}))
        p = subprocess.Popen([sys.executable, str(SERVIDOR / "grabador.py"), "--config", str(cfg)],
                             stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
                             env=dict(os.environ, PYTHONDONTWRITEBYTECODE="1"))
        try:
            limite = time.time() + 20
            while time.time() < limite and p.poll() is None and not (datos / "estado.json").exists():
                time.sleep(0.2)
            self.assertIsNone(p.poll(), "el grabador salió sin canales: %s" % (p.stdout.read() if p.poll() else ""))
            self.assertTrue((datos / "estado.json").exists())
        finally:
            p.kill()
            p.communicate()

    def test_el_ancla_exacta_se_busca_con_el_vod_de_la_grabacion_viva(self):
        indice = gs.Indice(self.raiz)
        vieja = gs.Grabacion(self.raiz, "canal", PDT0, 1.0, indice)
        vieja.terminar()
        canal = self.canal(indice)
        canal.grab = gs.Grabacion(self.raiz, "canal", PDT0 + 5, 1.0, indice)   # la misma carpeta, tras un corte
        videos = {"user": {"videos": {"edges": [{"node": {"id": "4242", "recordedAt": "2027-01-15T08:00:00Z",
                                                          "createdAt": None}}]}}}
        pedido = []
        with mock.patch.object(cn, "gql", return_value=videos), \
                mock.patch.object(cn, "iso_a_unix", return_value=PDT0), \
                mock.patch.object(canal, "streamlink", side_effect=lambda url, **_: pedido.append(url)):
            canal.resolver_vod(vieja)
        self.assertEqual(canal.grab.info["vod_id"], "4242")
        self.assertEqual(pedido, ["https://www.twitch.tv/videos/4242"])

    def test_un_solo_relleno_por_carpeta(self):
        # Dos objetos de la misma grabación (el del canal y el del repaso) no rellenan a la vez
        indice = gs.Indice(self.raiz)
        a = gs.Grabacion(self.raiz, "canal", PDT0, 1000.0, indice)
        a.info.update(dt=M.DT, vod_id="99", ancla=ANCLA, ancla_exacta=True)
        a.anadir(ANCLA + 100 * M.DT, M.adts(10))
        a.terminar()
        b = gs.Grabacion.abrir(a.carpeta, indice)
        canal = self.canal(indice)
        dentro, seguir, llamadas = threading.Event(), threading.Event(), []

        def streamlink(url, **_):
            llamadas.append(url)
            dentro.set()
            seguir.wait(5)
        with mock.patch.object(canal, "streamlink", side_effect=streamlink):
            h = threading.Thread(target=canal.rellenar, args=(a,))
            h.start()
            self.assertTrue(dentro.wait(5))
            canal.rellenar(b)
            seguir.set()
            h.join(5)
        self.assertEqual(len(llamadas), 1)

    def test_la_lista_que_falla_pide_otra_direccion_pronto(self):
        canal = self.canal()
        caida = cn.urllib.error.HTTPError("u", 503, "Service Unavailable", {}, None)
        with mock.patch.object(cn, "http_get", side_effect=caida) as pedir, \
                mock.patch.object(rd.PARAR, "wait", return_value=False):
            self.assertEqual(canal.sesion("https://video.ejemplo/a.m3u8", None), "sin_respuesta")
        self.assertEqual(pedir.call_count, 3)   # antes, 8 (unos 2 min sin audio con tiempos de espera)

    def test_la_lista_que_tarda_pide_otra_direccion_a_los_20_s(self):
        canal = self.canal()
        reloj = [1000.0]

        def tarda(*_, **__):
            reloj[0] += 15   # cada intento agota su tiempo de espera
            raise TimeoutError("timed out")
        with mock.patch.object(cn, "http_get", side_effect=tarda) as pedir, \
                mock.patch.object(rd.PARAR, "wait", return_value=False), \
                mock.patch.object(g.time, "time", side_effect=lambda: reloj[0]):
            self.assertEqual(canal.sesion("https://video.ejemplo/a.m3u8", None), "sin_respuesta")
        self.assertEqual(pedir.call_count, 2)

    def test_una_sola_escritura_atomica(self):
        # «Una sola forma de cada cosa»: escribir entero o nada solo lo hace disco.py
        for f in list(SERVIDOR.glob("*.py")) + list(SERVIDOR.glob("*.sh")):
            if f.name == "disco.py":
                continue
            texto = f.read_text("utf-8")
            self.assertFalse("os.replace(" in texto or "def escribir_atomico" in texto, f.name)
        for f in SERVIDOR.glob("*.sh"):   # ni temporales propios en bash («… > x.nuevo; mv x.nuevo x»)
            self.assertNotIn('.nuevo"', f.read_text("utf-8"), f.name)

    @unittest.skipIf(os.name == "nt", "los permisos de Linux")
    def test_los_permisos_van_puestos_desde_el_temporal(self):
        # config.json lleva la sesión de Twitch: ni un instante legible para otros mientras se escribe. Lo que sirve
        # Caddy (otro usuario), legible para él.
        r = self.raiz / "a.json"
        visto = []
        cambiar = os.replace

        def mirar(a, b):
            visto.append(os.stat(a).st_mode & 0o777)
            cambiar(a, b)
        vieja = os.umask(0o022)
        try:
            with mock.patch.object(disco.os, "replace", side_effect=mirar):
                disco.escribir_atomico(r, b"{}", modo=0o600)
                disco.escribir_atomico(r, b"{}", modo=0o640)
                disco.escribir_atomico(r, b"{}")
        finally:
            os.umask(vieja)
        self.assertEqual(visto, [0o600, 0o640, 0o644])
        self.assertEqual(r.stat().st_mode & 0o777, 0o644)

    @unittest.skipUnless((SERVIDOR.parent / "tools").is_dir(), "en el servidor solo está servidor/")
    def test_las_herramientas_del_pc_arrancan(self):
        # Usan el grabador: si se le quita algo que usan, que se note aquí y no al ir a usarlas. En el servidor,
        # actualizar.sh pasa estas pruebas con solo la carpeta servidor/: allí no están y se salta
        r = subprocess.run([sys.executable, str(SERVIDOR.parent / "tools" / "grabacion_con_hueco.py"), "--help"],
                           capture_output=True, text=True, env=dict(os.environ, PYTHONDONTWRITEBYTECODE="1"))
        self.assertEqual(r.returncode, 0, r.stderr)

    def test_dos_hilos_escriben_el_mismo_archivo_sin_pisarse_el_temporal(self):
        # Mientras un hilo está a punto de cambiar su temporal por el bueno, otro escribe el mismo archivo (el canal y
        # el repaso con info.json): cada uno con su temporal, los dos acaban bien
        ruta = self.raiz / "info.json"
        cambiar = os.replace
        fallos = []

        def otro_hilo():
            try:
                disco.escribir_atomico(ruta, b"del otro")
            except Exception as e:   # noqa: BLE001
                fallos.append(e)

        def cambiar_tras_el_otro(a, b):
            if not fallos and threading.current_thread() is threading.main_thread():
                h = threading.Thread(target=otro_hilo)
                h.start()
                h.join()
            cambiar(a, b)
        with mock.patch.object(disco.os, "replace", side_effect=cambiar_tras_el_otro):
            disco.escribir_atomico(ruta, b"de este")
        self.assertEqual(fallos, [])
        self.assertEqual(ruta.read_bytes(), b"de este")
        self.assertEqual([p.name for p in self.raiz.iterdir()], ["info.json"])


class PuertaCuentas(unittest.TestCase):
    """R30: quitar una cuenta vale siempre, aunque cuentas.json no se pueda leer justo un instante."""

    def test_una_lectura_fallida_no_deja_la_lista_vieja(self):
        d = Path(tempfile.mkdtemp(prefix="puerta-"))
        self.addCleanup(lambda: __import__("shutil").rmtree(d, True))
        cuentas = d / "cuentas.json"
        cuentas.write_text(json.dumps({"cuentas": {"111": "yo", "222": "hermano"}}), "utf-8")
        puerta = P.Puerta(cuentas, d / "aparatos.json",
                          validar=lambda s: {"user_id": {"ses-yo": "111", "ses-h": "222"}[s], "login": s,
                                             "client_id": "kimne78kx3ncx6brgo4mv6wki5h1ko"})
        hermano = puerta.entrar("ses-h", {"tipo": "movil", "nombre": "Pixel"})
        # actualizar.sh --quitar-cuenta 222 con un vídeo sonando: la puerta mira justo cuando no lo puede leer
        cuentas.write_text(json.dumps({"cuentas": {"111": "yo"}}), "utf-8")
        leer = Path.read_text
        veces = [0]

        def leer_una_vez_mal(self, *a, **k):
            if self == cuentas and veces[0] == 0:
                veces[0] += 1
                raise PermissionError(13, "Permission denied")
            return leer(self, *a, **k)
        with mock.patch.object(Path, "read_text", leer_una_vez_mal):
            puerta.comprobar(hermano["permiso"])
            self.assertEqual(veces[0], 1)
            self.assertIsNone(puerta.comprobar(hermano["permiso"]), "la cuenta quitada sigue entrando")


if __name__ == "__main__":
    unittest.main()
