package com.github.andreyasadchy.xtra.tv

import android.content.SharedPreferences
import android.os.Bundle
import androidx.fragment.app.Fragment
import com.github.andreyasadchy.xtra.model.PlaybackState
import com.github.andreyasadchy.xtra.ui.player.BasePlaybackService
import com.github.andreyasadchy.xtra.ui.player.ExoPlayerFragment
import com.github.andreyasadchy.xtra.ui.player.MediaPlayerFragment
import com.github.andreyasadchy.xtra.ui.player.PlayerFragment
import com.github.andreyasadchy.xtra.util.C

/**
 * Lo que le piden a nuestro reproductor del móvil los diálogos de Xtra que usa tal cual: «Volumen» (`PlayerVolumeDialog`)
 * y «Capítulos» (`PlayerGamesDialog`). Antes solo hablaban con el reproductor de Xtra (`PlayerFragment`).
 */
interface DialogosDeXtra {
    fun cambiarVolumen(v: Float)
    fun irA(ms: Long)
}

/**
 * Lo que la actividad de Xtra (`MainActivity`) y su chat le piden al reproductor del móvil, sea el nuestro
 * (`ReproductorMovil`) o el de Xtra que sigue para lo descargado y el reproductor alternativo (`PlayerFragment`).
 * Así la actividad trata a los dos igual con un enganche mínimo ([de]).
 */
interface ReproductorEnApp {
    fun minimize()
    fun maximize()
    fun close(deleteStates: Boolean = true)
    fun playPause()
    fun startAudioOnly()
    fun canEnterPictureInPicture(): Boolean
    fun secondViewIsHidden(): Boolean

    companion object {
        /** El reproductor que hay en [fragmento], o null si no hay ninguno. */
        fun de(fragmento: Fragment?): ReproductorEnApp? = when (fragmento) {
            is ReproductorEnApp -> fragmento
            is PlayerFragment -> DeXtra(fragmento)
            else -> null
        }

        /** Antes de abrir otro vídeo se cierra el que hay, sin borrar lo que se va a abrir (como hacía Xtra). */
        fun alAbrirOtro(fragmento: Fragment?) {
            when (fragmento) {
                is ReproductorMovil -> fragmento.close(deleteStates = false)
                is ExoPlayerFragment -> fragmento.close(deleteStates = false)
            }
        }

        /**
         * La pantalla con la que se abre [estado]: la nuestra para los VOD, los directos y los clips
         * (`MedioMovil.usaElNuestro`); la de Xtra, como antes, para lo descargado y su reproductor alternativo.
         */
        fun fragmento(prefs: SharedPreferences, estado: PlaybackState?): Fragment {
            val reproductor = prefs.getString(C.PLAYER, C.EXOPLAYER)
            return when {
                MedioMovil.usaElNuestro(estado, reproductor) -> ReproductorMovil.nuevo(estado!!)
                reproductor == C.MEDIA_PLAYER -> MediaPlayerFragment()
                else -> ExoPlayerFragment()
            }.apply {
                if (estado?.type == BasePlaybackService.OFFLINE_VIDEO) {
                    arguments = (arguments ?: Bundle()).apply { putBoolean(PlayerFragment.KEY_OFFLINE, true) }
                }
            }
        }
    }

    private class DeXtra(private val f: PlayerFragment) : ReproductorEnApp {
        // Un reproductor de Xtra restaurado aún sin vista no se puede minimizar: su `minimize` usa la vista y se cae (R13).
        override fun minimize() { if (f.view != null) f.minimize() }
        override fun maximize() = f.maximize()
        override fun close(deleteStates: Boolean) = f.close(deleteStates)
        override fun playPause() = f.playPause()
        override fun startAudioOnly() = f.startAudioOnly()
        override fun canEnterPictureInPicture() = f.canEnterPictureInPicture()
        override fun secondViewIsHidden() = f.secondViewIsHidden()
    }
}
