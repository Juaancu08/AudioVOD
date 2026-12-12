package com.github.andreyasadchy.xtra.tv

import android.app.Application
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.XtraApp
import com.github.andreyasadchy.xtra.model.PlaybackState
import com.github.andreyasadchy.xtra.ui.main.MainActivity
import com.github.andreyasadchy.xtra.ui.player.PlayerViewModel
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * El reproductor del móvil, nuestro (lámina `MovilReproductor` de Design), en lugar del de Xtra (`ExoPlayerFragment`):
 * la actividad de Xtra lo abre con `ReproductorEnApp.fragmento` para los VOD, los directos y los clips. Va sobre el
 * mismo motor que la tele (`EstadoReproductor`, con el reproductor del servicio de Xtra y su notificación); la cara la
 * pinta `CaraMovil`. Aquí, lo que pide Android: abrirlo, minimizarlo, la ventana flotante, seguir sonando fuera de la
 * app y cerrarlo.
 */
class ReproductorMovil : Fragment(), ReproductorEnApp, AnfitrionChat, DialogosDeXtra {

    /** El motor vive aquí: así sobrevive a que Android rehaga la pantalla (cambiar de tema con el vídeo abierto). */
    class Modelo(app: Application) : AndroidViewModel(app) {
        val repo = Repositorio(app)
        var e by mutableStateOf<EstadoReproductor?>(null)
            private set
        /** No hay qué abrir (un estado sin vídeo): la actividad cierra el reproductor. */
        var vacio by mutableStateOf(false)
            private set
        private var abierto: PlaybackState? = null
        private var cerrado = false

        /** La última posición guardada para volver a abrirlo (`MedioMovil.posicionParaVolver`). */
        private var posicionGuardada: Long? = null

        fun abrir(estado: PlaybackState) {
            if (abierto != null || cerrado) return
            abierto = estado
            val app = getApplication<Application>()
            // La grabación de un VOD la busca el motor al cargarlo (`ReglasMotor.grabacion`), como en la tele: así existe
            // ya, y una pausa (salir enseguida con «Seguir sonando» apagado) se respeta aunque aún esté cargando.
            val medio = MedioMovil.de(estado) ?: run { vacio = true; return }
            android.util.Log.i("AudioVOD", "móvil: abre ${estado.type}")
            val motor = EstadoReproductor(app, repo, medio, viewModelScope, MotorServicio.Aviso(estado.title, estado.channelName, estado.channelImage))
            // Al volver tras cerrarse la app, como lo dejó Xtra: si estaba en pausa, empieza en pausa.
            motor.quiereSonar = !estado.paused
            // Hasta que cargue, lo guardado para volver es por donde se pidió abrirlo (un 0 no dice nada).
            posicionGuardada = estado.position?.takeIf { it > 0 }
            e = motor
            viewModelScope.launch {
                // El motor avanza aquí y no en la pantalla: los huecos de la grabación se cruzan también sonando fuera.
                var guardado = 0L
                while (!cerrado) {
                    motor.tic()
                    val ahora = System.currentTimeMillis()
                    if (ahora - guardado > 10_000) {
                        guardado = ahora
                        guardarEstado(estado, motor)
                    }
                    delay(250)
                }
            }
        }

