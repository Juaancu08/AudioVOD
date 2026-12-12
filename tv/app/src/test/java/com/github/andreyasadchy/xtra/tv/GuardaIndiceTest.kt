package com.github.andreyasadchy.xtra.tv

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

/** El índice del servidor guardado unos minutos (`GuardaIndice`, lo que hay dentro de `IndiceServidor`). */
class GuardaIndiceTest {

    private val g = Grabacion("canal", "2026-12-01", 0.0, "123", enDirecto = false)
    private var ahora = 1_000_000L
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun guarda() = GuardaIndice(alcance) { ahora }

    @Test
    fun loPedidoHaceMenosDeCincoMinutosSeReutiliza() = runBlocking {
        val guarda = guarda()
        var veces = 0
        guarda.grabaciones("s", nuevo = false) { veces++; listOf(g) }
        ahora += 4 * 60_000
        guarda.grabaciones("s", nuevo = false) { veces++; listOf(g) }
        assertEquals(1, veces)
        ahora += 2 * 60_000
        guarda.grabaciones("s", nuevo = false) { veces++; listOf(g) }
        assertEquals(2, veces)
        assertEquals(listOf(g), guarda.conocidas("s"))
        assertNull("con otro servidor no vale", guarda.conocidas("otro"))
    }

    @Test
    fun conElServidorCaidoNoSeVuelveAPedirEnUnMinuto() = runBlocking {
        val guarda = guarda()
        var veces = 0
        try {
            guarda.grabaciones("s", nuevo = false) { veces++; throw IOException("no responde") }
            fail()
        } catch (e: IOException) {}
        try {
            guarda.grabaciones("s", nuevo = false) { veces++; listOf(g) }
            fail()
        } catch (e: IOException) {}
        assertEquals(1, veces)
        // Con «nuevo» (el Inicio, al recargar) sí.
        assertEquals(listOf(g), guarda.grabaciones("s", nuevo = true) { veces++; listOf(g) })
    }

    /**
     * Lo que vio la revisión del lote 1 de Audio: el motor deja de esperar a los 4 s y la petición sigue; si luego falla,
     * se apunta igual, y el siguiente VOD no vuelve a esperar.
     */
    @Test
    fun unFalloQueLlegaCuandoYaNadieEsperaSeApuntaIgual() = runBlocking {
        val guarda = guarda()
        val respuesta = CompletableDeferred<List<Grabacion>>()
        try {
            withTimeout(50) { guarda.grabaciones("s", nuevo = false) { respuesta.await() } }
            fail()
        } catch (e: TimeoutCancellationException) {}
        respuesta.completeExceptionally(IOException("se acabó el tiempo de la conexión"))
        repeat(20) { yield(); Thread.sleep(5) }
        var veces = 0
        try {
            guarda.grabaciones("s", nuevo = false) { veces++; listOf(g) }
            fail("se volvió a pedir con el fallo recién apuntado")
        } catch (e: IOException) {}
        assertEquals(0, veces)
    }

    /** Con el servidor colgado (sin responder ni fallar), el segundo VOD no espera otros 4 s a la misma petición. */
    @Test
    fun unaPeticionQueYaTardaDemasiadoNoSeVuelveAEsperar() = runBlocking {
        val guarda = guarda()
        val colgada = CompletableDeferred<List<Grabacion>>()
        try {
            withTimeout(50) { guarda.grabaciones("s", nuevo = false) { colgada.await() } }
            fail()
        } catch (e: TimeoutCancellationException) {}
        try {
            // Si vuelve a esperar a la petición colgada, se acaba el tiempo y falla.
            withTimeout(1_000) { guarda.grabaciones("s", nuevo = false) { colgada.await() } }
            fail()
        } catch (e: TimeoutCancellationException) {
            fail("volvió a esperar a la petición colgada")
        } catch (e: IOException) {}
        colgada.complete(listOf(g))
        Unit
    }

    /**
     * Lo que vio la revisión del lote: un servidor lento pero sano (el Inicio pide el índice y tarda más de 4 s) no deja
     * al primer VOD sin grabación; solo se deja de esperar una petición que alguien ya dio por colgada.
     */
    @Test
    fun unaPeticionLentaQueNadieHaDadoPorColgadaSeEspera() = runBlocking {
        val guarda = guarda()
        val lenta = CompletableDeferred<List<Grabacion>>()
        val inicio = alcance.async { guarda.grabaciones("s", nuevo = true) { lenta.await() } }
        repeat(20) { yield(); Thread.sleep(5) }
        ahora += 2 * ReglasMotor.ESPERA_INDICE_MS
        val motor = alcance.async { guarda.grabaciones("s", nuevo = false) { throw AssertionError("no se pide otra") } }
        repeat(20) { yield(); Thread.sleep(5) }
        lenta.complete(listOf(g))
        assertEquals(listOf(g), motor.await())
        assertEquals(listOf(g), inicio.await())
    }

    @Test
    fun variasALaVezHacenUnaSolaPeticion() = runBlocking {
        val guarda = guarda()
        var veces = 0
        val respuesta = CompletableDeferred<List<Grabacion>>()
        val a = alcance.async { guarda.grabaciones("s", false) { veces++; respuesta.await() } }
        val b = alcance.async { guarda.grabaciones("s", false) { veces++; respuesta.await() } }
        repeat(20) { yield(); Thread.sleep(5) }
        respuesta.complete(listOf(g))
        assertEquals(listOf(g), a.await())
        assertEquals(listOf(g), b.await())
        assertEquals(1, veces)
    }
}
