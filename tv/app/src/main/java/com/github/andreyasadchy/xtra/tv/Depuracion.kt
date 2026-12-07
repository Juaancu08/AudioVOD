package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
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

    /** Con la medida activada, [player] anota cada fotograma que enseña. */
    fun vigilar(player: ExoPlayer): ExoPlayer {
        if (medirSincronia) player.setVideoFrameMetadataListener(VideoFrameMetadataListener { t, _, _, _ -> Log.d(ETIQUETA, "$modo V $t") })
        return player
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
