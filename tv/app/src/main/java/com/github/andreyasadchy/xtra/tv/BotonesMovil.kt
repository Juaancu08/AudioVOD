package com.github.andreyasadchy.xtra.tv

import com.github.andreyasadchy.xtra.model.VideoQuality
import kotlin.math.ceil

/**
 * Qué botones, qué menú ⋮ y qué gestos tiene el reproductor del móvil (lámina `MovilReproductor` de Design), según
 * «Botones del reproductor» de Ajustes, con las mismas claves y valores de fábrica que Xtra. Sin Android: lo lee la
 * prueba en el PC. Lo pinta `CaraMovil` y lo hace `AccionesMovil`.
 */
object BotonesMovil {

    enum class Tipo { VOD, DIRECTO, CLIP }

    /** Lo que hace falta saber, aparte de los Ajustes, para decidir qué sale. */
    data class Situacion(
        val tipo: Tipo,
        /** Android 9 o más: «Igualar el volumen» lo necesita. */
        val android9: Boolean = true,
        /** Hay sesión de Twitch: sin ella no se puede escribir en el chat ni seguir al canal. */
        val conSesion: Boolean = false,
        /** «Seguir al canal» de Xtra guarda en Twitch o en el móvil (0 o 1); con otro valor, el botón no sale. */
        val seguirPosible: Boolean = true,
        /** El VOD tiene capítulos (los juegos que Twitch marca en él). */
        val hayCapitulos: Boolean = false,
        val haySubtitulos: Boolean = false,
        /** «Quitar el chat» de Ajustes: sin chat, nada de lo suyo. */
        val chatQuitado: Boolean = false,
        /** De pie o tumbado: «Forma de la imagen» y «Ver u ocultar el chat» del menú solo salen tumbado, como en Xtra. */
        val vertical: Boolean = true,
    )

    /** Los botones sobre el vídeo: arriba (los de la izquierda del ⋮) y abajo. */
    data class Botones(
        val minimizar: Boolean,
        val descargar: Boolean,
        val seguir: Boolean,
        val temporizador: Boolean,
        val forma: Boolean,
        val velocidad: Boolean,
        val calidad: Boolean,
        val menu: Boolean,
        val capitulos: Boolean,
        val recargar: Boolean,
        val irAlDirecto: Boolean,
        val volumen: Boolean,
        val igualar: Boolean,
        val soloAudio: Boolean,
        val subtitulos: Boolean,
        val escribir: Boolean,
        val chat: Boolean,
        val pantallaCompleta: Boolean,
        /** El botón grande de pausa: siempre con barra; en un directo, solo con «Pausa en los directos». */
        val pausa: Boolean,
    )

    /** Los botones según los Ajustes ([leer]: la clave de Xtra y su valor de fábrica). */
    fun botones(s: Situacion, leer: (String, Boolean) -> Boolean): Botones {
        val directo = s.tipo == Tipo.DIRECTO
        return Botones(
            minimizar = leer("player_minimize", true),
            descargar = leer("player_download", false),
            seguir = leer("player_follow", false) && s.seguirPosible,
            temporizador = leer("player_sleep", false),
            forma = leer("player_aspect", true),
            velocidad = !directo && leer("player_speedbutton", true),
            calidad = leer("player_settings", true),
            menu = leer("player_menu", true),
            capitulos = s.tipo == Tipo.VOD && s.hayCapitulos && leer("player_gamesbutton", true),
            recargar = leer("player_restart", true),
            irAlDirecto = directo && leer("player_seeklive", false),
            volumen = leer("player_volumebutton", true),
            igualar = s.android9 && leer("player_audio_compressor_button", true),
            soloAudio = leer("player_mode", false),
            subtitulos = s.haySubtitulos && leer("player_subtitles", false),
            escribir = directo && s.conSesion && !s.chatQuitado && leer("player_chatbartoggle", false),
            chat = s.tipo != Tipo.CLIP && !s.chatQuitado && leer("player_chattoggle", true),
            pantallaCompleta = leer("player_fullscreen", true),
            pausa = !directo || leer("player_pause", false),
        )
    }

