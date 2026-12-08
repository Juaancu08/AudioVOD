package com.github.andreyasadchy.xtra.tv

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import com.github.andreyasadchy.xtra.util.prefs

/**
 * El tema del móvil (objetivo «Móvil nuevo», 14): «Automático» (sigue al móvil, viene puesto), «Claro» u «Oscuro», en
 * la fila «Tema» de Ajustes (`CatalogoAjustes`). Es la única regla: la usan nuestras pantallas (`TemaReswitch`) y las
 * de Xtra que quedan (`applyTheme`, en `util/ContextExtensions.kt`, pide aquí su tema), así nunca queda una en claro y
 * otra en oscuro. La tele va siempre en oscuro, también lo de Xtra que se abre desde ella.
 */
object TemaMovil {
    /** Se guarda en los ajustes de Xtra, así va también en la copia de seguridad. */
    const val CLAVE = "reswitch_tema"
    const val AUTOMATICO = "auto"
    const val CLARO = "claro"
    const val OSCURO = "oscuro"

    val opciones = listOf(AUTOMATICO to "Automático", CLARO to "Claro", OSCURO to "Oscuro")

    /** Lo que se enseña debajo de cada opción en la lista. */
    val notas = mapOf(AUTOMATICO to "Claro de día y oscuro de noche, como el móvil")

    /** Si toca oscuro. Lo no elegido, o un valor que no se conoce, es «Automático». */
    fun oscuro(elegido: String?, sistemaOscuro: Boolean, tele: Boolean): Boolean = when {
        tele -> true
        elegido == CLARO -> false
        elegido == OSCURO -> true
        else -> sistemaOscuro
    }

    /** El tema de Xtra que corresponde: su «Oscuro» (0) o su «Claro» (2), sin los colores del fondo de pantalla. */
    fun temaXtra(oscuro: Boolean) = if (oscuro) "0" else "2"

    fun oscuro(context: Context): Boolean = oscuro(
        context.prefs().getString(CLAVE, AUTOMATICO),
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES,
        esTele(context),
    )

    /** Para `applyTheme` de Xtra. */
    fun temaXtra(context: Context) = temaXtra(oscuro(context))

    fun esTele(context: Context) =
        (context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}
