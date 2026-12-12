package com.github.andreyasadchy.xtra.tv

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Lo que decide el motor del reproductor (`ReglasMotor`, `EleccionAudio.delServidor`), lo mismo en la tele y en el
 * móvil: adónde saltar al cargar, cuándo se puede cambiar de audio, de dónde busca la grabación y qué hacer si falla.
 */
class ReglasMotorTest {

    private val hora = 3_600_000L

    @Test
    fun alAbrirLoGuardadoMuyCercaDelFinalEmpiezaDesdeElPrincipio() {
        assertEquals(600_000L, ReglasMotor.salto(600_000, hora, recarga = false))
        assertNull(ReglasMotor.salto(hora - 10_000, hora, recarga = false))
        assertNull(ReglasMotor.salto(0, hora, recarga = false))
        // Sin duración conocida (un clip, un VOD sin ella), se salta igual.
        assertEquals(600_000L, ReglasMotor.salto(600_000, 0, recarga = false))
    }

    @Test
    fun conMenosDeUnMinutoPorDelanteSeAbreDesdeElPrincipio() {
        // Revisión 18 (pregunta 15): el último minuto cuenta como visto, igual que en «Seguir viendo».
        assertNull(ReglasMotor.salto(hora - 30_000, hora, recarga = false))
        assertNull(ReglasMotor.salto(hora - 59_000, hora, recarga = false))
        assertEquals(hora - 61_000, ReglasMotor.salto(hora - 61_000, hora, recarga = false))
    }

    @Test
    fun elUltimoMinutoEsUnaSolaReglaEnElReproductorYEnSeguirViendo() {
        // Revisión 18: abrir el vídeo, «Seguir viendo» y lo que se manda a Twitch dicen lo mismo en cada punto.
        val r = PosicionTwitch.Ritmo()
        for (pos in listOf(1_000L, 600_000L, hora - 61_000, hora - 60_000, hora - 59_000, hora - 1_000)) {
            val cerca = ReglasMotor.cercaDelFinal(pos, hora)
            assertEquals(cerca, ReglasMotor.salto(pos, hora, recarga = false) == null)
            assertEquals(cerca, PosicionTwitch.alEmpezar(pos, hora) == 0L)
            assertEquals(!cerca, r.toca(pos, ahora = pos * 10, forzar = true, duracionMs = hora))
        }
        assertFalse(ReglasMotor.cercaDelFinal(hora - 1_000, null))
    }

    @Test
    fun elNombreDeUnaCalidadSaleDeUnSoloSitio() {
        assertEquals("1080p60", nombreCalidad(1080, 60f))
        assertEquals("720p", nombreCalidad(720, 30f))
    }

    @Test
    fun alRecargarCercaDelFinalSigueDondeIba() {
        // R24: la grabación acaba unos segundos antes que el VOD y el cambio a Twitch llega en los últimos 15 s.
        assertEquals(hora - 10_000, ReglasMotor.salto(hora - 10_000, hora, recarga = true))
        assertEquals(600_000L, ReglasMotor.salto(600_000, hora, recarga = true))
    }

    @Test
    fun conElReproductorVacioOParadoNoSeCambiaDeAudio() {
        // R5: el temporizador del servicio vació el reproductor; su posición 0 no debe recargar ni poner a sonar.
        assertFalse(ReglasMotor.puedeCambiarAudio(conVideo = false, cargando = false, saltando = false))
        assertTrue(ReglasMotor.puedeCambiarAudio(conVideo = true, cargando = false, saltando = false))
        assertFalse(ReglasMotor.puedeCambiarAudio(conVideo = true, cargando = true, saltando = false))
        assertFalse(ReglasMotor.puedeCambiarAudio(conVideo = true, cargando = false, saltando = true))
    }

    private val grabacion = Grabacion("canal", "2026-12-01", 0.0, "123", enDirecto = false)
    private val otra = Grabacion("canal", "2026-12-02", 0.0, "456", enDirecto = false)

