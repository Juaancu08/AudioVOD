package com.github.andreyasadchy.xtra.tv

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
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
     * La conexión del motor con el servicio: al conectarse, [alConectar] recibe el reproductor; si no se puede conectar,
     * [alFallar]; y si Xtra vuelve a coger el servicio (la interfaz de móvil abierta en la tele), [alPerder]. [soltar]
     * la cierra, y el servicio se para con su reproductor, sin notificación ni nada que quede vivo.
     */
    class Conexion(
        context: Context,
        private val alConectar: (ExoPlayer) -> Unit,
        private val alFallar: () -> Unit,
        private val alPerder: () -> Unit,
    ) {
        private val app = context.applicationContext
        private var soltada = false
        private var servicio: ExoPlayerService? = null

        private val conexion = object : ServiceConnection {
            override fun onServiceConnected(nombre: ComponentName?, binder: IBinder?) {
                if (soltada) return
                val s = (binder as? ExoPlayerService.ServiceBinder)?.getService() ?: return alFallar()
                servicio = s
                val reproductor = s.reproductorDelMotor() ?: return alFallar()
                s.alQuitarMotor = { if (!soltada) alPerder() }
                alConectar(reproductor)
            }

            override fun onServiceDisconnected(nombre: ComponentName?) {}
        }

        private val enlazada = app.bindService(Intent(app, ExoPlayerService::class.java), conexion, Context.BIND_AUTO_CREATE)

        init {
            if (!enlazada) alFallar()
        }

        fun soltar() {
            if (soltada) return
            soltada = true
            servicio?.soltarMotor()
            servicio = null
            if (enlazada) app.unbindService(conexion)
        }
    }
}
