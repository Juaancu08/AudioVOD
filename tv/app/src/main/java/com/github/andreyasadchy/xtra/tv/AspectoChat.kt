package com.github.andreyasadchy.xtra.tv

import android.app.Activity
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.ViewTreeObserver
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import com.github.andreyasadchy.xtra.R

/**
 * El chat de Xtra con el aspecto de nuestros reproductores. Lo llama `ChatFragment`; fuera de ellos (el chat de la página
 * de un canal) sigue como Xtra, con sus Ajustes.
 *
 * - **Tele** (`TeleReproductor`, `.chatR`): Inter 15 con 21 de interlínea, nombres en negrita, 12 entre mensajes y
 *   márgenes de 24 arriba y abajo y 20 a los lados. Las medidas van en las de la lámina: la tele pinta la pantalla como
 *   1280 de ancho (`Lienzo`), pero el chat es una vista de Android, que mide con la densidad del aparato; [escala] pasa
 *   de una a otra.
 * - **Móvil** (`MovilReproductor`, `.chatV`): Inter con 20 de interlínea para 14 (la letra, la de los Ajustes del chat:
 *   14 de fábrica, como la lámina), nombres en negrita, 10 entre mensajes y márgenes de 12 arriba y abajo y 16 a los lados.
 *
 * En los dos, los mensajes resaltados (primera vez en el chat, recompensas, avisos, menciones) llevan un color del tema
 * en lugar de los verdes y azules de Xtra.
 */
object AspectoChat {
    private enum class Donde { TELE, MOVIL }

    private const val LETRA_TELE = 15f
    private const val INTERLINEA_TELE = 21f
    private const val ENTRE_TELE = 12f
    private const val LADOS_TELE = 20f
    private const val ARRIBA_ABAJO_TELE = 24f

    private const val INTERLINEA_MOVIL = 20f / 14f
    private const val ENTRE_MOVIL = 10f
    private const val LADOS_MOVIL = 16f
    private const val ARRIBA_ABAJO_MOVIL = 12f

    private fun donde(chat: Fragment): Donde? = when {
        chat.activity is AnfitrionChat -> Donde.TELE
        chat.parentFragment is ReproductorMovil -> Donde.MOVIL
        else -> null
    }

    /** Píxeles por cada punto de la lámina: la pantalla de la tele mide 1280 de ancho en Design. */
    private fun escala(actividad: Activity) = actividad.resources.displayMetrics.widthPixels / 1280f

    /** El tamaño de letra de los mensajes (en sp): en la tele, el de la lámina; si no, el de los Ajustes del chat. */
    fun letra(chat: Fragment, deAjustes: Float): Float {
        val actividad = chat.activity ?: return deAjustes
        if (donde(chat) != Donde.TELE) return deAjustes
        val m = actividad.resources.displayMetrics
        return LETRA_TELE * escala(actividad) / (m.density * actividad.resources.configuration.fontScale)
    }

    /** Un tamaño en píxeles calculado con la densidad del aparato (emotes, insignias), pasado a la escala de la lámina. */
    fun medida(chat: Fragment, px: Int): Int {
        val actividad = chat.activity ?: return px
        return if (donde(chat) != Donde.TELE) px else (px * escala(actividad) / actividad.resources.displayMetrics.density).toInt()
    }

    /** Nombres en negrita: en nuestros reproductores, siempre; si no, lo que digan los Ajustes del chat. */
    fun negrita(chat: Fragment, deAjustes: Boolean) = donde(chat) != null || deAjustes

