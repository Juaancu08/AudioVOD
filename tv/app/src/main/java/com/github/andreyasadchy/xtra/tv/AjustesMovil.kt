package com.github.andreyasadchy.xtra.tv

import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.github.andreyasadchy.xtra.util.C

/**
 * Lo que se esconde de los ajustes de Xtra en la interfaz de móvil: los ajustes que se han traído a nuestros Ajustes
 * (`AjustesActivity`), para que cada uno se cambie en un solo sitio, y los que Reswitch deja sin efecto.
 */
object AjustesMovil {

    private val OCULTOS = listOf(
        // En nuestros Ajustes.
        C.PLAYER_DEFAULT_QUALITY, C.PLAYER_BACKGROUND_AUDIO_LOCKED, C.UPDATE_CHECK_ENABLED,
        // Sin efecto: los directos se piden sin intermediarios (ver `Repositorio.urlDirecto`).
        "player_use_custom_proxy", "custom_proxy_settings", "player_use_stream_proxy", "stream_proxy_settings",
    )

    /** Se llama al crear cada pantalla de ajustes de Xtra que tiene alguno de ellos. */
    fun preparar(fragment: PreferenceFragmentCompat) {
        OCULTOS.forEach { fragment.findPreference<Preference>(it)?.isVisible = false }
    }

    /** Para el buscador de los ajustes de Xtra, que lee las pantallas enteras: lo escondido no sale. */
    fun oculto(clave: String?) = clave in OCULTOS
}
