package com.github.andreyasadchy.xtra.tv

import com.github.andreyasadchy.xtra.model.VideoQuality
import com.github.andreyasadchy.xtra.util.C
import kotlin.math.floor

/**
 * Lo que el reproductor hace según los Ajustes (decidido por el usuario, `docs/PLAN.md`, «Los ajustes del reproductor,
 * de verdad en la tele»): saltos, velocidades, calidad al empezar, 1440p, pausar solo, pantalla encendida, dónde te
 * quedaste, carga del vídeo, directos y chat. Se lee al abrir un vídeo, en el motor (`EstadoReproductor`), no en la
 * pantalla: así lo reutiliza el reproductor único del móvil.
 *
 * Los valores de fábrica salen de [CatalogoAjustes] (una sola lista de ajustes) y se leen como los guarda Xtra. Sin nada
 * de Android: la prueba (`AjustesReproductorTest`) lo lee en el PC. Lo que en la tele no se puede conectar bien no sale
 * en sus Ajustes (`Requisito.MOVIL` en el catálogo): tapar los anuncios, el ancho del chat con el móvil tumbado y
 * seguir en el chat con la app en segundo plano.
 */
class AjustesReproductor private constructor(private val valores: Map<String, Any?>) {

    /** Cuánto vídeo carga por adelantado, en ms, ya arreglado para que el reproductor lo acepte. */
    data class Carga(val minimoMs: Int, val maximoMs: Int, val empezarMs: Int, val trasParonMs: Int)

    /** Cómo sigue los directos: cuánto ir por detrás y entre qué velocidades corregir (null: lo que elija él). */
    data class Directo(val retrasoMs: Long?, val velocidadMinima: Float?, val velocidadMaxima: Float?)

    private fun texto(clave: String): String = valores[clave]?.toString() ?: deFabrica(clave)
    private fun si(clave: String): Boolean = valores[clave] as? Boolean ?: deFabrica(clave).toBoolean()

    /** Un número guardado que tiene que ser mayor que 0; si no lo es, el de fábrica. */
    private fun positivo(clave: String): Double = numero(clave, minimo = 0.0, conCero = false)

    /** Un número guardado de al menos [minimo] (y 0 si [conCero]); si no lo es, el de fábrica. */
    private fun numero(clave: String, minimo: Double, conCero: Boolean): Double =
        texto(clave).trim().toDoubleOrNull()?.takeIf { it > minimo || (conCero && it == 0.0) } ?: deFabrica(clave).toDouble()

    // ----- Saltos y velocidad -----

    val retrocederMs: Long = (positivo(C.PLAYER_REWIND) * 1000).toLong()
    val avanzarMs: Long = (positivo(C.PLAYER_FORWARD) * 1000).toLong()

    /** Las velocidades que se ofrecen, de menor a mayor. */
    val velocidades: List<Float> = velocidadesDe(texto(C.PLAYER_SPEED_LIST)) ?: velocidadesDe(deFabrica(C.PLAYER_SPEED_LIST))!!

    // ----- Calidad -----

    private val calidadAlEmpezar: String = texto(C.PLAYER_DEFAULT_QUALITY)

    /** Con «La última que usaste», la que se elija en el reproductor se guarda para la próxima vez. */
    val guardaLaCalidad: Boolean = calidadAlEmpezar == LA_ULTIMA

    /**
     * La calidad con la que empezar, de [calidades] (alto y fps, de más a menos, como las ordena el reproductor): su
     * posición en la lista, o null para la automática. Como Xtra: la que pide o, si no está, la siguiente por debajo.
     */
    fun calidadInicial(calidades: List<Pair<Int, Float>>): Int? {
        if (calidades.isEmpty()) return null
        val pedida = if (guardaLaCalidad) valores[C.PLAYER_QUALITY]?.toString() ?: VideoQuality.AUTO_QUALITY else calidadAlEmpezar
        val nombre = pedida.substringBefore(" ")
        if (nombre == ORIGINAL) return 0
        val partes = Regex("""^(\d+)p?(\d*)""").find(nombre) ?: return null
        val alto = partes.groupValues[1].toInt()
        val fps = partes.groupValues[2].toIntOrNull() ?: 30
        val i = calidades.indexOfFirst { (a, f) -> (a == alto && fps >= floor(f)) || alto > a }
        return if (i >= 0) i else calidades.lastIndex
    }

    /** Lo que se guarda al elegir la calidad [nombre] en el reproductor (null: la automática); null si no se guarda. */
    fun calidadQueGuardar(nombre: String?): String? = if (guardaLaCalidad) nombre ?: VideoQuality.AUTO_QUALITY else null

    // ----- 1440p -----

    /** Los formatos que se piden a Twitch: con HEVC y AV1, Twitch da el 1440p. */
    val codecs: String = valores[C.TOKEN_SUPPORTED_CODECS]?.toString() ?: CODECS_CON_1440

