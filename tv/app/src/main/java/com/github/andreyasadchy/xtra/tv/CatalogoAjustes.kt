package com.github.andreyasadchy.xtra.tv

import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.util.C

/**
 * Todos los Ajustes del móvil en un solo sitio (objetivo «Móvil nuevo», 10): qué pantallas hay, qué filas lleva cada
 * una, en qué clave de Xtra guarda cada fila (la misma que usaba Xtra, para que su motor la siga leyendo y nadie pierda
 * lo que tenía puesto) y su valor de fábrica. De aquí salen las pantallas (`AjustesActivity`), lo que se esconde en los
 * ajustes que se fuerzan al abrir la app (`AjustesMovil`), el buscador y la prueba que vigila que no falte ninguno
 * (`CatalogoAjustesTest`). Desde el lote 2 de «Todos los ajustes» no queda ningún camino a los ajustes de Xtra.
 *
 * Sin nada de Android (solo el número de un texto de `R`): así la prueba lo lee en el PC.
 */
object CatalogoAjustes {

    /** Lo que necesita una fila para verse: si el aparato no lo tiene, no sale (como en Xtra). */
    enum class Requisito(
        /** En la tele no sirve (decidido por el usuario, `docs/PLAN.md`): allí no sale. */
        val soloMovil: Boolean = false,
    ) {
        /** La ventana flotante: en la tele no se usa. */
        VENTANA_FLOTANTE(soloMovil = true),
        ANDROID_9,

        /** La traducción del chat (ML Kit) solo va en móviles de 64 bits ARM, como en Xtra. */
        ARM64,

        /**
         * Solo en el móvil: en la tele no hace nada (el tema, que allí es siempre oscuro; el segundo plano, los datos
         * móviles, los botones del reproductor del móvil…).
         */
        MOVIL(soloMovil = true),

        /** Solo en un móvil con Android 9 o más (la zona de la cámara). */
        MOVIL_ANDROID_9(soloMovil = true),

        /** Solo en un móvil con Android 12 o más (apartar de las esquinas redondeadas). */
        MOVIL_ANDROID_12(soloMovil = true),

        /** Solo en la tele (Xtra clásico: en el móvil, Xtra ya es la app). */
        TELE,
    }

    /** Lo que hace Xtra al cambiar un ajuste, además de guardarlo. */
    enum class Efecto {
        /** Pide el permiso de avisar y empieza o para la vigilancia de directos (`SettingsViewModel.toggleNotifications`). */
        AVISOS_DE_DIRECTOS,

        /** Al encenderlo, pide a Android ser administrador del dispositivo para poder bloquear la pantalla. */
        PERMISO_DE_BLOQUEO,

        /**
         * Guarda también el ancho del chat en píxeles (`C.LANDSCAPE_CHAT_WIDTH`), que es lo que lee el reproductor, y
         * rehace la pantalla de debajo, como Xtra.
         */
        ANCHO_DEL_CHAT,
    }

    /** Filas que hacen algo al tocarlas, sin guardar nada. */
    enum class Accion {
        OLVIDAR_POSICIONES, IMPORTAR_DESCARGAS, ADMINISTRADOR_DEL_DISPOSITIVO,
        BORRAR_BUSQUEDAS, IDIOMAS_DESCARGADOS, GUARDAR_COPIA, RECUPERAR_COPIA, BUSCAR_VERSION,
    }

    /** Filas hechas a mano en `AjustesActivity` (servidor, cuenta…): llevan su propia lógica. */
    enum class Propia { SERVIDOR, APARATOS, CUENTA, CALIDAD_2K, ACTUALIZAR_SOLA, XTRA_CLASICO, ACERCA_DE, TRADUCIR_A }

    sealed class Ajuste(
        /** La clave de Xtra donde se guarda (o la de la fila de Xtra a la que sustituye); null si no tiene. */
        val clave: String?,
        val titulo: String,
        val explicacion: String?,
        val ico: Ico?,
        val requisito: Requisito?,
    ) {
        /** El valor de fábrica, como lo escribe Xtra en su XML; null si no guarda nada. */
        open val deFabrica: String? get() = null
    }

    class Interruptor(
        clave: String, titulo: String, val encendido: Boolean,
        explicacion: String? = null, ico: Ico? = null, requisito: Requisito? = null, val efecto: Efecto? = null,
    ) : Ajuste(clave, titulo, explicacion, ico, requisito) {
        override val deFabrica get() = encendido.toString()
    }

    /**
     * Una de varias opciones (valor guardado → nombre que se enseña). `recurso`: si el de fábrica depende del aparato
     * (las columnas, más en una tableta), el texto de Xtra que lo dice; `valor` es entonces su nombre, como en el XML.
     */
    class Eleccion(
        clave: String, titulo: String, val valor: String, val opciones: List<Pair<String, String>>, ico: Ico? = null,
        explicacion: String? = null, val recurso: Int? = null,
        /** Una línea debajo de alguna opción de la lista (valor guardado → texto). */
        val notas: Map<String, String> = emptyMap(),
        requisito: Requisito? = null,
        /** Lo que se cambie se ve en toda la app: la pantalla de debajo se vuelve a crear. */
        val rehaceLaDeDebajo: Boolean = false,
        /** Las opciones que en la tele no se ofrecen (valores guardados), porque allí no sirven. */
        val soloMovil: Set<String> = emptySet(),
    ) : Ajuste(clave, titulo, explicacion, ico, requisito) {
        override val deFabrica get() = valor
    }

