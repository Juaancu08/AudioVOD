package com.github.andreyasadchy.xtra.tv

import android.util.Base64

/*
 * Los datos con los que trabaja la app, sin Android salvo `ListaAudio`: grabaciones del servidor, vídeos, directos,
 * canales, juegos, clips, tramos silenciados y lo que se saca de las listas de Twitch. Los piden `Repositorio` y el motor.
 */

/** Una grabación de audio guardada en el servidor de AudioVOD. */
data class Grabacion(
    val canal: String,
    val carpeta: String,
    val inicio: Double,
    val vodId: String?,
    val enDirecto: Boolean,
)

data class Trozo(val nombre: String, val marca: Double, val tramas: Int)

data class InfoGrabacion(val ancla: Double, val dt: Double, val trozos: List<Trozo>)

/** Intervalo de tiempo del VOD, en segundos. */
data class Tramo(val inicio: Double, val fin: Double) {
    val duracion get() = fin - inicio
}

/** Lista HLS generada para el audio de una grabación, alineada con el tiempo del VOD. */
class ListaAudio(val texto: String, val huecos: List<Tramo>, val marcas: Map<String, Double>) {
    /** La misma lista como dirección «data:», para cargarla como fuente independiente. */
    val uriDatos: String
        get() = "data:application/vnd.apple.mpegurl;base64," + Base64.encodeToString(texto.toByteArray(), Base64.NO_WRAP)
}

/** Lo que se saca de las listas de Twitch de un VOD antes de reproducirlo. */
class AnalisisVod(
    val maestra: String,
    val tramos: List<Tramo>,
    val discontinuidades: Boolean,
    /** Calidades que existen pero que Twitch no nos da, con el motivo. */
    val negadas: List<Negada> = emptyList(),
    /** El permiso de reproducción que ha dado Twitch va a nombre de un usuario (hay sesión válida). */
    val conSesion: Boolean = false,
    /** Duración total del VOD según la lista, en segundos. */
    val duracion: Double = 0.0,
)

/** Calidad que existe pero no se puede elegir, con el motivo en claro. */
data class Negada(val nombre: String, val motivo: String)

data class Video(
    val id: String,
    val titulo: String,
    val canalLogin: String,
    val canalNombre: String,
    val canalLogo: String?,
    val duracion: Int,
    val miniatura: String?,
    val creado: String?,
    val juego: String?,
    val canalId: String? = null,
)

/** Hojas de miniaturas que Twitch genera para un VOD: una imagen cada [intervalo] segundos, en rejilla. */
class VistaPrevia private constructor(
    val intervalo: Int,
    val ancho: Int,
    val alto: Int,
    val columnas: Int,
    val filas: Int,
    val total: Int,
    val hojas: List<String>,
) {
    private val porHoja get() = columnas * filas

    /** La miniatura del instante [posMs], entre las que hay. */
    private fun indice(posMs: Long) =
        (posMs / 1000 / intervalo).coerceIn(0L, (minOf(total, porHoja * hojas.size) - 1).toLong()).toInt()

    /** En qué hoja está la miniatura de [posMs]. */
    fun hoja(posMs: Long) = indice(posMs) / porHoja

    /** Su sitio dentro de la hoja (de izquierda a derecha y de arriba abajo). */
    fun celda(posMs: Long) = indice(posMs) % porHoja

    companion object {
        /** Null si Twitch da una rejilla sin sentido (algo en 0 o sin hojas): sin miniaturas, en vez de dividir por cero (R28). */
        fun de(intervalo: Int, ancho: Int, alto: Int, columnas: Int, filas: Int, total: Int, hojas: List<String>): VistaPrevia? =
            if (listOf(intervalo, ancho, alto, columnas, filas, total).any { it <= 0 } || hojas.isEmpty()) null
            else VistaPrevia(intervalo, ancho, alto, columnas, filas, total, hojas)
    }
}

data class Canal(val login: String, val nombre: String, val logo: String?, val ultimoDirecto: String?, val enDirecto: Boolean = false)

/** Un directo en vivo. */
data class Directo(
    val id: String?,
    val canalLogin: String,
    val canalNombre: String,
    val canalLogo: String?,
    val canalId: String?,
    val titulo: String,
    val juego: String?,
    val miniatura: String?,
    val espectadores: Int,
    val inicio: String?,
)

data class Juego(val id: String, val nombre: String, val caratula: String?, val espectadores: Int)

data class Clip(
    val slug: String,
    val titulo: String,
    val canalNombre: String,
    val miniatura: String?,
    val duracion: Int,
    val vistas: Int,
    val juego: String?,
    val creado: String?,
    /** El usuario del canal, para abrirlo en el reproductor del móvil con su chat; null si no se sabe. */
    val canalLogin: String? = null,
)

data class Reciente(val video: Video, val posicion: Long, val visto: Long)

/**
 * Grabación del servidor junto con lo que Twitch sabe de su VOD. [huecos], los de su lista de audio (como en el
 * reproductor), solo se piden para la portada del Inicio (`DatosInicio.cargarHuecos`): null hasta entonces.
 */
data class Elemento(val grabacion: Grabacion, val video: Video?, val tramos: List<Tramo>?, val huecos: Huecos? = null)

/** Los huecos de una grabación en su VOD; [lista] null si no se puede colocar en él (`CaraReproductor.tramos`). */
data class Huecos(val lista: List<Tramo>?)
