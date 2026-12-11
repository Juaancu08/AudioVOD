package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import com.github.andreyasadchy.xtra.R

/**
 * Los diálogos de Xtra que abre nuestro reproductor del móvil (Descargar, Capítulos, Volumen, Lista de espectadores) se
 * ven con los colores de Reswitch, en claro u oscuro como el resto (`TemaMovil`), y la letra Inter, sin rehacerlos:
 * los estilos `Reswitch…` de `res/values/audiovod.xml` van encima del tema de Xtra.
 */
object TemaDialogos {

    /** Las hojas de Xtra (`BottomSheetDialogFragment`): se les da el tema antes de enseñarlas. */
    fun hoja(dialogo: DialogFragment, context: Context): DialogFragment = dialogo.apply {
        setStyle(DialogFragment.STYLE_NORMAL, if (TemaMovil.oscuro(context)) R.style.ReswitchHojaOscura else R.style.ReswitchHojaClara)
    }

    /**
     * El contexto con que un diálogo de Xtra arma su ventana: con el tema de Reswitch si lo ha abierto nuestro
     * reproductor; si no (el reproductor de Xtra para lo descargado), el suyo de siempre.
     */
    fun contexto(dialogo: Fragment): Context {
        val c = dialogo.requireContext()
        if (dialogo.parentFragment !is ReproductorMovil) return c
        return ContextThemeWrapper(c, if (TemaMovil.oscuro(c)) R.style.ReswitchDialogoOscuro else R.style.ReswitchDialogoClaro)
    }
}