    /**
     * Un número. Se enseña y se escribe en `unidad`; se guarda multiplicado por `escala` (los milisegundos de Xtra se
     * enseñan en segundos). `entero`: Xtra lo guarda como número (barra deslizante), no como texto.
     */
    class Numero(
        clave: String, titulo: String, val valor: String, val unidad: String,
        explicacion: String? = null, ico: Ico? = null,
        val escala: Int = 1, val decimales: Boolean = false, val entero: Boolean = false,
        val minimo: Double? = null, val maximo: Double? = null,
        /** Si se puede dejar vacío, lo que se enseña entonces. */
        val vacio: String? = null,
        val efecto: Efecto? = null,
        requisito: Requisito? = null,
    ) : Ajuste(clave, titulo, explicacion, ico, requisito) {
        override val deFabrica get() = valor
    }

    /** Las velocidades que ofrece el reproductor: una por línea. */
    class Velocidades(clave: String, titulo: String, val valor: String, ico: Ico? = null) :
        Ajuste(clave, titulo, null, ico, null) {
        override val deFabrica get() = valor
    }

    class Hacer(
        val accion: Accion, clave: String, titulo: String, explicacion: String?, ico: Ico? = null, requisito: Requisito? = null,
    ) : Ajuste(clave, titulo, explicacion, ico, requisito)

    /** `enLaTele`: la explicación en la tele, si allí la pantalla tiene otras cosas (sin lo que solo sirve en el móvil). */
    class Abrir(
        val pantalla: Pantalla, clave: String?, titulo: String, explicacion: String?, ico: Ico? = null, requisito: Requisito? = null,
        val enLaTele: String? = null,
    ) : Ajuste(clave, titulo, explicacion, ico, requisito)

    /** Las pestañas de una pantalla de la app: abre el diálogo que las ordena (`Pestanas`). */
    class Orden(val lista: Pestanas.Lista, clave: String) :
        Ajuste(clave, lista.titulo, lista.nombres.values.joinToString(", "), null, null)

    /**
     * `titulo` y `explicacion` son para el buscador: la fila los pone a mano según su estado. [valor]: el de fábrica, si
     * guarda algo en una clave de Xtra (para que lo vigile la prueba de valores de fábrica, como los demás).
     */
    class Propio(
        val cual: Propia, titulo: String, explicacion: String?, clave: String? = null, requisito: Requisito? = null,
        val valor: String? = null,
    ) : Ajuste(clave, titulo, explicacion, null, requisito) {
        override val deFabrica get() = valor
    }

    class Bloque(val titulo: String, val filas: List<Ajuste>)

    /** Si la fila sale en los Ajustes de la tele: todas menos las que solo sirven en el móvil (sin mirar el aparato). */
    fun seVeEnLaTele(a: Ajuste) = a.requisito?.soloMovil != true

    /** `rehaceLaDeDebajo`: lo que se cambie aquí se ve en las listas, así que la pantalla de debajo se vuelve a crear. */
    class Pantalla(val titulo: String, val rehaceLaDeDebajo: Boolean = false, bloques: () -> List<Bloque>) {
        val bloques by lazy(bloques)
    }

    /**
     * Un ajuste de Xtra que no está en nuestros Ajustes (decidido por el usuario, `docs/PLAN.md`). Al abrir la app vuelve
     * a `valor` (`AjustesMovil.forzar`), para que nadie se quede con uno que ya no puede cambiar.
     */
    class Quitado private constructor(
        val valor: Any?,
        val porque: String,
        /** El valor no es el de fábrica de Xtra sino el que necesita Reswitch. */
        val loNecesitaReswitch: Boolean,
        /** Tiene valor pero no se toca (la sesión de Twitch, datos que escribe la propia app). */
        val sinForzar: Boolean,
    ) {
        companion object {
            fun vuelveA(valor: Any, porque: String, loNecesitaReswitch: Boolean = false) =
                Quitado(valor, porque, loNecesitaReswitch, false)

            fun seQueda(porque: String) = Quitado(null, porque, false, true)

            /** Una fila de Xtra que no guarda nada: abría una pantalla o hacía algo. */
            fun sinValor(porque: String) = Quitado(null, porque, false, false)
        }
    }

    private val calidades = listOf(
        "saved" to "La última que usaste",
        "auto" to "Automática",
        "Source" to "La original (la más alta)",
        "1080p60" to "1080p60", "1080" to "1080p", "720p60" to "720p60", "720" to "720p",
        "480" to "480p", "360" to "360p", "160" to "160p",
        "audio_only" to "Solo audio",
        "chat_only" to "Solo el chat",
    )

    private val horas = listOf(
        "0" to "9:05", "1" to "09:05", "2" to "9:05:30", "3" to "09:05:30",
        "4" to "9:05 p. m.", "5" to "09:05 p. m.", "6" to "9:05:30 p. m.", "7" to "09:05:30 p. m.",
    )
    private val primerosMensajes = listOf(
        "0" to "Con su etiqueta y otro fondo", "1" to "Solo con otro fondo", "2" to "Como un mensaje más",
    )
    private val calidadImagen = listOf("1" to "Normal (1×)", "2" to "2×", "3" to "3×", "4" to "La más nítida (4×)")
    private fun columnas(hasta: Int) = (1..hasta).map { "$it" to if (it == 1) "1 columna" else "$it columnas" }
    private val sinVistaPrevia = listOf("all" to "Todos", "followed" to "Solo los que sigues", "disabled" to "Ninguno")
    private val nombres = listOf("0" to "El nombre y el usuario", "1" to "Solo el nombre", "2" to "Solo el usuario")
    private val botonSeguir = listOf(
        "0" to "Seguir con tu cuenta de Twitch", "1" to "Seguir solo en este móvil", "2" to "Sin botón",
    )

    // ----- Las pantallas -----

