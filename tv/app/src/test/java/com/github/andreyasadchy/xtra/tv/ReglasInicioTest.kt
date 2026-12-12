package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lo que enseña el Inicio, el mismo en la tele y el móvil (`ReglasInicio`): qué vídeo va en la portada, con qué
 * etiqueta y botones, qué se dice de lo recuperado, cuándo sale «Sin conexión», la fila de grabaciones, el aviso de
 * entrar con Twitch y el de «Todavía no hay grabaciones». Las láminas `TeleInicio` y `MovilInicio` (decisiones de la
 * pregunta 12).
 */
class ReglasInicioTest {

    private fun video(id: String, dur: Int = 13087) = Video(id, "Título $id", "canal", "Canal", null, dur, null, "2026-11-22T20:00:00Z", "Juego")
    private fun grabacion(vod: String?, enDirecto: Boolean = false) = Grabacion("canal", "c$vod", 0.0, vod, enDirecto)
    private val dosTramos = listOf(Tramo(100.0, 200.0), Tramo(1000.0, 1300.0))

    @Test
    fun laPortadaEsLoUltimoQueVisteYSiNoLaUltimaGrabacion() {
        val visto = Reciente(video("1"), 4_360_000, 10)
        val p = ReglasInicio.portada(listOf(visto), listOf(Elemento(grabacion("2"), video("2"), null)))!!
        assertEquals("1", p.video.id)
        assertTrue(p.seguir)
        assertEquals("SEGUIR VIENDO", p.etiqueta)
        assertEquals(4_360_000L, p.posicion)

        val g = ReglasInicio.portada(emptyList(), listOf(Elemento(grabacion("3"), null, null), Elemento(grabacion("2"), video("2"), null)))!!
        assertEquals("2", g.video.id)
        assertFalse(g.seguir)
        assertEquals("ÚLTIMA GRABACIÓN", g.etiqueta)

        assertNull(ReglasInicio.portada(emptyList(), emptyList()))
    }

    @Test
    fun conPosicionContinuarYDesdeElPrincipioSinEllaReproducir() {
        assertTrue(ReglasInicio.Portada(video("1"), 4_360_000, true, null).continuar)
        assertFalse(ReglasInicio.Portada(video("1"), 0, true, null).continuar)
    }

    @Test
    fun elTiempoDiceDondeVasYSiNoLaDuracion() {
        assertEquals("1:12:40 de 3:38:07", ReglasInicio.Portada(video("1"), 4_360_000, true, null).tiempo)
        assertEquals("3:38:07", ReglasInicio.Portada(video("1"), 0, false, null).tiempo)
        assertEquals(4_360f / 13087, ReglasInicio.Portada(video("1"), 4_360_000, true, null).progreso!!, 0.0001f)
        assertNull(ReglasInicio.Portada(video("1"), 0, false, null).progreso)
    }

    @Test
    fun loRecuperadoSeCuentaComoEnElReproductor() {
        val e = Elemento(grabacion("1"), video("1"), dosTramos, Huecos(emptyList()))
        val r = ReglasInicio.recuperado(e, servidorOk = true)!!
        assertTrue(r.completo)
        assertEquals("6 min recuperados en 2 tramos", r.linea)

        // Con un hueco que tapa el segundo tramo: no es audio completo y la línea dice lo que falta.
        val conHueco = ReglasInicio.recuperado(e.copy(huecos = Huecos(listOf(Tramo(900.0, 1400.0)))), servidorOk = true)!!
        assertFalse(conHueco.completo)
        assertEquals(CaraReproductor.resumenPortada(CaraReproductor.tramos(dosTramos, true, listOf(Tramo(900.0, 1400.0)))), conHueco.linea)
    }

    @Test
    fun mientrasNoSeSabeONoHayServidorNoSeDiceNada() {
        val e = Elemento(grabacion("1"), video("1"), dosTramos, Huecos(emptyList()))
        assertNull(ReglasInicio.recuperado(e.copy(huecos = null), servidorOk = true))
        assertNull(ReglasInicio.recuperado(e.copy(tramos = null), servidorOk = true))
        assertNull(ReglasInicio.recuperado(null, servidorOk = true))
        // Sin servidor la portada sigue, sin la insignia ni los tramos (pregunta 12e).
        assertNull(ReglasInicio.recuperado(e, servidorOk = false))
    }

    @Test
    fun sinConexionSoloSiFallaUnServidorEncendido() {
        assertTrue(ReglasInicio.sinConexion(sesion = true, servidorEnUso = true, servidorOk = false))
        assertFalse(ReglasInicio.sinConexion(sesion = true, servidorEnUso = true, servidorOk = true))
        assertFalse(ReglasInicio.sinConexion(sesion = true, servidorEnUso = true, servidorOk = null))
        // Apagado en Ajustes (o sin dirección) no es un fallo: no se dice nada.
        assertFalse(ReglasInicio.sinConexion(sesion = true, servidorEnUso = false, servidorOk = false))
        // Sin sesión de Twitch no se puede entrar en el servidor: lo dice el aviso de entrar, no «Sin conexión».
        assertFalse(ReglasInicio.sinConexion(sesion = false, servidorEnUso = true, servidorOk = false))
    }

