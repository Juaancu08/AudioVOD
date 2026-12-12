package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Las miniaturas de la barra de la tele (R28): una rejilla rara de Twitch no cierra la app y cada instante va a su hoja. */
class VistaPreviaTest {

    private val hojas = listOf("a.jpg", "b.jpg", "c.jpg")

    @Test
    fun unaRejillaSinSentidoNoDaMiniaturas() {
        assertNull(VistaPrevia.de(10, 220, 124, 0, 5, 60, hojas))
        assertNull(VistaPrevia.de(10, 220, 124, 5, 5, 60, emptyList()))
        assertNull(VistaPrevia.de(0, 220, 124, 5, 5, 60, hojas))
        assertNull(VistaPrevia.de(10, 0, 124, 5, 5, 60, hojas))
        assertNotNull(VistaPrevia.de(10, 220, 124, 5, 5, 60, hojas))
    }

    @Test
    fun cadaInstanteEnSuHojaYSuCelda() {
        val v = VistaPrevia.de(10, 220, 124, 5, 5, 60, hojas)!!
        // 25 por hoja: el segundo 255 es la miniatura 25, la primera de la segunda hoja.
        assertEquals(1, v.hoja(255_000))
        assertEquals(0, v.celda(255_000))
        assertEquals(0, v.hoja(0))
        assertEquals(7, v.celda(70_000))
        // Más allá del final, la última que hay; la hoja nunca pasa de las que hay.
        assertEquals(2, v.hoja(10_000_000))
        assertEquals(9, v.celda(10_000_000))
    }
}