    val CARGA = Pantalla("Carga del vídeo") {
        listOf(
            Bloque(
                "Por adelantado",
                listOf(
                    Numero(C.PLAYER_BUFFER_MIN, "Como mínimo", "15000", "segundos", "Lo que intenta tener siempre cargado", escala = 1000, decimales = true),
                    Numero(C.PLAYER_BUFFER_MAX, "Como máximo", "50000", "segundos", "No carga más de esto", escala = 1000, decimales = true),
                    Numero(C.PLAYER_BUFFER_PLAYBACK, "Para empezar", "2000", "segundos", "Lo que carga antes de empezar a verse", escala = 1000, decimales = true),
                    Numero(C.PLAYER_BUFFER_REBUFFER, "Tras un parón", "2000", "segundos", "Lo que carga antes de seguir si se ha parado", escala = 1000, decimales = true),
                ),
            ),
            Bloque(
                "En directo",
                listOf(
                    Numero(C.PLAYER_LIVE_TARGET_OFFSET, "Cuánto ir por detrás del directo", "2000", "segundos", escala = 1000, decimales = true),
                    Numero(C.PLAYER_LIVE_MIN_SPEED, "Velocidad mínima para seguir el directo", "", "×", "Si se queda atrás o se adelanta, ajusta la velocidad entre esta y la máxima", decimales = true, minimo = 0.1, vacio = "La que elija el reproductor"),
                    Numero(C.PLAYER_LIVE_MAX_SPEED, "Velocidad máxima para seguir el directo", "", "×", decimales = true, minimo = 0.1, vacio = "La que elija el reproductor"),
                ),
            ),
        )
    }

    val REPRODUCTOR = Pantalla("Reproductor") {
        listOf(
            Bloque(
                "Con la app en segundo plano",
                listOf(
                    Interruptor(C.PLAYER_USE_BACKGROUND_AUDIO_TRACK, "Pasar a solo audio", false, "Gasta menos datos y batería", Ico.Auriculares, Requisito.MOVIL),
                    Interruptor(C.PLAYER_DISABLE_BACKGROUND_VIDEO, "No pintar la imagen", true, "Sigue sonando, pero sin dibujar el vídeo", Ico.OjoTachado, Requisito.MOVIL),
                    Interruptor(C.PLAYER_BACKGROUND_AUDIO_PIP_CLOSED, "Seguir sonando al cerrar la ventana flotante", false, null, Ico.Flotante, Requisito.VENTANA_FLOTANTE),
                    Interruptor(C.PLAYER_BACKGROUND_AUDIO_PIP_LOCKED, "Seguir sonando con la ventana flotante y la pantalla apagada", true, null, Ico.Candado, Requisito.VENTANA_FLOTANTE),
                ),
            ),
            Bloque(
                "Pausar solo",
                listOf(
                    Interruptor(C.PLAYER_AUDIO_FOCUS, "Cuando otra app pone sonido", false, null, Ico.Altavoz),
                    Interruptor(C.PLAYER_HANDLE_AUDIO_BECOMING_NOISY, "Al quitar los auriculares", true, null, Ico.SinAuriculares),
                    Interruptor(C.PLAYER_KEEP_SCREEN_ON_WHEN_PAUSED, "Pantalla encendida en pausa", false, "No deja que se apague mientras está en pausa", Ico.Sol),
                ),
            ),
            Bloque(
                "Saltos y velocidad",
                listOf(
                    Numero(C.PLAYER_REWIND, "Retroceder", "10", "segundos", ico = Ico.Retroceder, minimo = 1.0),
                    Numero(C.PLAYER_FORWARD, "Avanzar", "10", "segundos", ico = Ico.Avanzar, minimo = 1.0),
                    Velocidades(C.PLAYER_SPEED_LIST, "Velocidades que se ofrecen", "0.25\n0.5\n0.75\n1.0\n1.25\n1.5\n1.75\n2.0\n3.0\n4.0\n8.0", Ico.Velocidad),
                ),
            ),
            Bloque(
                "Directos",
                listOf(
                    Propio(Propia.CALIDAD_2K, "1440p cuando lo haya", "Apágalo si el móvil se traba con esa calidad", C.TOKEN_SUPPORTED_CODECS, valor = AjustesReproductor.CODECS_CON_1440),
                    // En la tele no: su reproductor no reconoce aún los anuncios (apuntado en `docs/TAREAS.md`).
                    Interruptor(C.PLAYER_HIDE_ADS, "Tapar la imagen durante los anuncios", false, "El sonido del anuncio sigue", Ico.VideoTachado, Requisito.MOVIL),
                    Interruptor(C.PLAYER_SHOW_STREAM_NOTIFICATION_SEEKBAR, "Barra de avance en la notificación", true, null, Ico.Campana, Requisito.MOVIL),
                ),
            ),
            Bloque(
                "Dónde te quedaste",
                listOf(
                    Interruptor(C.PLAYER_USE_VIDEO_POSITIONS, "Recordar dónde te quedaste", true, "Cada vídeo sigue donde lo dejaste", Ico.Marcador),
                    Hacer(Accion.OLVIDAR_POSICIONES, "delete_video_positions", "Olvidarlo en todos los vídeos", "Pregunta antes de borrarlo", Ico.Papelera),
                ),
            ),
            Bloque(
                "Pantalla",
                listOf(
                    Interruptor(C.PLAYER_ROUNDED_CORNER_PADDING, "Apartar de las esquinas redondeadas", false, "Para que no se corten los botones", Ico.Movil, Requisito.MOVIL_ANDROID_12),
                    Interruptor(C.PLAYER_MOVE_FREELY, "Mover el reproductor pequeño libremente", false, "Si no, se queda en una esquina", Ico.Mover, Requisito.MOVIL),
                ),
            ),
            Bloque(
                "Avanzado",
                listOf(Abrir(CARGA, "buffer_settings", "Carga del vídeo", "Cuánto vídeo se carga por adelantado", Ico.Barras)),
            ),
        )
    }