    /** Márgenes, separación entre mensajes, la letra Inter y el color del resalte en cada mensaje que aparece. */
    fun preparar(chat: Fragment, lista: RecyclerView, letraSp: Float) {
        val actividad = chat.activity ?: return
        val donde = donde(chat) ?: return
        val px: (Float) -> Int = when (donde) {
            Donde.TELE -> { v -> (v * escala(actividad)).toInt() }
            Donde.MOVIL -> { v -> (v * actividad.resources.displayMetrics.density).toInt() }
        }
        val lados = px(if (donde == Donde.TELE) LADOS_TELE else LADOS_MOVIL)
        val arriba = px(if (donde == Donde.TELE) ARRIBA_ABAJO_TELE else ARRIBA_ABAJO_MOVIL)
        lista.setPadding(lados, arriba, lados, arriba)
        lista.clipToPadding = false
        val entre = px(if (donde == Donde.TELE) ENTRE_TELE else ENTRE_MOVIL)
        lista.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(r: Rect, v: View, padre: RecyclerView, estado: RecyclerView.State) {
                if (padre.getChildAdapterPosition(v) > 0) r.top = entre
            }
        })
        val inter = ResourcesCompat.getFont(lista.context, R.font.inter_chat)
        val interlinea = when (donde) {
            Donde.TELE -> px(INTERLINEA_TELE)
            Donde.MOVIL -> (letraSp * INTERLINEA_MOVIL * actividad.resources.displayMetrics.scaledDensity).toInt()
        }
        val resaltes = resaltes(actividad)
        // En el móvil, los resaltes con un poco de aire; en la tele, sin relleno, como antes.
        val aire = if (donde == Donde.MOVIL) px(8f) to px(4f) else 0 to 0
        val nuestros = resaltes.values.toSet()
        fun aplicar(v: View) {
            val t = v as? TextView ?: return
            if (inter != null && t.typeface != inter) t.typeface = inter
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && t.lineHeight != interlinea) t.lineHeight = interlinea
            // Xtra pone el resalte como fondo de un color fijo: se cambia por el del tema.
            val fondo = (t.background as? ColorDrawable)?.color
            val nuevo = fondo?.let { resaltes[it] }
            val (lado, alto) = if (nuevo != null || (fondo != null && fondo in nuestros)) aire else 0 to 0
            if (nuevo != null) t.setBackgroundColor(nuevo)
            if (t.paddingLeft != lado || t.paddingTop != alto) t.setPadding(lado, alto, lado, alto)
        }
        lista.addOnChildAttachStateChangeListener(object : RecyclerView.OnChildAttachStateChangeListener {
            override fun onChildViewAttachedToWindow(v: View) = aplicar(v)
            override fun onChildViewDetachedFromWindow(v: View) {}
        })
        // Xtra también repinta en su sitio las filas que se ven (al llegar los emotes, al borrar o traducir un mensaje)
        // y vuelve a poner su color: antes de cada dibujo se repasan las que hay a la vista. Solo mientras la lista está
        // en la ventana: el oyente va a la de la actividad y, si no se quitara, cada chat cerrado se quedaría en memoria.
        val repaso = ViewTreeObserver.OnPreDrawListener {
            for (i in 0 until lista.childCount) aplicar(lista.getChildAt(i))
            true
        }
        lista.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = v.viewTreeObserver.addOnPreDrawListener(repaso)
            override fun onViewDetachedFromWindow(v: View) = v.viewTreeObserver.removeOnPreDrawListener(repaso)
        })
        if (lista.isAttachedToWindow) lista.viewTreeObserver.addOnPreDrawListener(repaso)
    }

    /** Los colores de resalte de Xtra y el que toca en su lugar: morado del tema; las menciones, el rojo del tema. */
    private fun resaltes(actividad: Activity): Map<Int, Int> {
        val p = if (TemaMovil.oscuro(actividad)) Reswitch.oscuro else Reswitch.claro
        val morado = p.colores.primaryContainer.toArgb()
        val rojo = p.colores.errorContainer.toArgb()
        fun c(id: Int) = ContextCompat.getColor(actividad, id)
        return mapOf(
            c(R.color.chatMessageFirst) to morado,
            c(R.color.chatMessageReward) to morado,
            c(R.color.chatMessageNotice) to morado,
            c(R.color.chatMessageMention) to rojo,
        )
    }
}