    @Test
    fun laGrabacionQueNoSabiaElInicioLaBuscaElMotorEnElIndice() = runBlocking {
        // R7: la tele abre el VOD antes de que el Inicio tenga el índice.
        val g = ReglasMotor.grabacion("123", conocida = null, pedir = { listOf(otra, grabacion) }, conocidas = { null })
        assertEquals(grabacion, g)
    }

    @Test
    fun conLaGrabacionYaSabidaNoSePideNada() = runBlocking {
        val g = ReglasMotor.grabacion("123", grabacion, pedir = { throw AssertionError("no se pide") }, conocidas = { null })
        assertEquals(grabacion, g)
    }

    @Test
    fun siElIndiceTardaOFallaSeUsaLoYaConocido() = runBlocking {
        val lento = ReglasMotor.grabacion("123", null, pedir = { awaitCancellation() }, conocidas = { listOf(grabacion) }, esperaMs = 50)
        assertEquals(grabacion, lento)
        val caido = ReglasMotor.grabacion("123", null, pedir = { throw IOException("no responde") }, conocidas = { listOf(grabacion) })
        assertEquals(grabacion, caido)
        val nada = ReglasMotor.grabacion("123", null, pedir = { throw IOException("no responde") }, conocidas = { null })
        assertNull(nada)
        val sinElla = ReglasMotor.grabacion("999", null, pedir = { listOf(grabacion) }, conocidas = { null })
        assertNull(sinElla)
    }

    private val servidor = "https://servidor.example/audio"

    @Test
    fun soloEsDelServidorLoQueSeLePideAEl() {
        // R8: un trozo de Twitch que falla al cambiar de wifi a datos no es culpa del servidor.
        assertFalse(EleccionAudio.delServidor(listOf("https://d1m7jfoe9zdc1j.cloudfront.net/abc/chunked/12.ts"), servidor))
        assertFalse(EleccionAudio.delServidor(emptyList(), servidor))
        assertTrue(EleccionAudio.delServidor(listOf("$servidor/canal/2026-12-01/000123.aac"), servidor))
        // Nuestras listas en memoria (la maestra con la pista, la de la grabación).
        assertTrue(EleccionAudio.delServidor(listOf(FuenteAvod.URI_AUDIO), servidor))
        // Sin servidor configurado, nada es suyo.
        assertFalse(EleccionAudio.delServidor(listOf("https://cualquiera/1.ts"), ""))
    }

    @Test
    fun cadaReintentoEsperaMasQueElAnteriorParaDarTiempoALaRed() {
        // Un corte de red de medio minuto: los cuatro reintentos lo cubren antes de enseñar el error.
        val esperas = (1..ReglasMotor.REINTENTOS).map { ReglasMotor.esperaReintento(it, enVivo = false) }
        assertEquals(listOf(2_000L, 4_000L, 8_000L, 16_000L), esperas)
        assertTrue(esperas.sum() >= 30_000L)
        // En un directo, como hasta ahora: se vuelve a enganchar enseguida.
        assertEquals(0L, ReglasMotor.esperaReintento(1, enVivo = true))
    }

    @Test
    fun losReintentosSoloVuelvenACeroSiElVideoAvanzaMasAllaDelFallo() {
        // Un trozo que falla siempre unos segundos más allá no debe recargar sin fin.
        assertFalse(ReglasMotor.reintentosAlDia(posicion = 605_000, posFallo = 600_000))
        assertTrue(ReglasMotor.reintentosAlDia(posicion = 631_000, posFallo = 600_000))
    }

    @Test
    fun laCargaSuenaSoloSiSeHaPedidoYSePuede() {
        // R6: en pausa, una recarga no lo pone a sonar.
        assertFalse(ReglasMotor.sonarAlCargar(quiere = false, puede = true))
        assertTrue(ReglasMotor.sonarAlCargar(quiere = true, puede = null))
        // Android abrió el reproductor con la pantalla apagándose y «Seguir sonando» apagado.
        assertFalse(ReglasMotor.sonarAlCargar(quiere = true, puede = false))
    }