    val MENU = Pantalla("Menú ⋮ del reproductor") {
        listOf(
            Bloque(
                "Lo que sale en el menú",
                listOf(
                    Interruptor("player_menu_quality", "Calidad", false),
                    Interruptor("player_menu_speed", "Velocidad", false),
                    Interruptor("player_menu_viewer_list", "Lista de espectadores", true),
                    Interruptor("player_menu_games", "Capítulos", false),
                    Interruptor("player_menu_download", "Descargar", true),
                    Interruptor("player_menu_bookmark", "Guardar", true),
                    Interruptor("player_menu_share", "Compartir", true),
                    Interruptor("player_menu_find_vod", "Buscar el vídeo de este directo", true),
                    Interruptor("player_menu_sleep", "Apagar a una hora", true),
                    Interruptor("player_menu_aspect", "Forma de la imagen", false),
                    Interruptor("player_menu_volume", "Volumen", false),
                    Interruptor("player_menu_subtitles", "Subtítulos", true),
                    Interruptor("player_menu_restart", "Volver a cargar", false),
                    Interruptor("player_menu_chat_bar", "Escribir en el chat", true),
                    Interruptor("player_menu_chat_toggle", "Ver u ocultar el chat", false),
                    Interruptor("player_menu_reload_emotes", "Volver a cargar los emotes", true),
                    Interruptor("player_menu_chat_disconnect", "Salir del chat", true),
                ),
            ),
        )
    }

    val BOTONES = Pantalla("Botones del reproductor") {
        listOf(
            Bloque(
                "Botones que se ven",
                listOf(
                    Interruptor("player_minimize", "Minimizar", true),
                    Interruptor("player_download", "Descargar", false),
                    Interruptor("player_follow", "Seguir al canal", false),
                    Interruptor("player_sleep", "Apagar a una hora", false),
                    Interruptor("player_aspect", "Forma de la imagen", true),
                    Interruptor("player_speedbutton", "Velocidad", true),
                    // La misma clave que la fila de Xtra que abría su pantalla «Reproductor»: así se esconden las dos.
                    Interruptor("player_settings", "Calidad", true),
                    Interruptor("player_menu", "Menú ⋮", true),
                    Interruptor("player_gamesbutton", "Capítulos", true),
                    Interruptor("player_restart", "Volver a cargar", true),
                    Interruptor("player_seeklive", "Ir al directo", false),
                    Interruptor("player_volumebutton", "Volumen", true),
                    Interruptor(C.PLAYER_AUDIO_COMPRESSOR_BUTTON, "Igualar el volumen", true, "Sube lo bajo y baja lo alto", requisito = Requisito.ANDROID_9),
                    Interruptor("player_mode", "Solo audio", false),
                    Interruptor("player_subtitles", "Subtítulos", false),
                    Interruptor("player_chatbartoggle", "Escribir en el chat", false),
                    Interruptor("player_chattoggle", "Ver u ocultar el chat", true),
                    Interruptor("player_fullscreen", "Pantalla completa", true),
                    Interruptor("player_pause", "Pausa en los directos", false),
                ),
            ),
            Bloque(
                "Gestos",
                listOf(Interruptor("player_doubletap", "Dos toques para ver u ocultar el chat", true)),
            ),
            Bloque(
                "Lo que se ve encima del vídeo",
                listOf(
                    Interruptor("player_channel", "Nombre del canal", true),
                    Interruptor("player_title", "Título", true),
                    Interruptor("player_category", "Categoría", true),
                    Interruptor("player_show_uptime", "Tiempo en directo", true),
                    Interruptor("player_viewericon", "Iconos junto a espectadores y tiempo", true),
                    Interruptor("player_viewerlist", "Tocar los espectadores abre la lista", false),
                ),
            ),
            Bloque(
                "Menú ⋮",
                listOf(Abrir(MENU, "player_menu_settings", "Lo que sale en el menú", "Calidad, velocidad, compartir…")),
            ),
            Bloque(
                "Apagar a una hora",
                listOf(
                    Interruptor("sleep_timer_use_time_picker", "Elegir la hora con un reloj", false),
                    Interruptor("sleep_timer_lock", "Bloquear la pantalla al acabar", false, "Pide a Android el permiso de bloquearla", efecto = Efecto.PERMISO_DE_BLOQUEO),
                    Hacer(Accion.ADMINISTRADOR_DEL_DISPOSITIVO, "admin_settings", "Quitar o dar ese permiso", "Se cambia en los ajustes de Android"),
                ),
            ),
        )
    }

    val DESCARGAS = Pantalla("Descargas") {
        listOf(
            Bloque(
                "Al descargar",
                listOf(
                    Interruptor(C.DOWNLOAD_PLAYLIST_TO_FILE, "Guardar cada vídeo en un solo archivo", false, "Si no, en muchos trozos"),
                    Interruptor(C.DOWNLOAD_WIFI_ONLY, "Solo con wifi", false),
                    Numero(C.DOWNLOAD_LIMIT, "Descargas a la vez", "2", "", entero = true, minimo = 1.0, maximo = 10.0),
                    Numero(C.DOWNLOAD_CONCURRENT_LIMIT, "Trozos a la vez en cada descarga", "10", "", "Más va más rápido, pero gasta más", entero = true, minimo = 1.0, maximo = 20.0),
                ),
            ),
            Bloque(
                "Grabar directos",
                listOf(
                    Numero(C.DOWNLOAD_STREAM_LIVE_CHECK, "Cada cuánto mira si hay trozos nuevos", "2", "segundos", minimo = 2.0),
                    Numero(C.DOWNLOAD_STREAM_OFFLINE_CHECK, "Cada cuánto mira si ha empezado", "10", "segundos", minimo = 2.0),
                    Numero(C.DOWNLOAD_STREAM_START_WAIT, "Cuánto espera a que empiece", "120", "minutos"),
                    Numero(C.DOWNLOAD_STREAM_END_WAIT, "Cuánto espera a otro directo al acabar", "15", "minutos"),
                ),
            ),
            Bloque(
                "Descargas de antes",
                listOf(Hacer(Accion.IMPORTAR_DESCARGAS, "import_app_downloads", "Traer las guardadas dentro de la app", "Las que se descargaron en la carpeta propia de la app")),
            ),
        )
    }

