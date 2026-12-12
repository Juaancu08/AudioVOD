package com.github.andreyasadchy.xtra.tv

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async

/**
 * El índice del servidor guardado unos minutos, sin Android: lo que hay dentro de [IndiceServidor]. Lo prueba
 * `GuardaIndiceTest`. [ahora], el reloj (en milisegundos); [alcance], donde van las peticiones, que siguen aunque quien
 * las esperaba se canse (el motor espera como mucho `ReglasMotor.ESPERA_INDICE_MS`).
 */
class GuardaIndice(private val alcance: CoroutineScope, private val ahora: () -> Long = System::currentTimeMillis) {

    private class Indice(val servidor: String, val hora: Long, val grabaciones: List<Grabacion>)
    private class Peticion(val servidor: String, val resultado: Deferred<List<Grabacion>>) {
        /** Alguien se cansó de esperarla (el motor, a los `ReglasMotor.ESPERA_INDICE_MS`): el servidor está colgado. */
        @Volatile
        var colgada = false
    }

    @Volatile
    private var indice: Indice? = null

    @Volatile
    private var pidiendo: Peticion? = null

    @Volatile
    private var fallo: Pair<String, Long>? = null

    /** Cuándo se guardó el índice de ahora; 0 si no hay. */
    val hora: Long get() = indice?.hora ?: 0L

    suspend fun grabaciones(servidor: String, nuevo: Boolean, pedir: suspend () -> List<Grabacion>): List<Grabacion> {
        val guardado = indice
        if (!nuevo && guardado != null && guardado.servidor == servidor && ahora() - guardado.hora < GUARDADO_MS) {
            return guardado.grabaciones
        }
        val caido = fallo
        if (!nuevo && caido != null && caido.first == servidor && ahora() - caido.second < CAIDO_MS) {
            throw IOException("El servidor no responde")
        }
        val enCurso = synchronized(this) {
            val antes = pidiendo?.takeIf { it.servidor == servidor && it.resultado.isActive && !nuevo }
            // Una petición que alguien ya se cansó de esperar (el servidor colgado): no se vuelve a esperar. Una que solo
            // es lenta (el Inicio la espera entera), sí.
            if (antes != null && antes.colgada) throw IOException("El servidor no responde")
            antes ?: Peticion(servidor, alcance.async { pedirYApuntar(servidor, pedir) }).also { pidiendo = it }
        }
        return try {
            enCurso.resultado.await()
        } catch (e: TimeoutCancellationException) {
            enCurso.colgada = true
            throw e
        }
    }

    /**
     * Pide el índice y apunta lo que pase, aunque quien lo pidió ya no espere: así un fallo que llega tarde también cuenta
     * para no volver a pedirlo en un minuto.
     */
    private suspend fun pedirYApuntar(servidor: String, pedir: suspend () -> List<Grabacion>): List<Grabacion> {
        val lista = try {
            pedir()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fallo = servidor to ahora()
            throw e
        }
        fallo = null
        indice = Indice(servidor, ahora(), lista)
        return lista
    }

    /** Las grabaciones ya conocidas de [servidor], sin pedir nada; null si no se han pedido aún. */
    fun conocidas(servidor: String): List<Grabacion>? = indice?.takeIf { it.servidor == servidor }?.grabaciones

    companion object {
        /** Lo pedido se reutiliza durante cinco minutos. */
        const val GUARDADO_MS = 5 * 60_000L

        /** Con el servidor caído, no se vuelve a pedir en un minuto (salvo con «nuevo»). */
        const val CAIDO_MS = 60_000L
    }
}
