package com.github.andreyasadchy.xtra.tv

import android.content.Context
import androidx.core.content.edit
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.github.andreyasadchy.xtra.util.prefs

/**
 * Los ajustes de Xtra frente a los nuestros (`CatalogoAjustes`): lo que ya está en nuestros Ajustes o se ha quitado se
 * esconde en las pantallas de Xtra, para que cada ajuste se cambie en un solo sitio, y lo quitado vuelve a su valor
 * seguro al abrir la app.
 */
object AjustesMovil {

    private fun escondido(clave: String?) = clave != null && (clave in CatalogoAjustes.claves || clave in CatalogoAjustes.DESCARTADOS)

    /** Se llama al crear cada pantalla de ajustes de Xtra que tiene alguno de ellos. */
    fun preparar(fragment: PreferenceFragmentCompat) {
        val raiz = fragment.preferenceScreen ?: return
        fun recorrer(p: Preference) {
            if (escondido(p.key)) p.isVisible = false
            if (p is androidx.preference.PreferenceGroup) (0 until p.preferenceCount).forEach { recorrer(p.getPreference(it)) }
        }
        recorrer(raiz)
    }

    /** Para el buscador de los ajustes de Xtra, que lee las pantallas enteras: lo escondido no sale. */
    fun oculto(clave: String?) = escondido(clave)

    /**
     * Pone cada ajuste quitado en su valor seguro (decidido por el usuario, `docs/PLAN.md`): así nadie se queda con uno
     * que ya no puede cambiar (por ejemplo, el reproductor que no lleva el audio recuperado). Se llama al abrir la
     * interfaz de móvil (`MainActivity.onCreate`), justo después de que Xtra ponga al día sus ajustes (en la primera
     * instalación escribe el tema), y solo escribe lo que ha cambiado.
     */
    fun forzar(context: Context) {
        val prefs = context.prefs()
        val todo = prefs.all
        // Lo que no está guardado usa el de fábrica de Xtra, salvo lo que Reswitch necesita distinto: eso se escribe siempre.
        val cambios = CatalogoAjustes.DESCARTADOS.filter { (clave, q) ->
            q.valor != null && todo[clave] != q.valor && (todo[clave] != null || q.loNecesitaReswitch)
        }
        if (cambios.isNotEmpty()) {
            prefs.edit {
                cambios.forEach { (clave, q) ->
                    when (val v = q.valor) {
                        is Boolean -> putBoolean(clave, v)
                        is String -> putString(clave, v)
                        else -> Unit
                    }
                }
            }
        }
    }
}
