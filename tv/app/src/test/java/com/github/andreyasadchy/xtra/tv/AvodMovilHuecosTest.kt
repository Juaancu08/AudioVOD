package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.github.andreyasadchy.xtra.model.VideoQuality

/**
 * En el móvil, con una grabación con un hueco: en el hueco suena Twitch y al acabar vuelve la grabación, como en la tele.
 * Al avanzar, [AvodMovil.alAvanzar] dice a qué lista hay que cambiar (o null si a ninguna), también en «solo audio».
 * Si el servidor cae, [AvodMovil.sinServidor] sigue con Twitch; y al restaurar el reproductor tras cerrar la app,
 * [AvodMovil.perdida] dice si la lista guardada es nuestra y hay que volver a prepararla.
 */
class AvodMovilHuecosTest {

    private val servidor = "avod://lista/maestra.m3u8"
    private val soloAudioServidor = "avod://lista/audio.m3u8"
    private val twitch = "https://twitch/vod.m3u8"
    private val soloAudioTwitch = "https://twitch/audio_only/index-dvr.m3u8"
    private val huecos = listOf(Tramo(100.0, 140.0))
    private fun suena() = AvodMovil.suena.value?.second

    private fun elegir(video: String, huecos: List<Tramo>) =
        AvodMovil.elegir(video, huecos, servidor, soloAudioServidor, twitch, soloAudioTwitch)

    private fun cambio(video: String, ms: Long, cargada: String = servidor) =
        AvodMovil.alAvanzar(video, ms, cargada)?.let { it.cargar to it.completa }

    @Test
    fun enElHuecoSuenaTwitchYDespuesVuelveLaGrabacion() {
        assertEquals(servidor, elegir("1", huecos))
        assertEquals(AvodMovil.Suena.SERVIDOR, suena())
        assertNull(cambio("1", 90_000))
        // Un poco antes del hueco se pasa a Twitch...
        assertEquals(twitch to twitch, cambio("1", 97_000))
        assertEquals(AvodMovil.Suena.TWITCH, suena())
        assertNull(cambio("1", 120_000, twitch))
        // ...y al acabar vuelve la grabación.
        assertEquals(servidor to servidor, cambio("1", 140_600, twitch))
        assertEquals(AvodMovil.Suena.SERVIDOR, suena())
        assertNull(cambio("1", 200_000))
    }

    @Test
    fun siEmpiezaEnElHuecoSeCargaLaGrabacionYEnseguidaTwitch() {
        // Se empieza siempre con la grabación: así el «solo audio» de Xtra es el de la grabación.
        assertEquals(servidor, elegir("2", huecos))
        assertEquals(twitch to twitch, cambio("2", 120_000))
        // Saltar hacia atrás, fuera del hueco, vuelve a la grabación.
        assertEquals(servidor to servidor, cambio("2", 10_000, twitch))
    }

    @Test
    fun enSoloAudioSeCambiaEntreLasPistasDeSoloAudio() {
        elegir("3", huecos)
        // Suena la pista de solo audio de la grabación: en el hueco, la de solo audio de Twitch (y Xtra recuerda la lista entera).
        assertEquals(soloAudioTwitch to twitch, cambio("3", 100_000, soloAudioServidor))
        assertEquals(soloAudioServidor to servidor, cambio("3", 150_000, soloAudioTwitch))
    }

    @Test
    fun sinHuecosNoSeCambiaNunca() {
        assertEquals(servidor, elegir("4", emptyList()))
        assertNull(cambio("4", 120_000))
    }

    @Test
    fun otroVideoNoCambiaNada() {
        elegir("5", huecos)
        assertNull(cambio("6", 120_000))
    }

    @Test
    fun siElServidorSeCaeSeQuedaEnTwitchHastaElFinal() {
        elegir("7", huecos)
        assertEquals(twitch, AvodMovil.sinServidor("7", servidor)?.cargar)
        assertEquals(AvodMovil.Suena.TWITCH, suena())
        // Ya no se vuelve a la grabación, ni pasado el hueco.
        assertNull(cambio("7", 160_000, twitch))
        assertNull(cambio("7", 10_000, twitch))
    }

