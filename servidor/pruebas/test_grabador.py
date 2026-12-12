"""Pruebas del grabador (`servidor/grabador.py`), sin red ni Twitch.

    python -m unittest discover -s servidor/pruebas

Las lanza `tools/check.ps1`. Los trozos de muestra salen de `muestras.py`.
"""
import json
import logging
import shutil
import tempfile
import time
import unittest
from pathlib import Path
from unittest import mock

import muestras as M
from muestras import F

import canal as cn
import grabaciones as gs
import grabador as g

logging.disable(logging.ERROR)   # los avisos y errores del grabador no son fallos de la prueba


class ListaHls(unittest.TestCase):
    URL = "https://video.ejemplo/canal/audio_only/index.m3u8"

    def test_lee_secuencia_tiempos_y_mapa(self):
        txt = "\n".join([
            "#EXTM3U", "#EXT-X-MEDIA-SEQUENCE:100", "#EXT-X-TWITCH-ELAPSED-SECS:3600.5",
            '#EXT-X-MAP:URI="init-0.mp4"',
            "#EXT-X-PROGRAM-DATE-TIME:2026-12-08T20:00:00.000Z", "#EXTINF:2.000,live", "100.mp4",
            "#EXTINF:2.000,live", "101.mp4",
        ])
        r = F.parse_lista(txt, self.URL)
        self.assertEqual(r["seq"], 100)
        self.assertEqual(r["elapsed"], 3600.5)
        self.assertFalse(r["fin"])
        self.assertEqual([s["seq"] for s in r["segs"]], [100, 101])
        self.assertEqual(r["segs"][0]["uri"], "https://video.ejemplo/canal/audio_only/100.mp4")
        self.assertEqual(r["segs"][0]["mapa"], "https://video.ejemplo/canal/audio_only/init-0.mp4")
        self.assertEqual(r["segs"][1]["pdt"] - r["segs"][0]["pdt"], 2.0)
        self.assertEqual(r["segs"][1]["rel"], 2.0)
        self.assertFalse(any(s["anuncio"] for s in r["segs"]))

    def test_marca_los_anuncios(self):
        txt = "\n".join([
            "#EXTM3U", "#EXT-X-MEDIA-SEQUENCE:5",
            '#EXT-X-DATERANGE:ID="x",CLASS="twitch-stitched-ad",START-DATE="2026-12-08T20:00:02.000Z",DURATION=4.0',
            "#EXT-X-PROGRAM-DATE-TIME:2026-12-08T20:00:00.000Z",
            "#EXTINF:2.000,live", "a.ts", "#EXTINF:2.000,live", "b.ts", "#EXTINF:2.000,live", "c.ts",
            "#EXTINF:2.000,live", "d.ts", "#EXTINF:2.000,Amazon|123", "e.ts", "#EXT-X-ENDLIST",
        ])
        r = F.parse_lista(txt, self.URL)
        self.assertTrue(r["fin"])
        self.assertEqual([s["anuncio"] for s in r["segs"]], [False, True, True, False, True])


class TramasTs(unittest.TestCase):
    def test_saca_la_marca_y_las_tramas(self):
        tramas = M.adts(30)
        marca, hz, leidas = F.tramas_ts(M.ts(1234.5, tramas))
        self.assertAlmostEqual(marca, 1234.5, places=4)
        self.assertEqual(hz, 48000)
        self.assertEqual(leidas, tramas)

    def test_marca_grande_sin_desbordar(self):
        # La marca de 33 bits de Twitch puede pasar de 2^32 / 90000 s (unas 13 h)
        marca, _, _ = F.tramas_ts(M.ts(60000.0, M.adts(2)))
        self.assertAlmostEqual(marca, 60000.0, places=4)

    def test_primera_marca_ts(self):
        self.assertAlmostEqual(F.primera_marca(M.ts(77.0, M.adts(3)), None), 77.0, places=4)