    @Test
    fun playYPausaMientrasCargaCambiaLoPedidoSinRecargarNiEmpezarDeCero() {
        assertEquals(ReglasMotor.Pulsar.CAMBIAR_PEDIDO, ReglasMotor.alPulsar(cargando = true, conError = false, parado = true, acabado = false))
        assertEquals(ReglasMotor.Pulsar.RECARGAR, ReglasMotor.alPulsar(cargando = false, conError = true, parado = true, acabado = false))
        assertEquals(ReglasMotor.Pulsar.RECARGAR, ReglasMotor.alPulsar(cargando = false, conError = false, parado = true, acabado = false))
        assertEquals(ReglasMotor.Pulsar.DESDE_EL_PRINCIPIO, ReglasMotor.alPulsar(cargando = false, conError = false, parado = false, acabado = true))
        assertEquals(ReglasMotor.Pulsar.ALTERNAR, ReglasMotor.alPulsar(cargando = false, conError = false, parado = false, acabado = false))
    }

    @Test
    fun unFalloDeRedRecargaYUnoDelServidorPasaATwitch() {
        assertEquals(
            ReglasMotor.Respuesta.A_TWITCH,
            ReglasMotor.alFallar(delServidor = true, suenaServidor = true, caido = false, intentos = 0),
        )
        assertEquals(
            ReglasMotor.Respuesta.RECARGAR,
            ReglasMotor.alFallar(delServidor = false, suenaServidor = true, caido = false, intentos = 0),
        )
        // Tras varios intentos sin que el vídeo arranque, se enseña el error.
        assertEquals(
            ReglasMotor.Respuesta.ERROR,
            ReglasMotor.alFallar(delServidor = false, suenaServidor = false, caido = false, intentos = ReglasMotor.REINTENTOS),
        )
        // Un fallo sin dirección con nuestro audio sonando (un trozo roto): tras los reintentos, a Twitch y no al error.
        assertEquals(
            ReglasMotor.Respuesta.A_TWITCH,
            ReglasMotor.alFallar(delServidor = false, suenaServidor = true, caido = false, intentos = ReglasMotor.REINTENTOS),
        )
        // Del servidor, pero ya sonaba Twitch (o ya se había caído): no es una caída nueva, se recarga.
        assertEquals(
            ReglasMotor.Respuesta.RECARGAR,
            ReglasMotor.alFallar(delServidor = true, suenaServidor = false, caido = false, intentos = 0),
        )
        assertEquals(
            ReglasMotor.Respuesta.RECARGAR,
            ReglasMotor.alFallar(delServidor = true, suenaServidor = true, caido = true, intentos = 0),
        )
        // Un directo que se queda atrás, igual: se vuelve a enganchar.
        assertEquals(
            ReglasMotor.Respuesta.RECARGAR,
            ReglasMotor.alFallar(delServidor = false, suenaServidor = false, caido = false, intentos = 1),
        )
    }

    /**
     * R24 (revisión del motor, 1.8): con el motor, lo que manda la notificación (saltar, la barra, la velocidad) y el
     * temporizador pasan por él (`MotorServicio.Mandos`); el servicio no toca el reproductor por su cuenta.
     */
    @Test
    fun laNotificacionPasaPorElMotor() {
        val codigo = java.io.File("src/main/java/com/github/andreyasadchy/xtra/ui/player/ExoPlayerService.kt").readText()
        fun cuerpo(inicio: String): String {
            val i = codigo.indexOf(inicio)
            assertTrue("no está $inicio", i >= 0)
            return codigo.substring(i, minOf(codigo.length, i + 400))
        }
        assertTrue(cuerpo("fun seekBack()").contains("mandosMotor"))
        assertTrue(cuerpo("fun seekForward()").contains("mandosMotor"))
        assertTrue(cuerpo("fun seekTo(position: Long)").contains("mandosMotor"))
        assertTrue(cuerpo("override fun onSetPlaybackSpeed(").contains("mandosMotor"))
        assertTrue(cuerpo("schedule(duration)").contains("mandosMotor"))
    }
}
