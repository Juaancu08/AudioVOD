package com.github.andreyasadchy.xtra.tv

/**
 * Lo que enseña el Inicio, el mismo en la tele (`Pantallas.kt`, lámina `TeleInicio`) y en el móvil (`InicioMovil.kt`,
 * lámina `MovilInicio`): qué vídeo va en la portada, qué se dice de lo recuperado, cuándo se avisa de que el servidor
 * no responde, cuándo sale la fila de grabaciones y qué aviso va en lugar de la portada. Sin Android: lo prueba
 * `ReglasInicioTest`. Los datos, en `DatosInicio`.
 */
object ReglasInicio {

    /** El vídeo de la portada, por dónde ibas ([posicion], en ms) y su grabación si la tiene ([elemento]). */
    class Portada(val video: Video, val posicion: Long, val seguir: Boolean, val elemento: Elemento?) {
        /** «SEGUIR VIENDO» si es lo último que viste; si no, la última grabación. */
        val etiqueta get() = if (seguir) "SEGUIR VIENDO" else "ÚLTIMA GRABACIÓN"

        /** Con posición, «Continuar» y «Desde el principio»; sin ella, «Reproducir». */
        val continuar get() = posicion > 0

        /** «1:12:40 de 3:38:07»; sin posición, la duración. */
        val tiempo: String
            get() = if (continuar && video.duracion > 0) "${reloj(posicion / 1000)} de ${reloj(video.duracion.toLong())}"
            else reloj(video.duracion.toLong())

        /** Lo visto, de 0 a 1; null sin posición. */
        val progreso: Float? get() = if (continuar && video.duracion > 0) posicion / 1000f / video.duracion else null
    }

    /** Lo último que viste (en este aparato o en tu cuenta de Twitch) y, si no, la última grabación con su vídeo. */
    fun portada(recientes: List<Reciente>, elementos: List<Elemento>): Portada? {
        val reciente = recientes.firstOrNull()
        val video = reciente?.video ?: elementos.firstOrNull { it.video != null }?.video ?: return null
        return Portada(video, reciente?.posicion ?: 0L, reciente != null, elementos.firstOrNull { it.grabacion.vodId == video.id })
    }

    /** Lo recuperado de la portada: la insignia «Audio completo» ([completo]) y su línea. */
    class Recuperado(val completo: Boolean, val linea: String?)

    /**
     * Contado como en el reproductor (`CaraReproductor`): solo lo que la grabación cubre de verdad. Null mientras no se
     * saben los tramos o los huecos, sin grabación o sin servidor (la portada sigue, sin insignia ni tramos).
     */
    fun recuperado(e: Elemento?, servidorOk: Boolean?): Recuperado? {
        if (e == null || servidorOk == false) return null
        val tramos = e.tramos ?: return null
        val huecos = e.huecos ?: return null
        val barra = CaraReproductor.tramos(tramos, hayGrabacion = true, huecos = huecos.lista)
        return Recuperado(CaraReproductor.audioCompleto(barra), CaraReproductor.resumenPortada(barra))
    }

    /**
     * «Sin conexión» (móvil) solo si falla el servidor que se usa: apagado en Ajustes o sin dirección no es un fallo, y
     * sin sesión de Twitch no se puede entrar en él (lo dice el aviso de entrar, como en la lámina).
     */
    fun sinConexion(sesion: Boolean, servidorEnUso: Boolean, servidorOk: Boolean?) = sesion && servidorEnUso && servidorOk == false

    /**
     * La fila «Con audio completo»: con grabaciones, o mientras se piden por primera vez; nunca con el servidor fallando
     * (pregunta 12e: sin servidor no sale), aunque se hubieran cargado antes.
     */
    fun filaGrabaciones(servidorEnUso: Boolean, elementos: List<Elemento>, cargando: Boolean, servidorOk: Boolean?) =
        servidorEnUso && servidorOk != false && (elementos.isNotEmpty() || cargando)

    /** Lo visto de un vídeo de [duracionS] segundos, de 0 a 1, para la barra de su tarjeta; null si no se ha visto. */
    fun progreso(posicionMs: Long?, duracionS: Int): Float? =
        posicionMs?.takeIf { it > 0 && duracionS > 0 }?.let { it / 1000f / duracionS }

    enum class Aviso { ENTRAR, VACIO, CARGANDO }

    /**
     * Lo que va en lugar de la portada en el móvil: sin sesión de Twitch, «Entra con tu cuenta de Twitch»; sin nada que
     * enseñar y con el servidor respondiendo, «Todavía no hay grabaciones»; mientras se pide, la espera.
     */
    fun aviso(sesion: Boolean, hayPortada: Boolean, servidorEnUso: Boolean, servidorOk: Boolean?, cargando: Boolean): Aviso? = when {
        !sesion -> Aviso.ENTRAR
        hayPortada -> null
        cargando && servidorEnUso && servidorOk != false -> Aviso.CARGANDO
        servidorEnUso && servidorOk == true -> Aviso.VACIO
        else -> null
    }

    /** El canal de «Próximo directo»: el de la última grabación. */
    fun canalProximo(elementos: List<Elemento>): String =
        elementos.firstOrNull()?.let { it.video?.canalNombre ?: it.grabacion.canal } ?: "el canal"
}
