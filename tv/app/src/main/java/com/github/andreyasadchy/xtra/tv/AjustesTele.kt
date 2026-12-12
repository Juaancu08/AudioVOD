package com.github.andreyasadchy.xtra.tv

import androidx.activity.ComponentActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.ViewModelProvider
import com.github.andreyasadchy.xtra.ui.settings.SettingsViewModel
import kotlinx.coroutines.delay

/**
 * Los Ajustes en la tele (lámina `TeleAjustes` de Design): los mismos de Ajustes del móvil, con su catálogo
 * (`CatalogoAjustes`) y su lógica (`PantallaAjustes`), sin los que en la tele no sirven, pintados para el mando: filas
 * grandes en una sola columna centrada y el foco claro con anillo. Viven en la pestaña Ajustes, bajo la cabecera.
 */

/** Los Ajustes se pintan como en la tele. Lo leen las piezas de `FilasAjustes` para elegir su aspecto. */
val LocalAjustesTele = staticCompositionLocalOf { false }

/** La fila de Ajustes de la tele que lo contiene tiene el foco: lo de la derecha (la flecha) se oscurece con ella. */
val LocalFilaEnfocada = compositionLocalOf { false }

/**
 * En la tele, al volver de una subpantalla, la fila que la abrió («pantalla/fila», por sus títulos): esa fila recupera el
 * foco del mando. Con el título de su pantalla, para que no lo coja una fila del mismo nombre en la que se va.
 */
val LocalVolverAFila = staticCompositionLocalOf<MutableState<String?>?> { null }

/** El título de la pantalla de Ajustes en la que está una fila (en la tele). */
val LocalPantallaTele = staticCompositionLocalOf { "" }

/** Lo que en la tele se hace distinto que en el móvil: la cuenta, con la sesión de la tele y su código de twitch.tv/activate. */
class AjustesEnLaTele(
    val usuario: String?,
    /** Lo que sabe del servidor el Inicio de la tele, lo mismo que dice su cabecera (null mientras se pide). */
    val servidor: EstadoDelServidor?,
    val entrar: () -> Unit,
    val cerrarSesion: () -> Unit,
)

/** La pestaña Ajustes de la tele. */
@Composable
fun AjustesDeLaTele(m: Modelo) {
    val actividad = LocalContext.current as ComponentActivity
    val xtra = remember { ViewModelProvider(actividad, SettingsViewModel.SettingsViewModelFactory)[SettingsViewModel::class.java] }
    TemaReswitch {
        // En los diálogos (elegir, escribir un número, preguntar), el foco del mando se ve mucho más que en el móvil: la
        // capa clara de Material sobre lo enfocado pasa del 10 % al 35 %.
        val foco = RippleConfiguration(Col.Texto, RippleAlpha(0.16f, 0.35f, 0.08f, 0.16f))
        CompositionLocalProvider(LocalAjustesTele provides true, LocalRippleConfiguration provides foco) {
            PantallaAjustes(
                vuelta = 1,
                xtra = xtra,
                version = m.version,
                alSalir = {},
                // Lo que cambia las listas (el servidor, «Listas y pantallas») se ve al momento: se vuelven a pedir.
                alCambiar = { m.inicio.reintentar() },
                alCambiarCuenta = { m.inicio.sesionCambiada() },
                tele = AjustesEnLaTele(
                    usuario = m.inicio.usuario,
                    servidor = m.inicio.servidor,
                    entrar = { m.abrir(Pantalla.Sesion) },
                    cerrarSesion = { m.cerrarSesion() },
                ),
            )
        }
    }
}

/**
 * Una pantalla de Ajustes en la tele: «‹ Ajustes» encima si es una subpantalla, el título a 40 y la lista de 880 en el
 * centro (`TeleAjustesRepro`). Al entrar en una subpantalla, o al volver, el foco va a la lista (a la fila de la que se
 * salió, si se vuelve); al abrir la pestaña se queda en la cabecera.
 */
@Composable
fun PantallaDeAjustesTele(
    titulo: String,
    volverA: String?,
    desplazamiento: ScrollState,
    pedirFoco: Boolean,
    contenido: @Composable () -> Unit,
) {
    val lista = remember { FocusRequester() }
    // Solo al aparecer: después, quien tenga el foco ya lo lleva (y al volver lo pide la fila de la que se salió).
    val alAparecer = remember { pedirFoco }
    if (alAparecer) {
        LaunchedEffect(Unit) {
            repeat(10) {
                delay(60)
                val hecho = try {
                    lista.requestFocus()
                } catch (e: IllegalStateException) {
                    false
                }
                if (hecho) return@LaunchedEffect
            }
        }
    }
    // El desplazamiento ocupa todo el ancho, para que no recorte el anillo de foco de las filas.
    Column(
        Modifier.fillMaxSize().verticalScroll(desplazamiento).padding(bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.width(880.dp)) {
            if (volverA != null) {
                Row(
                    Modifier.padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icono(Ico.Atras, Col.Texto2, 18)
                    Texto(volverA, tam = 16, color = Col.Texto2, lineas = 1)
                }
            }
            Texto(
                titulo, Modifier.padding(bottom = 4.dp).semantics { heading() },
                tam = 40, peso = 700, fuente = Grotesk, interlineado = 1.1f, espaciado = -0.01f, lineas = 1,
            )
            Column(Modifier.focusRequester(lista).focusRestorer().focusGroup()) { contenido() }
        }
    }
}

