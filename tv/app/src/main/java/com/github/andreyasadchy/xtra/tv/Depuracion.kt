package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import java.nio.ByteBuffer
import java.util.zip.CRC32

/**
 * Herramienta de medida de sincronía, en la tele y en el móvil. Solo se activa a mano con:
 *
 *     adb shell setprop log.tag.AudioVODsync DEBUG
 *
 * Anota, para cada bloque de sonido que llega a la salida de audio, su instante de presentación y una huella de su
 * contenido, y para cada fotograma del vídeo, su instante. Cada carga del vídeo cuenta el tiempo desde su propia base
 * (en los VOD en fMP4 cambia entre 16 y 32 ms según el trozo por el que empieza), así que el audio se mide contra el
 * vídeo de la misma carga: lo calcula `tools/medir-sincronia.js` (ver docs/HERRAMIENTAS.md).
 */
@OptIn(UnstableApi::class)
object Depuracion {
    private const val ETIQUETA = "AudioVODsync"

    val medirSincronia: Boolean get() = Log.isLoggable(ETIQUETA, Log.DEBUG)

    /** Qué audio suena ahora (el modo de la tele o lo que dice `AvodMovil`): va en cada línea del registro. */
    @Volatile
    var modo: String = ""

    /** Con la medida activada, el reproductor que se construye con [builder] anota su sonido. */
    fun preparar(context: Context, builder: ExoPlayer.Builder): ExoPlayer.Builder =
        if (medirSincronia) builder.setRenderersFactory(renderizadores(context)) else builder

    /** Con la medida activada, [player] anota cada fotograma que enseña; con la de saltos, cada salto y sus descargas. */
    fun vigilar(player: ExoPlayer): ExoPlayer {
        if (medirSincronia) player.setVideoFrameMetadataListener(VideoFrameMetadataListener { t, _, _, _ -> Log.d(ETIQUETA, "$modo V $t") })
        if (Log.isLoggable(SALTOS, Log.DEBUG)) player.addAnalyticsListener(MedidaSaltos())
        return player
    }

    private const val SALTOS = "AudioVODsalto"

    /** Con la medida de saltos activada, anota cada pulsación de salto (la tele y el móvil juntan las seguidas en un salto). */
    fun pulsacion(deltaMs: Long) {
        if (Log.isLoggable(SALTOS, Log.DEBUG)) Log.i(SALTOS, "$modo PULSACION ${deltaMs / 1000}s")
    }

    /**
     * Medida de los saltos, activada a mano con `adb shell setprop log.tag.AudioVODsalto DEBUG` (va en la versión final:
     * anota con `Log.i`). Para cada salto: desde que se pide, cuánto tarda cada descarga (de Twitch o del servidor, con
     * sus bytes), cuándo el reproductor está listo y cuándo vuelve a sonar. Ver docs/HERRAMIENTAS.md.
     */
    private class MedidaSaltos : AnalyticsListener {
        private var salto = 0L

        private fun desde(t: Long) = if (salto == 0L) "-" else "${t - salto}ms"

        override fun onPositionDiscontinuity(
            eventTime: AnalyticsListener.EventTime,
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason != Player.DISCONTINUITY_REASON_SEEK) return
            salto = eventTime.realtimeMs
            Log.i(SALTOS, "$modo SALTO ${oldPosition.positionMs / 1000}s -> ${newPosition.positionMs / 1000}s búfer=${eventTime.totalBufferedDurationMs}ms")
        }

        override fun onLoadStarted(eventTime: AnalyticsListener.EventTime, info: LoadEventInfo, datos: MediaLoadData, retryCount: Int) {
            if (datos.dataType != C.DATA_TYPE_MEDIA) return
            Log.i(SALTOS, "$modo PIDE ${tipo(datos)} ${info.uri.lastPathSegment} +${desde(eventTime.realtimeMs)}")
        }

        override fun onLoadCompleted(eventTime: AnalyticsListener.EventTime, info: LoadEventInfo, datos: MediaLoadData) {
            if (datos.dataType != C.DATA_TYPE_MEDIA) return
            val kbps = if (info.loadDurationMs > 0) info.bytesLoaded * 8 / info.loadDurationMs else 0
            Log.i(SALTOS, "$modo BAJADO ${tipo(datos)} ${info.uri.lastPathSegment} ${info.bytesLoaded}B en ${info.loadDurationMs}ms ($kbps kbit/s) +${desde(eventTime.realtimeMs)}")
        }

        override fun onLoadCanceled(eventTime: AnalyticsListener.EventTime, info: LoadEventInfo, datos: MediaLoadData) {
            if (datos.dataType != C.DATA_TYPE_MEDIA) return
            Log.i(SALTOS, "$modo CANCELADO ${tipo(datos)} ${info.uri.lastPathSegment} ${info.bytesLoaded}B +${desde(eventTime.realtimeMs)}")
        }

        override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
            val nombre = when (state) { Player.STATE_BUFFERING -> "CARGANDO"; Player.STATE_READY -> "LISTO"; Player.STATE_ENDED -> "FIN"; else -> "PARADO" }
            Log.i(SALTOS, "$modo $nombre +${desde(eventTime.realtimeMs)} búfer=${eventTime.totalBufferedDurationMs}ms")
        }

        override fun onAudioPositionAdvancing(eventTime: AnalyticsListener.EventTime, playoutStartSystemTimeMs: Long) {
            Log.i(SALTOS, "$modo SUENA +${desde(eventTime.realtimeMs)}")
        }

        override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
            Log.i(SALTOS, "$modo IMAGEN +${desde(eventTime.realtimeMs)}")
        }

        private fun tipo(d: MediaLoadData) = when (d.trackType) {
            C.TRACK_TYPE_AUDIO -> "audio"
            C.TRACK_TYPE_VIDEO -> "video"
            else -> "mixto"
        }
    }

    private fun renderizadores(context: Context) = object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink? {
            val real = super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams) ?: return null
            return object : ForwardingAudioSink(real) {
                private var ultimo = Long.MIN_VALUE
                private val crc = CRC32()

                override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
                    if (presentationTimeUs != ultimo) {
                        ultimo = presentationTimeUs
                        crc.reset()
                        crc.update(buffer.duplicate())
                        Log.d(ETIQUETA, "$modo $presentationTimeUs ${buffer.remaining()} ${crc.value}")
                    }
                    return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
                }
            }
        }
    }
}
