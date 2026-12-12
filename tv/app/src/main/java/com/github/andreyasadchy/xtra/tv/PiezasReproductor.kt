package com.github.andreyasadchy.xtra.tv

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import com.github.andreyasadchy.xtra.ui.chat.ChatFragment

/*
 * Piezas de la pantalla del reproductor de la tele (lámina `TeleReproductor`): la rueda de carga, el aviso flotante,
 * el chat de Xtra incrustado y los botones redondos translúcidos. Solo pintan; las monta `PantallaReproductor`.
 */

private val Cristal = Color(0x29FFFFFF)

/** Rueda de carga. */
@Composable
internal fun Rueda() {
    val giro by rememberInfiniteTransition(label = "rueda").animateFloat(
        0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "giro",
    )
    Canvas(Modifier.size(54.dp)) {
        val grosor = 5.dp.toPx()
        drawArc(Color(0x40FFFFFF), 0f, 360f, false, Offset(grosor, grosor), Size(size.width - grosor * 2, size.height - grosor * 2), style = Stroke(grosor))
        drawArc(
            Col.Texto, giro, 96f, false, Offset(grosor, grosor), Size(size.width - grosor * 2, size.height - grosor * 2),
            style = Stroke(grosor, cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
    }
}

/**
 * Aviso flotante (`TeleReproductor`): uno del motor (la caída del servidor, «Sigues donde lo dejaste») o, con los
 * controles o la barra a la vista, el tramo silenciado en el que se está.
 */
@Composable
internal fun AvisoTramo(e: EstadoReproductor, panel: Boolean, conControles: Boolean, modifier: Modifier) {
    val tramo = e.tramoActual()
    val delMotor = e.aviso
    androidx.compose.animation.AnimatedVisibility(
        !panel && !e.buscando && (delMotor != null || (tramo != null && conControles)),
        modifier, enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 2 }, exit = fadeOut(tween(200)),
    ) {
        Row(
            Modifier.height(44.dp)
                .background(Col.Dialogo, CircleShape)
                .border(1.dp, Col.Acento, CircleShape)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(9.dp).background(Col.Acento, CircleShape))
            if (delMotor != null) {
                Texto(delMotor.texto, tam = 16, peso = 700, lineas = 1)
            } else {
                Texto("Tramo silenciado en Twitch", tam = 16, peso = 700, lineas = 1)
                Texto(CaraReproductor.detalleTramo(e.suenaServidor, e.hayGrabacion), tam = 16, color = Col.Texto2, lineas = 1)
            }
        }
    }
}

/**
 * Incrusta el chat original de Xtra (un fragmento) en la pantalla de tele. Solo se lee: el foco del mando no entra.
 */
@Composable
internal fun ChatXtra(clave: String, modifier: Modifier, crear: () -> ChatFragment) {
    val actividad = LocalContext.current as? FragmentActivity ?: return
    val idContenedor = remember { View.generateViewId() }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            FragmentContainerView(ctx).apply {
                id = idContenedor
                isFocusable = false
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            }
        },
    )
    DisposableEffect(clave) {
        val fm = actividad.supportFragmentManager
        val etiqueta = "chat_tv"
        val principal = Handler(Looper.getMainLooper())
        principal.post {
            if (!fm.isStateSaved && !fm.isDestroyed && actividad.findViewById<View>(idContenedor) != null) {
                fm.beginTransaction().replace(idContenedor, crear(), etiqueta).commitAllowingStateLoss()
            }
        }
        onDispose {
            principal.removeCallbacksAndMessages(null)
            if (!fm.isDestroyed) {
                fm.findFragmentByTag(etiqueta)?.let { fm.beginTransaction().remove(it).commitAllowingStateLoss() }
            }
        }
    }
}

/** Botón redondo translúcido del reproductor. Con el foco se vuelve claro con anillo, crece y enseña su nombre encima. */
@Composable
internal fun BotonCristal(
    icono: Ico,
    etiqueta: String,
    onClick: () -> Unit,
    foco: FocusRequester? = null,
    tam: Int = 52,
    texto: String? = null,
    activo: Boolean = false,
    numero: Int? = null,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    val fondo by animateColorAsState(if (enfocado) Col.Texto else if (activo) Col.AcentoFondo else Cristal, tween(140), label = "cristal")
    val tinta by animateColorAsState(if (enfocado) Col.Fondo else if (activo) Col.AcentoTexto else Col.Texto, tween(140), label = "tinta")
    val escala = escalaInteractiva(enfocado, fuente, 1.12f)
    Box(Modifier.conFoco(foco), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .graphicsLayer { scaleX = escala; scaleY = escala }
                .height(tam.dp)
                .then(if (texto == null) Modifier.width(tam.dp) else Modifier)
                .anilloFoco(f, (tam / 2).dp)
                .background(fondo, CircleShape)
                .onFocusChanged { enfocado = it.isFocused }
                .clickable(interactionSource = fuente, indication = null, onClick = onClick)
                .padding(horizontal = if (texto == null) 0.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        ) {
            // Como en la lámina: Pausa y Reproducir a 28, las flechas con su número a 24 y lo demás a 22.
            Crossfade(icono, animationSpec = tween(150), label = "icono") {
                Icono(it, tinta, if (tam > 56) 28 else if (numero != null) 24 else 22, numero = numero)
            }
            if (texto != null) Texto(texto, tam = 16, peso = 600, color = tinta, lineas = 1, tabular = true)
        }
        if (f > 0.01f) {
            // Su nombre, 16 por encima del botón (el crecimiento con el foco incluido).
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = (-16 - tam * 0.06f).dp).flotanteArriba()
                    .alpha(f).background(Col.Dialogo, CircleShape).padding(horizontal = 12.dp, vertical = 5.dp),
            ) { Texto(etiqueta, tam = 13, peso = 600, interlineado = 1.38f, lineas = 1) }
        }
    }
}
