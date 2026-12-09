package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Los saltos con las flechas (tele y móvil): la primera pulsación salta ya, las seguidas se juntan, y los dos
 * reproductores guardan lo último visto para volver atrás sin bajarlo otra vez.
 */
class SaltosTest {

    @Test
    fun laPrimeraPulsacionSaltaSinEsperar() {
        assertEquals(0L, Saltos.espera(10_000, null))
        assertEquals(0L, Saltos.espera(10_000, 10_000 - Saltos.JUNTAR_MS))
        assertEquals(0L, Saltos.espera(10_000, 2_000))
    }

    @Test
    fun lasPulsacionesSeguidasSeJuntan() {
        assertEquals(Saltos.JUNTAR_MS, Saltos.espera(10_000, 9_900))
        assertEquals(Saltos.JUNTAR_MS, Saltos.espera(10_000, 10_000))
    }

    @Test
    fun seGuardaLoVistoParaDosPulsacionesAtras() {
        assertTrue(Saltos.ATRAS_MS >= 20_000)
    }

    /** Si un reproductor deja de guardar lo visto, cada salto atrás vuelve a bajar vídeo y audio (de 0,8 a 2,5 s). */
    @Test
    fun losDosReproductoresGuardanLoVisto() {
        val carpeta = "src/main/java/com/github/andreyasadchy/xtra"
        for (archivo in listOf("$carpeta/tv/Reproductor.kt", "$carpeta/ui/player/ExoPlayerService.kt")) {
            val codigo = File(archivo).readText()
            assertTrue("$archivo no guarda lo ya visto (setBackBuffer con Saltos.ATRAS_MS)", codigo.contains("setBackBuffer(") && codigo.contains("Saltos.ATRAS_MS"))
        }
    }
}