    /** Lo que hay en el menú ⋮ («Más opciones»). */
    enum class Id {
        CALIDAD, VELOCIDAD, ESPECTADORES, CAPITULOS, DESCARGAR, GUARDAR, COMPARTIR, BUSCAR_VIDEO, APAGAR, FORMA, VOLUMEN,
        SUBTITULOS, RECARGAR, ESCRIBIR, CHAT, EMOTES, SALIR_CHAT,
    }

    /** Una fila del menú: su nombre y, si lo tiene, lo que dice debajo («Quedan 25 min»). */
    data class Entrada(val id: Id, val nombre: String, val detalle: String? = null)

    /** Lo que cambia el nombre de algunas filas del menú. */
    data class Estado(
        val guardado: Boolean = false,
        /** Lo que falta para que se pare el vídeo («Apagar a una hora»), o null si no está puesto. */
        val quedaMs: Long? = null,
        val subtitulosPuestos: Boolean = false,
        val cajaDelChat: Boolean = true,
        val chatConectado: Boolean = true,
        val chatAbierto: Boolean = false,
    )

    /**
     * El menú ⋮, como el de Xtra (sus mismas filas, con sus claves de «Lo que sale en el menú») y en el orden de la
     * lámina: un directo, «Lista de espectadores» … «Salir del chat»; un VOD, «Descargar» … «Volver a cargar los
     * emotes»; un clip, «Descargar», «Compartir» y «Apagar a una hora». Las filas que vienen apagadas de fábrica van en
     * su sitio si se encienden.
     */
    fun menu(s: Situacion, e: Estado, leer: (String, Boolean) -> Boolean): List<Entrada> {
        val directo = s.tipo == Tipo.DIRECTO
        val vod = s.tipo == Tipo.VOD
        val conChat = !s.chatQuitado && s.tipo != Tipo.CLIP
        return buildList {
            if (leer("player_menu_quality", false)) add(Entrada(Id.CALIDAD, "Calidad"))
            if (!directo && leer("player_menu_speed", false)) add(Entrada(Id.VELOCIDAD, "Velocidad"))
            if (directo && leer("player_menu_viewer_list", true)) add(Entrada(Id.ESPECTADORES, "Lista de espectadores"))
            if (vod && s.hayCapitulos && leer("player_menu_games", false)) add(Entrada(Id.CAPITULOS, "Capítulos"))
            if (leer("player_menu_download", true)) add(Entrada(Id.DESCARGAR, "Descargar"))
            if (vod && leer("player_menu_bookmark", true)) add(Entrada(Id.GUARDAR, if (e.guardado) "Quitar de guardados" else "Guardar"))
            if (leer("player_menu_share", true)) add(Entrada(Id.COMPARTIR, "Compartir"))
            if (directo && leer("player_menu_find_vod", true)) add(Entrada(Id.BUSCAR_VIDEO, "Buscar el vídeo de este directo"))
            if (leer("player_menu_sleep", true)) add(Entrada(Id.APAGAR, "Apagar a una hora", e.quedaMs?.let { quedan(it) }))
            if (!s.vertical && leer("player_menu_aspect", false)) add(Entrada(Id.FORMA, "Forma de la imagen"))
            if (leer("player_menu_volume", false)) add(Entrada(Id.VOLUMEN, "Volumen"))
            if (s.haySubtitulos && leer("player_menu_subtitles", true)) {
                add(Entrada(Id.SUBTITULOS, if (e.subtitulosPuestos) "Quitar los subtítulos" else "Ver los subtítulos"))
            }
            if (leer("player_menu_restart", false)) add(Entrada(Id.RECARGAR, "Volver a cargar"))
            if (directo && conChat && s.conSesion && leer("player_menu_chat_bar", true)) {
                add(Entrada(Id.ESCRIBIR, if (e.cajaDelChat) "Ocultar la caja de escribir" else "Escribir en el chat"))
            }
            if (!s.vertical && conChat && leer("player_menu_chat_toggle", false)) {
                add(Entrada(Id.CHAT, if (e.chatAbierto) "Ocultar el chat" else "Ver el chat"))
            }
            if (conChat && leer("player_menu_reload_emotes", true)) add(Entrada(Id.EMOTES, "Volver a cargar los emotes"))
            if (directo && conChat && leer("player_menu_chat_disconnect", true)) {
                add(Entrada(Id.SALIR_CHAT, if (e.chatConectado) "Salir del chat" else "Volver a entrar en el chat"))
            }
        }
    }

    // ----- «Apagar a una hora» -----

