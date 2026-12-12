@file:kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.github.andreyasadchy.xtra.tv

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

/*
 * Lo que el reproductor del móvil cuenta del vídeo: de pie, debajo del vídeo, el título, el canal, la insignia y la
 * leyenda de los tramos; y las piezas que comparte con los botones (la pastilla, el avatar, la línea del directo).
 */

/** De pie, debajo del vídeo: título, canal, la insignia y la leyenda de los tramos (o «En directo»). */
@Composable
internal fun Info(e: EstadoReproductor, espectadores: Int?, abrirOpciones: () -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val paleta = LocalPaleta.current
    val directo = (e.medio as? Medio.EnVivo)?.directo
    val insignia = CaraReproductor.insignia(e.hayGrabacion, e.servidorEnUso, e.tramosBarra)
    Column(modifier.background(c.background)) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)) {
            Text(e.titulo, style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 16.sp, lineHeight = 22.sp), color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (e.subtitulo.isNotBlank()) Text(e.subtitulo, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (insignia != null || directo != null || e.tramosBarra.isNotEmpty()) {
                FlowRow(
                    Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (directo != null) {
                        PastillaMovil("● En directo", paleta.enDirecto, paleta.sobreDirecto)
                        Text(lineaDirecto(directo, espectadores), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    } else {
                        InsigniaMovil(e, sobreVideo = false, onClick = abrirOpciones)
                        if (e.tramosBarra.isNotEmpty()) {
                            Leyenda(e.tramosBarra, e.grabacionApartada, c.primary, paleta.enDirecto, c.onSurfaceVariant, Arrangement.spacedBy(14.dp))
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
    }
}

/**
 * La insignia: «Audio completo» con el icono de Reswitch o «Audio de Twitch» (`CaraReproductor.insignia`); tocarla abre
 * «Calidad y opciones», que también se abre siempre desde su botón (decisión 10c).
 */
@Composable
internal fun InsigniaMovil(e: EstadoReproductor, sobreVideo: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    when (CaraReproductor.insignia(e.hayGrabacion, e.servidorEnUso, e.tramosBarra)) {
        CaraReproductor.Insignia.COMPLETO -> PastillaMovil(
            "Audio completo",
            if (sobreVideo) Color(0xFF330C6E) else c.primaryContainer,
            if (sobreVideo) Color(0xFFE3D1FF) else c.onPrimaryContainer,
            conIcono = true, descripcion = "Audio completo, de tu servidor. Cambiar", onClick = onClick,
        )
        CaraReproductor.Insignia.TWITCH -> PastillaMovil(
            "Audio de Twitch",
            if (sobreVideo) Color(0x2EFFFFFF) else c.surfaceContainerHighest,
            if (sobreVideo) SobreVideo.Texto else c.onSurface,
            descripcion = "Audio de Twitch. Cambiar", onClick = onClick,
        )
        null -> {}
    }
}

/**
 * Una pastilla de 32 de alto (la insignia y «En directo» del reproductor, «Audio completo» en la portada del Inicio);
 * con [onClick], se cuadra un poco al pulsarla.
 */
@Composable
internal fun PastillaMovil(
    texto: String, fondo: Color, color: Color, conIcono: Boolean = false, descripcion: String? = null, onClick: (() -> Unit)? = null,
) {
    val fuente = remember { MutableInteractionSource() }
    val pulsada by fuente.collectIsPressedAsState()
    val radio by animateDpAsState(if (pulsada) 10.dp else 16.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "insignia")
    Row(
        Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(radio)).background(fondo)
            .then(
                if (onClick != null) Modifier.selectable(false, interactionSource = fuente, indication = null, role = Role.Button, onClick = onClick)
                    .semantics { if (descripcion != null) contentDescription = descripcion } else Modifier
            )
            .padding(start = if (conIcono) 4.dp else 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (conIcono) IconoReswitch(24, conSombra = false)
        Text(texto, style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 14.sp, lineHeight = 20.sp), color = color, maxLines = 1)
    }
}

/** La leyenda de los colores de los tramos (`CaraReproductor.leyenda`). */
@Composable
internal fun Leyenda(tramos: List<CaraReproductor.TramoBarra>, apartada: Boolean, morado: Color, rojo: Color, texto: Color, separacion: Arrangement.Horizontal) {
    val l = CaraReproductor.leyenda(tramos, apartada)
    FlowRow(horizontalArrangement = separacion, verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        l.recuperados?.let { Muestra(morado, it, texto) }
        l.sinGrabacion?.let { Muestra(rojo, it, texto) }
    }
}

@Composable
private fun Muestra(color: Color, texto: String, colorTexto: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(14.dp).height(6.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(6.dp))
        Text(texto, style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp), color = colorTexto)
    }
}

/** El avatar del canal (tumbado). */
@Composable
internal fun Avatar(e: EstadoReproductor) {
    val logo = when (val m = e.medio) {
        is Medio.Vod -> m.video.canalLogo
        is Medio.EnVivo -> m.directo.canalLogo
        is Medio.Recorte -> null
    }
    Box(Modifier.padding(start = 2.dp).size(36.dp).clip(CircleShape).background(Color(0xFF26262C)), contentAlignment = Alignment.Center) {
        if (!logo.isNullOrBlank()) AsyncImage(model = logo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icono(Ico.Persona, Color(0xFF3B3B44), tam = 20)
    }
}

/** «3,1 mil personas viendo · 2:14:05» (`CaraReproductor.lineaDirecto`). */
internal fun lineaDirecto(d: Directo, espectadores: Int?): String =
    CaraReproductor.lineaDirecto(espectadores ?: d.espectadores, segundosDesde(d.inicio))
