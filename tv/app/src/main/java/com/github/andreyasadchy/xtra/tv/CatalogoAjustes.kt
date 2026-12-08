package com.github.andreyasadchy.xtra.tv

import com.github.andreyasadchy.xtra.util.C

/**
 * Todos los Ajustes del móvil en un solo sitio (objetivo «Móvil nuevo», 10): qué pantallas hay, qué filas lleva cada
 * una, en qué clave de Xtra guarda cada fila (la misma que usaba Xtra, para que su motor la siga leyendo y nadie pierda
 * lo que tenía puesto) y su valor de fábrica. De aquí salen las pantallas (`AjustesActivity`), lo que se esconde en los
 * ajustes de Xtra (`AjustesMovil`) y la prueba que vigila que no falte ninguno (`CatalogoAjustesTest`).
 *
 * Sin nada de Android: así la prueba lo lee en el PC.
 */
object CatalogoAjustes {

    /** Lo que necesita una fila para verse: si el aparato no lo tiene, no sale (como en Xtra). */
    enum class Requisito { VENTANA_FLOTANTE, ANDROID_9, ANDROID_12 }

    /** Lo que hace Xtra al cambiar un ajuste, además de guardarlo. */
    enum class Efecto {
        /** Pide el permiso de avisar y empieza o para la vigilancia de directos (`SettingsViewModel.toggleNotifications`). */
        AVISOS_DE_DIRECTOS,

        /** Al encenderlo, pide a Android ser administrador del dispositivo para poder bloquear la pantalla. */
        PERMISO_DE_BLOQUEO,
    }

    /** Filas que hacen algo al tocarlas, sin guardar nada. */
    enum class Accion { OLVIDAR_POSICIONES, IMPORTAR_DESCARGAS, ADMINISTRADOR_DEL_DISPOSITIVO }

    /** Filas hechas a mano en `AjustesActivity` (servidor, cuenta…): llevan su propia lógica. */
    enum class Propia { SERVIDOR, DIRECCION, CUENTA, CALIDAD_2K, ACTUALIZAR_SOLA, ACERCA_DE, LOS_DE_XTRA }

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

    /** Una de varias opciones (valor guardado → nombre que se enseña). */
    class Eleccion(
        clave: String, titulo: String, val valor: String, val opciones: List<Pair<String, String>>, ico: Ico? = null,
    ) : Ajuste(clave, titulo, null, ico, null) {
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
    ) : Ajuste(clave, titulo, explicacion, ico, null) {
        override val deFabrica get() = valor
    }

    /** Las velocidades que ofrece el reproductor: una por línea. */
    class Velocidades(clave: String, titulo: String, val valor: String, ico: Ico? = null) :
        Ajuste(clave, titulo, null, ico, null) {
        override val deFabrica get() = valor
    }

    class Hacer(val accion: Accion, clave: String, titulo: String, explicacion: String?, ico: Ico? = null) :
        Ajuste(clave, titulo, explicacion, ico, null)

    class Abrir(val pantalla: Pantalla, clave: String?, titulo: String, explicacion: String?, ico: Ico? = null) :
        Ajuste(clave, titulo, explicacion, ico, null)

    class Propio(val cual: Propia, clave: String? = null) : Ajuste(clave, "", null, null, null)

    class Bloque(val titulo: String, val filas: List<Ajuste>)

    class Pantalla(val titulo: String, bloques: () -> List<Bloque>) {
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
                    Interruptor(C.PLAYER_USE_BACKGROUND_AUDIO_TRACK, "Pasar a solo audio", false, "Gasta menos datos y batería", Ico.Auriculares),
                    Interruptor(C.PLAYER_DISABLE_BACKGROUND_VIDEO, "No pintar la imagen", true, "Sigue sonando, pero sin dibujar el vídeo", Ico.OjoTachado),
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
                    Propio(Propia.CALIDAD_2K, C.TOKEN_SUPPORTED_CODECS),
                    Interruptor(C.PLAYER_HIDE_ADS, "Tapar la imagen durante los anuncios", false, "El sonido del anuncio sigue", Ico.VideoTachado),
                    Interruptor(C.PLAYER_SHOW_STREAM_NOTIFICATION_SEEKBAR, "Barra de avance en la notificación", true, null, Ico.Campana),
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
                    Interruptor(C.PLAYER_ROUNDED_CORNER_PADDING, "Apartar de las esquinas redondeadas", false, "Para que no se corten los botones", Ico.Movil, Requisito.ANDROID_12),
                    Interruptor(C.PLAYER_MOVE_FREELY, "Mover el reproductor pequeño libremente", false, "Si no, se queda en una esquina", Ico.Mover),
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