    @Test
    fun laFilaDeGrabacionesSaleConGrabacionesOMientrasCarga() {
        val l = listOf(Elemento(grabacion("1"), video("1"), null))
        assertTrue(ReglasInicio.filaGrabaciones(true, l, cargando = false, servidorOk = true))
        assertTrue(ReglasInicio.filaGrabaciones(true, emptyList(), cargando = true, servidorOk = null))
        assertFalse(ReglasInicio.filaGrabaciones(true, emptyList(), cargando = true, servidorOk = false))
        // Sin servidor no sale, aunque ya se hubieran cargado grabaciones (pregunta 12e).
        assertFalse(ReglasInicio.filaGrabaciones(true, l, cargando = false, servidorOk = false))
        assertFalse(ReglasInicio.filaGrabaciones(true, emptyList(), cargando = false, servidorOk = true))
        assertFalse(ReglasInicio.filaGrabaciones(false, l, cargando = false, servidorOk = true))
    }

    @Test
    fun avisoDeEntrarSinSesionYDeVacioSinNadaQueEnsenar() {
        assertEquals(ReglasInicio.Aviso.ENTRAR, ReglasInicio.aviso(sesion = false, hayPortada = false, servidorEnUso = true, servidorOk = true, cargando = false))
        assertEquals(ReglasInicio.Aviso.VACIO, ReglasInicio.aviso(sesion = true, hayPortada = false, servidorEnUso = true, servidorOk = true, cargando = false))
        assertNull(ReglasInicio.aviso(sesion = true, hayPortada = true, servidorEnUso = true, servidorOk = true, cargando = false))
        // Mientras carga o si el servidor falla, no se da por vacío.
        assertEquals(ReglasInicio.Aviso.CARGANDO, ReglasInicio.aviso(sesion = true, hayPortada = false, servidorEnUso = true, servidorOk = null, cargando = true))
        assertNull(ReglasInicio.aviso(sesion = true, hayPortada = false, servidorEnUso = true, servidorOk = false, cargando = false))
        assertNull(ReglasInicio.aviso(sesion = true, hayPortada = false, servidorEnUso = false, servidorOk = null, cargando = false))
    }

    @Test
    fun laBarraDeUnaTarjetaEsLoVisto() {
        assertEquals(0.5f, ReglasInicio.progreso(50_000, 100)!!, 0.0001f)
        assertNull(ReglasInicio.progreso(null, 100))
        assertNull(ReglasInicio.progreso(0, 100))
        assertNull(ReglasInicio.progreso(50_000, 0))
    }

    @Test
    fun elProximoDirectoEsDelCanalDeLaUltimaGrabacion() {
        assertEquals("Canal", ReglasInicio.canalProximo(listOf(Elemento(grabacion("1"), video("1"), null))))
        assertEquals("canal", ReglasInicio.canalProximo(listOf(Elemento(grabacion("1"), null, null))))
        assertEquals("el canal", ReglasInicio.canalProximo(emptyList()))
    }

    // ----- R23: qué se pide a Twitch al recargar el Inicio -----

    private val hora = 3_600_000L
    private fun grabada(vod: String?, inicioS: Double, enDirecto: Boolean = false) = Grabacion("canal", "c$vod", inicioS, vod, enDirecto)

    @Test
    fun soloSePideLoQueFalta() {
        val g = grabada("1", 1_000_000.0)
        val ahora = 1_000_000_000L + 100 * hora
        // Nada sabido: el vídeo y los tramos.
        ReglasInicio.quePedir(g, hayVideo = false, tramosGuardados = null, ahoraMs = ahora).let { assertTrue(it.video && it.tramos) }
        // Con el vídeo y los tramos guardados 2 días después del directo: nada (Twitch ya no silencia más).
        ReglasInicio.quePedir(g, hayVideo = true, tramosGuardados = 1_000_000_000L + 49 * hora, ahoraMs = ahora).let { assertFalse(it.video || it.tramos) }
        // Sin número de VOD no hay nada que pedir.
        ReglasInicio.quePedir(grabada(null, 0.0), hayVideo = false, tramosGuardados = null, ahoraMs = ahora).let { assertFalse(it.video || it.tramos) }
    }

    @Test
    fun losTramosDeUnVodRecienteSeRevisanDeVezEnCuando() {
        // Twitch puede silenciar tramos nuevos un tiempo después del directo: hasta 48 h, se miran cada 30 min como mucho.
        val g = grabada("1", 1_000_000.0)
        val guardados = 1_000_000_000L + 2 * hora
        assertFalse(ReglasInicio.quePedir(g, true, guardados, guardados + 10 * 60_000).tramos)
        assertTrue(ReglasInicio.quePedir(g, true, guardados, guardados + 31 * 60_000).tramos)
        assertFalse(ReglasInicio.quePedir(g, true, guardados, guardados + 31 * 60_000).video)
    }

