package com.github.andreyasadchy.xtra.tv

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/**
 * Lo que decide el motor del reproductor (`EstadoReproductor`) al cargar, al avanzar y al fallar, lo mismo en la tele y
 * en el móvil. Sin Android: lo prueba `ReglasMotorTest`.
 */
object ReglasMotor {

    /**
     * Con menos de un minuto por delante, un vídeo cuenta como visto: se abre desde el principio, sale de «Seguir
     * viendo» y no se manda a Twitch (decidido por el usuario el 2026-12-12, pregunta 15). La única regla
     * de «cerca del final», en la tele y el móvil: la usan [salto] y `PosicionTwitch`.
     */
    const val CERCA_DEL_FINAL_MS = 60_000L

    /** Si a [posMs] le queda menos de [CERCA_DEL_FINAL_MS] para acabar; sin duración conocida, nunca. */
    fun cercaDelFinal(posMs: Long, duracionMs: Long?): Boolean =
        duracionMs != null && duracionMs > 0 && posMs > duracionMs - CERCA_DEL_FINAL_MS

    /**
     * Adónde saltar al cargar, en milisegundos; null, desde el principio. [recarga]: el mismo vídeo otra vez (un hueco
     * de la grabación, el interruptor del audio, un fallo), que sigue por donde iba aunque sea al final.
     */
    fun salto(inicio: Long, duracionMs: Long, recarga: Boolean): Long? = when {
        inicio <= 0 -> null
        recarga || !cercaDelFinal(inicio, duracionMs) -> inicio
        else -> null
    }

    /**
     * Si el avance puede cambiar de audio al entrar o salir de un hueco: con el vídeo puesto ([conVideo]: el reproductor
     * tiene algo cargado y no está parado), sin otra carga en marcha y sin un salto pendiente.
     */
    fun puedeCambiarAudio(conVideo: Boolean, cargando: Boolean, saltando: Boolean): Boolean =
        conVideo && !cargando && !saltando

    /** Lo más que se espera al índice del servidor para abrir un VOD: luego, con lo ya conocido. */
    const val ESPERA_INDICE_MS = 4_000L

    /**
     * La grabación del VOD [vodId], buscada por el motor al abrirlo, igual en la tele y en el móvil: la que ya se sabía
     * ([conocida], la del Inicio) o, si no, la del índice del servidor ([pedir], esperando como mucho [esperaMs]). Si el
     * índice no llega, la de lo ya conocido ([conocidas]); null si no hay.
     */
    suspend fun grabacion(
        vodId: String,
        conocida: Grabacion?,
        pedir: suspend () -> List<Grabacion>,
        conocidas: () -> List<Grabacion>?,
        esperaMs: Long = ESPERA_INDICE_MS,
    ): Grabacion? {
        if (conocida != null) return conocida
        val lista = try {
            withTimeout(esperaMs) { pedir() }
        } catch (e: TimeoutCancellationException) {
            conocidas()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            conocidas()
        }
        return lista?.firstOrNull { it.vodId == vodId }
    }

    /** Cuántas veces se vuelve a cargar tras un fallo que no es del servidor, antes de dar el vídeo por perdido. */
    const val REINTENTOS = 4

    /**
     * Cuánto esperar antes del reintento número [n] (desde 1): 2, 4, 8 y 16 s, medio minuto para que vuelva la red. En un
     * directo, nada: se vuelve a enganchar al vivo enseguida, como siempre.
     */
    fun esperaReintento(n: Int, enVivo: Boolean): Long = if (enVivo) 0L else 2_000L shl (n - 1).coerceIn(0, 10)

    /** Los reintentos vuelven a cero cuando el vídeo ha pasado 30 s más allá de donde falló ([posFallo]). */
    fun reintentosAlDia(posicion: Long, posFallo: Long): Boolean = posicion > posFallo + 30_000L

    /** Si una carga acaba sonando: lo pedido ([quiere]), salvo que ahora no se pueda ([puede], null si no se sabe). */
    fun sonarAlCargar(quiere: Boolean, puede: Boolean?): Boolean = quiere && puede != false

    /** Qué hace Play/Pausa (la pantalla, el mando, la ventana flotante). */
    enum class Pulsar {
        /** Mientras carga: cambia lo pedido, y la carga lo respeta al acabar (sin recargar ni empezar de cero). */
        CAMBIAR_PEDIDO,

        /** Con un error o parado desde fuera: otra vez por donde iba, sonando. */
        RECARGAR,

        /** Acabado: desde el principio. */
        DESDE_EL_PRINCIPIO,

        /** Lo normal: pausa o sigue. */
        ALTERNAR,
    }

    fun alPulsar(cargando: Boolean, conError: Boolean, parado: Boolean, acabado: Boolean): Pulsar = when {
        cargando -> Pulsar.CAMBIAR_PEDIDO
        conError || parado -> Pulsar.RECARGAR
        acabado -> Pulsar.DESDE_EL_PRINCIPIO
        else -> Pulsar.ALTERNAR
    }

    /** Qué hacer cuando el reproductor falla. */
    enum class Respuesta {
        /** El servidor ha fallado: se sigue con el audio de Twitch hasta el final, avisándolo. */
        A_TWITCH,

        /** Otro fallo (la red, Twitch, un directo que se queda atrás): se vuelve a cargar en el mismo punto. */
        RECARGAR,

        /** Ya se ha reintentado bastante: se enseña el error. */
        ERROR,
    }

    /**
     * El reproductor ha fallado: [delServidor], el fallo es de algo pedido a tu servidor ([EleccionAudio.delServidor]);
     * [suenaServidor], sonaba la grabación; [intentos], recargas seguidas sin que el vídeo pase del sitio del fallo.
     * Un fallo sin dirección con la grabación sonando (un trozo roto, el permiso) se reintenta y, si sigue, también
     * pasa a Twitch: así el vídeo sigue.
     */
    fun alFallar(delServidor: Boolean, suenaServidor: Boolean, caido: Boolean, intentos: Int): Respuesta = when {
        delServidor && suenaServidor && !caido -> Respuesta.A_TWITCH
        intentos < REINTENTOS -> Respuesta.RECARGAR
        suenaServidor && !caido -> Respuesta.A_TWITCH
        else -> Respuesta.ERROR
    }
}
