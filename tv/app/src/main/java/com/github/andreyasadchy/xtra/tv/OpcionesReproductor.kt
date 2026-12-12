package com.github.andreyasadchy.xtra.tv

import androidx.annotation.OptIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/*
 * El panel de opciones del reproductor de la tele sobre la tuerca (lámina `TeleReproOpciones`): calidad, audio y
 * velocidad.
 */

/** Calidad, audio y velocidad en un panel flotante sobre la tuerca (`TeleReproOpciones`). */
@kotlin.OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun TarjetaOpciones(e: EstadoReproductor, foco: FocusRequester, cerrar: () -> Unit) {
    Column(
        Modifier.width(360.dp).heightIn(max = 600.dp)
            .background(Col.Dialogo, RoundedCornerShape(Reswitch.radioBloque))
            .border(1.dp, Col.Borde, RoundedCornerShape(Reswitch.radioBloque))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TituloOpciones("Calidad", arriba = 6)
        Opcion("Automática", "", e.calidadFija == null, foco) {
            e.elegirCalidad(null)
            cerrar()
        }
        // Una opción por resolución: la de más calidad de cada una.
        for (c in e.calidades.distinctBy { it.nombre }.take(7)) {
            val fija = e.calidadFija
            Opcion(c.nombre, "", fija != null && fija.nombre == c.nombre, null) {
                e.elegirCalidad(c)
                cerrar()
            }
        }
        // Calidades que existen pero no se pueden elegir, con el motivo a la vista.
        for (n in e.negadas.take(2)) {
            Column(
                Modifier.fillMaxWidth().border(1.dp, Col.Borde, Reswitch.formaOpcion).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Texto("${n.nombre} · no disponible", tam = 14, peso = 600, color = Col.Texto2, interlineado = 1.36f, lineas = 1)
                Texto(n.motivo.replaceFirstChar { it.uppercase() }, tam = 14, color = Col.Texto2, interlineado = 1.36f)
            }
        }
        if (e.hayServidor && !e.enVivo) {
            TituloOpciones("Audio")
            Opcion("Tu servidor", "completo", e.usarServidor, null) {
                e.elegirAudio(true)
                cerrar()
            }
            Opcion("Twitch", "con silencios", !e.usarServidor, null) {
                e.elegirAudio(false)
                cerrar()
            }
        }
        if (!e.enVivo) {
            TituloOpciones("Velocidad")
            // Las que se ofrecen en Ajustes, en una sola fila como en la lámina (`TeleReproOpciones`): se ven cuatro, del
            // mismo ancho que allí, y la fila se desplaza con el foco. Al bajar a ellas, el foco cae en la elegida, no en
            // la que pille debajo, y la fila empieza enseñándola.
            val velocidades = e.ajustes.velocidades
            val focos = remember { velocidades.map { FocusRequester() } }
            val elegida = velocidades.indexOf(e.velocidad).takeIf { it >= 0 } ?: velocidades.indexOf(1f).coerceAtLeast(0)
            val desplazamiento = rememberScrollState()
            val ancho = with(LocalDensity.current) { (ANCHO_VELOCIDAD + ENTRE_VELOCIDADES).dp.roundToPx() }
            LaunchedEffect(Unit) { desplazamiento.scrollTo((elegida - 1).coerceAtLeast(0) * ancho) }
            // Al moverse, cada velocidad queda entera sin desplazar la fila si ya se ve (`MargenFila`).
            val respiro = with(LocalDensity.current) { RESPIRO_VELOCIDADES.dp.toPx() }
            CompositionLocalProvider(LocalBringIntoViewSpec provides remember(respiro) { MargenFila(respiro) }) {
            Row(
                Modifier.fillMaxWidth().focusRestorer(focos[elegida]).focusGroup().horizontalScroll(desplazamiento)
                    .padding(horizontal = RESPIRO_VELOCIDADES.dp),
                horizontalArrangement = Arrangement.spacedBy(ENTRE_VELOCIDADES.dp),
            ) {
                for ((i, v) in velocidades.withIndex()) {
                    Velocidad(AjustesReproductor.nombreVelocidad(v), e.velocidad == v, Modifier.width(ANCHO_VELOCIDAD.dp).focusRequester(focos[i])) {
                        e.elegirVelocidad(v)
                        cerrar()
                    }
                }
            }
            }
        }
    }
}

/**
 * El ancho de cada velocidad: el de las cuatro de la lámina en el panel de 360 (328 por dentro, con 6 entre ellas),
 * menos el respiro de 2 a cada lado para que la que tiene el foco no se recorte al crecer.
 */
private const val ANCHO_VELOCIDAD = 76
private const val RESPIRO_VELOCIDADES = 2
private const val ENTRE_VELOCIDADES = 6

@Composable
private fun TituloOpciones(texto: String, arriba: Int = 10) {
    Texto(texto, Modifier.padding(start = 8.dp, end = 8.dp, top = arriba.dp, bottom = 2.dp), tam = 15, peso = 700,
        color = Col.Texto2, interlineado = 1.33f, lineas = 1)
}

/** Una fila del panel: su nombre, su detalle en gris y, a la derecha, el punto morado si es la elegida. */
@Composable
private fun Opcion(titulo: String, detalle: String, elegida: Boolean, foco: FocusRequester?, onClick: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val fondo by animateColorAsState(if (enfocado) Col.Texto else Color.Transparent, tween(120), label = "opción")
    val tinta by animateColorAsState(if (enfocado) Col.Fondo else Col.Texto, tween(120), label = "tinta")
    val escala = escalaInteractiva(enfocado, fuente, 1.03f)
    Row(
        Modifier.fillMaxWidth().conFoco(foco)
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .height(44.dp)
            .background(fondo, Reswitch.formaOpcion)
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Texto(titulo, tam = 16, peso = 600, color = tinta, lineas = 1)
        if (detalle.isNotEmpty()) Texto(detalle, tam = 16, color = if (enfocado) Col.Texto2Foco else Col.Texto2, lineas = 1)
        Spacer(Modifier.weight(1f))
        if (elegida) Box(Modifier.size(10.dp).background(if (enfocado) Col.Fondo else Col.Acento, CircleShape))
    }
}

/** Una velocidad: centrada; la elegida, con un aro morado por dentro (oscuro si además tiene el foco). */
@Composable
private fun Velocidad(nombre: String, elegida: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val fondo by animateColorAsState(if (enfocado) Col.Texto else Color.Transparent, tween(120), label = "velocidad")
    val escala = escalaInteractiva(enfocado, fuente, 1.03f)
    val forma = Reswitch.formaOpcion
    Box(
        modifier
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .height(44.dp)
            .background(fondo, forma)
            .then(if (elegida) Modifier.border(2.dp, if (enfocado) Col.Fondo else Col.Acento, forma) else Modifier)
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Texto(nombre, tam = 16, peso = 600, color = if (enfocado) Col.Fondo else Col.Texto, lineas = 1) }
}