    val CHAT = Pantalla("Chat") {
        listOf(
            Bloque(
                "Al ver un vídeo",
                listOf(
                    Interruptor("chat_disable", "Quitar el chat", false, "No se conecta ni se ve"),
                    Interruptor("player_keep_chat_open", "Seguir conectado con la app en segundo plano", false, requisito = Requisito.MOVIL),
                    Interruptor("chat_recent", "Cargar los mensajes de antes de entrar", true),
                    Numero("chat_recent_limit", "Cuántos mensajes de antes", "100", "", entero = true, minimo = 1.0, maximo = 800.0),
                    Numero("chat_limit", "Mensajes que se guardan a la vez", "600", "", "Los más viejos se van quitando", entero = true, minimo = 1.0, maximo = 1000.0),
                ),
            ),
            Bloque(
                "Tamaño",
                listOf(
                    Numero("chat_size_modifier", "Tamaño de todo el chat", "100", "%", entero = true, minimo = 1.0, maximo = 200.0),
                    Numero("chat_text_size", "Letra", "14", "", decimales = true, minimo = 1.0),
                    Numero("chat_emote_size", "Emotes", "29.5", "", decimales = true, minimo = 1.0),
                    Numero("chat_badge_size", "Insignias", "18.5", "", decimales = true, minimo = 1.0),
                    Numero("chat_gif_size", "GIF", "79.5", "", decimales = true, minimo = 1.0),
                    Numero("chatWidth", "Ancho con el móvil tumbado", "30", "%", "Lo que ocupa de la pantalla", entero = true, minimo = 0.0, maximo = 100.0, efecto = Efecto.ANCHO_DEL_CHAT, requisito = Requisito.MOVIL),
                ),
            ),
            Bloque(
                "Nombres y mensajes",
                listOf(
                    Interruptor("chat_boldnames", "Nombres en negrita", false),
                    Interruptor("chat_randomcolor", "Un color al azar a quien no ha elegido uno", true),
                    Interruptor("chat_theme_adapted_username_color", "Aclarar los colores que no se leen", true, "Sobre el fondo oscuro"),
                    Interruptor("chat_timestamps", "Hora de cada mensaje", false),
                    Eleccion("chat_timestamp_format", "Cómo se escribe la hora", "0", horas),
                    Eleccion("chat_firstmsg_visibility", "Primeros mensajes y canjes con texto", "0", primerosMensajes),
                    Interruptor("chat_show_usernotice", "Avisos de suscripciones e incursiones", true),
                    Interruptor("chat_show_clearmsg", "Avisar cuando se borra un mensaje", true),
                    Interruptor("chat_show_clearchat", "Avisar de expulsiones", true),
                ),
            ),
            Bloque(
                "Emotes e imágenes",
                listOf(
                    Interruptor("animatedGifEmotes", "Emotes animados", true),
                    Interruptor("chat_zerowidth", "Emotes encima de otros", true, "Los que se ponen sobre el anterior"),
                    Interruptor("chat_system_message_emotes", "Emotes en los avisos del chat", true),
                    Interruptor("chat_show_gif_messages", "Mensajes con GIF", true),
                    Eleccion("chat_image_quality", "Calidad de las imágenes", "4", calidadImagen),
                    Interruptor("chat_use_webp", "Imágenes en WebP", true, "Pesan menos"),
                ),
            ),
            Bloque(
                "7TV, BTTV y FFZ",
                listOf(
                    Interruptor("chat_enable_stv", "Emotes de 7TV", true),
                    Interruptor("chat_enable_bttv", "Emotes de BTTV", true),
                    Interruptor("chat_enable_ffz", "Emotes de FFZ", true),
                    Interruptor("chat_show_paints", "Colores de nombre de 7TV", true),
                    Interruptor("chat_show_stv_badges", "Insignias de 7TV", true),
                    Interruptor("chat_show_personal_emotes", "Emotes personales de 7TV", true),
                    Interruptor("chat_stv_live_updates", "Emotes de 7TV al día mientras ves", true),
                ),
            ),
            Bloque(
                "Puntos, incursiones y encuestas",
                listOf(
                    Interruptor("chat_points_collect", "Recoger los puntos del canal solo", true),
                    Interruptor("chat_points_notify", "Avisar al ganar puntos", false),
                    Interruptor("chat_raids_show", "Enseñar las incursiones", true),
                    Interruptor("chat_raids_auto_switch", "Ir al canal de la incursión solo", true),
                    Interruptor("chat_polls_show", "Encuestas", true),
                    Interruptor("chat_predictions_show", "Predicciones", true),
                ),
            ),
            Bloque(
                "Traducir",
                listOf(
                    Interruptor("chat_translate", "Traducir los mensajes", false, "Sin conexión, en el propio móvil", requisito = Requisito.ARM64),
                    Propio(Propia.TRADUCIR_A, "Traducir a", "El idioma al que se traducen", "chat_translate_target", Requisito.ARM64, valor = "en"),
                    Hacer(Accion.IDIOMAS_DESCARGADOS, "downloaded_languages", "Idiomas descargados", "Los que se pueden traducir sin internet", requisito = Requisito.ARM64),
                ),
            ),
        )
    }