    /** «1440p cuando lo haya». */
    val con1440: Boolean = codecs != SOLO_H264

    // ----- Pausar solo y pantalla -----

    val pausarConOtraApp: Boolean = si(C.PLAYER_AUDIO_FOCUS)
    val pausarSinAuriculares: Boolean = si(C.PLAYER_HANDLE_AUDIO_BECOMING_NOISY)
    val pantallaEnPausa: Boolean = si(C.PLAYER_KEEP_SCREEN_ON_WHEN_PAUSED)

    /** Si la pantalla se queda encendida: con el vídeo en marcha o cargando, y en pausa si se ha pedido. */
    fun pantallaEncendida(reproduciendo: Boolean, cargando: Boolean) = reproduciendo || cargando || pantallaEnPausa

    // ----- Al salir de la app (móvil) -----

    /**
     * Si el vídeo sigue sonando cuando el reproductor del móvil deja de verse: al salir de la app o con la pantalla
     * apagada; desde la ventana flotante, al cerrarla o con la pantalla apagada. Si no, se pausa. Como Xtra.
     */
    fun sigueSonando(enVentana: Boolean, pantallaEncendida: Boolean): Boolean = when {
        !enVentana && pantallaEncendida -> si(C.PLAYER_BACKGROUND_AUDIO)
        !enVentana -> si(C.PLAYER_BACKGROUND_AUDIO_LOCKED)
        pantallaEncendida -> si(C.PLAYER_BACKGROUND_AUDIO_PIP_CLOSED)
        else -> si(C.PLAYER_BACKGROUND_AUDIO_PIP_LOCKED)
    }

    /** «No pintar la imagen»: sonando fuera de la app, sin dibujar el vídeo (gasta menos). */
    val sinImagenFuera: Boolean = si(C.PLAYER_DISABLE_BACKGROUND_VIDEO)

    // ----- Dónde te quedaste -----

    /** Si no, cada vídeo empieza por el principio y no se guarda por dónde vas (ni en el aparato ni en Twitch). */
    val recordarPosicion: Boolean = si(C.PLAYER_USE_VIDEO_POSITIONS)

    // ----- Carga del vídeo -----

    val carga: Carga = run {
        // Para empezar y tras un parón admiten 0 (empezar ya), como en Xtra.
        fun ms(clave: String, conCero: Boolean = false) = numero(clave, 0.0, conCero).toInt()
        val minimo = ms(C.PLAYER_BUFFER_MIN)
        Carga(
            minimo, maxOf(ms(C.PLAYER_BUFFER_MAX), minimo),
            minOf(ms(C.PLAYER_BUFFER_PLAYBACK, conCero = true), minimo), minOf(ms(C.PLAYER_BUFFER_REBUFFER, conCero = true), minimo),
        )
    }

    val directo: Directo = Directo(
        texto(C.PLAYER_LIVE_TARGET_OFFSET).trim().toDoubleOrNull()?.takeIf { it >= 0 }?.toLong(),
        texto(C.PLAYER_LIVE_MIN_SPEED).trim().toFloatOrNull()?.takeIf { it > 0 },
        texto(C.PLAYER_LIVE_MAX_SPEED).trim().toFloatOrNull()?.takeIf { it > 0 },
    )

    // ----- Chat -----

    /** «Quitar el chat»: sin chat ni su botón. */
    val conChat: Boolean = !si(C.CHAT_DISABLE)

    companion object {
        /** De las preferencias de la app (`prefs().all`) o, en la prueba, de un mapa. */
        fun de(valores: Map<String, Any?>) = AjustesReproductor(valores)

        /** El valor de fábrica de una fila del catálogo, como lo guarda Xtra. */
        fun deFabrica(clave: String): String =
            CatalogoAjustes.todas.first { it.clave == clave }.deFabrica ?: error("«$clave» no tiene valor de fábrica")

        /** Los de Xtra: con HEVC y AV1 (1440p) o solo H.264. */
        const val CODECS_CON_1440 = "av1,h265,h264"
        const val SOLO_H264 = "h264"

        private const val LA_ULTIMA = "saved"

        /** «La original»: así la guarda el catálogo (y la lee Xtra en `BasePlaybackService`). */
        private const val ORIGINAL = "Source"

        /** Las calidades de «Calidad al empezar» que en la tele no se ofrecen: su reproductor siempre enseña el vídeo. */
        val SOLO_MOVIL = setOf(VideoQuality.AUDIO_ONLY_QUALITY, VideoQuality.CHAT_ONLY_QUALITY)

        /** «1,25×», como en Ajustes. */
        fun nombreVelocidad(v: Float): String = FormatoAjustes.numero(v.toBigDecimal().toPlainString(), "×")

        private fun velocidadesDe(guardado: String): List<Float>? =
            guardado.lines().mapNotNull { it.trim().toFloatOrNull()?.takeIf { v -> v > 0 } }.distinct().sorted()
                .takeIf { it.isNotEmpty() }
    }
}
