package com.github.andreyasadchy.xtra.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp

// Las medidas y piezas con las que se colocan las filas de tarjetas de la tele (`Fila`, en `Pantallas.kt`) y otras
// filas que se desplazan con el mando (las velocidades del reproductor).

/** El margen de la pantalla de la tele y el de una tarjeta de vídeo (`TeleInicio`). */
const val MARGEN = 64
const val ANCHO_TARJETA = 272
/** Lo que sale por los lados una tarjeta con el foco: el anillo (4 separado 4) y su crecimiento del 6 %. */
const val SITIO_FOCO = 16
/** Lo que sale por arriba: el anillo y el crecimiento, que va hacia arriba (la tarjeta crece desde abajo). */
const val ARRIBA_FOCO = 20

/** Sube el contenido `dp` sin ocupar ese sitio: lo de arriba (el título) queda más cerca y lo de abajo, también. */
fun Modifier.subir(dp: Int) = layout { medible, restricciones ->
    val p = medible.measure(restricciones)
    val px = dp.dp.roundToPx()
    layout(p.width, (p.height - px).coerceAtLeast(0)) { p.place(0, -px) }
}

/** Ocupa `dp` menos por abajo sin recortar nada: lo que va debajo queda más cerca. */
fun Modifier.acortar(dp: Int) = layout { medible, restricciones ->
    val p = medible.measure(restricciones)
    layout(p.width, (p.height - dp.dp.roundToPx()).coerceAtLeast(0)) { p.place(0, 0) }
}

/** Al mover el foco por una fila, la tarjeta queda entera y a [margen] de cada borde; si ya lo está, no se mueve. */
@OptIn(ExperimentalFoundationApi::class)
class MargenFila(private val margen: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val antes = offset - margen
        val despues = offset + size - (containerSize - margen)
        return when {
            antes < 0 -> antes
            despues > 0 -> despues
            else -> 0f
        }
    }
}