    val LISTAS = Pantalla("Listas y pantallas", rehaceLaDeDebajo = true) {
        listOf(
            Bloque(
                "Pestañas",
                listOf(
                    Orden(Pestanas.NAVEGACION, "ui_navigation_tab_list_dialog"),
                    Orden(Pestanas.SIGUIENDO, "ui_following_tabs_dialog"),
                    Orden(Pestanas.GUARDADO, "ui_saved_tabs_dialog"),
                    Orden(Pestanas.CANAL, "ui_channel_tabs_dialog"),
                    Orden(Pestanas.JUEGO, "ui_game_tabs_dialog"),
                    Orden(Pestanas.BUSQUEDA, "ui_search_tabs_dialog"),
                    Interruptor("ui_followpager", "«Siguiendo» con pestañas", true, "Si no, todo en una sola lista"),
                    Interruptor("ui_savedpager", "«Guardado» con pestañas", true),
                    Interruptor("ui_gamepager", "Los juegos con pestañas", true),
                ),
            ),
            Bloque(
                "Listas",
                listOf(
                    Eleccion(C.PORTRAIT_COLUMN_COUNT, "Columnas con el móvil de pie", "@string/portraitColumns", columnas(4), recurso = R.string.portraitColumns, requisito = Requisito.MOVIL),
                    Eleccion(C.LANDSCAPE_COLUMN_COUNT, "Columnas con el móvil tumbado", "@string/landscapeColumns", columnas(6), recurso = R.string.landscapeColumns),
                    Eleccion(C.COMPACT_STREAMS, "Directos sin la imagen de vista previa", "disabled", sinVistaPrevia),
                    Interruptor("ui_uptime", "Tiempo en directo", true),
                    Interruptor("ui_tags", "Etiquetas", true),
                    Interruptor("ui_broadcasterscount", "Cuántos emiten en cada juego", true),
                    Interruptor("ui_truncateviewcount", "Números cortos", true, "1,2 mil en lugar de 1234"),
                    Interruptor("ui_bookmark_time_left", "Lo que falta en los vídeos guardados", true),
                    Interruptor("ui_rounduserimage", "Fotos de perfil redondas", true),
                    Interruptor("ui_scrolltop", "Botón para volver arriba", true),
                ),
            ),
            Bloque(
                "Canales",
                listOf(
                    Eleccion("ui_name_display", "Nombre de los canales", "0", nombres, explicacion = "Si el nombre no coincide con el usuario"),
                    Eleccion("ui_follow_button", "Botón de seguir", "0", botonSeguir),
                    Interruptor("ui_activate_notifications_when_following", "Avisar de sus directos al seguir un canal", true),
                ),
            ),
            Bloque(
                "Búsquedas",
                listOf(
                    Interruptor("ui_store_recent_searches", "Recordar lo que buscas", true),
                    Hacer(Accion.BORRAR_BUSQUEDAS, "delete_recent_searches", "Borrar las búsquedas recordadas", "Pregunta antes de borrarlas", Ico.Papelera),
                ),
            ),
            Bloque(
                "Pantalla",
                listOf(Interruptor(C.UI_DRAW_BEHIND_CUTOUTS, "Usar también la zona de la cámara", false, "En los móviles con la cámara dentro de la pantalla", requisito = Requisito.MOVIL_ANDROID_9)),
            ),
        )
    }

    val PRINCIPAL = Pantalla("Ajustes") {
        listOf(
            Bloque(
                "Audio recuperado",
                listOf(
                    Propio(Propia.SERVIDOR, "Audio de mi servidor", "Recupera el audio que Twitch silencia"),
                    Propio(Propia.APARATOS, PANTALLA_APARATOS, "Estado, tu cuenta, los aparatos con acceso y la dirección", requisito = Requisito.MOVIL),
                ),
            ),
            Bloque("Cuenta", listOf(Propio(Propia.CUENTA, "Twitch", "Entrar o cerrar sesión"))),
            Bloque(
                "Aspecto",
                listOf(
                    Eleccion(
                        TemaMovil.CLAVE, "Tema", TemaMovil.AUTOMATICO, TemaMovil.opciones, Ico.Tema,
                        notas = TemaMovil.notas, requisito = Requisito.MOVIL, rehaceLaDeDebajo = true,
                    ),
                ),
            ),
            Bloque(
                "Reproducción",
                listOf(
                    // Solo audio y solo el chat, en la tele no: su reproductor siempre enseña el vídeo (`AjustesReproductor`).
                    Eleccion(C.PLAYER_DEFAULT_QUALITY, "Calidad al empezar", "saved", calidades, Ico.Video, soloMovil = AjustesReproductor.SOLO_MOVIL),
                    Eleccion(C.PLAYER_DEFAULT_CELLULAR_QUALITY, "Calidad con datos móviles", "saved", calidades, Ico.Senal, requisito = Requisito.MOVIL),
                    Interruptor(C.PLAYER_BACKGROUND_AUDIO, "Seguir sonando al salir de la app", true, null, Ico.Auriculares, Requisito.MOVIL),
                    Interruptor(C.PLAYER_BACKGROUND_AUDIO_LOCKED, "Seguir sonando con la pantalla apagada", true, null, Ico.Candado, Requisito.MOVIL),
                    Interruptor(C.PLAYER_PICTURE_IN_PICTURE, "Ventana flotante al salir de la app", true, null, Ico.Flotante, Requisito.VENTANA_FLOTANTE),
                    Abrir(REPRODUCTOR, null, "Reproductor", "Segundo plano, pausas, saltos y directos", Ico.Tuerca, enLaTele = "Pausas, saltos, directos y carga del vídeo"),
                    Abrir(BOTONES, "player_button_settings", "Botones del reproductor", "Qué botones y qué menú se ven", Ico.Botones, Requisito.MOVIL),
                ),
            ),
            Bloque(
                "Avisos",
                listOf(Interruptor("live_notifications_enabled", "Avisar cuando empieza un directo", false, "De los canales que sigues", Ico.Campana, Requisito.MOVIL, Efecto.AVISOS_DE_DIRECTOS)),
            ),
            Bloque(
                "Más",
                listOf(
                    Abrir(CHAT, "chat_settings", "Chat", "Tamaño, emotes, puntos y traducir", Ico.Bocadillo),
                    Abrir(LISTAS, "ui_settings", "Listas y pantallas", "Pestañas, columnas y lo que se ve", Ico.Lista, enLaTele = "Pestañas y lo que se ve en las listas"),
                    Abrir(DESCARGAS, "download_settings", "Descargas", "A la vez, solo con wifi y grabar directos", Ico.Descarga),
                ),
            ),
            Bloque(
                "Copia de seguridad",
                listOf(
                    // En la tele no hay dónde elegir la carpeta ni los archivos.
                    Hacer(Accion.GUARDAR_COPIA, "backup_settings", "Guardar una copia", "Tus ajustes, marcadores y descargas, en una carpeta", Ico.Copia, Requisito.MOVIL),
                    Hacer(Accion.RECUPERAR_COPIA, "restore_settings", "Recuperar una copia", "Sustituye lo de ahora por lo de la copia", Ico.Recuperar, Requisito.MOVIL),
                ),
            ),
            Bloque(
                "Aplicación",
                listOf(
                    Propio(Propia.ACTUALIZAR_SOLA, "Actualizar sola", "Busca versión nueva y la instala al salir de la app", C.UPDATE_CHECK_ENABLED, valor = "true"),
                    Hacer(Accion.BUSCAR_VERSION, "check_updates", "Buscar versión nueva ahora", null, Ico.Buscar),
                    Propio(Propia.XTRA_CLASICO, "Xtra clásico", "La interfaz original de Xtra: descargas, marcadores y escribir en el chat", requisito = Requisito.TELE),
                    Propio(Propia.ACERCA_DE, "Acerca de Reswitch", "Versión, licencia y código"),
                ),
            ),
        )
    }