class Fmp4(unittest.TestCase):
    def test_lee_el_inicio(self):
        self.assertEqual(F.info_init(M.init_fmp4()), (48000, 1, 3, 2, 48000))

    def test_lee_las_tramas_y_su_marca(self):
        tramas = M.crudas(10)
        primera, durt, leidas, bits = F.muestras_fmp4(M.seg_fmp4(48000 * 500, tramas))
        self.assertEqual(primera, 48000 * 500)
        self.assertEqual(bits, 64)
        self.assertEqual(durt, 1024)
        self.assertEqual(leidas, tramas)

    def test_primera_marca_fmp4(self):
        self.assertAlmostEqual(F.primera_marca(M.seg_fmp4(48000 * 63, M.crudas(2)), M.init_fmp4()), 63.0)

    def test_trozo_truncado_avisa(self):
        seg = M.seg_fmp4(0, M.crudas(10))
        with self.assertRaises(ValueError):
            F.muestras_fmp4(seg[:-30])

    def test_cabecera_adts_coincide_con_la_del_ts(self):
        # Lo que se guarda de un fMP4 se lee igual que si viniera de un TS
        x = M.crudas(1, tam=300)[0]
        trama = F.cab_adts(1, 3, 2, len(x)) + x
        _, hz, leidas = F.tramas_ts(M.ts(0.0, [trama]))
        self.assertEqual((hz, leidas), (48000, [trama]))


class ConCarpeta(unittest.TestCase):
    def setUp(self):
        self.raiz = Path(tempfile.mkdtemp(prefix="grabador-"))
        self.addCleanup(shutil.rmtree, self.raiz, True)

    def grabacion(self, inicio=1_800_000_000.0, seg_trozo=1.0):
        indice = gs.Indice(self.raiz)
        grab = gs.Grabacion(self.raiz, "canal", inicio, seg_trozo, indice)
        grab.info["dt"] = M.DT
        return indice, grab

    def leer(self, ruta):
        return json.loads((self.raiz / ruta).read_text("utf-8"))


class Grabacion(ConCarpeta):
    def test_corta_trozos_del_largo_pedido(self):
        # Cada trozo de Twitch se añade entero: el de 1 s se cierra al pasar de 1 s (5 de 10 tramas = 1,07 s)
        _, grab = self.grabacion(seg_trozo=1.0)
        for i in range(12):
            grab.anadir(100.0 + i * 10 * M.DT, M.adts(10))
        grab.terminar()
        n = [t[2] for t in grab.info["trozos"]]
        self.assertEqual(n, [50, 50, 20])
        self.assertAlmostEqual(grab.info["trozos"][1][1], 100.0 + 50 * M.DT, places=4)
        for nombre, _, _ in grab.info["trozos"]:
            self.assertTrue((grab.carpeta / nombre).exists())

    def test_no_duplica_al_reconectar(self):
        _, grab = self.grabacion(seg_trozo=10.0)
        grab.anadir(100.0, M.adts(20))
        # Al reconectar llegan otra vez las 5 últimas y 10 nuevas
        grab.anadir(100.0 + 15 * M.DT, M.adts(15)[:15])
        grab.terminar()
        self.assertEqual(sum(t[2] for t in grab.info["trozos"]), 30)
        self.assertEqual(len(grab.info["trozos"]), 1)

    def test_todo_repetido_no_anade_nada(self):
        _, grab = self.grabacion(seg_trozo=10.0)
        grab.anadir(100.0, M.adts(20))
        grab.anadir(100.0, M.adts(20))
        grab.terminar()
        self.assertEqual(sum(t[2] for t in grab.info["trozos"]), 20)

    def test_un_salto_abre_trozo_nuevo(self):
        _, grab = self.grabacion(seg_trozo=10.0)
        grab.anadir(100.0, M.adts(10))
        grab.anadir(200.0, M.adts(10))   # hueco: corte en el directo
        grab.terminar()
        self.assertEqual([round(t[1], 3) for t in grab.info["trozos"]], [100.0, 200.0])

    def test_sigue_la_misma_emision_tras_reiniciar(self):
        indice, grab = self.grabacion()
        grab.anadir(100.0, M.adts(50))
        grab.terminar()
        otra = gs.Grabacion(self.raiz, "canal", grab.info["inicio"] + 30, 1.0, indice)
        self.assertEqual(otra.carpeta, grab.carpeta)
        self.assertEqual(len(otra.info["trozos"]), len(grab.info["trozos"]))

    def test_info_e_indice_en_disco(self):
        _, grab = self.grabacion()
        grab.anadir(100.0, M.adts(50))
        info = self.leer(grab.clave + "/info.json")
        self.assertTrue(info["en_directo"])
        self.assertEqual(self.leer("indice.json")["grabaciones"][0]["en_directo"], True)
        grab.terminar()
        self.assertFalse(self.leer(grab.clave + "/info.json")["en_directo"])
        self.assertEqual(self.leer("indice.json")["grabaciones"][0]["carpeta"], grab.carpeta.name)