    /** 1 h y 30 min → «1 h 30 min»; «1 h»; «30 min». */
    fun tiempo(horas: Int, minutos: Int): String = when {
        horas > 0 && minutos > 0 -> "$horas h $minutos min"
        horas > 0 -> "$horas h"
        else -> "$minutos min"
    }

    /** Lo que falta, redondeado al minuto de arriba (nunca «0 min» mientras corre): «Quedan 1 h 5 min». */
    fun quedan(ms: Long): String {
        val min = ceil(ms.coerceAtLeast(0) / 60_000.0).toInt().coerceAtLeast(1)
        return "Quedan " + tiempo(min / 60, min % 60)
    }

    /** El aviso al ponerlo: «Se para dentro de 1 h 30 min». */
    fun avisoTemporizador(horas: Int, minutos: Int): String = "Se para dentro de " + tiempo(horas, minutos)

    /** Al abrir el diálogo: lo que falta si está puesto (en pasos de 5 min, hacia arriba) o lo último que se eligió. */
    fun inicioTemporizador(quedaMs: Long?, ultimoMin: Int): Pair<Int, Int> {
        val min = if (quedaMs != null && quedaMs > 0) ceil(quedaMs / 60_000.0).toInt() else ultimoMin
        val redondo = (((min + 4) / 5) * 5).coerceIn(0, 23 * 60 + 55)
        return redondo / 60 to redondo % 60
    }

    // ----- Gestos -----

    enum class Zona { IZQUIERDA, CENTRO, DERECHA }

    /** Dónde cae un toque en el vídeo: el 35 % de cada lado salta; el centro, no (lámina). */
    fun zona(x: Float, ancho: Float): Zona {
        val f = if (ancho > 0) x / ancho else 0.5f
        return when {
            f < 0.35f -> Zona.IZQUIERDA
            f > 0.65f -> Zona.DERECHA
            else -> Zona.CENTRO
        }
    }

    enum class DosToques { ATRAS, ADELANTE, CHAT, BOTONES }

    /**
     * Dos toques seguidos en la misma [zona] (decisión 10a): a un lado saltan atrás o adelante, si hay barra; en el
     * centro, tumbado, abren o cierran el chat si «Dos toques para ver u ocultar el chat» está encendido y hay chat; si
     * no, enseñan u ocultan los botones, como un toque.
     */
    fun dosToques(zona: Zona, vertical: Boolean, hayBarra: Boolean, chatConDosToques: Boolean): DosToques = when {
        zona == Zona.IZQUIERDA && hayBarra -> DosToques.ATRAS
        zona == Zona.DERECHA && hayBarra -> DosToques.ADELANTE
        zona == Zona.CENTRO && !vertical && chatConDosToques -> DosToques.CHAT
        else -> DosToques.BOTONES
    }

    /** Arrastrar el vídeo hacia abajo (de pie): al soltar, se hace pequeño si bajó un cuarto del vídeo o se lanzó rápido. */
    fun minimizarAlSoltar(bajadoPx: Float, altoVideoPx: Float, velocidadPxS: Float): Boolean =
        bajadoPx > altoVideoPx / 4 || (velocidadPxS > 1500f && bajadoPx > altoVideoPx / 10)

    // ----- Descargar -----

    /**
     * Las calidades de la lista maestra de Twitch como las ordena Xtra en su servicio para «Descargar»: de mejor a peor
     * (alto, imágenes por segundo y bitrate), «source» la primera y el solo audio al final.
     */
    fun ordenarCalidades(todas: List<VideoQuality>): List<VideoQuality> =
        todas.sortedWith(
            compareByDescending<VideoQuality> { it.resolution ?: 0 }.thenByDescending { it.frameRate ?: 0f }.thenByDescending { it.bitrate ?: 0 }
        ).toMutableList().apply {
            find { it.name.equals("source", true) }?.let { s ->
                remove(s)
                add(0, VideoQuality(VideoQuality.SOURCE_QUALITY, s.resolution, s.frameRate, s.bitrate, s.codecs, s.url))
            }
            find { it.name?.startsWith("audio", true) == true }?.let { a ->
                remove(a)
                add(VideoQuality(VideoQuality.AUDIO_ONLY_QUALITY, a.resolution, a.frameRate, a.bitrate, a.codecs, a.url))
            }
        }
}
