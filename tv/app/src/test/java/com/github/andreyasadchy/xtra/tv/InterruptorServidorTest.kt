package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * El interruptor «Audio de mi servidor» de los Ajustes del móvil: apagado, la app no usa el servidor (todo suena con
 * Twitch), pero la dirección se queda guardada para volver a encenderlo sin escribirla.
 */
class InterruptorServidorTest {

    private val direccion = "https://ejemplo.duckdns.org/clave"

    @Test
    fun encendidoUsaLaDireccionGuardada() {
        assertEquals(direccion, Repositorio.servidorEnUso(direccion, activo = true))
    }

    @Test
    fun apagadoNoUsaNingunServidor() {
        assertEquals("", Repositorio.servidorEnUso(direccion, activo = false))
    }

    @Test
    fun sinDireccionNoHayServidorAunqueEsteEncendido() {
        assertEquals("", Repositorio.servidorEnUso("", activo = true))
    }
}