class Indice(ConCarpeta):
    def test_al_arrancar_cierra_lo_que_quedo_en_directo(self):
        _, grab = self.grabacion()
        grab.anadir(100.0, M.adts(5))
        grab.cerrar_trozo()   # apagado a medias: sigue «en directo»
        gs.Indice(self.raiz)
        self.assertFalse(self.leer(grab.clave + "/info.json")["en_directo"])
        self.assertFalse(self.leer("indice.json")["grabaciones"][0]["en_directo"])

    def test_limpiar_guarda_las_mas_recientes_entre_todos_los_canales(self):
        indice, a = self.grabacion(inicio=1_700_000_000.0)
        a.terminar()
        b = gs.Grabacion(self.raiz, "otro", 1_700_100_000.0, 1.0, indice)
        b.terminar()
        c = gs.Grabacion(self.raiz, "canal", 1_700_200_000.0, 1.0, indice)
        c.terminar()
        indice.limpiar(2)
        self.assertFalse(a.carpeta.exists())
        self.assertTrue(b.carpeta.exists() and c.carpeta.exists())
        self.assertEqual(len(self.leer("indice.json")["grabaciones"]), 2)

    def test_limpiar_nunca_borra_una_en_curso(self):
        indice, en_curso = self.grabacion(inicio=1_700_000_000.0)   # la más antigua, pero sigue grabando
        b = gs.Grabacion(self.raiz, "canal", 1_700_100_000.0, 1.0, indice)
        b.terminar()
        c = gs.Grabacion(self.raiz, "canal", 1_700_200_000.0, 1.0, indice)
        c.terminar()
        indice.limpiar(2)
        self.assertTrue(en_curso.carpeta.exists())
        self.assertTrue(c.carpeta.exists())
        self.assertFalse(b.carpeta.exists())   # la en curso cuenta: se va la terminada más antigua

    def test_limpiar_con_cero_no_borra(self):
        indice, vieja = self.grabacion(inicio=time.time() - 400 * 86400)
        vieja.terminar()
        indice.limpiar(0)
        self.assertTrue(vieja.carpeta.exists())

    def test_liberar_borra_las_mas_antiguas_hasta_bajar_del_porcentaje(self):
        indice, a = self.grabacion(inicio=1_700_000_000.0)
        a.terminar()
        b = gs.Grabacion(self.raiz, "canal", 1_700_100_000.0, 1.0, indice)
        b.terminar()
        c = gs.Grabacion(self.raiz, "canal", 1_700_200_000.0, 1.0, indice)
        c.terminar()
        libres = iter([5, 8, 12])   # GB libres de 100: 95 % usado, luego 92 % y 88 %
        uso = lambda _: mock.Mock(total=100 * 2**30, free=next(libres) * 2**30)  # noqa: E731
        with mock.patch.object(gs.shutil, "disk_usage", side_effect=uso), \
                mock.patch.object(gs, "tamano", return_value=4 * 2**30):
            self.assertEqual(indice.liberar(90), 12)
        self.assertFalse(a.carpeta.exists() or b.carpeta.exists())
        self.assertTrue(c.carpeta.exists())

    def test_liberar_no_borra_nada_si_las_grabaciones_no_bastan(self):
        # Si el disco lo llena otra cosa (registros, el sistema), borrar todas las grabaciones no bajaría del 90 %:
        # no se borra ninguna (se avisa)
        indice, a = self.grabacion(inicio=1_700_000_000.0)
        a.terminar()
        b = gs.Grabacion(self.raiz, "canal", 1_700_100_000.0, 1.0, indice)
        b.terminar()
        with mock.patch.object(gs.shutil, "disk_usage", return_value=mock.Mock(total=100 * 2**30, free=2 * 2**30)), \
                mock.patch.object(gs, "tamano", return_value=1 * 2**30):
            self.assertEqual(indice.liberar(90), 2)
        self.assertTrue(a.carpeta.exists() and b.carpeta.exists())

    def test_liberar_por_debajo_del_porcentaje_no_borra(self):
        indice, a = self.grabacion(inicio=1_700_000_000.0)
        a.terminar()
        with mock.patch.object(gs.shutil, "disk_usage", return_value=mock.Mock(total=100 * 2**30, free=11 * 2**30)):
            self.assertEqual(indice.liberar(90), 11)
        self.assertTrue(a.carpeta.exists())

    def test_liberar_nunca_borra_una_en_curso(self):
        indice, en_curso = self.grabacion(inicio=1_700_000_000.0)
        with mock.patch.object(gs.shutil, "disk_usage", return_value=mock.Mock(total=100 * 2**30, free=1 * 2**30)):
            self.assertEqual(indice.liberar(90), 1)
        self.assertTrue(en_curso.carpeta.exists())


