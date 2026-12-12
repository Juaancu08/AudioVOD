package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import android.os.SystemClock
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.github.andreyasadchy.xtra.util.prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Para los guardados que no deben cortarse al cerrar un vídeo (por dónde ibas). */
private val guardados = CoroutineScope(SupervisorJob() + Dispatchers.IO)

data class Calidad(val grupo: TrackGroup, val indice: Int, val alto: Int, val fps: Float, val bitrate: Int, val codecs: String?) {
    val nombre: String
        get() = "${alto}p" + (if (fps > 31f) fps.roundToInt().toString() else "")
    val formato: String
        get() = when {
            codecs == null -> ""
            codecs.startsWith("hev") || codecs.startsWith("hvc") -> "HEVC"
            codecs.startsWith("av01") -> "AV1"
            codecs.startsWith("avc") -> "H.264"
            else -> ""
        }
}

/**
 * Estado y lógica del reproductor: vídeo de Twitch y, si hay grabación, el audio del servidor.
 *
 * Modos de carga:
 *  - PISTA: nuestra grabación va como pista de audio de la propia lista de Twitch y comparte su reloj (lo normal).
 *  - COMBINADA: dos fuentes unidas, cada una con su reloj; respaldo si la lista de Twitch no admite el modo anterior.
 *  - TWITCH: solo Twitch (sin grabación, por elección del usuario, o mientras se cruza un hueco de la grabación).
 *
 * Es el motor del reproductor único: el reproductor es el del servicio de Xtra ([MotorServicio]), que llega al
 * conectarse ([player] es null hasta entonces); la grabación y qué suena en cada momento, de [AudioServidor], lo mismo
 * que en el móvil.
 */