    @Test
    fun alRestaurarTrasCerrarLaAppNuestraListaHayQuePrepararlaOtraVez() {
        // Xtra guarda la lista cargada y la reutiliza al volver a abrir la app; lo nuestro solo vive en memoria, así que
        // tras cerrar la app no hay nada preparado para ese vídeo.
        assertTrue(AvodMovil.perdida("9", listOf(servidor)))
        assertTrue(AvodMovil.perdida("9", listOf(soloAudioServidor)))
        // Cerrada en un hueco, la lista cargada es la de Twitch, pero las calidades guardadas llevan nuestro «solo audio».
        assertTrue(AvodMovil.perdida("9", listOf(twitch, "https://twitch/720p.m3u8", soloAudioServidor)))
        // Lo de Twitch no depende de nosotros.
        assertFalse(AvodMovil.perdida("9", listOf(twitch, soloAudioTwitch)))
        assertFalse(AvodMovil.perdida("9", listOf(null)))
        // Preparado este vídeo, nuestra lista sirve; la de otro vídeo, no.
        elegir("9", huecos)
        assertFalse(AvodMovil.perdida("9", listOf(servidor)))
        assertTrue(AvodMovil.perdida("10", listOf(servidor)))
    }

    @Test
    fun sinServidorAlPrepararSoloSeAvisaSiSeSabeQueHabiaGrabacion() {
        val indice = listOf(Grabacion(canal = "c", carpeta = "f", inicio = 0.0, vodId = "11", enDirecto = false))
        assertTrue(AvodMovil.avisarSinServidor("11", restaurando = true, conocidas = null))
        assertTrue(AvodMovil.avisarSinServidor("11", restaurando = false, conocidas = indice))
        // Sin índice o sin este vídeo en él, puede que no tenga grabación: se calla y suena Twitch, como siempre.
        assertFalse(AvodMovil.avisarSinServidor("12", restaurando = false, conocidas = indice))
        assertFalse(AvodMovil.avisarSinServidor("11", restaurando = false, conocidas = null))
    }

    @Test
    fun siElServidorSeCaeEnElHuecoNoHayNadaQueCambiar() {
        elegir("8", huecos)
        cambio("8", 120_000)
        // Suena Twitch: el fallo no es del servidor y Xtra sigue como siempre.
        assertNull(AvodMovil.sinServidor("8", twitch))
    }

    @Test
    fun siElServidorSeCaeElSoloAudioDeLasCalidadesPasaAlDeTwitch() {
        // Lo vio la revisión del lote «Audio 11»: tras la caída, elegir «Solo audio» cargaba el de la grabación y el
        // reproductor se quedaba en «Error del reproductor».
        elegir("13", huecos)
        val calidades = listOf(
            VideoQuality(VideoQuality.AUTO_QUALITY),
            VideoQuality("720p60", 720, 60f, 3_000_000, null, "https://twitch/720p60/index-dvr.m3u8"),
            VideoQuality(VideoQuality.AUDIO_ONLY_QUALITY, url = soloAudioServidor),
        )
        val caida = AvodMovil.sinServidor("13", servidor)!!
        assertEquals(twitch, caida.cargar)
        assertEquals(twitch, caida.completa)
        val nuevas = AvodMovil.calidadesSinServidor(calidades, caida)!!
        assertEquals(soloAudioTwitch, nuevas.single { it.name == VideoQuality.AUDIO_ONLY_QUALITY }.url)
        // Las demás calidades no cambian.
        assertEquals(calidades.take(2), nuevas.take(2))
        assertNull(AvodMovil.calidadesSinServidor(null, caida))
    }

    @Test
    fun laSenalSoloDiceAudioCompletoSiSeRecuperanTodosLosTramos() {
        assertEquals("Audio completo", AvodMovil.textoSenal(AvodMovil.Suena.SERVIDOR, completo = true))
        // Suena el servidor pero algún tramo silenciado no tiene grabación: sin señal (como la portada de la tele).
        assertNull(AvodMovil.textoSenal(AvodMovil.Suena.SERVIDOR, completo = false))
        assertEquals("Audio de Twitch", AvodMovil.textoSenal(AvodMovil.Suena.TWITCH, completo = false))
        assertNull(AvodMovil.textoSenal(null, completo = true))
    }

    @Test
    fun siSeCaeSonandoSoloAudioSigueConElSoloAudioDeTwitch() {
        // También con el audio en segundo plano, que en Xtra es el «solo audio».
        elegir("14", huecos)
        val caida = AvodMovil.sinServidor("14", soloAudioServidor)!!
        assertEquals(soloAudioTwitch, caida.cargar)
        assertEquals(twitch, caida.completa)
    }
}