        /**
         * Lo que Xtra usa para volver a abrir el reproductor tras cerrarse la app (`MainActivity`, `playbackStates`): el
         * vídeo y por dónde iba, como hacía su servicio.
         */
        private suspend fun guardarEstado(estado: PlaybackState, motor: EstadoReproductor) {
            val pos = posicionParaVolver(motor)
            val app = getApplication<Application>() as? XtraApp ?: return
            val nuevo = with(estado) {
                PlaybackState(
                    type = type, streamId = streamId, videoId = videoId, clipId = clipId, channelId = channelId,
                    channelLogin = channelLogin, channelName = channelName, channelImage = channelImage, gameId = gameId,
                    gameSlug = gameSlug, gameName = gameName, title = title, thumbnail = thumbnail, createdAt = createdAt,
                    viewerCount = viewerCount, durationSeconds = durationSeconds, videoType = videoType,
                    videoOffsetSeconds = videoOffsetSeconds, videoCreatedAt = videoCreatedAt,
                    videoAnimatedPreviewURL = videoAnimatedPreviewURL, position = pos, paused = !motor.quiereSonar,
                )
            }
            escritura.withLock {
                // Si mientras tanto se ha cerrado o se ha abierto otro vídeo, lo suyo no se pisa.
                if (cerrado) return
                try {
                    // Sustituye lo guardado de una vez (`replaceItems`).
                    app.xtraModule.playerRepository.savePlaybackStates(listOf(nuevo))
                } catch (ex: kotlinx.coroutines.CancellationException) {
                    throw ex
                } catch (ex: Exception) {
                    android.util.Log.w("AudioVOD", "móvil: no se pudo guardar el vídeo para volver a abrirlo (${ex.message})")
                }
            }
        }

        /**
         * Por dónde va, para volver a abrirlo: no el 0 de una carga (`MedioMovil.posicionParaVolver`). Lo usan el guardado
         * de Xtra y los argumentos del fragmento (si Android cierra la app, el fragmento vuelve con ellos).
         */
        fun posicionParaVolver(motor: EstadoReproductor? = e): Long? {
            val m = motor ?: return posicionGuardada
            val pos = MedioMovil.posicionParaVolver(
                esVod = m.medio is Medio.Vod, terminado = m.terminado, cargando = m.cargandoVideo,
                actual = m.player?.currentPosition ?: 0L, anterior = posicionGuardada,
            )
            posicionGuardada = pos
            return pos
        }

        /** Se cierra el vídeo; con [borrar], también lo guardado para volver a abrirlo (el usuario lo ha cerrado). */
        fun cerrar(borrar: Boolean) {
            if (cerrado) return
            cerrado = true
            e?.liberar()
            if (borrar) (getApplication<Application>() as? XtraApp)?.xtraModule?.let { m ->
                // Fuera del alcance de este modelo, que se borra con el reproductor; en orden con los guardados.
                fuera.launch { escritura.withLock { m.playerRepository.deletePlaybackStates() } }
            }
        }

        companion object {
            /** Guardar y borrar lo que Xtra usa para volver a abrir el vídeo, de uno en uno. */
            private val escritura = Mutex()
            private val fuera = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        }

        override fun onCleared() {
            cerrar(borrar = false)
        }
    }

    private val modelo: Modelo by viewModels()

    /** El modelo del reproductor de Xtra, tal cual: seguir al canal, guardar, capítulos y buscar el vídeo de un directo. */
    val modeloXtra: PlayerViewModel by viewModels { PlayerViewModel.PlayerViewModelFactory }

    /** Lo que Xtra pidió abrir (el canal, el título…): lo usan el menú ⋮ y sus diálogos. */
    val estadoXtra: PlaybackState by lazy { estadoDe(requireArguments()) }
    val repo: Repositorio get() = modelo.repo

    /** El menú ⋮ y los botones de «Botones del reproductor» (`AccionesMovil`). */
    lateinit var acciones: AccionesMovil
        private set

    /** Lo que la cara necesita saber de Android: si está a pantalla completa, minimizado o en la ventana flotante. */
    var maximizado by mutableStateOf(true)
        private set
    var enVentana by mutableStateOf(false)
        private set
    var vertical by mutableStateOf(true)
        private set
    /** Personas viendo un directo, según el chat de Xtra. */
    var espectadoresAhora by mutableStateOf<Int?>(null)
        private set
    /** Cambia cada vez que la actividad pide abrirlo grande (la notificación, la ventana flotante). */
    var abrirGrande by mutableIntStateOf(0)
        private set

    /** Sin enganchar aún a la actividad (o ya soltado) no hay motor: el modelo necesita el contexto. */
    val e: EstadoReproductor? get() = if (context != null) modelo.e else null

    /**
     * La actividad lo ha cerrado antes de engancharlo (al abrir un enlace de vídeo con la app cerrada y otro vídeo por
     * restaurar): no se abre nada.
     */
    private var cerradoAntes = false

