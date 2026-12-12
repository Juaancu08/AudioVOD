package com.github.andreyasadchy.xtra.tv

import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/*
 * La barra del tiempo del reproductor de la tele: el reloj, la leyenda de los tramos, la barra fina con los tramos
 * silenciados en dos colores y, al buscar, la miniatura de ese instante.
 */

/** Tiempo, barra fina con los tramos silenciados y, al moverse por ella, la miniatura de ese instante. */
@Composable
internal fun ZonaBarra(
    e: EstadoReproductor, vista: VistaPrevia?, hojas: Map<Int, ImageBitmap>, interactiva: Boolean,
    alBuscarHoja: (Int) -> Unit, alTocar: () -> Unit,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // La línea del tiempo: dónde se está, cuánto dura y, a la derecha, la leyenda de los colores de los tramos. La
        // barra mínima de los saltos con los controles ocultos va sin ella.
        if (interactiva) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto(reloj(e.posicion / 1000), tam = 22, peso = 700, interlineado = 1.27f, tabular = true, lineas = 1)
            Texto("/ ${reloj(e.duracion / 1000)}", tam = 17, color = Col.Texto2, interlineado = 1.41f, tabular = true, lineas = 1)
            if (e.tramosBarra.isNotEmpty()) {
                Spacer(Modifier.weight(1f))
                val l = CaraReproductor.leyenda(e.tramosBarra, e.grabacionApartada)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    l.recuperados?.let { Muestra(Col.Acento, it) }
                    l.sinGrabacion?.let { Muestra(Col.RojoDirecto, it) }
                }
            }
        }
        // Altura fija: la miniatura flota por encima sin empujar la barra.
        BoxWithConstraints(Modifier.fillMaxWidth().height(22.dp)) {
            val dur = e.duracion.coerceAtLeast(1).toFloat()
            val frac by animateFloatAsState(
                (e.posicion / dur).coerceIn(0f, 1f),
                if (e.buscando) tween(90) else tween(260, easing = LinearEasing), label = "barra",
            )
            val base = if (interactiva) {
                Modifier.fillMaxWidth()
                    .onKeyEvent { ev ->
                        if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                        // Una pulsación salta 30 s; manteniendo la tecla, el salto crece hasta ir por minutos.
                        val paso = Saltos.paso(ev.nativeKeyEvent.repeatCount, 30_000)
                        when (ev.key) {
                            Key.DirectionLeft -> { e.saltar(-paso); alTocar(); true }
                            Key.DirectionRight -> { e.saltar(paso); alTocar(); true }
                            else -> false
                        }
                    }
                    .onFocusChanged { enfocado = it.isFocused }
                    .focusable(interactionSource = fuente)
            } else Modifier.fillMaxWidth()
            Canvas(base.height(22.dp)) {
                val alto = (4 + 5 * f).dp.toPx()
                val y = (size.height - alto) / 2
                val radio = CornerRadius(alto / 2)
                drawRoundRect(Color(0x59FFFFFF), Offset(0f, y), Size(size.width, alto), radio)
                drawRoundRect(Col.Texto, Offset(0f, y), Size(size.width * frac, alto), radio)
                // Los tramos silenciados: morados si la grabación los recupera, rojos si no hay grabación (`CaraReproductor`).
                for (t in e.tramosBarra) {
                    val x0 = (t.inicio * 1000 / dur).toFloat().coerceIn(0f, 1f) * size.width
                    val x1 = (t.fin * 1000 / dur).toFloat().coerceIn(0f, 1f) * size.width
                    drawRect(if (t.recuperado) Col.Acento else Col.RojoDirecto, Offset(x0, y), Size((x1 - x0).coerceAtLeast(3.dp.toPx()), alto))
                }
                // El pomo: blanco de 12; con el foco, morado de 22 con un aro blanco de 3 pegado.
                val r = (6 + 5 * f).dp.toPx()
                val centro = Offset(size.width * frac, size.height / 2)
                if (f > 0.01f) drawCircle(Col.Texto.copy(alpha = f), r + 3.dp.toPx(), centro)
                drawCircle(if (enfocado) Col.Acento else Col.Texto, r, centro)
            }
            // Miniatura del instante al que se va, mientras se busca
            if (vista != null && e.buscando) {
                val ancho = 232.dp
                val x = (maxWidth * frac - ancho / 2).coerceIn(0.dp, (maxWidth - ancho).coerceAtLeast(0.dp))
                val hoja = vista.hoja(e.posicion)
                LaunchedEffect(hoja) { alBuscarHoja(hoja) }
                Miniaturita(vista, hojas, e.posicion, Modifier.offset(x = x, y = (-124).dp).width(ancho).requiredHeight(131.dp))
            }
        }
    }
}

/** Una línea de la leyenda: la muestra del color del tramo y lo que significa. */
@Composable
private fun Muestra(color: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(16.dp).height(6.dp).background(color, RoundedCornerShape(3.dp)))
        Texto(texto, tam = 15, color = Col.Texto2, interlineado = 1.33f, lineas = 1)
    }
}

@Composable
private fun Miniaturita(v: VistaPrevia, hojas: Map<Int, ImageBitmap>, posMs: Long, modifier: Modifier) {
    val hoja = hojas[v.hoja(posMs)]
    val celda = v.celda(posMs)
    val origen = IntOffset((celda % v.columnas) * v.ancho, (celda / v.columnas) * v.alto)
    Box(
        modifier.clip(Reswitch.formaOpcion).background(Col.Superficie).border(2.dp, Col.Texto, Reswitch.formaOpcion),
    ) {
        // Una hoja más pequeña de lo que dice Twitch no se dibuja (fuera de ella, Android se cierra).
        if (hoja != null && origen.x + v.ancho <= hoja.width && origen.y + v.alto <= hoja.height) {
            Canvas(Modifier.fillMaxSize()) {
                drawImage(
                    hoja,
                    srcOffset = origen,
                    srcSize = IntSize(v.ancho, v.alto),
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                )
            }
        }
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp).background(Color(0xCC000000), CircleShape)
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) { Texto(reloj(posMs / 1000), tam = 14, peso = 700, tabular = true, lineas = 1) }
    }
}
