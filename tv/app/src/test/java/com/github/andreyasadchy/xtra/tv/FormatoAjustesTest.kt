package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cómo se enseñan y se guardan los números de los Ajustes del móvil, en la misma forma que los guardaba Xtra. */
class FormatoAjustesTest {

    private val enSegundos = CatalogoAjustes.Numero("x", "Carga", "15000", "segundos", escala = 1000, decimales = true)
    private val velocidad = CatalogoAjustes.Numero("x", "Velocidad", "", "×", decimales = true, vacio = "La que elija el reproductor")
    private val aLaVez = CatalogoAjustes.Numero("x", "A la vez", "2", "", entero = true, minimo = 1.0, maximo = 10.0)

    @Test
    fun losMilisegundosSeEnsenanEnSegundos() {
        assertEquals("15 segundos", FormatoAjustes.numero("15000", "segundos", 1000))
        assertEquals("2,5 segundos", FormatoAjustes.numero("2500", "segundos", 1000))
        assertEquals("1 minuto", FormatoAjustes.numero("1", "minutos"))
        assertEquals("15", FormatoAjustes.paraEscribir("15000", 1000))
    }

    @Test
    fun loEscritoSeGuardaComoXtra() {
        assertEquals("2500", (FormatoAjustes.leerNumero("2,5", enSegundos) as FormatoAjustes.Leido.Bien).guardar)
        assertEquals("0.97", (FormatoAjustes.leerNumero("0,97", velocidad) as FormatoAjustes.Leido.Bien).guardar)
        assertEquals("3", (FormatoAjustes.leerNumero("3", aLaVez) as FormatoAjustes.Leido.Bien).guardar)
    }

    @Test
    fun vacioSoloSiSePuede() {
        assertEquals("", (FormatoAjustes.leerNumero(" ", velocidad) as FormatoAjustes.Leido.Bien).guardar)
        assertEquals("La que elija el reproductor", FormatoAjustes.numero("", "×", vacio = "La que elija el reproductor"))
        assertTrue(FormatoAjustes.leerNumero("", aLaVez) is FormatoAjustes.Leido.Mal)
    }

    @Test
    fun fueraDeLimitesOConLetrasNoSeGuarda() {
        assertTrue(FormatoAjustes.leerNumero("11", aLaVez) is FormatoAjustes.Leido.Mal)
        assertTrue(FormatoAjustes.leerNumero("0", aLaVez) is FormatoAjustes.Leido.Mal)
        assertTrue(FormatoAjustes.leerNumero("1,5", aLaVez) is FormatoAjustes.Leido.Mal)
        assertTrue(FormatoAjustes.leerNumero("diez", enSegundos) is FormatoAjustes.Leido.Mal)
    }

    @Test
    fun lasVelocidades() {
        val deFabrica = "0.25\n0.5\n0.75\n1.0\n1.25\n1.5\n1.75\n2.0\n3.0\n4.0\n8.0"
        assertEquals("De 0,25× a 8× · 11 velocidades", FormatoAjustes.velocidades(deFabrica))
        assertEquals("0.5\n1.0\n1.5", FormatoAjustes.leerVelocidades("1,5\n0,5\n\n1"))
        assertNull(FormatoAjustes.leerVelocidades("1\nrápido"))
        assertNull(FormatoAjustes.leerVelocidades("0"))
    }
}