    /** Todas las pantallas: la principal y a las que se entra desde ella. */
    val PANTALLAS: List<Pantalla> by lazy { listOf(PRINCIPAL, REPRODUCTOR, CARGA, BOTONES, MENU, CHAT, LISTAS, DESCARGAS) }

    /** Todas las filas de todas las pantallas. */
    val todas: List<Ajuste> by lazy { PANTALLAS.flatMap { p -> p.bloques.flatMap { it.filas } } }

    /** Las claves de Xtra que están en nuestros Ajustes. */
    val claves: Set<String> by lazy { todas.mapNotNull { it.clave }.toSet() }

    // ----- El buscador (la lupa) -----

    /** Una fila encontrada, con la pantalla y el bloque donde vive. */
    class Encontrado(val pantalla: Pantalla, val bloque: Bloque, val fila: Ajuste) {
        /** «Reproductor · Pausar solo», o solo el bloque si está en la principal. */
        val donde get() = if (pantalla === PRINCIPAL) bloque.titulo else "${pantalla.titulo} · ${bloque.titulo}"
    }

    /** Sin tildes ni mayúsculas, para que «donde» encuentre «dónde». */
    private fun llano(t: String) =
        java.text.Normalizer.normalize(t.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}"), "")

    /**
     * Las filas cuyo nombre o explicación tienen todas las palabras buscadas, en el orden de las pantallas. Las de
     * «Abrir» también salen: llevan a su pantalla.
     */
    fun buscar(texto: String): List<Encontrado> {
        val palabras = llano(texto).split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (palabras.isEmpty()) return emptyList()
        return PANTALLAS.flatMap { p ->
            p.bloques.flatMap { b ->
                b.filas.filter { a ->
                    val donde = llano("${a.titulo} ${a.explicacion.orEmpty()}")
                    palabras.all { it in donde }
                }.map { Encontrado(p, b, it) }
            }
        }
    }

    // ----- Lo quitado, con su valor seguro (decidido por el usuario el 2026-12-08, `docs/PLAN.md`) -----

    private const val INTERMEDIARIOS = "Reswitch pide los directos con tu sesión para tener 1440p, sin intermediarios."
    private const val DEPURAR = "De «Depurar»: para programadores."
    private const val TOKEN_API = "De «Token de la API»: técnico, y enseñaba tus claves de Twitch. La cuenta va en «Cuenta»."
    private const val SESION = "Es tu sesión de Twitch: la escribe la app al entrar y al salir de la cuenta."
    private const val TEMA = "El tema lo elige «Tema» (Aspecto), con los colores de Reswitch y en toda la app (`TemaMovil`): sin los del fondo de pantalla, AMOLED ni azul."
    private const val CHAT_TECNICO = "Cómo se conecta el chat: cambiarlo solo puede romperlo."
    private const val ACTUALIZAR = "Reswitch lo deja fijo: busca en sus propias versiones y se instala sola al salir."

