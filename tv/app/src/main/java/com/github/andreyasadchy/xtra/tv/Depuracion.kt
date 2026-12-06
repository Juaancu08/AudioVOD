package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.util.zip.CRC32

/**
 * Herramienta de medida de sincronía. Solo se activa a mano con:
 *
 *     adb shell setprop log.tag.AudioVODsync DEBUG
 *
 * Anota, para cada bloque de sonido que llega a la salida de audio, su instante de presentación y una huella
 * de su contenido. Como los fotogramas de audio de la grabación son idénticos a los del VOD, comparando las
 * huellas de una reproducción con el audio de Twitch y otra con el del servidor se obtiene el desfase exacto.
 */
@OptIn(UnstableApi::class)
object Depuracion {
    private const val ETIQUETA = "AudioVODsync"

    val medirSincronia: Boolean get() = Log.isLoggable(ETIQUETA, Log.DEBUG)

    @Volatile
    var modo: String = ""

    fun renderizadores(context: Context): RenderersFactory = object : DefaultRenderersFactory(context) {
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
