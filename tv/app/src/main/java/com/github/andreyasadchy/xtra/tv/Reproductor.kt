package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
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
import android.os.SystemClock
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
 */
@OptIn(UnstableApi::class)
class EstadoReproductor(
    private val context: Context,
    private val repo: Repositorio,
    val medio: Medio,
    private val scope: CoroutineScope,
) {
    private enum class Modo { PISTA, COMBINADA, TWITCH }

    /** Los Ajustes del reproductor, leídos al abrir el vídeo: lo que hace aquí cada uno, en [AjustesReproductor]. */
    val ajustes: AjustesReproductor = repo.ajustesReproductor()

    /** La calidad al empezar ya se ha puesto (solo la primera vez que llegan las calidades). */
    private var calidadPuesta = false

    var posicion by mutableLongStateOf(0L)
    private val vod = medio as? Medio.Vod
    private val grabacion: Grabacion? = vod?.grabacion
    private val desdeInicio: Boolean = vod?.desdeInicio == true

    /** Es un directo en vivo: no hay barra de tiempo ni posición que guardar. */
    val enVivo: Boolean = medio is Medio.EnVivo

    val titulo: String = when (medio) {
        is Medio.Vod -> medio.video.titulo
        is Medio.EnVivo -> medio.directo.titulo.ifBlank { medio.directo.canalNombre }
        is Medio.Recorte -> medio.clip.titulo
    }
    val subtitulo: String = when (medio) {
        is Medio.Vod -> listOfNotNull(medio.video.canalNombre.takeIf { it.isNotBlank() }, medio.video.juego).joinToString(" · ")
        is Medio.EnVivo -> listOfNotNull(medio.directo.canalNombre, medio.directo.juego).joinToString(" · ")
        is Medio.Recorte -> listOfNotNull(medio.clip.canalNombre, medio.clip.juego, "Clip").joinToString(" · ")
    }

    var velocidad by mutableStateOf(1f)

    /** Se está moviendo por la barra (hay un salto pendiente de aplicar). */
    var buscando by mutableStateOf(false)

    /** Avisos para el chat del VOD: el vídeo ha saltado a otra posición o ha cambiado de velocidad. */
    var alSaltar: ((Long) -> Unit)? = null
    var alCambiarVelocidad: ((Float) -> Unit)? = null

    /** Posición para el chat del VOD; se lee desde otros hilos. */
    @Volatile
    var posicionChat: Long = 0L
    private var reintentosVivo = 0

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

    /** Hay grabación del servidor utilizable para este vídeo. */
    var hayServidor by mutableStateOf(grabacion != null)

    /** El servidor tiene la grabación de este vídeo, aunque ahora no se pueda usar (se ha caído). */
    val hayGrabacion = grabacion != null

    /** El usuario quiere oír el audio del servidor (por defecto sí). */
    var usarServidor by mutableStateOf(true)

    /** Lo que suena ahora mismo viene del servidor. */
    var suenaServidor by mutableStateOf(false)

    var calidades by mutableStateOf<List<Calidad>>(emptyList())
    var calidadFija by mutableStateOf<Calidad?>(null)
    var calidadActual by mutableStateOf("")

    /** Calidades que existen pero no se pueden elegir (las niega Twitch o no las decodifica la tele), con el motivo. */
    var negadas by mutableStateOf<List<Negada>>(emptyList())
    private var negadasTwitch: List<Negada> = emptyList()

    private var modo = Modo.TWITCH
    private var huecos: List<Tramo> = emptyList()
    private var lista: ListaAudio? = null
    private var grupoServidor: TrackGroup? = null
    private var grupoTwitch: TrackGroup? = null
    private var objetivo: Long? = null
    private var trabajoSalto: Job? = null
    private var trabajoCarga: Job? = null
    private var ultimoGuardado = 0L
    private var falloServidor = false
    private var liberado = false

    private val http = DefaultDataSource.Factory(
        context,
        DefaultHttpDataSource.Factory()
            .setUserAgent("AudioVOD-TV")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(20000),
    )

    val player: ExoPlayer = Depuracion.preparar(context, ExoPlayer.Builder(context))
        // Lo último visto se guarda: volver atrás con las flechas no baja otra vez vídeo ni audio (Saltos).
        .setLoadControl(
            DefaultLoadControl.Builder()
                // «Carga del vídeo» (Ajustes → Reproductor → Avanzado).
                .setBufferDurationsMs(ajustes.carga.minimoMs, ajustes.carga.maximoMs, ajustes.carga.empezarMs, ajustes.carga.trasParonMs)
                .setBackBuffer(Saltos.ATRAS_MS, true)
                .build()
        )
        // «Pausar solo»: cuando otra app pone sonido y al quitar los auriculares.
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
            ajustes.pausarConOtraApp,
        )
        .setHandleAudioBecomingNoisy(ajustes.pausarSinAuriculares)
        .setTrackSelector(
            DefaultTrackSelector(context).apply {
                setParameters(
                    buildUponParameters()
                        // El 1440p va en HEVC y el resto en H.264: se permite pasar de uno a otro según la conexión.
                        .setAllowVideoMixedMimeTypeAdaptiveness(true)
                        // La interfaz de la tele es de 1080p aunque el panel sea 4K: no limitar el vídeo a ese tamaño.
                        .clearViewportSizeConstraints()
                )
            }
        )
        .build()
        .let(Depuracion::vigilar)

    private val escucha = object : Player.Listener {
        override fun onTracksChanged(tracks: Tracks) {
            var servidor: TrackGroup? = null
            var twitch: TrackGroup? = null
            val vistas = mutableListOf<Calidad>()
            val noTele = mutableListOf<Negada>()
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
                        else noTele.add(Negada(c.nombre, "esta tele no puede con ${c.formato.ifBlank { "su formato" }}"))
                    }
                }
            }
            grupoServidor = servidor
            grupoTwitch = twitch
            calidades = vistas.sortedWith(compareByDescending<Calidad> { it.alto }.thenByDescending { it.fps }.thenByDescending { it.bitrate })
            // «Calidad al empezar», la primera vez que se conocen las calidades.
            if (!calidadPuesta && calidades.isNotEmpty()) {
                calidadPuesta = true
                ajustes.calidadInicial(calidades.map { it.alto to it.fps })?.let { calidadFija = calidades[it] }
            }
            negadas = (negadasTwitch + noTele).distinctBy { it.nombre }.filter { n -> vistas.none { it.nombre == n.nombre } }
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

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            posicionChat = newPosition.positionMs
            alSaltar?.invoke(newPosition.positionMs)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            cargando = playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE
            if (playbackState == Player.STATE_READY) {
                reintentosVivo = 0
                if (!enVivo && player.duration > 0) duracion = player.duration
            }
            terminado = playbackState == Player.STATE_ENDED
        }

        override fun onPlayerError(e: PlaybackException) {
            Log.w("AudioVOD", "error de reproducción en modo $modo: ${e.errorCodeName}", e)
            if (modo != Modo.TWITCH) {
                // Si falla con nuestro audio, se sigue solo con Twitch para no dejar al usuario sin vídeo.
                falloServidor = true
                aviso = CaraReproductor.avisoSinServidor()
                recargar()
            } else if (enVivo && reintentosVivo < 4) {
                // En un directo es normal quedarse atrás o perder un trozo: se vuelve a enganchar al vivo.
                reintentosVivo++
                recargar()
            } else {
                error = if (enVivo) "El directo se ha cortado o ha terminado" else "No se ha podido reproducir el vídeo"
            }
        }
    }

    init {
        player.addListener(escucha)
        trabajoCarga = scope.launch { cargar(null) }
    }

    private fun pintarTramos() {
        tramosBarra = CaraReproductor.tramos(tramos, hayGrabacion, huecos)
    }

    private fun enHueco(pos: Long): Boolean = ListasHls.enHueco(huecos, pos / 1000.0)

    private fun recargar() {
        val pos = objetivo ?: player.currentPosition
        trabajoCarga?.cancel()
        trabajoCarga = scope.launch { cargar(pos) }
    }

    private suspend fun cargar(reanudarEn: Long?) {
        error = null
        cargando = true
        try {
            when (medio) {
                is Medio.EnVivo -> {
                    modo = Modo.TWITCH
                    val url = repo.urlDirecto(medio.directo.canalLogin)
                    if (liberado) return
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
                    player.playWhenReady = true
                    return
                }
                is Medio.Recorte -> {
                    modo = Modo.TWITCH
                    val url = repo.urlClip(medio.clip.slug) ?: throw IllegalStateException("clip sin dirección")
                    if (liberado) return
                    player.setMediaItem(MediaItem.fromUri(url))
                    player.prepare()
                    if (reanudarEn != null && reanudarEn > 0) player.seekTo(reanudarEn)
                    player.playWhenReady = true
                    return
                }
                is Medio.Vod -> {}
            }
            val video = vod!!.video
            val url = repo.urlLista(video.id)
            val analisis = repo.analizarVod(url)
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

            if (grabacion != null && lista == null && !falloServidor) {
                try {
                    lista = repo.listaHls(grabacion, repo.info(grabacion), video.duracion.toDouble())
                    huecos = lista?.huecos.orEmpty()
                    pintarTramos()
                } catch (e: Exception) {
                    falloServidor = true
                    aviso = CaraReproductor.avisoSinServidor()
                }
            }
            hayServidor = lista != null && !falloServidor
            // «Recordar dónde te quedaste» apagado: siempre por el principio.
            val inicio = reanudarEn ?: if (desdeInicio || !ajustes.recordarPosicion) 0L else repo.posicion(video.id)
            if (liberado) return
            // Al abrirlo por donde ibas, se dice (si no hay ya un aviso más importante, como la caída del servidor).
            if (reanudarEn == null && aviso == null) aviso = CaraReproductor.avisoSeguir(inicio)

            val audio = lista
            val conServidor = hayServidor && usarServidor && audio != null && !enHueco(inicio)
            val maestra = if (conServidor && !analisis.discontinuidades) ListasHls.maestraConAudio(analisis.maestra, FuenteAvod.URI_AUDIO) else null
            val parametros = player.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO).clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            when {
                conServidor && maestra != null -> {
                    modo = Modo.PISTA
                    val fabrica = FuenteAvod.Fabrica(
                        http,
                        mapOf("maestra.m3u8" to maestra.toByteArray(), "audio.m3u8" to audio!!.texto.toByteArray()),
                        repo.servidor,
                        audio.marcas,
                        repo.llave(),
                    )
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
                        MediaItem.Builder().setUri(audio!!.uriDatos).setMimeType(MimeTypes.APPLICATION_M3U8).build()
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
            Log.d("AudioVOD", "carga: modo=$modo inicio=${inicio / 1000}s tramos=${tramos.size} huecos=${huecos.size}")
            player.prepare()
            if (inicio > 0 && (duracion <= 0 || inicio < duracion - 15_000)) player.seekTo(inicio)
            player.playWhenReady = true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("AudioVOD", "no se pudo abrir el vídeo", e)
            error = when (medio) {
                is Medio.EnVivo -> "Este canal no está emitiendo ahora"
                is Medio.Recorte -> "No se ha podido abrir el clip"
                is Medio.Vod -> "No se ha podido abrir el vídeo en Twitch"
            }
            cargando = false
        }
    }

    private fun aplicarPistas() {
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
        player.setPlaybackSpeed(v)
        alCambiarVelocidad?.invoke(v)
    }

    fun elegirAudio(servidor: Boolean) {
        if (usarServidor == servidor) return
        usarServidor = servidor
        recargar()
    }

    /** Se llama varias veces por segundo desde la pantalla. */
    fun tic() {
        if (liberado) return
        if (objetivo == null) posicion = player.currentPosition
        posicionChat = posicion
        player.videoFormat?.let { f ->
            calidadActual = "${f.height}p" + (if (f.frameRate > 31f) f.frameRate.roundToInt().toString() else "")
        }
        // Si la grabación tiene un hueco, se cruza con el audio de Twitch y se vuelve al nuestro al salir.
        if (hayServidor && usarServidor && huecos.isNotEmpty() && trabajoCarga?.isActive != true && objetivo == null) {
            val deberia = !enHueco(posicion)
            if (deberia != suenaServidor) {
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
        val pos = if (terminado) 0L else player.currentPosition
        if (pos <= 0 && !desdeInicio && !terminado) return
        scope.launch { repo.guardarPosicion(video, pos) }
        // Al acabar no se le manda nada a Twitch: así no se borra lo visto (la próxima vez empieza de nuevo igual).
        if (!terminado) repo.avisarTwitch(video.id, pos, forzar, video.duracion * 1000L)
    }

    fun alternar() {
        if (error != null) {
            recargar()
            return
        }
        if (player.playWhenReady) player.pause() else player.play()
    }

    fun pausar() {
        player.pause()
        guardar()
    }

    private val juntador = Saltos.Juntador({ SystemClock.elapsedRealtime() }) { ms, accion ->
        val trabajo = scope.launch { delay(ms); accion() }
        ({ trabajo.cancel() })
    }

    /** Salto relativo: la primera pulsación salta ya; las que vienen seguidas se juntan en un solo salto (Saltos). */
    fun saltar(deltaMs: Long) {
        Depuracion.pulsacion(deltaMs)
        juntador.saltar(deltaMs, objetivo ?: player.currentPosition, alPedir = ::mostrar, aplicar = ::ir)
    }

    /** Salto directo a [ms] (los tramos silenciados): deja sin efecto las pulsaciones pendientes. */
    fun irA(ms: Long) {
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
            player.seekTo(destino)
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

    fun liberar() {
        if (liberado) return
        guardar()
        liberado = true
        trabajoCarga?.cancel()
        player.removeListener(escucha)
        player.release()
    }
}

