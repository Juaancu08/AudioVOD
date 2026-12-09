package com.github.andreyasadchy.xtra.tv

import android.app.Activity
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.RecyclerView
import com.github.andreyasadchy.xtra.R

/**
 * El chat de Xtra con el aspecto del chat del reproductor de la tele (`TeleReproductor`, `.chatR`): Inter 15 con 21 de
 * interlínea, los nombres en negrita, 12 entre mensajes y márgenes de 24 arriba y abajo y 20 a los lados. Solo en la
 * actividad de tele (`AnfitrionChat`); en el móvil el chat sigue con sus Ajustes. Lo llama `ChatFragment`.
 *
 * Las medidas van en las de la lámina: la tele pinta la pantalla como 1280 de ancho (`Lienzo`), pero el chat es una vista
 * de Android, que mide con la densidad del aparato; [escala] pasa de una a otra.
 */
object ChatTele {
    const val LETRA = 15f
    private const val INTERLINEA = 21f
    private const val ENTRE = 12f
    private const val LADOS = 20f
    private const val ARRIBA_ABAJO = 24f

    fun esTele(actividad: Activity?) = actividad is AnfitrionChat

    /** Píxeles por cada punto de la lámina: la pantalla de la tele mide 1280 de ancho en Design. */
    private fun escala(actividad: Activity) = actividad.resources.displayMetrics.widthPixels / 1280f

    /** El tamaño de letra de los mensajes (en sp): en la tele, el de la lámina; si no, el de los Ajustes del chat. */
    fun letra(actividad: Activity?, deAjustes: Float): Float {
        if (actividad == null || !esTele(actividad)) return deAjustes
        val m = actividad.resources.displayMetrics
        return LETRA * escala(actividad) / (m.density * actividad.resources.configuration.fontScale)
    }

    /** Un tamaño en píxeles calculado con la densidad del aparato (emotes, insignias), pasado a la escala de la lámina. */
    fun medida(actividad: Activity?, px: Int): Int =
        if (actividad == null || !esTele(actividad)) px else (px * escala(actividad) / actividad.resources.displayMetrics.density).toInt()

    /** Nombres en negrita: en la tele, siempre; si no, lo que digan los Ajustes del chat. */
    fun negrita(actividad: Activity?, deAjustes: Boolean) = esTele(actividad) || deAjustes

    /** Márgenes, separación entre mensajes y la letra Inter en cada mensaje que aparece. */
    fun preparar(actividad: Activity?, lista: RecyclerView) {
        if (actividad == null || !esTele(actividad)) return
        val e = escala(actividad)
        fun px(v: Float) = (v * e).toInt()
        lista.setPadding(px(LADOS), px(ARRIBA_ABAJO), px(LADOS), px(ARRIBA_ABAJO))
        lista.clipToPadding = false
        val entre = px(ENTRE)
        lista.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(r: Rect, v: View, padre: RecyclerView, estado: RecyclerView.State) {
                if (padre.getChildAdapterPosition(v) > 0) r.top = entre
            }
        })
        val inter = ResourcesCompat.getFont(lista.context, R.font.inter_chat)
        val interlinea = px(INTERLINEA)
        lista.addOnChildAttachStateChangeListener(object : RecyclerView.OnChildAttachStateChangeListener {
            override fun onChildViewAttachedToWindow(v: View) {
                val t = v as? TextView ?: return
                t.setPadding(0, 0, 0, 0)
                if (inter != null) t.typeface = inter
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) t.lineHeight = interlinea
            }

            override fun onChildViewDetachedFromWindow(v: View) {}
        })
    }
}