    /** Se ha pedido «Solo audio» desde la ventana flotante: al salir sigue sonando, como en Xtra, digan lo que digan los Ajustes. */
    private var soloAudio = false
    val vacio: Boolean get() = modelo.vacio

    private val atras = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() = minimize()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Si Android rehace la pantalla (cambiar el tema con el vídeo abierto), sigue como estaba: grande o pequeño.
        maximizado = savedInstanceState?.getBoolean(MAXIMIZADO, true) ?: true
        atras.isEnabled = maximizado
        acciones = AccionesMovil(this)
        if (!cerradoAntes) {
            modelo.abrir(estadoXtra)
            acciones.empezar()
        }
        // El motor vive más que el fragmento (cambiar de tema lo rehace): le pregunta siempre al de ahora.
        modelo.e?.puedeSonar = puedeSonarRef
        // Si Android rehace la pantalla, el chat restaurado se quedaría sin su contenedor (que es nuevo): fuera, y la cara
        // pone uno nuevo.
        if (savedInstanceState != null) {
            childFragmentManager.findFragmentByTag(ETIQUETA_CHAT)?.let { childFragmentManager.beginTransaction().remove(it).commitNow() }
        }
        requireActivity().onBackPressedDispatcher.addCallback(this, atras)
        vertical = resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        // La ventana flotante: los botones de pausa y «solo audio», al día con lo que suena.
        lifecycleScope.launch {
            snapshotFlow { (modelo.e?.reproduciendo == true) to maximizado }.collect { (sonando, grande) -> ventana(sonando, grande) }
        }
    }

    /**
     * Si Android cierra la app para ahorrar memoria, el fragmento vuelve con sus argumentos: se ponen al día por dónde
     * iba y si estaba en pausa (si no, volvería donde se abrió y sonando). Y si estaba grande o pequeño.
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(MAXIMIZADO, maximizado)
        val e = e ?: return
        arguments?.apply {
            val pos = modelo.posicionParaVolver()
            if (pos != null) putLong("position", pos) else remove("position")
            putBoolean("paused", !e.quiereSonar)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { TemaReswitch(barras = false) { CaraMovil(this@ReproductorMovil) } }
        }

    override fun onStart() {
        super.onStart()
        empezado = true
        soloAudio = false
        e?.let {
            it.sinImagen(acciones.soloAudio)
            acciones.alVolver(it)
        }
        barras()
    }

    override fun onStop() {
        super.onStop()
        val e = e ?: return
        // Android rehace la pantalla (cambiar el tema con el vídeo abierto): no se sale, el vídeo sigue igual.
        if (activity?.isChangingConfigurations == true) return
        // Lo que se ha pedido, como Xtra: si sale mientras carga, también sigue; y si se pausó, no.
        if (soloAudio || e.quiereSonar && sigueFuera(e)) {
            // «Solo audio» de la ventana flotante sigue sonando fuera: el temporizador pasa al servicio (como Xtra).
            if (!soloAudio && e.ajustes.sinImagenFuera) e.sinImagen(true)
            acciones.alSalir(e)
        } else {
            e.pausar()
        }
    }

    /** Al salir de la app, apagar la pantalla o cerrar la ventana flotante: si sigue sonando, según Ajustes. */
    private fun sigueFuera(e: EstadoReproductor): Boolean {
        val pantalla = (requireContext().getSystemService(android.content.Context.POWER_SERVICE) as PowerManager).isInteractive
        return e.ajustes.sigueSonando(enVentana, pantalla)
    }

    /**
     * Si el motor puede ponerse a sonar: a la vista, sí; fuera, como al salir ([onStop]). Android puede crear este
     * fragmento mientras se apaga la pantalla y no llamar a su `onStop`.
     */
    private val puedeSonarRef: () -> Boolean = { puedeSonar() }

    private fun puedeSonar(): Boolean =
        // Una vez en marcha, lo que pasa al salir lo decide `onStop` (una sola vez, con lo de ese momento).
        empezado || context == null || soloAudio || sigueFuera(e ?: return true)

    /** El fragmento ya se ha puesto en marcha alguna vez (`onStart`): desde entonces Android le avisa al salir. */
    private var empezado = false

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        vertical = newConfig.orientation != Configuration.ORIENTATION_LANDSCAPE
        barras()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        enVentana = isInPictureInPictureMode
        // Los diálogos de Xtra (volumen, capítulos, espectadores…) se cierran al pasar a la ventana flotante, como en Xtra.
        if (isInPictureInPictureMode) {
            (childFragmentManager.findFragmentByTag("closeOnPip") as? androidx.fragment.app.DialogFragment)?.dismissAllowingStateLoss()
        }
        if (isInPictureInPictureMode && !maximizado) {
            // Como Xtra: la ventana flotante enseña el vídeo grande aunque estuviera minimizado.
            maximizado = true
            atras.isEnabled = true
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        modelo.e?.let { if (it.puedeSonar == puedeSonarRef) it.puedeSonar = null }
        if (activity?.isChangingConfigurations != true) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            mostrarBarras(true)
        }
    }

    // ----- Lo que pide la actividad (`ReproductorEnApp`) -----

    override fun minimize() {
        if (!maximizado) return
        maximizado = false
        atras.isEnabled = false
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        barras()
    }

    override fun maximize() {
        maximizado = true
        atras.isEnabled = true
        abrirGrande++
        barras()
    }

    override fun close(deleteStates: Boolean) {
        if (context == null) {
            cerradoAntes = true
            return
        }
        modelo.cerrar(deleteStates)
    }

    /** La ✕ del reproductor pequeño, o el vídeo no se puede abrir: se cierra y se quita, como hace Xtra. */
    fun cerrarDelTodo() {
        close(deleteStates = true)
        (activity as? MainActivity)?.closePlayer()
    }

    override fun playPause() {
        e?.alternar()
    }

    override fun startAudioOnly() {
        soloAudio = true
        e?.sinImagen(true)
    }

    override fun canEnterPictureInPicture(): Boolean = e != null && maximizado

    override fun secondViewIsHidden(): Boolean = false

    // ----- El chat de Xtra (`AnfitrionChat`) -----

    override fun posicionChat(): Long? = e?.posicionChat

    override fun velocidadChat(): Float? = e?.velocidad

    // ----- Los diálogos de Xtra (`DialogosDeXtra`) -----

    override fun cambiarVolumen(v: Float) {
        e?.cambiarVolumen(v)
    }

    override fun irA(ms: Long) {
        e?.irA(ms)
    }

    fun espectadores(n: Int?) {
        if (n != null) espectadoresAhora = n
    }

    // ----- Pantalla -----

    /** «Pantalla completa»: tumbado; al salir, de pie, como Xtra. */
    fun girar() {
        activity?.requestedOrientation = if (vertical) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    /**
     * Las barras de Android: tumbado y grande, escondidas (salen al deslizar desde el borde); si no, a la vista. De pie y
     * grande, los iconos claros sobre el negro de encima del vídeo; minimizado, los del tema.
     */
    private fun barras() {
        val act = activity ?: return
        mostrarBarras(!(maximizado && !vertical && !enVentana))
        WindowCompat.getInsetsController(act.window, act.window.decorView).isAppearanceLightStatusBars =
            !maximizado && !TemaMovil.oscuro(act)
    }

    private fun mostrarBarras(mostrar: Boolean) {
        val act = activity ?: return
        WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (mostrar) show(WindowInsetsCompat.Type.systemBars()) else hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    /**
     * La ventana flotante: sus botones (lámina `MovilFlotante`: solo audio y pausa o reanudar, con los iconos de trazo
     * de Reswitch; lo que hacen lo atiende la actividad de Xtra; abrir y cerrar los pone Android) y, en Android 12 o
     * más, si entra sola al salir de la app: solo con el reproductor grande ([grande]), como Xtra.
     */
    private fun ventana(reproduciendo: Boolean, grande: Boolean) {
        val act = activity ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            !act.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) ||
            !act.prefs().getBoolean(C.PLAYER_PICTURE_IN_PICTURE, true)
        ) return
        fun accion(icono: Int, texto: Int, intent: String, codigo: Int) = RemoteAction(
            Icon.createWithResource(act, icono), getString(texto), getString(texto),
            PendingIntent.getBroadcast(act, codigo, Intent(intent).setPackage(act.packageName), PendingIntent.FLAG_IMMUTABLE),
        )
        try {
            act.setPictureInPictureParams(
                PictureInPictureParams.Builder().apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(grande)
                }.setActions(
                    listOf(
                        accion(R.drawable.reswitch_solo_audio, R.string.audio_only, MainActivity.INTENT_START_AUDIO_ONLY, 0),
                        if (reproduciendo) accion(R.drawable.reswitch_pausa, R.string.pause, MainActivity.INTENT_PLAY_PAUSE_PLAYER, 1)
                        else accion(R.drawable.reswitch_reproducir, R.string.resume, MainActivity.INTENT_PLAY_PAUSE_PLAYER, 1),
                    )
                ).build()
            )
        } catch (ex: IllegalStateException) {
        }
    }

    companion object {
        /** El chat de Xtra dentro del reproductor (`CaraMovil`). */
        const val ETIQUETA_CHAT = "chat_movil"

        private const val MAXIMIZADO = "reswitch_maximizado"

        fun nuevo(estado: PlaybackState) = ReproductorMovil().apply { arguments = paquete(estado) }

        /** Lo que hace falta para volver a abrir el vídeo si Android rehace la pantalla. */
        private fun paquete(e: PlaybackState) = Bundle().apply {
            putString("type", e.type)
            putString("streamId", e.streamId)
            putString("videoId", e.videoId)
            putString("clipId", e.clipId)
            putString("channelId", e.channelId)
            putString("channelLogin", e.channelLogin)
            putString("channelName", e.channelName)
            putString("channelImage", e.channelImage)
            putString("gameId", e.gameId)
            putString("gameSlug", e.gameSlug)
            putString("gameName", e.gameName)
            putString("title", e.title)
            putString("thumbnail", e.thumbnail)
            putString("createdAt", e.createdAt)
            e.viewerCount?.let { putInt("viewerCount", it) }
            e.durationSeconds?.let { putInt("durationSeconds", it) }
            putString("videoType", e.videoType)
            e.videoOffsetSeconds?.let { putInt("videoOffsetSeconds", it) }
            putString("videoCreatedAt", e.videoCreatedAt)
            putString("videoAnimatedPreviewURL", e.videoAnimatedPreviewURL)
            e.position?.let { putLong("position", it) }
            putBoolean("paused", e.paused)
        }

        private fun estadoDe(b: Bundle) = PlaybackState(
            type = b.getString("type"), streamId = b.getString("streamId"), videoId = b.getString("videoId"),
            clipId = b.getString("clipId"), channelId = b.getString("channelId"), channelLogin = b.getString("channelLogin"),
            channelName = b.getString("channelName"), channelImage = b.getString("channelImage"), gameId = b.getString("gameId"),
            gameSlug = b.getString("gameSlug"), gameName = b.getString("gameName"), title = b.getString("title"),
            thumbnail = b.getString("thumbnail"), createdAt = b.getString("createdAt"),
            viewerCount = b.takeIf { it.containsKey("viewerCount") }?.getInt("viewerCount"),
            durationSeconds = b.takeIf { it.containsKey("durationSeconds") }?.getInt("durationSeconds"),
            videoType = b.getString("videoType"),
            videoOffsetSeconds = b.takeIf { it.containsKey("videoOffsetSeconds") }?.getInt("videoOffsetSeconds"),
            videoCreatedAt = b.getString("videoCreatedAt"), videoAnimatedPreviewURL = b.getString("videoAnimatedPreviewURL"),
            position = b.takeIf { it.containsKey("position") }?.getLong("position"), paused = b.getBoolean("paused"),
        )
    }
}
