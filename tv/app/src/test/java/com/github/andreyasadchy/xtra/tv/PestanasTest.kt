package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Las pestañas de «Listas y pantallas» (objetivo «Móvil nuevo», 10): se leen y se guardan igual que Xtra
 * («clave:inicio:visible», separadas por comas), para que su motor las siga entendiendo.
 */
class PestanasTest {

    private val canal = Pestanas.CANAL // «4:0:1,0:0:1,1:1:1,2:0:1,3:0:1»

    @Test
    fun sinNadaGuardadoSalenLasDeFabrica() {
        val l = Pestanas.leer(null, canal)
        assertEquals(listOf("4", "0", "1", "2", "3"), l.map { it.clave })
        assertEquals("1", l.single { it.inicio }.clave)
        assertTrue(l.all { it.visible })
    }

    @Test
    fun loGuardadoSeRespetaYLoQueFaltaSeAnadeEnSuSitio() {
        // Como Xtra: lo que no conoce se quita y lo que falta entra en el puesto que tiene en las de fábrica.
        val l = Pestanas.leer("2:0:0,1:1:1,9:0:1", canal)
        assertEquals(listOf("4", "0", "2", "1", "3"), l.map { it.clave })
        assertEquals(false, l.single { it.clave == "2" }.visible)
    }

    @Test
    fun seGuardaComoXtra() {
        val l = Pestanas.leer(null, canal)
        assertEquals(canal.definicion, Pestanas.guardar(l))
    }

    @Test
    fun subirYBajar() {
        val l = Pestanas.leer(null, canal)
        assertEquals(listOf("0", "4", "1", "2", "3"), Pestanas.mover(l, 1, -1).map { it.clave })
        assertEquals(listOf("4", "0", "1", "2", "3"), Pestanas.mover(l, 0, -1).map { it.clave }) // la primera no sube
        assertEquals(listOf("4", "0", "1", "2", "3"), Pestanas.mover(l, 4, 1).map { it.clave }) // la última no baja
    }

    @Test
    fun soloUnaEsLaDeInicio() {
        val l = Pestanas.deInicio(Pestanas.leer(null, canal), "3")
        assertEquals(listOf("3"), l.filter { it.inicio }.map { it.clave })
    }

    @Test
    fun cadaListaTieneSusNombres() {
        Pestanas.TODAS.forEach { lista ->
            lista.definicion.split(',').forEach { p ->
                val clave = p.substringBefore(':')
                assertTrue("${lista.titulo}: falta el nombre de $clave", lista.nombres.containsKey(clave))
            }
        }
    }

    @Test
    fun laBarraDeAbajoEsSiguiendoExplorarYGuardadoSinPopular() {
        val n = Pestanas.NAVEGACION
        assertEquals(listOf("Siguiendo", "Explorar", "Guardado"), Pestanas.leer(null, n).map { it.nombre })
        // Lo que guardó Xtra (con «Popular» y otro orden) se respeta, sin «Popular».
        val guardado = Pestanas.leer("0:0:1,1:1:1,3:0:0,2:0:1", n)
        assertEquals(listOf("0", "3", "2"), guardado.map { it.clave })
        assertEquals(listOf(true, false, true), guardado.map { it.visible })
        assertEquals("0:0:1,3:0:0,2:0:1", Pestanas.guardar(guardado))
    }
}