    val PRINCIPAL = Pantalla("Ajustes") {
        listOf(
            Bloque("Audio recuperado", listOf(Propio(Propia.SERVIDOR), Propio(Propia.DIRECCION))),
            Bloque("Cuenta", listOf(Propio(Propia.CUENTA))),
            Bloque(
                "Reproducción",
                listOf(
                    Eleccion(C.PLAYER_DEFAULT_QUALITY, "Calidad al empezar", "saved", calidades, Ico.Video),
                    Eleccion(C.PLAYER_DEFAULT_CELLULAR_QUALITY, "Calidad con datos móviles", "saved", calidades, Ico.Senal),
                    Interruptor(C.PLAYER_BACKGROUND_AUDIO, "Seguir sonando al salir de la app", true, null, Ico.Auriculares),
                    Interruptor(C.PLAYER_BACKGROUND_AUDIO_LOCKED, "Seguir sonando con la pantalla apagada", true, null, Ico.Candado),
                    Interruptor(C.PLAYER_PICTURE_IN_PICTURE, "Ventana flotante al salir de la app", true, null, Ico.Flotante, Requisito.VENTANA_FLOTANTE),
                    Abrir(REPRODUCTOR, null, "Reproductor", "Segundo plano, pausas, saltos y directos", Ico.Engranaje),
                    Abrir(BOTONES, "player_button_settings", "Botones del reproductor", "Qué botones y qué menú se ven", Ico.Botones),
                ),
            ),
            Bloque(
                "Avisos",
                listOf(Interruptor("live_notifications_enabled", "Avisar cuando empieza un directo", false, "De los canales que sigues", Ico.Campana, efecto = Efecto.AVISOS_DE_DIRECTOS)),
            ),
            Bloque(
                "Más",
                listOf(
                    Abrir(DESCARGAS, "download_settings", "Descargas", "A la vez, solo con wifi y grabar directos", Ico.Descarga),
                    Propio(Propia.LOS_DE_XTRA),
                ),
            ),
            Bloque("Aplicación", listOf(Propio(Propia.ACTUALIZAR_SOLA, C.UPDATE_CHECK_ENABLED), Propio(Propia.ACERCA_DE))),
        )
    }

    /** Todas las filas de todas las pantallas. */
    val todas: List<Ajuste> by lazy {
        listOf(PRINCIPAL, REPRODUCTOR, CARGA, BOTONES, MENU, DESCARGAS).flatMap { p -> p.bloques.flatMap { it.filas } }
    }

    /** Las claves de Xtra que están en nuestros Ajustes. */
    val claves: Set<String> by lazy { todas.mapNotNull { it.clave }.toSet() }

    // ----- Lo que se queda para el lote 2 («Todos los ajustes» sigue abriendo estos en Xtra) -----

    private val PANTALLAS_DEL_LOTE_2 = setOf("chat_preferences.xml", "ui_preferences.xml")
    private val FILAS_DEL_LOTE_2 = setOf(
        C.UI_DRAW_BEHIND_CUTOUTS, "ui_settings", "chat_settings", "check_updates", "backup_settings", "restore_settings",
    )

    /** Lo que aún está solo en los ajustes de Xtra, hasta el lote 2 de «Todos los ajustes». */
    fun pendiente(archivo: String, clave: String) = archivo in PANTALLAS_DEL_LOTE_2 || clave in FILAS_DEL_LOTE_2

    // ----- Lo quitado, con su valor seguro (decidido por el usuario el 2026-12-08, `docs/PLAN.md`) -----

    private const val INTERMEDIARIOS = "Reswitch pide los directos con tu sesión para tener 1440p, sin intermediarios."
    private const val DEPURAR = "De «Depurar»: para programadores."
    private const val TOKEN_API = "De «Token de la API»: técnico, y enseñaba tus claves de Twitch. La cuenta va en «Cuenta»."
    private const val SESION = "Es tu sesión de Twitch: la escribe la app al entrar y al salir de la cuenta."
    private const val TEMA = "Reswitch es solo oscuro, con su aspecto; las pantallas de Xtra que quedan se irán sustituyendo."
    private const val CHAT = "Cómo se conecta el chat: cambiarlo solo puede romperlo."
    private const val ACTUALIZAR = "Reswitch lo deja fijo: mira cada día en sus propias versiones."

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
        C.THEME to Quitado.vuelveA("0", "$TEMA «Oscuro», sin los colores del fondo de pantalla (`docs/DISENO.md`)."),
        C.UI_THEME_FOLLOW_SYSTEM to Quitado.vuelveA(false, TEMA),
        C.UI_THEME_DARK_ON to Quitado.vuelveA("0", TEMA),
        C.UI_THEME_DARK_OFF to Quitado.vuelveA("2", TEMA),
        C.UI_THEME_ROUNDED_CORNERS to Quitado.vuelveA("0", TEMA),
        C.UI_THEME_REDUCED_PADDING to Quitado.vuelveA(false, TEMA),
        C.UI_THEME_COMPACT_TEXT to Quitado.vuelveA(false, TEMA),
        C.UI_THEME_APPBAR_LIFT to Quitado.vuelveA(true, TEMA),
        C.UI_THEME_BOTTOM_NAV_COLOR to Quitado.vuelveA(true, TEMA),
        C.UI_THEME_MATERIAL3 to Quitado.vuelveA(true, TEMA),
        // Chat técnico.
        "chat_use_websocket" to Quitado.vuelveA(true, CHAT),
        "chat_use_ssl" to Quitado.vuelveA(true, CHAT),
        "chat_pubsub_enabled" to Quitado.vuelveA(true, CHAT),
        "chat_recent_messages_url" to Quitado.vuelveA("https://recent-messages.robotty.de/api/v2/recent-messages/\$channel", CHAT),
        C.CHAT_IMAGE_LIBRARY to Quitado.seQueda("Con qué pieza se cargan las imágenes del chat: cambiarlo solo puede romperlo. La elige la app según el móvil (los Android viejos no leen WebP)."),
    )
}
