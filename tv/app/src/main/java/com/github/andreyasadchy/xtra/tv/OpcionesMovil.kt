@file:kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.github.andreyasadchy.xtra.tv

import androidx.annotation.OptIn
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/*
 * «Calidad y opciones» del reproductor del móvil: la hoja con la calidad, el audio de tu servidor y la velocidad.
 */

/**
 * «Calidad y opciones», la hoja que sube desde abajo (decisión 10c): la calidad, el audio de tu servidor con su
 * interruptor (decisión 10d) y la velocidad. Tumbado, centrada y más estrecha.
 */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HojaOpciones(e: EstadoReproductor, vertical: Boolean, cerrar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    HojaDeAbajo(vertical, cerrar) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text("Calidad y opciones", Modifier.padding(horizontal = 24.dp, vertical = 4.dp), style = Reswitch.tituloPequeno, color = c.onSurface)
            Apartado("Calidad")
            OpcionRadio("Automática", e.calidadFija == null) { e.elegirCalidad(null); cerrar() }
            e.calidades.distinctBy { it.nombre }.forEach { q ->
                OpcionRadio(q.nombre, e.calidadFija?.nombre == q.nombre) { e.elegirCalidad(q); cerrar() }
            }
            e.negadas.forEach { n ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Radio(false, apagado = true)
                    Column(Modifier.weight(1f)) {
                        Text("${n.nombre} · no disponible", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
                        Text(n.motivo.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                }
            }
            if (e.hayGrabacion && e.hayServidor) {
                Apartado("Audio")
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp)
                        .toggleable(e.usarServidor, role = Role.Switch) { e.elegirAudio(it) }
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Audio de tu servidor", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        Text(CaraReproductor.detalleAudio(e.usarServidor, e.tramosBarra), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                    Switch(
                        checked = e.usarServidor, onCheckedChange = null,
                        thumbContent = if (e.usarServidor) ({ Icon(tic(), null, Modifier.size(SwitchDefaults.IconSize)) }) else null,
                    )
                }
            }
            if (!e.enVivo) {
                Apartado("Velocidad")
                FlowRowVelocidades(e, cerrar)
            }
        }
    }
}

/** El tic del interruptor encendido. */
@Composable
private fun tic(): androidx.compose.ui.graphics.vector.ImageVector = remember {
    androidx.compose.ui.graphics.vector.ImageVector.Builder("tic", 24.dp, 24.dp, 24f, 24f).addPath(
        androidx.compose.ui.graphics.vector.PathParser().parsePathString("M5 12.5l4.5 4.5L19 7.5").toNodes(),
        stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 3f,
        strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round, strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
    ).build()
}

@Composable
private fun FlowRowVelocidades(e: EstadoReproductor, cerrar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    FlowRow(Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        e.ajustes.velocidades.forEach { v ->
            val elegida = abs(v - e.velocidad) < 0.001f
            val fuente = remember { MutableInteractionSource() }
            val pulsado by fuente.collectIsPressedAsState()
            val radio by animateDpAsState(if (pulsado) 10.dp else 18.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "chip")
            Box(
                Modifier.height(36.dp).clip(RoundedCornerShape(radio))
                    .then(if (elegida) Modifier.background(c.primaryContainer) else Modifier.border(1.dp, c.outline, RoundedCornerShape(radio)))
                    .selectable(elegida, interactionSource = fuente, indication = null, role = Role.Button) { e.elegirVelocidad(v); cerrar() }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    AjustesReproductor.nombreVelocidad(v),
                    style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 14.sp, fontFeatureSettings = "tnum"),
                    color = if (elegida) c.onPrimaryContainer else c.onSurface,
                )
            }
        }
    }
}

@Composable
private fun Apartado(texto: String) {
    Text(texto, Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun OpcionRadio(texto: String, elegida: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(elegida, role = Role.RadioButton, onClick = onClick).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Radio(elegida)
        Text(texto, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** El círculo de una opción de la lista, como en la lámina: borde gris y, elegida, morado con su punto. */
@Composable
private fun Radio(elegida: Boolean, apagado: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(20.dp).graphicsLayer { alpha = if (apagado) 0.5f else 1f }
            .border(2.dp, if (elegida) c.primary else c.onSurfaceVariant, CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (elegida) Box(Modifier.size(10.dp).background(c.primary, CircleShape)) }
}
