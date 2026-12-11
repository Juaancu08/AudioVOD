package com.github.andreyasadchy.xtra.tv

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import com.github.andreyasadchy.xtra.ui.player.ExoPlayerService

/**
 * El reproductor vive en el servicio de Xtra (`ExoPlayerService`), en la tele y en el móvil: el que sigue sonando con
 * la pantalla apagada, con su notificación, su ventana flotante y su temporizador. Nuestro motor (`EstadoReproductor`)
 * lo pide con [Conexion] y lo maneja él; el servicio lo construye con [configurar].
 */
@OptIn(UnstableApi::class)
object MotorServicio {

    /** Cómo se oye un vídeo: música y vídeo, para que Android lo trate como una película. */
    private val ATRIBUTOS = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build()

    /**
     * El reproductor del servicio, según los Ajustes del reproductor (`AjustesReproductor`, un solo sitio para la tele y
     * el móvil): la carga del vídeo, lo ya visto que se guarda para volver atrás sin bajarlo otra vez (`Saltos`), pausar
     * solo cuando otra app pone sonido o al quitar los auriculares, y cuánto saltan los botones.
     */
    fun configurar(context: Context, builder: ExoPlayer.Builder) {
        val ajustes = Repositorio(context.applicationContext).ajustesReproductor()
        val carga = ajustes.carga
        builder
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(carga.minimoMs, carga.maximoMs, carga.empezarMs, carga.trasParonMs)
                    .setBackBuffer(Saltos.ATRAS_MS, true)
                    .build()
            )
            .setAudioAttributes(ATRIBUTOS, ajustes.pausarConOtraApp)
            .setHandleAudioBecomingNoisy(ajustes.pausarSinAuriculares)
            .setSeekBackIncrementMs(ajustes.retrocederMs)
            .setSeekForwardIncrementMs(ajustes.avanzarMs)
    }

    /**
     * Lo que enseña la notificación del motor en el móvil: el título del vídeo, la segunda línea (el canal y qué audio
     * suena, `CaraReproductor.lineaNotificacion`) y la imagen del canal.
     */
    class Aviso(val titulo: String?, val canal: String?, val imagen: String?)

    /**
     * Lo que el servicio escucha del reproductor para tener al día su notificación y su sesión multimedia con el motor
     * del móvil: [estado], al saltar o cambiar de velocidad; [todo], al ponerse en marcha, pausarse o cargar.
     */
    fun escuchaDelAviso(estado: () -> Unit, todo: () -> Unit): Player.Listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) = todo()
        override fun onPlaybackStateChanged(playbackState: Int) = todo()
        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) = estado()
        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) = estado()
    }

    /**
     * La conexión del motor con el servicio: al conectarse, [alConectar] recibe el reproductor; si no se puede conectar,
     * [alFallar]; y si Xtra vuelve a coger el servicio (la interfaz de móvil abierta en la tele), [alPerder]. [soltar]
     * la cierra, y el servicio se para con su reproductor, sin notificación ni nada que quede vivo. Con [aviso] (el
     * móvil), el servicio enseña su notificación con los botones de siempre y deja seguir sonando fuera de la app; sin
     * él (la tele), ninguna. Los saltos de la notificación y de los auriculares van a [saltar], y el temporizador
     * del servicio («Apagar a una hora»), a [dormir].
     */
    class Conexion(
        context: Context,
        private val alConectar: (ExoPlayer) -> Unit,
        private val alFallar: () -> Unit,
        private val alPerder: () -> Unit,
        private var aviso: Aviso? = null,
        private val saltar: (Long) -> Unit = {},
        private val dormir: () -> Unit = {},
    ) {
        private val app = context.applicationContext
        private var soltada = false
        private var servicio: ExoPlayerService? = null

        private val conexion = object : ServiceConnection {
            override fun onServiceConnected(nombre: ComponentName?, binder: IBinder?) {
                if (soltada) return
                val s = (binder as? ExoPlayerService.ServiceBinder)?.getService() ?: return alFallar()
                servicio = s
                val reproductor = s.reproductorDelMotor(this@Conexion) ?: return alFallar()
                s.alQuitarMotor = { if (!soltada) alPerder() }
                // Los botones de la notificación y de los auriculares saltan con el motor, como sus botones.
                s.saltoDelMotor = { if (!soltada) saltar(it) }
                // «Apagar a una hora» pausa con el motor, donde iba (el de Xtra vaciaba el reproductor).
                s.pausaDelMotor = { if (!soltada) dormir() }
                alConectar(reproductor)
                aviso?.let { s.avisoDelMotor(it.titulo, it.canal, it.imagen) }
            }

            override fun onServiceDisconnected(nombre: ComponentName?) {}
        }

        private val enlazada = app.bindService(Intent(app, ExoPlayerService::class.java), conexion, Context.BIND_AUTO_CREATE)

        init {
            if (!enlazada) alFallar()
        }

        /** La notificación cambia (qué audio suena): se le dice al servicio si ya está conectado; si no, al conectarse. */
        fun avisar(nuevo: Aviso) {
            if (aviso == null || soltada) return
            aviso = nuevo
            // Si ya lo tiene otro vídeo, la notificación es suya.
            if (esSuyo()) servicio?.avisoDelMotor(nuevo.titulo, nuevo.canal, nuevo.imagen)
        }

        /** El reproductor sigue siendo de esta conexión: no lo ha cogido otro vídeo abierto después, ni Xtra. */
        fun esSuyo(): Boolean = servicio?.esDelMotor(this) == true

        /** El temporizador del servicio (`setSleepTimer`): devuelve cuándo acababa el de antes; 0 si no hay servicio. */
        fun temporizador(ms: Long): Long = servicio?.setSleepTimer(ms) ?: 0L

        /** «Igualar el volumen» del servicio ([cambiar]: encenderlo o apagarlo); false si no hay servicio. */
        fun igualar(cambiar: Boolean): Boolean = servicio?.igualarDelMotor(cambiar) ?: false

        fun soltar() {
            if (soltada) return
            soltada = true
            servicio?.soltarMotor(this)
            servicio = null
            if (enlazada) app.unbindService(conexion)
        }
    }
}
