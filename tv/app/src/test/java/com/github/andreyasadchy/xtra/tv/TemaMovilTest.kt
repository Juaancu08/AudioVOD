package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La regla del tema (objetivo «Móvil nuevo», 14): «Automático» sigue al móvil, «Claro» y «Oscuro» mandan, la tele va
 * siempre en oscuro y lo que no se ha elegido nunca (o un valor raro) es «Automático». La misma regla vale para
 * nuestras pantallas y para las de Xtra (`TemaMovil.temaXtra`).
 */
class TemaMovilTest {

    @Test
    fun automaticoSigueAlMovil() {
        assertTrue(TemaMovil.oscuro(TemaMovil.AUTOMATICO, sistemaOscuro = true, tele = false))
        assertFalse(TemaMovil.oscuro(TemaMovil.AUTOMATICO, sistemaOscuro = false, tele = false))
    }

    @Test
    fun claroYOscuroMandanSobreElMovil() {
        assertFalse(TemaMovil.oscuro(TemaMovil.CLARO, sistemaOscuro = true, tele = false))
        assertTrue(TemaMovil.oscuro(TemaMovil.OSCURO, sistemaOscuro = false, tele = false))
    }

    @Test
    fun sinElegirEsAutomatico() {
        assertFalse(TemaMovil.oscuro(null, sistemaOscuro = false, tele = false))
        assertTrue(TemaMovil.oscuro(null, sistemaOscuro = true, tele = false))
        assertFalse(TemaMovil.oscuro("cualquier cosa", sistemaOscuro = false, tele = false))
    }

    @Test
    fun laTeleVaSiempreEnOscuro() {
        listOf(null, TemaMovil.AUTOMATICO, TemaMovil.CLARO, TemaMovil.OSCURO).forEach { elegido ->
            listOf(true, false).forEach { sistema ->
                assertTrue("$elegido con el sistema ${if (sistema) "oscuro" else "claro"}", TemaMovil.oscuro(elegido, sistema, tele = true))
            }
        }
    }

    /** Xtra solo recibe su «Oscuro» (0) o su «Claro» (2): nunca los colores del fondo de pantalla, AMOLED ni azul. */
    @Test
    fun aXtraLePasaSuOscuroOSuClaro() {
        assertEquals("0", TemaMovil.temaXtra(oscuro = true))
        assertEquals("2", TemaMovil.temaXtra(oscuro = false))
    }

    @Test
    fun laFilaTemaEstaEnAspectoConAutomaticoDeFabrica() {
        val bloque = CatalogoAjustes.PRINCIPAL.bloques.single { it.titulo == "Aspecto" }
        val fila = bloque.filas.single() as CatalogoAjustes.Eleccion
        assertEquals(TemaMovil.CLAVE, fila.clave)
        assertEquals(TemaMovil.AUTOMATICO, fila.valor)
        assertEquals(listOf("Automático", "Claro", "Oscuro"), fila.opciones.map { it.second })
        assertEquals(CatalogoAjustes.Requisito.MOVIL, fila.requisito)
    }
}