class Mejoras(ConCarpeta):
    """S1, S2, S3, S6, S7 y S10 (`docs/REVISION.md`, «El servidor»)."""

    def canal(self, **cfg):
        base = dict(g.DEFECTO, streamlink="streamlink")
        base.update(cfg)
        return cn.Canal("Canal", base, self.raiz, gs.Indice(self.raiz))

    def test_la_sesion_de_twitch_no_va_en_la_orden(self):
        canal = self.canal(oauth_token="secreto123")
        visto = {}

        def ejecutar(orden, **_):
            visto["orden"] = orden
            conf = orden[orden.index("--config") + 1]
            visto["conf"] = conf
            visto["texto"] = Path(conf).read_text()
            return mock.Mock(returncode=0, stdout="https://video.ejemplo/a.m3u8\n", stderr="")
        with mock.patch.object(cn.subprocess, "run", side_effect=ejecutar):
            self.assertEqual(canal.streamlink("https://www.twitch.tv/canal"), "https://video.ejemplo/a.m3u8")
        self.assertNotIn("secreto123", " ".join(visto["orden"]))
        self.assertIn("Authorization=OAuth secreto123", visto["texto"])
        self.assertFalse(Path(visto["conf"]).exists())   # se borra al acabar

    def test_un_fallo_de_streamlink_queda_anotado(self):
        canal = self.canal()
        fallo = mock.Mock(returncode=1, stdout="", stderr="error: No playable streams found on this URL\n")
        with mock.patch.object(cn.subprocess, "run", return_value=fallo):
            self.assertIsNone(canal.streamlink("https://www.twitch.tv/canal"))
        self.assertIn("No playable streams", canal.estado["ultimo_error"]["texto"])

    def test_direccion_caducada_se_pide_otra_en_el_acto(self):
        canal = self.canal()
        caducada = cn.urllib.error.HTTPError("u", 403, "Forbidden", {}, None)
        with mock.patch.object(cn, "http_get", side_effect=caducada) as pedir:
            self.assertEqual(canal.sesion("https://video.ejemplo/a.m3u8", None), "caducada")
        self.assertEqual(pedir.call_count, 1)

    def test_info_roto_se_aparta_y_no_se_pisa(self):
        indice = gs.Indice(self.raiz)
        inicio = 1_800_000_000.0
        carpeta = self.raiz / "canal" / gs.unix_a_nombre(inicio)
        carpeta.mkdir(parents=True)
        (carpeta / "info.json").write_text("{roto")
        gs.Grabacion(self.raiz, "canal", inicio, 1.0, indice)
        apartados = list(carpeta.glob("info.json.roto-*"))
        self.assertEqual(len(apartados), 1)
        self.assertEqual(apartados[0].read_text(), "{roto")
        self.assertTrue(self.leer("canal/%s/info.json" % carpeta.name)["en_directo"])

    def test_repasa_solo_lo_reciente_terminado_y_sin_vod(self):
        ahora = time.time()
        indice = gs.Indice(self.raiz)

        def grab(horas, vod=None, exacta=False, en_directo=False):
            gr = gs.Grabacion(self.raiz, "canal", ahora - horas * 3600, 1.0, indice)
            gr.info.update(vod_id=vod, ancla_exacta=exacta, en_directo=en_directo)
            gr.guardar()
            gr.info["actualizado"] = int(ahora - 3600)   # terminada hace una hora
            gs.escribir_atomico(gr.carpeta / "info.json", json.dumps(gr.info).encode())
            return gr.carpeta
        sin_vod = grab(5)
        sin_ancla = grab(10, vod="123")
        grab(20, vod="456", exacta=True)          # completa
        grab(100)                                 # demasiado vieja
        grab(2, en_directo=True)                  # en directo: es de su canal
        self.assertEqual(sorted(c for _, c in indice.por_repasar(ahora)), sorted([sin_vod, sin_ancla]))

    def test_repaso_completa_el_vod_de_una_grabacion_terminada(self):
        indice = gs.Indice(self.raiz)
        gr = gs.Grabacion(self.raiz, "canal", 1_800_000_000.0, 1.0, indice)
        gr.terminar()
        abierta = gs.Grabacion.abrir(gr.carpeta, indice)
        abierta.info["vod_id"] = "789"
        abierta.guardar()
        self.assertEqual(self.leer(gr.clave + "/info.json")["vod_id"], "789")
        self.assertFalse(self.leer(gr.clave + "/info.json")["en_directo"])
        self.assertEqual(self.leer("indice.json")["grabaciones"][0]["vod_id"], "789")

    def test_canales_se_anaden_y_se_quitan_sin_reiniciar(self):
        v = g.Vigilante(dict(g.DEFECTO), self.raiz, gs.Indice(self.raiz), arrancar=False)
        v.poner(["Uno", "dos"])
        self.assertEqual(sorted(v.canales), ["dos", "uno"])
        dos = v.canales["dos"]
        v.poner(["uno", "tres"])
        self.assertTrue(dos.retirado.is_set())   # acaba lo que grababa…
        v.poner(["uno", "tres"])
        self.assertEqual(sorted(v.canales), ["tres", "uno"])   # …y a la vuelta siguiente se olvida
        v.poner(["uno", "tres", "dos"])
        self.assertFalse(v.canales["dos"].retirado.is_set())   # vuelto a poner: otro canal nuevo

    def test_escribe_en_la_grabacion_viva_de_la_misma_carpeta(self):
        # Tras un corte, el canal abre otra vez la misma carpeta: lo que llegue para la vieja va a la nueva
        indice, vieja = self.grabacion()
        vieja.anadir(100.0, M.adts(50))
        vieja.terminar()
        canal = cn.Canal("canal", dict(g.DEFECTO), self.raiz, indice)
        canal.grab = gs.Grabacion(self.raiz, "canal", vieja.info["inicio"] + 5, 1.0, indice)
        self.assertIs(canal.viva(vieja), canal.grab)
        self.assertIs(canal.viva(canal.grab), canal.grab)
        otra = gs.Grabacion(self.raiz, "canal", vieja.info["inicio"] + 9999, 1.0, indice)
        self.assertIs(canal.viva(otra), otra)

    def test_leer_config_completa_y_normaliza(self):
        ruta = self.raiz / "config.json"
        ruta.write_text(json.dumps({"canales": ["MiCanal ", "micanal", ""], "grabaciones_maximas": 50}))
        cfg = g.leer_config(ruta)
        self.assertEqual(cfg["canales"], ["micanal"])
        self.assertEqual(cfg["grabaciones_maximas"], 50)
        self.assertEqual(cfg["disco_maximo_pct"], 90)
        self.assertEqual(cfg["segundos_por_trozo"], 30)

    def test_leer_config_sin_las_opciones_viejas(self):
        """Una configuración de antes de 2c (borrar por días) sigue valiendo y ya no borra por días."""
        ruta = self.raiz / "config.json"
        ruta.write_text(json.dumps({"canales": ["c"], "dias_retencion": 10, "gb_libres_minimos": 3}))
        cfg = g.leer_config(ruta)
        self.assertNotIn("dias_retencion", cfg)
        self.assertNotIn("gb_libres_minimos", cfg)
        self.assertEqual(cfg["grabaciones_maximas"], 180)

    def test_migrar_config_quita_lo_viejo_y_pone_lo_nuevo(self):
        ruta = self.raiz / "config.json"
        ruta.write_text(json.dumps({"canales": ["c"], "dias_retencion": 10, "oauth_token": "x"}))
        self.assertTrue(g.migrar_config(ruta))
        datos = json.loads(ruta.read_text("utf-8"))
        self.assertEqual(datos, {"canales": ["c"], "oauth_token": "x", "grabaciones_maximas": 180,
                                 "disco_maximo_pct": 90})
        self.assertFalse(g.migrar_config(ruta))   # la segunda vez no cambia nada

    def test_estado_para_la_app(self):
        v = g.Vigilante(dict(g.DEFECTO), self.raiz, gs.Indice(self.raiz), arrancar=False)
        v.poner(["uno"])
        v.canales["uno"].aviso("streamlink falló (%s): %s", "x", "sin red")
        e = json.loads(json.dumps(g.estado(v, 12.345, 1000, ahora=2000)))
        self.assertEqual(e["version"], g.VERSION)
        self.assertEqual((e["latido"], e["arranque"], e["gb_libres"]), (2000, 1000, 12.3))
        self.assertEqual(e["canales"]["uno"]["ultimo_error"]["texto"], "streamlink falló (x): sin red")


