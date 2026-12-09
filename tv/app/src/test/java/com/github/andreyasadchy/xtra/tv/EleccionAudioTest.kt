package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Qué audio suena en cada momento de un VOD con grabación (`EleccionAudio`), lo mismo en la tele y en el móvil: en un
 * hueco de la grabación, Twitch (con sus márgenes, `ListasHls.enHueco`); con el interruptor de audio en Twitch, Twitch;
 * y si el servidor se cae mientras suena, Twitch hasta el final del vídeo.
 */
class EleccionAudioTest {

    private val huecos = listOf(Tramo(100.0, 140.0))

    @Test
    fun enElHuecoSuenaTwitchYAlSalirVuelveLaGrabacion() {
        val e = EleccionAudio(huecos)
        assertTrue(e.servidor(90_000))
        // Un poco antes del hueco (3 s) ya toca Twitch, y hasta medio segundo después de acabar.
        assertFalse(e.servidor(97_500))
        assertFalse(e.servidor(140_200))
        assertTrue(e.servidor(140_600))
    }

    @Test
    fun soloHayQueCambiarSiLoQueSuenaNoEsLoQueToca() {
        val e = EleccionAudio(huecos)
        assertFalse(e.hayQueCambiar(90_000, suenaServidor = true))
        assertTrue(e.hayQueCambiar(120_000, suenaServidor = true))
        assertFalse(e.hayQueCambiar(120_000, suenaServidor = false))
        assertTrue(e.hayQueCambiar(150_000, suenaServidor = false))
    }

    @Test
    fun sinHuecosNoSeCambiaNuncaAlAvanzar() {
        val e = EleccionAudio(emptyList())
        assertFalse(e.hayQueCambiar(120_000, suenaServidor = true))
        // Aunque suene Twitch (lo eligió el usuario o se acaba de cargar así): eso no lo decide el avance.
        assertFalse(e.hayQueCambiar(120_000, suenaServidor = false, quiere = true))
    }

    @Test
    fun conElAudioDeTwitchElegidoNoSuenaLaGrabacion() {
        val e = EleccionAudio(huecos)
        assertFalse(e.servidor(10_000, quiere = false))
        assertFalse(e.hayQueCambiar(10_000, suenaServidor = false, quiere = false))
        assertFalse(e.hayQueCambiar(150_000, suenaServidor = false, quiere = false))
    }

    @Test
    fun siElServidorCaeMientrasSuenaSeQuedaTwitchHastaElFinal() {
        val e = EleccionAudio(huecos)
        assertTrue(e.caer(suenaServidor = true))
        assertTrue(e.caido)
        assertFalse(e.servidor(10_000))
        assertFalse(e.hayQueCambiar(10_000, suenaServidor = false))
        assertFalse(e.hayQueCambiar(160_000, suenaServidor = false))
        // Una segunda caída ya no cambia nada.
        assertFalse(e.caer(suenaServidor = false))
    }

    /**
     * Una sola forma (reproductor único): la tele y el móvil deciden los huecos con [EleccionAudio], no cada uno con
     * `ListasHls.enHueco`, y dónde empieza un VOD con `Repositorio.inicio`.
     */
    @Test
    fun laTeleYElMovilDecidenEnElMismoSitio() {
        val carpeta = "src/main/java/com/github/andreyasadchy/xtra"
        for (archivo in listOf("$carpeta/tv/Reproductor.kt", "$carpeta/tv/AvodMovil.kt")) {
            val codigo = java.io.File(archivo).readText()
            assertFalse("$archivo decide los huecos por su cuenta (ListasHls.enHueco)", codigo.contains("ListasHls.enHueco("))
            assertTrue("$archivo no usa EleccionAudio", codigo.contains("EleccionAudio"))
        }
        for (archivo in listOf("$carpeta/tv/Reproductor.kt", "$carpeta/ui/player/ExoPlayerService.kt")) {
            val codigo = java.io.File(archivo).readText()
            assertTrue("$archivo no decide dónde empieza con Repositorio.inicio", codigo.contains(".inicio("))
            assertFalse("$archivo decide dónde empieza por su cuenta (posicion)", codigo.contains(".posicion("))
        }
    }

    @Test
    fun siElFalloLlegaConTwitchSonandoNoEsDelServidor() {
        val e = EleccionAudio(huecos)
        assertFalse(e.caer(suenaServidor = false))
        assertFalse(e.caido)
        assertTrue(e.servidor(150_000))
    }
}
