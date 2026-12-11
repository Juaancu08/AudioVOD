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

    /** Seis toques seguidos de 10 s atrás: el primero salta ya y los otros cinco, juntos, en un solo salto al final. */
    @Test
    fun elMovilJuntaLosToquesSeguidos() {
        var reloj = 0L
        val pendientes = mutableListOf<Pair<Long, () -> Unit>>()
        val saltos = mutableListOf<Long>()
        val j = Saltos.Juntador({ reloj }) { ms, accion ->
            val p = (reloj + ms) to accion
            pendientes.add(p)
            ({ pendientes.remove(p) })
        }
        var posicion = 100_000L
        val aplicar = { destino: Long -> saltos.add(destino); posicion = destino }
        j.saltar(-10_000, posicion, aplicar = aplicar)
        for (i in 1..5) {
            reloj += 50
            j.saltar(-10_000, posicion, aplicar = aplicar)
        }
        assertEquals(listOf(90_000L), saltos)
        assertEquals(1, pendientes.size)
        reloj = pendientes[0].first
        pendientes.removeAt(0).second()
        assertEquals(listOf(90_000L, 40_000L), saltos)
        // Un toque suelto, más tarde, salta ya.
        reloj += 5_000
        j.saltar(10_000, posicion, aplicar = aplicar)
        assertEquals(50_000L, saltos.last())
    }

    @Test
    fun seEnsenaElDestinoYSePuedeAnular() {
        var reloj = 0L
        val pendientes = mutableListOf<() -> Unit>()
        val vistos = mutableListOf<Long>()
        val saltos = mutableListOf<Long>()
        val j = Saltos.Juntador({ reloj }) { _, accion -> pendientes.add(accion); ({ pendientes.remove(accion) }) }
        j.saltar(10_000, 0, alPedir = { vistos.add(it) }) { saltos.add(it) }
        reloj += 50
        j.saltar(10_000, 10_000, alPedir = { vistos.add(it) }) { saltos.add(it) }
        assertEquals(listOf(10_000L, 20_000L), vistos)
        // Un salto directo (o cambiar de vídeo) olvida el pendiente.
        j.anular()
        assertTrue(pendientes.isEmpty())
        assertEquals(listOf(10_000L), saltos)
    }

    /** Una sola forma de juntar pulsaciones: la tele, el móvil y su notificación, con el Juntador del motor. */
    @Test
    fun laTeleYElMovilJuntanIgual() {
        val carpeta = "src/main/java/com/github/andreyasadchy/xtra"
        val servicio = File("$carpeta/ui/player/ExoPlayerService.kt").readText()
        // Los botones de la notificación y de los auriculares saltan con el motor (sus toques seguidos también se juntan).
        assertTrue("la notificación no salta con el motor (saltoDelMotor)", servicio.contains("saltoDelMotor?.let"))
        assertTrue("el motor no recibe los saltos de la notificación", File("$carpeta/tv/MotorServicio.kt").readText().contains("saltoDelMotor ="))
        val motor = File("$carpeta/tv/Reproductor.kt").readText()
        assertTrue("el motor no usa Saltos.Juntador", motor.contains("Saltos.Juntador("))
        assertTrue("el motor junta a su manera (Saltos.espera)", !motor.contains("Saltos.espera("))
    }

    /**
     * Si el reproductor deja de guardar lo visto, cada salto atrás vuelve a bajar vídeo y audio (de 0,8 a 2,5 s). Hay
     * uno solo para la tele y el móvil, el del servicio de Xtra, y lo construye `MotorServicio.configurar`.
     */
    @Test
    fun elReproductorUnicoGuardaLoVisto() {
        val carpeta = "src/main/java/com/github/andreyasadchy/xtra"
        val motor = File("$carpeta/tv/MotorServicio.kt").readText()
        assertTrue("MotorServicio no guarda lo ya visto (setBackBuffer con Saltos.ATRAS_MS)", motor.contains("setBackBuffer(Saltos.ATRAS_MS"))
        val servicio = File("$carpeta/ui/player/ExoPlayerService.kt").readText()
        assertTrue("el servicio no construye su reproductor con MotorServicio.configurar", servicio.contains("MotorServicio.configurar("))
        val tele = File("$carpeta/tv/Reproductor.kt").readText()
        assertTrue("la tele vuelve a crear su propio reproductor en vez de usar el del servicio", !tele.contains("ExoPlayer.Builder("))
    }
}