@OptIn(UnstableApi::class)
class EstadoReproductor(
    private val context: Context,
    private val repo: Repositorio,
    val medio: Medio,
    private val scope: CoroutineScope,
    /** Con él (el móvil), el servicio enseña su notificación y se puede seguir oyendo fuera de la app. */
    avisoServicio: MotorServicio.Aviso? = null,
) {
    private enum class Modo { PISTA, COMBINADA, TWITCH }

    private val tele = TemaMovil.esTele(context)

    /** Cómo se nombra el aparato en las calidades que no puede reproducir. */
    private val aparato = if (tele) "esta tele" else "este móvil"

    /** Los Ajustes del reproductor, leídos al abrir el vídeo: lo que hace aquí cada uno, en [AjustesReproductor]. */
    val ajustes: AjustesReproductor = repo.ajustesReproductor()

    /** La calidad al empezar ya se ha puesto (solo la primera vez que llegan las calidades). */
    private var calidadPuesta = false

    var posicion by mutableLongStateOf(0L)
    private val vod = medio as? Medio.Vod
    /** La grabación de este VOD: la que se sabía al abrirlo o, si no, la que busca la primera carga en el índice. */
    private var grabacion: Grabacion? = vod?.grabacion
    /** La primera carga ya buscó la grabación (`ReglasMotor.grabacion`): no se vuelve a buscar al recargar. */
    private var grabacionBuscada = false
    private val desdeInicio: Boolean = vod?.desdeInicio == true

    /** Es un directo en vivo: no hay barra de tiempo ni posición que guardar. */
    val enVivo: Boolean = medio is Medio.EnVivo

    val titulo: String = when (medio) {
        is Medio.Vod -> medio.video.titulo
        is Medio.EnVivo -> medio.directo.titulo.ifBlank { medio.directo.canalNombre }
        // Un clip abierto desde un enlace puede llegar sin título: al menos dice qué es.
        is Medio.Recorte -> medio.clip.titulo.ifBlank { "Clip" }
    }
    val subtitulo: String = when (medio) {
        // Canal, juego y el día del directo, como en `TeleReproductor` («[canal] · [juego] · 22 nov»).
        is Medio.Vod -> listOfNotNull(
            medio.video.canalNombre.takeIf { it.isNotBlank() },
            medio.video.juego?.takeIf { it.isNotBlank() },
            diaCorto(iso = medio.video.creado).takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        is Medio.EnVivo -> listOfNotNull(medio.directo.canalNombre, medio.directo.juego).filter { it.isNotBlank() }.joinToString(" · ")
        is Medio.Recorte -> listOfNotNull(medio.clip.canalNombre, medio.clip.juego, "Clip".takeIf { medio.clip.titulo.isNotBlank() })
            .filter { it.isNotBlank() }.joinToString(" · ")
    }

    var velocidad by mutableStateOf(1f)

    /** Se está moviendo por la barra (hay un salto pendiente de aplicar). */
    var buscando by mutableStateOf(false)

    /**
     * Si el vídeo debe sonar: lo que se ha pedido (Play, pausa, salir con «Seguir sonando» apagado, el temporizador),
     * aunque el reproductor aún no esté o esté cargando. Cada carga lo respeta. El móvil lo pone en false al volver a
     * abrir un vídeo que se cerró en pausa.
     */
    var quiereSonar by mutableStateOf(true)

    /**
     * Si puede ponerse a sonar ahora (el móvil: la app a la vista o, fuera, con «Seguir sonando»). Cada carga lo mira
     * antes de sonar: Android puede abrir el reproductor justo cuando se apaga la pantalla y no avisarle de que sale.
     */
    var puedeSonar: (() -> Boolean)? = null

    /** Lo que suena al acabar una carga: lo pedido, si se puede ([puedeSonar]); si no, queda en pausa. */
    private fun sonarAlCargar(): Boolean {
        quiereSonar = ReglasMotor.sonarAlCargar(quiereSonar, puedeSonar?.invoke())
        return quiereSonar
    }

    /** Avisos para el chat del VOD: el vídeo ha saltado a otra posición o ha cambiado de velocidad. */
    var alSaltar: ((Long) -> Unit)? = null
    var alCambiarVelocidad: ((Float) -> Unit)? = null

    /** Posición para el chat del VOD; se lee desde otros hilos. */
    @Volatile
    var posicionChat: Long = 0L
    /** Recargas seguidas tras un fallo sin que el vídeo pase del sitio del fallo (`ReglasMotor.alFallar`). */
    private var reintentos = 0
    /** Dónde falló por última vez (para saber cuándo volver los reintentos a cero, `ReglasMotor.reintentosAlDia`). */
    private var posFallo = 0L

    var duracion by mutableLongStateOf(
        when (medio) {
            is Medio.Vod -> medio.video.duracion * 1000L
            is Medio.Recorte -> medio.clip.duracion * 1000L
            is Medio.EnVivo -> 0L
        }
    )
    var reproduciendo by mutableStateOf(false)
    var cargando by mutableStateOf(true)
    var error by mutableStateOf<String?>(null)
    /** Aviso flotante (la caída del servidor, «Sigues donde lo dejaste»); la pantalla lo quita al pasar su tiempo. */
    var aviso by mutableStateOf<CaraReproductor.Aviso?>(null)
    var tramos by mutableStateOf<List<Tramo>>(emptyList())
        private set

    /** Los tramos silenciados con su color para la barra: recuperados por la grabación o sin grabación. */
    var tramosBarra by mutableStateOf<List<CaraReproductor.TramoBarra>>(emptyList())
        private set
    var terminado by mutableStateOf(false)

    /** Xtra ha vuelto a coger el reproductor del servicio (la interfaz de móvil abierta en la tele): hay que salir. */
    var cerrado by mutableStateOf(false)
        private set

    /** Hay grabación del servidor utilizable para este vídeo. */
    var hayServidor by mutableStateOf(grabacion != null)

    /** El servidor tiene la grabación de este vídeo, aunque ahora no se pueda usar (se ha caído). */
    var hayGrabacion by mutableStateOf(grabacion != null)
        private set

    /** El usuario quiere oír el audio del servidor (por defecto sí). */
    var usarServidor by mutableStateOf(true)
        private set

    /** El audio del servidor está en uso: hay grabación que funciona y el usuario lo quiere (la insignia y la leyenda). */
    val servidorEnUso: Boolean get() = hayServidor && usarServidor

    /** Hay grabación, pero apartada (el interruptor apagado o el servidor caído): la leyenda no dice «sin grabación». */
    val grabacionApartada: Boolean get() = hayGrabacion && !servidorEnUso

    /** Lo que suena ahora mismo viene del servidor. */
    var suenaServidor by mutableStateOf(false)

    /** El vídeo trae subtítulos, y si se ven ahora (`ponerSubtitulos`). */
    var haySubtitulos by mutableStateOf(false)
        private set
    var subtitulosPuestos by mutableStateOf(false)
        private set

    var calidades by mutableStateOf<List<Calidad>>(emptyList())
    var calidadFija by mutableStateOf<Calidad?>(null)
    var calidadActual by mutableStateOf("")

    /** Calidades que existen pero no se pueden elegir (las niega Twitch o no las decodifica el aparato), con el motivo. */
    var negadas by mutableStateOf<List<Negada>>(emptyList())
    private var negadasTwitch: List<Negada> = emptyList()

    private var modo = Modo.TWITCH
    private var audio: AudioServidor? = null
    private var eleccion: EleccionAudio? = null
    private var grupoServidor: TrackGroup? = null
    private var grupoTwitch: TrackGroup? = null
    private var objetivo: Long? = null
    private var trabajoSalto: Job? = null
    private var trabajoCarga: Job? = null
    private var ultimoGuardado = 0L
    /** No se pudo pedir la grabación al abrir el vídeo (el servidor no respondía): no se vuelve a pedir. */
    private var sinGrabacion = false
    /** La grabación llegó pero no se puede colocar en el VOD (no hay lista de audio): no recupera ningún tramo. */
    private var sinLista = false
    private var liberado = false

    private val http = DefaultDataSource.Factory(
        context,
        DefaultHttpDataSource.Factory()
            .setUserAgent("AudioVOD-TV")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(20000),
    )

    /** El reproductor del servicio de Xtra; null hasta que se conecta (unos milisegundos al abrir). */
    var player by mutableStateOf<ExoPlayer?>(null)
        private set

    private val conexion = MotorServicio.Conexion(
        context,
        alConectar = ::enganchar,
        alFallar = {
            error = "No se ha podido reproducir el vídeo"
            cargando = false
        },
        mandos = object : MotorServicio.Mandos {
            // Los botones de la notificación y de los auriculares saltan aquí, como los de la pantalla.
            override fun saltar(ms: Long) = this@EstadoReproductor.saltar(ms)
            // La barra de la notificación: como un salto a un tramo, sin pulsaciones pendientes.
            override fun ir(ms: Long) = irA(ms)
            // Su velocidad, como la de la pantalla: así lo sabe el chat del VOD.
            override fun velocidad(v: Float) = elegirVelocidad(v)
            // «Apagar a una hora» del servicio pausa aquí, donde iba, sin vaciar el reproductor.
            override fun dormir() = pausar()
            override fun perder() = this@EstadoReproductor.perder()
        },
        aviso = avisoServicio?.let { conAudio(it) },
    )

    /** La notificación con qué audio suena junto al canal ([CaraReproductor.audioNotificacion]). */
    private fun conAudio(a: MotorServicio.Aviso) = MotorServicio.Aviso(
        a.titulo,
        CaraReproductor.lineaNotificacion(a.canal, CaraReproductor.audioNotificacion(enVivo, hayGrabacion, servidorEnUso)),
        a.imagen,
    )

    /** Tiene al día la notificación con qué audio suena; se para al soltar el reproductor. */
    private val vigilaAviso: Job? = if (avisoServicio == null) null else scope.launch {
        // Si cambia el audio (el interruptor, la caída del servidor), la notificación lo dice al momento.
        snapshotFlow { conAudio(avisoServicio).canal }.drop(1).distinctUntilChanged().collect {
            conexion.avisar(conAudio(avisoServicio))
        }
    }

    private val escucha = object : Player.Listener {
        override fun onTracksChanged(tracks: Tracks) {
            var servidor: TrackGroup? = null
            var twitch: TrackGroup? = null
            val vistas = mutableListOf<Calidad>()
            val noAparato = mutableListOf<Negada>()
            for (g in tracks.groups) {
                when (g.type) {
                    C.TRACK_TYPE_AUDIO -> {
                        // En una fuente combinada, los grupos de la segunda fuente (la nuestra) llevan el prefijo «1:».
                        if (modo == Modo.COMBINADA && g.mediaTrackGroup.id.startsWith("1:")) servidor = g.mediaTrackGroup
                        else if (twitch == null) twitch = g.mediaTrackGroup
                    }
                    C.TRACK_TYPE_VIDEO -> for (i in 0 until g.length) {
                        val f = g.getTrackFormat(i)
                        val c = Calidad(g.mediaTrackGroup, i, f.height, f.frameRate, f.bitrate, f.codecs)
                        if (g.isTrackSupported(i)) vistas.add(c)
                        else noAparato.add(Negada(c.nombre, "$aparato no puede con ${c.formato.ifBlank { "su formato" }}"))
                    }
                }
            }
            grupoServidor = servidor
            grupoTwitch = twitch
            val conTexto = tracks.groups.any { it.type == C.TRACK_TYPE_TEXT }
            if (conTexto && !haySubtitulos && !tele) {
                // La primera vez que llegan, como se dejaron (`PLAYER_SUBTITLES_ENABLED`, la clave de Xtra).
                haySubtitulos = true
                ponerSubtitulos(context.prefs().getBoolean(com.github.andreyasadchy.xtra.util.C.PLAYER_SUBTITLES_ENABLED, false))
            }
            haySubtitulos = conTexto
            subtitulosPuestos = tracks.groups.any { it.type == C.TRACK_TYPE_TEXT && it.isSelected }
            calidades = vistas.sortedWith(compareByDescending<Calidad> { it.alto }.thenByDescending { it.fps }.thenByDescending { it.bitrate })
            // «Calidad al empezar», la primera vez que se conocen las calidades.
            if (!calidadPuesta && calidades.isNotEmpty()) {
                calidadPuesta = true
                ajustes.calidadInicial(calidades.map { it.alto to it.fps })?.let { calidadFija = calidades[it] }
            }
            negadas = (negadasTwitch + noAparato).distinctBy { it.nombre }.filter { n -> vistas.none { it.nombre == n.nombre } }
            Log.i(
                "AudioVOD",
                "calidades: " + calidades.joinToString { it.nombre + "/" + it.formato } +
                    " · no disponibles: " + negadas.joinToString { it.nombre + " (" + it.motivo + ")" }
            )
            aplicarPistas()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            reproduciendo = isPlaying
        }

        // Lo que pausa o pone en marcha el reproductor por su cuenta (la notificación, los auriculares, otra app con
        // sonido) también cuenta como lo pedido.
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            quiereSonar = playWhenReady
        }

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            posicionChat = newPosition.positionMs
            alSaltar?.invoke(newPosition.positionMs)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            cargando = playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE
            if (playbackState == Player.STATE_READY) {
                // En un directo, enganchado otra vez al vivo; en un VOD, cuando pasa del sitio del fallo (`tic`).
                if (enVivo) reintentos = 0
                val p = player
                if (!enVivo && p != null && p.duration > 0) duracion = p.duration
            }
            terminado = playbackState == Player.STATE_ENDED
        }

        override fun onPlayerError(e: PlaybackException) {
            // Otro vídeo abierto después ya tiene el reproductor: su fallo no es de este.
            if (!conexion.esSuyo()) return
            posFallo = player?.currentPosition ?: posFallo
            val delServidor = EleccionAudio.delServidor(direcciones(e), repo.servidor)
            // Sin la causa entera: llevaría la dirección del servidor al registro.
            Log.w("AudioVOD", "error de reproducción en modo $modo (del servidor: $delServidor): ${e.errorCodeName}")
            when (ReglasMotor.alFallar(delServidor, modo != Modo.TWITCH, eleccion?.caido == true, reintentos)) {
                ReglasMotor.Respuesta.A_TWITCH -> {
                    // Si falla nuestro audio, se sigue solo con Twitch para no dejar al usuario sin vídeo.
                    eleccion?.caer(true)
                    hayServidor = false
                    pintarTramos()
                    aviso = CaraReproductor.avisoSinServidor()
                    recargar()
                }
                // Un corte de red, un trozo de Twitch, un directo que se queda atrás: otra vez en el mismo punto, con
                // el mismo audio.
                ReglasMotor.Respuesta.RECARGAR -> {
                    reintentos++
                    recargarTras(ReglasMotor.esperaReintento(reintentos, enVivo))
                }
                ReglasMotor.Respuesta.ERROR ->
                    error = if (enVivo) "El directo se ha cortado o ha terminado" else "No se ha podido reproducir el vídeo"
            }
        }
    }

    /** Con el reproductor del servicio ya conectado: se prepara como lo quiere la tele y se abre el vídeo. */
    private fun enganchar(p: ExoPlayer) {
        if (liberado) return
        (p.trackSelector as? DefaultTrackSelector)?.let { ts ->
            ts.setParameters(
                ts.buildUponParameters()
                    // El 1440p va en HEVC y el resto en H.264: se permite pasar de uno a otro según la conexión.
                    .setAllowVideoMixedMimeTypeAdaptiveness(true)
                    .apply {
                        // La interfaz de la tele es de 1080p aunque el panel sea 4K: no limitar el vídeo a ese tamaño. En
                        // el móvil, la automática sí se queda en el tamaño de la pantalla (gasta menos datos y batería).
                        if (tele) clearViewportSizeConstraints()
                    }
            )
        }
        // Por si Xtra lo dejó en «solo audio»: al abrir un vídeo siempre se enseña la imagen.
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false).build()
        // El volumen que se eligió en el reproductor del móvil (`PLAYER_VOLUME`, el de Xtra); en la tele, siempre entero.
        p.volume = if (tele) 1f else context.prefs().getInt(com.github.andreyasadchy.xtra.util.C.PLAYER_VOLUME, 100) / 100f
        p.setPlaybackSpeed(velocidad)
        p.addListener(escucha)
        player = p
        trabajoCarga = scope.launch { cargar(null) }
    }

    /**
     * Los tramos con su color. Sin el audio del servidor (no se pudo pedir, se ha caído o no se puede colocar en el VOD)
     * no se recupera ninguno: `CaraReproductor.tramos` con los huecos sin saber. Mientras se pide, como si los
     * recuperara todos.
     */
    private fun pintarTramos() {
        tramosBarra = CaraReproductor.tramos(tramos, hayGrabacion, CaraReproductor.huecosBarra(sinLista || sinGrabacion, servidorEnUso, audio?.huecos))
    }

    /**
     * Hay una carga en marcha (al abrir, al recargar, esperando para reintentar): la posición del reproductor aún no es
     * la del vídeo.
     */
    val cargandoVideo: Boolean get() = trabajoCarga?.isActive == true

    /** «Volver a cargar» (el móvil): el mismo vídeo, por donde iba, con los reintentos desde cero. */
    fun volverACargar() {
        reintentos = 0
        recargar()
    }

    /** Sonando fuera de la app con «No pintar la imagen»: sin dibujar el vídeo, y otra vez con él al volver. */
    fun sinImagen(sin: Boolean) {
        val p = player ?: return
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, sin).build()
    }

    private fun recargar() = recargarTras(0)

    /** Vuelve a cargar el vídeo por donde iba, tras [esperaMs] (los reintentos tras un fallo). */
    private fun recargarTras(esperaMs: Long) {
        val player = player ?: return
        val pos = objetivo ?: player.currentPosition
        trabajoCarga?.cancel()
        trabajoCarga = scope.launch {
            if (esperaMs > 0) delay(esperaMs)
            cargar(pos)
        }
    }

    /** Las direcciones de lo que falló, por toda la cadena del error: para saber si es de tu servidor. */
    private fun direcciones(e: Throwable): List<String> =
        generateSequence(e) { it.cause }.take(12).mapNotNull {
            (it as? HttpDataSource.HttpDataSourceException)?.dataSpec?.uri?.toString() ?: (it as? FuenteAvod.Fallo)?.direccion
        }.toList()

    private suspend fun cargar(reanudarEn: Long?) {
        val player = player ?: return
        // Tras cada espera: si se ha cerrado o Xtra se ha quedado el reproductor, esta carga ya no toca nada.
        fun fuera() = liberado || this.player !== player
        error = null
        cargando = true
        try {
            when (medio) {
                is Medio.EnVivo -> {
                    modo = Modo.TWITCH
                    val url = repo.urlDirecto(medio.directo.canalLogin)
                    if (fuera()) return
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .clearOverridesOfType(C.TRACK_TYPE_AUDIO).clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false).build()
                    // «Carga del vídeo» → En directo: cuánto ir por detrás y entre qué velocidades corregir.
                    val d = ajustes.directo
                    val vivo = MediaItem.LiveConfiguration.Builder().apply {
                        d.retrasoMs?.let { setTargetOffsetMs(it) }
                        d.velocidadMinima?.let { setMinPlaybackSpeed(it) }
                        d.velocidadMaxima?.let { setMaxPlaybackSpeed(it) }
                    }.build()
                    player.setMediaSource(
                        HlsMediaSource.Factory(http).createMediaSource(MediaItem.Builder().setUri(url).setLiveConfiguration(vivo).build())
                    )
                    player.prepare()
                    player.playWhenReady = sonarAlCargar()
                    return
                }
                is Medio.Recorte -> {
                    modo = Modo.TWITCH
                    val url = repo.urlClip(medio.clip.slug) ?: throw IllegalStateException("clip sin dirección")
                    if (fuera()) return
                    player.setMediaItem(MediaItem.fromUri(url))
                    player.prepare()
                    if (reanudarEn != null && reanudarEn > 0) player.seekTo(reanudarEn)
                    player.playWhenReady = sonarAlCargar()
                    return
                }
                is Medio.Vod -> {}
            }
            val video = vod!!.video
            // La lista del VOD en Twitch y, a la vez, la grabación si no se sabía al abrir (la tele, antes de que llegue
            // el índice al Inicio; el móvil, siempre): así la espera al índice no retrasa el vídeo. Los tramos se
            // cuentan cuando se sabe las dos cosas, para no decir «sin grabación» mientras se busca.
            val buscar = !grabacionBuscada
            var encontrada = grabacion
            val (url, analisis) = coroutineScope {
                val lista = async {
                    val url = repo.urlLista(video.id)
                    url to repo.analizarVod(url)
                }
                if (buscar) {
                    encontrada = ReglasMotor.grabacion(
                        video.id, grabacion,
                        pedir = { IndiceServidor.grabaciones(context) },
                        conocidas = { IndiceServidor.conocidas(context) },
                    )
                    Log.i("AudioVOD", "abre el VOD ${video.id}, con grabación: ${encontrada != null} (${if (vod.grabacion != null) "la sabía" else "buscada en el índice"})")
                }
                lista.await()
            }
            if (fuera()) return
            // Se da por buscada solo si la carga llega hasta aquí: si la lista falla o se cancela, la siguiente carga
            // vuelve a buscarla y pone al día lo que se enseña (leyenda, barra, notificación).
            if (buscar) {
                grabacion = encontrada
                grabacionBuscada = true
                hayGrabacion = encontrada != null
                hayServidor = encontrada != null
            }
            val grabacion = this.grabacion
            tramos = analisis.tramos
            pintarTramos()
            val sesionEnApp = repo.usuario != null
            negadasTwitch = analisis.negadas.map { n ->
                // La app tiene sesión guardada pero Twitch ha dado un permiso anónimo: la sesión ya no vale.
                if (sesionEnApp && !analisis.conSesion && n.motivo.startsWith("inicia")) n.copy(motivo = "Twitch no acepta la sesión guardada: ciérrala y vuelve a iniciarla")
                else n
            }
            Log.i("AudioVOD", "permiso de Twitch: sesión en la app=$sesionEnApp, sesión reconocida=${analisis.conSesion}, negadas=${negadasTwitch.size}")
            repo.guardarTramos(video.id, analisis.tramos)

            if (grabacion != null && audio == null && !sinGrabacion) {
                try {
                    audio = AudioServidor.preparar(repo, grabacion, video.duracion.toDouble())
                    sinLista = audio == null
                    eleccion = audio?.let { EleccionAudio(it.huecos) }
                    pintarTramos()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    // Una carga nueva ha sustituido a esta: no es que el servidor no responda.
                    throw e
                } catch (e: Exception) {
                    // Solo el tipo: el mensaje llevaría la dirección del servidor al registro.
                    Log.w("AudioVOD", "no se pudo pedir la grabación: ${e.javaClass.simpleName}")
                    sinGrabacion = true
                    aviso = CaraReproductor.avisoSinServidor()
                }
            }
            hayServidor = audio != null && eleccion?.caido != true
            pintarTramos()
            val inicio = reanudarEn ?: vod.desde ?: repo.inicio(video.id, ajustes, desdeInicio)
            if (fuera()) return
            // Al abrirlo por donde ibas, se dice (si no hay ya un aviso más importante, como la caída del servidor).
            if (reanudarEn == null && aviso == null) aviso = CaraReproductor.avisoSeguir(inicio)

            val audio = audio
            val conServidor = hayServidor && audio != null && eleccion?.servidor(inicio, usarServidor) == true
            val maestra = if (conServidor) audio!!.maestra(analisis) else null
            val parametros = player.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO).clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            when {
                conServidor && maestra != null -> {
                    modo = Modo.PISTA
                    val contenido = audio!!.contenido(maestra)
                    val fabrica = FuenteAvod.Fabrica(http) { contenido }
                    player.trackSelectionParameters = parametros.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false).build()
                    player.setMediaSource(
                        HlsMediaSource.Factory(fabrica).createMediaSource(
                            MediaItem.Builder().setUri(FuenteAvod.URI_MAESTRA).setMimeType(MimeTypes.APPLICATION_M3U8).build()
                        )
                    )
                }
                conServidor -> {
                    modo = Modo.COMBINADA
                    val twitch = HlsMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(url))
                    // Los trozos, con el permiso del aparato (sin marcas: aquí no hace falta la etiqueta).
                    val conPermiso = FuenteAvod.Fabrica(http, emptyMap(), repo.servidor, emptyMap(), repo.llave())
                    val propio = HlsMediaSource.Factory(conPermiso).createMediaSource(
                        MediaItem.Builder().setUri(audio!!.lista.uriDatos).setMimeType(MimeTypes.APPLICATION_M3U8).build()
                    )
                    // El audio se activa en cuanto se conocen las pistas, ya con la del servidor elegida.
                    player.trackSelectionParameters = parametros.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
                    player.setMediaSource(MergingMediaSource(twitch, propio))
                }
                else -> {
                    modo = Modo.TWITCH
                    player.trackSelectionParameters = parametros.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false).build()
                    player.setMediaSource(HlsMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(url)))
                }
            }
            suenaServidor = modo != Modo.TWITCH
            Depuracion.modo = modo.name
            Log.d("AudioVOD", "carga: modo=$modo inicio=${inicio / 1000}s tramos=${tramos.size} huecos=${audio?.huecos?.size ?: 0}")
            player.prepare()
            ReglasMotor.salto(inicio, duracion, recarga = reanudarEn != null)?.let(player::seekTo)
            player.playWhenReady = sonarAlCargar()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("AudioVOD", "no se pudo abrir el vídeo: ${e.javaClass.simpleName}")
            // Al recargar tras un fallo (un corte de red que aún dura), se vuelve a probar con más espera cada vez.
            if (reanudarEn != null && reintentos < ReglasMotor.REINTENTOS) {
                reintentos++
                delay(ReglasMotor.esperaReintento(reintentos, enVivo))
                if (!fuera()) cargar(reanudarEn)
                return
            }
            error = when (medio) {
                is Medio.EnVivo -> "Este canal no está emitiendo ahora"
                is Medio.Recorte -> "No se ha podido abrir el clip"
                is Medio.Vod -> "No se ha podido abrir el vídeo en Twitch"
            }
            cargando = false
        }
    }

    private fun aplicarPistas() {
        val player = player ?: return
        val actual = player.trackSelectionParameters
        val b = actual.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (modo == Modo.COMBINADA) {
            (grupoServidor ?: grupoTwitch)?.let { b.addOverride(TrackSelectionOverride(it, 0)) }
        }
        calidadFija?.let { c ->
            calidades.firstOrNull { it.nombre == c.nombre }?.let { b.addOverride(TrackSelectionOverride(it.grupo, it.indice)) }
        }
        val nuevo = b.build()
        if (nuevo != actual) {
            player.trackSelectionParameters = nuevo
            Log.d("AudioVOD", "pistas: modo=$modo calidad=${calidadFija?.nombre ?: "auto"} calidades=${calidades.joinToString { it.nombre + "/" + it.formato }}")
        }
    }

    fun elegirCalidad(c: Calidad?) {
        calidadFija = c
        aplicarPistas()
        // «Calidad al empezar: la última que usaste».
        ajustes.calidadQueGuardar(c?.nombre)?.let(repo::guardarCalidad)
    }

    fun elegirVelocidad(v: Float) {
        velocidad = v
        player?.setPlaybackSpeed(v)
        alCambiarVelocidad?.invoke(v)
    }

    fun elegirAudio(servidor: Boolean) {
        if (usarServidor == servidor) return
        usarServidor = servidor
        pintarTramos()
        recargar()
    }

    /** Se llama varias veces por segundo: desde la pantalla en la tele, desde el modelo del reproductor en el móvil. */
    fun tic() {
        val player = player
        if (liberado || player == null || !conexion.esSuyo()) return
        if (objetivo == null) posicion = player.currentPosition
        if (reintentos > 0 && !enVivo && ReglasMotor.reintentosAlDia(posicion, posFallo)) reintentos = 0
        posicionChat = posicion
        player.videoFormat?.let { f ->
            calidadActual = "${f.height}p" + (if (f.frameRate > 31f) f.frameRate.roundToInt().toString() else "")
        }
        // Si la grabación tiene un hueco, se cruza con el audio de Twitch y se vuelve al nuestro al salir (`EleccionAudio`).
        // Con el reproductor vacío o parado (el temporizador de Xtra, un fallo) su posición 0 no cuenta.
        val conVideo = player.mediaItemCount > 0 && player.playbackState != Player.STATE_IDLE
        if (hayServidor && ReglasMotor.puedeCambiarAudio(conVideo, trabajoCarga?.isActive == true, objetivo != null)) {
            if (eleccion?.hayQueCambiar(posicion, suenaServidor, usarServidor) == true) {
                val deberia = !suenaServidor
                Log.i("AudioVOD", "${if (deberia) "fin del hueco" else "hueco"} en el segundo ${posicion / 1000}: suena ${if (deberia) "la grabación" else "Twitch"}")
                recargar()
            }
        }
        val ahora = System.currentTimeMillis()
        if (reproduciendo && ahora - ultimoGuardado > 10_000) guardar(forzar = false)
    }

    /** Guarda la posición en el aparato y la manda a tu cuenta de Twitch ([forzar]: al pausar o cerrar, ya). */
    fun guardar(forzar: Boolean = true) {
        ultimoGuardado = System.currentTimeMillis()
        // «Recordar dónde te quedaste» apagado: no se guarda ni en el aparato ni en Twitch (como el móvil).
        if (!ajustes.recordarPosicion) return
        // Al acabar el vídeo se guarda el principio, para que la próxima vez no «continúe» desde el final.
        val video = vod?.video ?: return
        val pos = if (terminado) 0L else player?.currentPosition ?: return
        if (pos <= 0 && !desdeInicio && !terminado) return
        // Aparte del alcance del vídeo: al cerrarlo, el alcance se acaba enseguida y no debe cortar este guardado.
        guardados.launch { repo.guardarPosicion(video, pos) }
        // Al acabar no se le manda nada a Twitch: así no se borra lo visto (la próxima vez empieza de nuevo igual).
        if (!terminado) repo.avisarTwitch(video.id, pos, forzar, video.duracion * 1000L)
    }

    fun alternar() {
        val player = player ?: return
        when (
            ReglasMotor.alPulsar(
                cargando = trabajoCarga?.isActive == true,
                conError = error != null,
                parado = player.playbackState == Player.STATE_IDLE,
                acabado = player.playbackState == Player.STATE_ENDED,
            )
        ) {
            // Mientras carga (o espera para reintentar): lo pedido cambia y la carga lo respeta al acabar.
            ReglasMotor.Pulsar.CAMBIAR_PEDIDO -> {
                quiereSonar = !quiereSonar
                player.playWhenReady = quiereSonar
            }
            // Con un error, o parado desde fuera (el botón de parar de la notificación): por donde iba, ya sonando.
            ReglasMotor.Pulsar.RECARGAR -> {
                quiereSonar = true
                reintentos = 0
                recargar()
            }
            // Acabado, vuelve a empezar (el móvil se queda en el vídeo al acabar; la tele sale de él).
            ReglasMotor.Pulsar.DESDE_EL_PRINCIPIO -> {
                player.seekTo(0)
                player.play()
            }
            ReglasMotor.Pulsar.ALTERNAR -> if (player.playWhenReady) player.pause() else player.play()
        }
    }

    /** Pausa, también mientras carga o antes de tener el reproductor: la carga lo respeta. */
    fun pausar() {
        quiereSonar = false
        player?.pause()
        guardar()
    }

    private val juntador = Saltos.Juntador({ SystemClock.elapsedRealtime() }) { ms, accion ->
        val trabajo = scope.launch { delay(ms); accion() }
        ({ trabajo.cancel() })
    }

    /** Salto relativo: la primera pulsación salta ya; las que vienen seguidas se juntan en un solo salto (Saltos). */
    fun saltar(deltaMs: Long) {
        // En un directo no hay duración: los botones de la notificación y de los auriculares no llevan al principio.
        if (enVivo) return
        Depuracion.pulsacion(deltaMs)
        val desde = objetivo ?: player?.currentPosition ?: return
        juntador.saltar(deltaMs, desde, alPedir = ::mostrar, aplicar = ::ir)
    }

    /** Salto directo a [ms] (los tramos silenciados): deja sin efecto las pulsaciones pendientes. */
    fun irA(ms: Long) {
        // En un directo no hay barra (la de la notificación tampoco lleva a ningún sitio).
        if (enVivo) return
        juntador.anular()
        ir(ms)
    }

    private fun limitado(ms: Long) = ms.coerceIn(0, (duracion - 2000).coerceAtLeast(0))

    /** Enseña ya el destino, aunque el salto aún espere a juntarse con otras pulsaciones. */
    private fun mostrar(ms: Long) {
        objetivo = limitado(ms)
        posicion = objetivo!!
        buscando = true
    }

    private fun ir(ms: Long) {
        val destino = limitado(ms)
        mostrar(destino)
        trabajoSalto?.cancel()
        trabajoSalto = scope.launch {
            player?.seekTo(destino)
            objetivo = null
            delay(700)
            buscando = false
        }
    }

    fun tramoActual(): Tramo? {
        val s = posicion / 1000.0
        return tramos.firstOrNull { s >= it.inicio && s < it.fin }
    }

    fun tramoSiguiente() {
        val s = posicion / 1000.0
        tramos.firstOrNull { it.inicio > s + 1 }?.let { irA((it.inicio * 1000).toLong()) }
    }

    fun tramoAnterior() {
        val s = posicion / 1000.0
        tramos.lastOrNull { it.inicio < s - 5 }?.let { irA((it.inicio * 1000).toLong()) }
    }

    /** «Ir al directo»: vuelve al borde del directo. */
    fun irAlDirecto() {
        player?.seekToDefaultPosition()
    }

    /** El volumen del reproductor (0 a 1), del diálogo «Volumen» de Xtra. */
    fun cambiarVolumen(v: Float) {
        player?.volume = v.coerceIn(0f, 1f)
    }

    /**
     * Enciende o apaga los subtítulos, como Xtra (`toggleSubtitles`): encendidos, se elige a la fuerza la primera pista de
     * texto (si no, el reproductor solo pone las que vienen marcadas de fábrica). Cómo quedan lo dice `onTracksChanged`.
     */
    fun ponerSubtitulos(si: Boolean) {
        val p = player ?: return
        val b = p.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !si)
        if (si) p.currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_TEXT }?.let { b.setOverrideForType(TrackSelectionOverride(it.mediaTrackGroup, 0)) }
        p.trackSelectionParameters = b.build()
    }

    /**
     * «Apagar a una hora» del servicio (`ExoPlayerService.setSleepTimer`): con el vídeo sonando fuera de la app, el
     * servicio lo para cuando toca. Devuelve cuándo acababa el que hubiera (0 si ninguno); con [ms] ≤ 0 lo quita.
     */
    fun temporizadorServicio(ms: Long): Long = conexion.temporizador(ms)

    /** «Igualar el volumen» del servicio: [cambiar] lo enciende o apaga; si no, lo pone como se dejó. Si está encendido. */
    fun igualarVolumen(cambiar: Boolean): Boolean = conexion.igualar(cambiar)

    /** Xtra se ha quedado el reproductor: se guarda por dónde iba y se sale, sin tocar lo que ahora suena en Xtra. */
    private fun perder() {
        guardar()
        // Lo que estuviera en marcha ya no toca el reproductor, que es de Xtra.
        trabajoCarga?.cancel()
        trabajoSalto?.cancel()
        juntador.anular()
        player?.removeListener(escucha)
        player = null
        cerrado = true
    }

    fun liberar() {
        if (liberado) return
        guardar()
        liberado = true
        trabajoCarga?.cancel()
        vigilaAviso?.cancel()
        // El reproductor es del servicio: se para y se suelta, y el servicio se cierra con él (`MotorServicio.Conexion`);
        // si ya lo tiene otro vídeo abierto después, no se le toca nada.
        player?.let { p ->
            p.removeListener(escucha)
            if (conexion.esSuyo()) {
                p.stop()
                p.clearMediaItems()
            }
        }
        player = null
        conexion.soltar()
    }
}