    val DESCARTADOS: Map<String, Quitado> = mapOf(
        // Intermediarios y cambio de vídeo en los anuncios (los directos se piden sin ellos, `Repositorio.urlDirecto`).
        // Apagado aunque Xtra lo trae encendido: las grabaciones de directos (Descargas) aún lo leen.
        "player_use_custom_proxy" to Quitado.vuelveA(false, INTERMEDIARIOS, loNecesitaReswitch = true),
        "custom_proxy_settings" to Quitado.sinValor(INTERMEDIARIOS),
        "player_use_stream_proxy" to Quitado.vuelveA(false, INTERMEDIARIOS),
        "stream_proxy_settings" to Quitado.sinValor(INTERMEDIARIOS),
        C.PROXY_TIMEOUT to Quitado.vuelveA("3000", INTERMEDIARIOS),
        C.PLAYER_USE_VIDEO_SWAP to Quitado.vuelveA(false, "Solo funcionaba con los intermediarios y pedía fuentes de otras webs."),
        "video_swap_settings" to Quitado.sinValor("Solo funcionaba con los intermediarios."),
        C.TOKEN_INCLUDE_TOKEN_STREAM to Quitado.vuelveA(true, "Reswitch ya pide siempre con tu sesión."),
        C.TOKEN_INCLUDE_TOKEN_VIDEO to Quitado.vuelveA(true, "Reswitch ya pide siempre con tu sesión."),
        "playback_settings" to Quitado.sinValor("Abría la pantalla de Xtra: lo que servía está en Reproductor."),
        // Token de la API.
        "api_token_settings" to Quitado.sinValor(TOKEN_API),
        C.API_LOGIN to Quitado.seQueda("$TOKEN_API Lo usa la app al entrar en Twitch: cambiarlo obligaría a entrar otra vez."),
        C.HELIX_CLIENT_ID to Quitado.seQueda("$TOKEN_API Lo usa la app al entrar en Twitch: cambiarlo obligaría a entrar otra vez."),
        "helix_redirect" to Quitado.seQueda("$TOKEN_API Lo usa la app al entrar en Twitch: cambiarlo obligaría a entrar otra vez."),
        C.GQL_CLIENT_ID2 to Quitado.seQueda("$TOKEN_API La cambia la app al entrar en Twitch."),
        C.USER_ID to Quitado.seQueda(SESION),
        C.USERNAME to Quitado.seQueda(SESION),
        C.TOKEN to Quitado.seQueda(SESION),
        C.GQL_TOKEN2 to Quitado.seQueda(SESION),
        C.GQL_TOKEN_WEB to Quitado.seQueda(SESION),
        "validate_tokens" to Quitado.vuelveA(true, TOKEN_API),
        // Depurar.
        "debug_settings" to Quitado.sinValor(DEPURAR),
        "debug_chat_fullmsg" to Quitado.vuelveA(false, DEPURAR),
        "debug_api_commands" to Quitado.vuelveA(true, DEPURAR),
        "debug_api_chat_messages" to Quitado.vuelveA(true, DEPURAR),
        "debug_websocket_info" to Quitado.vuelveA(false, DEPURAR),
        C.PLAYER to Quitado.vuelveA(C.EXOPLAYER, "$DEPURAR El otro reproductor no lleva el audio recuperado.", loNecesitaReswitch = true),
        "debug_eventsub_chat" to Quitado.vuelveA(false, DEPURAR),
        "debug_player_menu_playlist_tags" to Quitado.vuelveA(false, DEPURAR),
        C.ENABLE_INTEGRITY to Quitado.vuelveA(false, DEPURAR),
        "use_webview_integrity" to Quitado.vuelveA(true, DEPURAR),
        C.GET_ALL_GQL_HEADERS to Quitado.vuelveA(false, DEPURAR),
        C.GQL_HEADERS to Quitado.seQueda("$DEPURAR Lo escribe la app al entrar en Twitch."),
        "get_integrity_token" to Quitado.sinValor(DEPURAR),
        // Otros técnicos.
        C.NETWORK_LIBRARY to Quitado.seQueda("Con qué pieza se conecta a internet: cambiarlo solo puede romper cosas. La elige la app según el móvil al instalarse."),
        C.UI_LANGUAGE to Quitado.seQueda("Nuestras pantallas son solo en español. El idioma de la app lo guarda Android (desde Android 13 se cambia en sus ajustes), no esta clave: no se toca."),
        // Actualizaciones.
        "update_settings" to Quitado.sinValor(ACTUALIZAR),
        C.UPDATE_URL to Quitado.vuelveA("https://api.github.com/repos/${Actualizador.REPOSITORIO}/releases/latest", ACTUALIZAR),
        C.UPDATE_CHECK_FREQUENCY to Quitado.vuelveA("1", ACTUALIZAR),
        C.UPDATE_USE_BROWSER to Quitado.vuelveA(false, ACTUALIZAR),
        // Tema.
        "theme_settings" to Quitado.sinValor(TEMA),
        C.THEME to Quitado.vuelveA("0", "$TEMA Xtra ya no lo lee: su tema sale de `TemaMovil`."),
        C.UI_THEME_FOLLOW_SYSTEM to Quitado.vuelveA(false, TEMA),
        C.UI_THEME_DARK_ON to Quitado.vuelveA("0", TEMA),
        C.UI_THEME_DARK_OFF to Quitado.vuelveA("2", TEMA),
        C.UI_THEME_ROUNDED_CORNERS to Quitado.vuelveA("0", TEMA),
        C.UI_THEME_REDUCED_PADDING to Quitado.vuelveA(false, TEMA),
        C.UI_THEME_COMPACT_TEXT to Quitado.vuelveA(false, TEMA),
        C.UI_THEME_APPBAR_LIFT to Quitado.vuelveA(true, TEMA),
        C.UI_THEME_BOTTOM_NAV_COLOR to Quitado.vuelveA(true, TEMA),
        C.UI_THEME_MATERIAL3 to Quitado.vuelveA(true, TEMA),
        // La pantalla con la que abre la app.
        "ui_startonfollowed" to Quitado.vuelveA("2", "La app abre siempre en el Inicio de Reswitch (pregunta 12 de «Espera por ti»).", loNecesitaReswitch = true),
        // Chat técnico.
        "chat_use_websocket" to Quitado.vuelveA(true, CHAT_TECNICO),
        "chat_use_ssl" to Quitado.vuelveA(true, CHAT_TECNICO),
        "chat_pubsub_enabled" to Quitado.vuelveA(true, CHAT_TECNICO),
        "chat_recent_messages_url" to Quitado.vuelveA("https://recent-messages.robotty.de/api/v2/recent-messages/\$channel", CHAT_TECNICO),
        C.CHAT_IMAGE_LIBRARY to Quitado.seQueda("Con qué pieza se cargan las imágenes del chat: cambiarlo solo puede romperlo. La elige la app según el móvil (los Android viejos no leen WebP)."),
    )
}
