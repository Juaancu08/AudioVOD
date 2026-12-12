package com.github.andreyasadchy.xtra.tv

import androidx.media3.datasource.DataSource

/**
 * El audio del servidor en un VOD, lo mismo en la tele y en el móvil: el motor del reproductor único (`EstadoReproductor`)
 * lo prepara y decide aquí, en un solo sitio, qué suena en cada momento.
 *
 * [preparar] pide la grabación una vez por vídeo; en cada carga, [maestra] la mete como pista de audio en la lista de
 * Twitch recién analizada (así comparte reloj con el vídeo) y [contenido] es lo que sirve `FuenteAvod`. Una
 * [EleccionAudio] con sus [huecos] dice si en cada segundo suena ella o Twitch.
 */
class AudioServidor private constructor(
    val lista: ListaAudio,
    private val servidor: String,
    private val llave: FuenteAvod.Llave?,
) {
    val huecos: List<Tramo> get() = lista.huecos

    /**
     * La lista maestra de Twitch ([analisis], de esta carga) con nuestra pista; null si el VOD tiene discontinuidades y
     * no admite ese modo.
     */
    fun maestra(analisis: AnalisisVod): String? =
        if (analisis.discontinuidades) null
        else ListasHls.maestraConAudio(analisis.maestra, FuenteAvod.URI_AUDIO)

    /** Lo que sirve `FuenteAvod` con la [maestra] de esta carga: las listas en memoria, la marca de cada trozo y el permiso. */
    fun contenido(maestra: String): FuenteAvod.Contenido = FuenteAvod.Contenido(
        mapOf("maestra.m3u8" to maestra.toByteArray(), "audio.m3u8" to lista.texto.toByteArray()),
        servidor,
        lista.marcas,
        llave,
    )

    /**
     * Para el modo combinado (el VOD con discontinuidades): los trozos del servidor con el permiso del aparato, sobre
     * [http]. Sin marcas: ahí no hace falta la etiqueta.
     */
    fun fabricaTrozos(http: DataSource.Factory): FuenteAvod.Fabrica =
        FuenteAvod.Fabrica(http, emptyMap(), servidor, emptyMap(), llave)

    companion object {
        /**
         * Pide la grabación [grabacion] para un VOD que dura [duracionS]. Lanza una excepción si el servidor no responde;
         * null si no hay lista que hacer.
         */
        suspend fun preparar(repo: Repositorio, grabacion: Grabacion, duracionS: Double): AudioServidor? {
            val lista = repo.listaHls(grabacion, repo.info(grabacion), duracionS) ?: return null
            return AudioServidor(lista, repo.servidor, repo.llave())
        }
    }
}

/**
 * Qué audio suena en cada momento de un VOD con grabación, en la tele y en el móvil (sin Android: lo prueba
 * `EleccionAudioTest`). Suena la grabación salvo en sus huecos (con los márgenes de `ListasHls.enHueco`), si se ha
 * elegido el audio de Twitch o si el servidor se ha caído mientras sonaba: entonces Twitch hasta el final del vídeo.
 */
class EleccionAudio(private val huecos: List<Tramo>) {

    /** El servidor ha fallado mientras sonaba: ya solo suena Twitch en este vídeo. */
    var caido = false
        private set

    /** Si en [posMs] debe sonar la grabación; [quiere]: el usuario no ha elegido el audio de Twitch. */
    fun servidor(posMs: Long, quiere: Boolean = true): Boolean =
        quiere && !caido && !ListasHls.enHueco(huecos, posMs / 1000.0)

    /**
     * Al avanzar (o tras un salto) hasta [posMs]: si hay que cambiar de audio porque se entra o se sale de un hueco. Sin
     * huecos no se cambia nunca: lo que suena lo decidió la carga.
     */
    fun hayQueCambiar(posMs: Long, suenaServidor: Boolean, quiere: Boolean = true): Boolean =
        huecos.isNotEmpty() && servidor(posMs, quiere) != suenaServidor

    /**
     * El reproductor ha fallado. Si sonaba la grabación ([suenaServidor]), el fallo es del servidor: se apunta y se
     * devuelve true, para seguir con Twitch en el mismo punto. Si sonaba Twitch, el fallo no es nuestro: false.
     */
    fun caer(suenaServidor: Boolean): Boolean {
        if (!suenaServidor || caido) return false
        caido = true
        return true
    }

    companion object {
        /**
         * Si un fallo del reproductor es de algo pedido a tu servidor: alguna de las [direcciones] de la cadena del error
         * empieza por [servidor] o es una lista nuestra en memoria (`avod:`). Un fallo de Twitch o de la red, no.
         */
        fun delServidor(direcciones: List<String>, servidor: String): Boolean =
            direcciones.any { it.startsWith(FuenteAvod.ESQUEMA + ":") || (servidor.isNotEmpty() && it.startsWith(servidor)) }
    }
}
