package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * En el móvil, con una grabación con un hueco: en el hueco suena Twitch y al acabar vuelve la grabación, como en la tele.
 * Al avanzar, [AvodMovil.alAvanzar] dice a qué lista hay que cambiar (o null si a ninguna), también en «solo audio».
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
        assertEquals(twitch, AvodMovil.sinServidor("7"))
        assertEquals(AvodMovil.Suena.TWITCH, suena())
        // Ya no se vuelve a la grabación, ni pasado el hueco.
        assertNull(cambio("7", 160_000, twitch))
        assertNull(cambio("7", 10_000, twitch))
    }

    @Test
    fun siElServidorSeCaeEnElHuecoNoHayNadaQueCambiar() {
        elegir("8", huecos)
        cambio("8", 120_000)
        // Suena Twitch: el fallo no es del servidor y Xtra sigue como siempre.
        assertNull(AvodMovil.sinServidor("8"))
    }
}