    @Test
    fun loQueFallaNoSeRepiteEnseguida() {
        // Un VOD que Twitch ya borró: ni el vídeo ni los tramos llegan; no se vuelve a pedir en cada vuelta al Inicio.
        val g = grabada("1", 1_000_000.0)
        val fallo = 1_000_000_000L
        ReglasInicio.quePedir(g, false, null, fallo + 5 * 60_000, falloEn = fallo).let { assertFalse(it.video || it.tramos) }
        ReglasInicio.quePedir(g, false, null, fallo + 31 * 60_000, falloEn = fallo).let { assertTrue(it.video && it.tramos) }
    }

    @Test
    fun unaGrabacionRecienTerminadaSePideEntera() {
        // Se tenía el vídeo de cuando iba por 2 h; el directo acaba: su duración y sus tramos se piden otra vez.
        val g = grabada("1", 1_000_000.0)
        ReglasInicio.quePedir(g, hayVideo = true, tramosGuardados = 1_000_000_000L, ahoraMs = 1_000_000_000L + 60_000, antesEnDirecto = true)
            .let { assertTrue(it.video && it.tramos) }
    }

    @Test
    fun unaGrabacionEnDirectoSeVuelveAPedir() {
        val g = grabada("1", 1_000_000.0, enDirecto = true)
        ReglasInicio.quePedir(g, hayVideo = true, tramosGuardados = 1_000_000_000L, ahoraMs = 1_000_000_000L + 60_000).let { assertTrue(it.video && it.tramos) }
    }

    // ----- R28: el aviso en lugar de la portada, el mismo para la tele y el móvil -----

    @Test
    fun avisoDeLaTele() {
        fun tele(enUso: Boolean, ok: Boolean?, cargando: Boolean, sesion: Boolean = true, portada: Boolean = false) =
            ReglasInicio.aviso(sesion, portada, enUso, ok, cargando, tele = true)
        assertEquals(ReglasInicio.Aviso.SIN_SERVIDOR, tele(enUso = false, ok = null, cargando = false))
        assertEquals(ReglasInicio.Aviso.CARGANDO, tele(enUso = true, ok = null, cargando = true))
        // «Reintentar» tras un fallo: se ve que lo intenta.
        assertEquals(ReglasInicio.Aviso.CARGANDO, tele(enUso = true, ok = false, cargando = true))
        assertEquals(ReglasInicio.Aviso.FALLO, tele(enUso = true, ok = false, cargando = false))
        assertEquals(ReglasInicio.Aviso.VACIO, tele(enUso = true, ok = true, cargando = false))
        // La tele no pide entrar en lugar de la portada (se entra desde Ajustes) y con portada no hay aviso.
        assertEquals(ReglasInicio.Aviso.VACIO, tele(enUso = true, ok = true, cargando = false, sesion = false))
        assertNull(tele(enUso = false, ok = false, cargando = false, portada = true))
    }

    @Test
    fun indicadorDeLaCabecera() {
        val bien = AccesoServidor.Resumen(true, "Funcionando", "", "Funcionando · 3 grabaciones")
        val mal = AccesoServidor.Resumen(false, "Sin acceso", "", "Esta cuenta no tiene acceso")
        assertEquals(ReglasInicio.Indicador("Sin servidor", ReglasInicio.Tono.MAL), ReglasInicio.indicador(false, null, null))
        assertEquals(ReglasInicio.Indicador("Conectando…", ReglasInicio.Tono.NEUTRO), ReglasInicio.indicador(true, null, null))
        assertEquals(ReglasInicio.Indicador("Servidor conectado", ReglasInicio.Tono.BIEN), ReglasInicio.indicador(true, true, bien))
        assertEquals(ReglasInicio.Indicador("Servidor conectado", ReglasInicio.Tono.BIEN), ReglasInicio.indicador(true, true, null))
        assertEquals(ReglasInicio.Indicador("Esta cuenta no tiene acceso", ReglasInicio.Tono.MAL), ReglasInicio.indicador(true, true, mal))
        assertEquals(ReglasInicio.Indicador("Esta cuenta no tiene acceso", ReglasInicio.Tono.MAL), ReglasInicio.indicador(true, false, mal))
        assertEquals(ReglasInicio.Indicador("Servidor sin conexión", ReglasInicio.Tono.MAL), ReglasInicio.indicador(true, false, null))
    }

    // ----- Siguiendo (tele): los canales con grabaciones primero, luego los que sigues -----

    @Test
    fun canalesDeSiguiendo() {
        val seguidos = listOf(Canal("b", "B", "logoB", "2026"), Canal("a", "A", "logoA", "2025"))
        val elementos = listOf(Elemento(Grabacion("A", "1", 0.0, "1", false), null, null), Elemento(Grabacion("c", "2", 0.0, "2", false), video("2"), null))
        val l = ReglasInicio.canalesSiguiendo(elementos, seguidos)
        assertEquals(listOf("a", "c", "b"), l.map { it.login.lowercase() })
        assertEquals("logoA", l[0].logo) // el seguido, con su logo
        assertEquals("Canal", l[1].nombre) // sin seguir: el nombre del vídeo
        assertEquals(listOf("A"), ReglasInicio.canalesSiguiendo(elementos.take(1), emptyList()).map { it.nombre })
    }
}
