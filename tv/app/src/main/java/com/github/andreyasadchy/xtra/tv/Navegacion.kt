package com.github.andreyasadchy.xtra.tv

import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * El movimiento entre pantallas del móvil (`docs/DISENO.md`, «Movimiento»): una pila de pantallas en la que la nueva
 * entra deslizándose desde la derecha y la de atrás se aparta un poco; al volver con la flecha, al revés.
 *
 * El gesto de atrás de Android (atrás predictivo) mueve las pantallas con el dedo, como pide la guía de Android: la de
 * arriba se encoge del 100 % al 90 %, se redondea y se aparta hacia el lado del gesto, y la de debajo asoma tras un velo
 * suave y pasa del 110 % al 100 %. El avance va suavizado al principio del gesto. Si se suelta antes, vuelve a su
 * sitio; si se completa, la de arriba se va. Las curvas son las de `Reswitch.transicion` (Material hace el paso entre
 * pantallas con curvas y duraciones, sin rebote). Con las animaciones quitadas en Android, todo cambia al momento
 * (Compose lo respeta solo).
 *
 * `pila`: las claves de las pantallas abiertas encima de la principal (vacía = la principal). `atras`: quita la de
 * arriba. En la principal no se coge el gesto: sale el de Android, el de volver a la pantalla anterior de la app.
 * Con el buscador abierto, el atrás es suyo (es una ventana encima).
 *
 * En la tele no hay gesto (`docs/DISENO.md`): la tecla Atrás del mando quita la de arriba sin más, con la misma animación
 * que la flecha, y así la pantalla de debajo no se monta dos veces ni pierde el foco del mando.
 */
@Composable
fun PilaAnimada(
    pila: List<String>,
    atras: () -> Unit,
    contenido: @Composable (pila: List<String>) -> Unit,
) {
    val alcance = rememberCoroutineScope()
    /** Cuánto se ha arrastrado el gesto (0 a 1). */
    val arrastre = remember { Animatable(0f) }
    /** Tras soltar el gesto completo, cuánto se ha ido la pantalla de arriba (0 a 1). */
    val salida = remember { Animatable(0f) }
    var borde by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    /** La pila al empezar el gesto, mientras dura; null sin gesto. */
    var conGesto by remember { mutableStateOf<List<String>?>(null) }

    // La pila de ahora, también dentro de un gesto que empezó antes de que cambiara.
    val pilaActual by rememberUpdatedState(pila)
    val tele = LocalAjustesTele.current
    // Con otra pantalla de la tele encima (o yéndose esta), el Atrás no es de aquí.
    BackHandler(enabled = tele && pila.isNotEmpty() && LocalPantallaActiva.current) { atras() }
    PredictiveBackHandler(enabled = !tele && pila.isNotEmpty()) { eventos ->
        val inicio = pilaActual
        conGesto = inicio
        salida.snapTo(0f)
        var completado = false
        try {
            eventos.collect {
                borde = it.swipeEdge
                arrastre.snapTo(Reswitch.transicion.gesto.transform(it.progress))
            }
            // Completado: se quita ya (así un segundo atrás rápido quita la siguiente) y la de arriba termina de irse.
            completado = true
            if (pilaActual == inicio) atras()
            salida.animateTo(1f, Reswitch.transicion.completarGesto())
        } catch (e: CancellationException) {
            // Soltado sin completar: la pantalla vuelve a su sitio. Si ya estaba completado, lo corta un atrás nuevo.
            if (!completado) {
                alcance.launch {
                    arrastre.animateTo(0f, Reswitch.transicion.cancelarGesto())
                    if (conGesto === inicio) conGesto = null
                }
            }
            throw e
        } finally {
            // Terminado (o cortado por otro atrás): se deja todo quieto, salvo que ya haya empezado otro gesto.
            if (completado && conGesto === inicio) {
                conGesto = null
                alcance.launch {
                    arrastre.snapTo(0f)
                    salida.snapTo(0f)
                }
            }
        }
    }

    val enGesto = conGesto
    if (enGesto != null) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val ancho = constraints.maxWidth.toFloat()
            val p = arrastre.value
            val s = salida.value
            val lado = if (borde == BackEventCompat.EDGE_LEFT) 1f else -1f
            val velo = MaterialTheme.colorScheme.scrim
            // La de debajo, del 110 % al 100 % con el gesto (y del todo al completarse). Crece solo dentro de la zona
            // segura: así no pinta encima de la barra de gestos ni de la de arriba, que quedan con el fondo. Encima, un
            // velo que se aclara al completarse para que se distinga de la de arriba.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .clipToBounds(),
            ) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val escala = 1.1f - 0.1f * p
                        val final = escala + (1f - escala) * s
                        scaleX = final
                        scaleY = final
                    },
                ) { contenido(enGesto.dropLast(1)) }
            }
            Box(Modifier.fillMaxSize().background(velo.copy(alpha = Reswitch.transicion.veloGesto * (1f - s))))
            // La de arriba se encoge, se redondea y se aparta; al completarse, se va del todo.
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val escala = 1f - 0.1f * p
                    scaleX = escala
                    scaleY = escala
                    translationX = lado * (ancho * 0.06f * p + ancho * s)
                    alpha = 1f - s
                    shape = RoundedCornerShape(Reswitch.transicion.radioGesto * p)
                    clip = true
                },
            ) { contenido(enGesto) }
        }
    } else {
        AnimatedContent(
            pila,
            transitionSpec = { if (targetState.size >= initialState.size) entrar() else volver() },
            contentKey = { it.lastOrNull() },
            label = "pantallas",
        ) { claves -> contenido(claves) }
    }
}

/** Entrar en una pantalla: la nueva llega desde la derecha y la de atrás se aparta un poco hacia la izquierda. */
private fun entrar(): ContentTransform {
    val t = Reswitch.transicion
    return (slideInHorizontally(t.llegar()) { it } + fadeIn(t.fundidoEntra()))
        .togetherWith(slideOutHorizontally(t.irse()) { -it / 4 } + fadeOut(t.fundidoSale()))
        .apply { targetContentZIndex = 1f }
}

/** Volver con la flecha: la de arriba se encoge y se va a la derecha, y la de atrás vuelve a su sitio. */
private fun volver(): ContentTransform {
    val t = Reswitch.transicion
    return (slideInHorizontally(t.llegar()) { -it / 4 } + fadeIn(t.fundidoEntra()))
        .togetherWith(scaleOut(t.irse(), targetScale = 0.9f) + slideOutHorizontally(t.irse()) { it / 3 } + fadeOut(t.irse()))
        .apply { targetContentZIndex = -1f }
}