class Relleno(ConCarpeta):
    """S11: los huecos de la grabación se rellenan con el audio del VOD en curso, en su sitio y sin pisar nada."""
    ANCLA = 64.0

    def grabacion_con_hueco(self):
        _, gr = self.grabacion(seg_trozo=1000.0)
        gr.info.update(vod_id="99", ancla=self.ANCLA, ancla_exacta=True)
        dt = M.DT
        gr.anadir(self.ANCLA + 100 * dt, M.adts(100))       # empezó tarde: falta del 0 al 100
        gr.cerrar_trozo()
        gr.anadir(self.ANCLA + 300 * dt, M.adts(100))       # se cortó: falta del 200 al 300
        gr.cerrar_trozo()
        return gr

    def grabacion_con_hueco_en(self, raiz):
        raiz.mkdir()
        indice = gs.Indice(raiz)
        gr = gs.Grabacion(raiz, "canal", 1_800_000_000.0, 1000.0, indice)
        gr.info.update(dt=M.DT, vod_id="99", ancla=self.ANCLA, ancla_exacta=True)
        gr.anadir(self.ANCLA + 100 * M.DT, M.adts(100))
        gr.cerrar_trozo()
        gr.anadir(self.ANCLA + 300 * M.DT, M.adts(100))
        gr.cerrar_trozo()
        return gr

    def test_encuentra_los_huecos(self):
        gr = self.grabacion_con_hueco()
        dt = M.DT
        h = gr.huecos()
        self.assertEqual(len(h), 2)
        self.assertAlmostEqual(h[0][0], self.ANCLA, places=4)
        self.assertAlmostEqual(h[0][1], self.ANCLA + 100 * dt, places=4)
        self.assertAlmostEqual(h[1][0], self.ANCLA + 200 * dt, places=4)
        self.assertAlmostEqual(h[1][1], self.ANCLA + 300 * dt, places=4)

    def test_sin_ancla_exacta_no_cuenta_el_principio(self):
        gr = self.grabacion_con_hueco()
        gr.info["ancla_exacta"] = False
        self.assertEqual(len(gr.huecos()), 1)

    def test_rellena_solo_lo_que_falta(self):
        gr = self.grabacion_con_hueco()
        dt = M.DT
        a, b = gr.huecos()[1]
        # Un trozo del VOD que cubre del 150 al 350: solo valen del 200 al 300
        vod = M.adts(200, tam=33)
        self.assertEqual(gr.rellenar(a, b, self.ANCLA + 150 * dt, dt, vod), 100)
        self.assertEqual(len(gr.huecos()), 1)
        nombre, m, n = gr.info["trozos"][1]
        self.assertAlmostEqual(m, self.ANCLA + 200 * dt, places=4)
        self.assertEqual(n, 100)
        self.assertEqual((gr.carpeta / nombre).read_bytes(), b"".join(vod[50:150]))
        info = self.leer(gr.clave + "/info.json")
        self.assertEqual(info["rellenos"], [nombre])
        self.assertEqual([t[1] for t in info["trozos"]], sorted(t[1] for t in info["trozos"]))
        self.assertEqual(self.leer("indice.json")["grabaciones"][0]["rellenado_s"], round(100 * dt))
        # Otra vez lo mismo: ya no queda sitio
        self.assertEqual(gr.rellenar(a, b, self.ANCLA + 150 * dt, dt, vod), 0)

    def test_no_mezcla_formatos_distintos(self):
        gr = self.grabacion_con_hueco()
        a, b = gr.huecos()[1]
        self.assertEqual(gr.rellenar(a, b, a, 1024 / 44100, M.adts(10)), 0)

    def test_canal_rellena_desde_la_lista_del_vod_sin_lo_silenciado(self):
        gr = self.grabacion_con_hueco()
        dt = M.DT
        canal = cn.Canal("canal", dict(g.DEFECTO), self.raiz, gr.indice)
        # VOD en fMP4 con trozos de 50 tramas; el que cubre del 200 al 250 está silenciado
        lista = ["#EXTM3U", "#EXT-X-PLAYLIST-TYPE:EVENT", '#EXT-X-MAP:URI="init.mp4"']
        trozos = {"https://vod.ejemplo/init.mp4": M.init_fmp4()}
        for k in range(8):
            nombre = "%d%s.mp4" % (k, "-muted" if k == 4 else "")
            lista += ["#EXTINF:%.6f," % (50 * dt), nombre]
            trozos["https://vod.ejemplo/" + nombre] = M.seg_fmp4(round((self.ANCLA + 50 * k * dt) * 48000),
                                                                M.crudas(50, tam=40))
        trozos["https://vod.ejemplo/index.m3u8"] = "\n".join(lista).encode()
        with mock.patch.object(canal, "streamlink", return_value="https://vod.ejemplo/index.m3u8"), \
                mock.patch.object(cn, "http_get", side_effect=lambda url, **_: trozos[url]):
            canal.rellenar(gr)
        h = gr.huecos()
        self.assertEqual(len(h), 1)   # queda solo lo silenciado
        self.assertAlmostEqual(h[0][0], self.ANCLA + 200 * dt, places=4)
        self.assertAlmostEqual(h[0][1], self.ANCLA + 250 * dt, places=4)
        self.assertEqual(sum(t[2] for t in gr.info["trozos"]), 200 + 100 + 50)
        # Con un límite pequeño, va primero lo más reciente
        gr2 = self.grabacion_con_hueco_en(self.raiz / "otra")
        with mock.patch.object(canal, "streamlink", return_value="https://vod.ejemplo/index.m3u8"),                 mock.patch.object(cn, "http_get", side_effect=lambda url, **_: trozos[url]):
            canal.rellenar(gr2, limite=120 * dt)   # cabe el 250-300; el principio, no
        self.assertEqual(len(gr2.huecos()), 2)
        self.assertAlmostEqual(gr2.huecos()[1][1], self.ANCLA + 250 * dt, places=4)   # del 250 al 300, ya puesto


    def vod_falso(self, desplazar=0.0):
        dt = M.DT
        lista = ["#EXTM3U", '#EXT-X-MAP:URI="init.mp4"']
        trozos = {"https://vod.ejemplo/init.mp4": M.init_fmp4()}
        for k in range(8):
            lista += ["#EXTINF:%.6f," % (50 * dt), "%d.mp4" % k]
            trozos["https://vod.ejemplo/%d.mp4" % k] = M.seg_fmp4(
                round((self.ANCLA + desplazar + 50 * k * dt) * 48000), M.crudas(50, tam=40))
        trozos["https://vod.ejemplo/index.m3u8"] = "\n".join(lista).encode()
        return trozos

    def rellenar_con(self, canal, gr, trozos):
        with mock.patch.object(canal, "streamlink", return_value="https://vod.ejemplo/index.m3u8") as sl, \
                mock.patch.object(cn, "http_get", side_effect=lambda url, **_: trozos[url]):
            canal.rellenar(gr)
        return sl.call_count

    def test_un_vod_que_no_cuadra_no_se_usa_y_se_espera_mas(self):
        gs.RELLENO_SIN_EXITO.clear()
        gr = self.grabacion_con_hueco()
        canal = cn.Canal("canal", dict(g.DEFECTO), self.raiz, gr.indice)
        antes = len(gr.huecos())
        self.assertEqual(self.rellenar_con(canal, gr, self.vod_falso(desplazar=60)), 1)
        self.assertEqual(len(gr.huecos()), antes)   # nada puesto
        # Sin éxito: el intento siguiente, enseguida, ni pregunta a Twitch
        self.assertEqual(self.rellenar_con(canal, gr, self.vod_falso()), 0)
        gs.RELLENO_SIN_EXITO.clear()
        self.assertEqual(self.rellenar_con(canal, gr, self.vod_falso()), 1)
        self.assertEqual(gr.huecos(), [])

    def test_un_relleno_a_medias_se_vuelve_a_escribir(self):
        gr = self.grabacion_con_hueco()
        dt = M.DT
        a, b = gr.huecos()[1]
        nombre = "%011d.aac" % int(round(a * 1000))
        (gr.carpeta / nombre).write_bytes(b"a medias")   # quedó en disco sin entrar en info.json
        self.assertEqual(gr.rellenar(a, b, a, dt, M.adts(100)), 100)
        self.assertNotEqual((gr.carpeta / nombre).read_bytes(), b"a medias")

    def test_con_el_disco_lleno_no_rellena(self):
        gr = self.grabacion_con_hueco()
        canal = cn.Canal("canal", dict(g.DEFECTO), self.raiz, gr.indice)
        cn.SIN_ESPACIO.set()
        try:
            self.assertEqual(self.rellenar_con(canal, gr, self.vod_falso()), 0)
        finally:
            cn.SIN_ESPACIO.clear()

if __name__ == "__main__":
    unittest.main()
