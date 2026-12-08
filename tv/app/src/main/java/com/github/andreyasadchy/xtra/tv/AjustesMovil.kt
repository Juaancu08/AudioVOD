package com.github.andreyasadchy.xtra.tv

import android.content.Context
import androidx.core.content.edit
import com.github.andreyasadchy.xtra.util.prefs

/**
 * Los ajustes de Xtra que no están en los nuestros (`CatalogoAjustes.DESCARTADOS`): vuelven a su valor seguro al abrir
 * la app. Los ajustes de Xtra ya no se abren nunca (`AjustesActivity.desviar`), así que no hay nada que esconder en ellos.
 */
object AjustesMovil {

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