/** El título de un apartado en la tele: gris, 16 seminegrita. */
@Composable
fun TituloBloqueTele(titulo: String) {
    Texto(
        titulo, Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 10.dp).semantics { heading() },
        tam = 16, peso = 600, color = Col.Texto2, interlineado = 1.25f, lineas = 1,
    )
}

/**
 * Una fila de Ajustes en la tele (`TeleFoco`, «Fila de Ajustes»): 84 de alto sobre el gris de los bloques, icono gris de
 * 26, nombre a 20 y explicación a 16. Con el foco, la fila entera se vuelve clara con el texto oscuro, crece un 2 % y
 * lleva el anillo claro separado: se ve de lejos. Con `Pulsar.Alternar`, la fila entera es el interruptor.
 */
@Composable
fun FilaTele(
    ico: Ico?,
    titulo: String,
    detalle: String?,
    forma: CornerBasedShape,
    punto: Color?,
    pulsar: Pulsar,
    final: @Composable () -> Unit,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    val fondo by animateColorAsState(if (enfocado) Col.Texto else Col.Bloque, tween(140), label = "fila")
    val tinta by animateColorAsState(if (enfocado) Col.Fondo else Col.Texto, tween(140), label = "tinta")
    val tinta2 by animateColorAsState(if (enfocado) Col.Texto2Foco else Col.Texto2, tween(140), label = "tinta2")
    val escala = escalaInteractiva(enfocado, fuente, 1.02f)
    val tacto = LocalHapticFeedback.current
    val foco = remember { FocusRequester() }
    val volverA = LocalVolverAFila.current
    val pantalla = LocalPantallaTele.current
    if (volverA != null && volverA.value == "$pantalla/$titulo") {
        LaunchedEffect(Unit) {
            // Primero se deja terminar de irse a la subpantalla (`Reswitch.transicion`): al desaparecer, suelta el foco
            // y Android lo daría a la primera fila.
            delay(450)
            repeat(10) {
                delay(60)
                val hecho = try {
                    foco.requestFocus()
                } catch (e: IllegalStateException) {
                    false
                }
                if (hecho) {
                    volverA.value = null
                    return@LaunchedEffect
                }
            }
            volverA.value = null
        }
    }
    val (alTocar, comoEs) = when (pulsar) {
        is Pulsar.Tocar -> pulsar.alTocar to Modifier.semantics { role = Role.Button }
        is Pulsar.Alternar -> {
            val cambiar = { vibrarAlternar(tacto, !pulsar.encendido); pulsar.alCambiar(!pulsar.encendido) }
            cambiar to Modifier.comoInterruptor(pulsar.encendido)
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            // La fila con el foco, por encima de las de al lado: que no tapen su anillo.
            .zIndex(if (enfocado) 1f else 0f)
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .heightIn(min = 84.dp)
            .anilloFoco(f, forma)
            .background(fondo, forma)
            .focusRequester(foco)
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = alTocar)
            .then(comoEs)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (ico != null) Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Icono(ico, tinta2, 26) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(titulo, tam = 20, peso = 600, color = tinta, interlineado = 1.3f)
            if (detalle != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (punto != null) Box(Modifier.size(8.dp).background(punto, CircleShape))
                    Texto(detalle, tam = 16, color = tinta2, interlineado = 1.375f)
                }
            }
        }
        CompositionLocalProvider(LocalFilaEnfocada provides enfocado) { final() }
    }
}

/** El anillo de foco (`anilloFoco`) con las esquinas de una forma redondeada distinta en cada lado (las filas pegadas). */
fun Modifier.anilloFoco(intensidad: Float, forma: CornerBasedShape, grueso: Dp = 3.dp): Modifier = drawBehind {
    if (intensidad > 0.01f) {
        val grosor = grueso.toPx()
        val fuera = 4.dp.toPx() + grosor / 2
        fun esquina(c: androidx.compose.foundation.shape.CornerSize) = CornerRadius(c.toPx(size, this) + fuera)
        val anillo = Path().apply {
            addRoundRect(
                RoundRect(
                    Rect(-fuera, -fuera, size.width + fuera, size.height + fuera),
                    esquina(forma.topStart), esquina(forma.topEnd), esquina(forma.bottomEnd), esquina(forma.bottomStart),
                ),
            )
        }
        drawPath(anillo, Col.Texto.copy(alpha = intensidad), style = Stroke(grosor))
    }
}

/** La forma de la fila `i` de un bloque de `n`: redondeada por fuera y casi recta por dentro (`docs/DISENO.md`). */
fun formaEnBloque(i: Int, n: Int): RoundedCornerShape {
    val arriba = if (i == 0) Reswitch.radioBloque else Reswitch.radioUnion
    val abajo = if (i == n - 1) Reswitch.radioBloque else Reswitch.radioUnion
    return RoundedCornerShape(topStart = arriba, topEnd = arriba, bottomStart = abajo, bottomEnd = abajo)
}
