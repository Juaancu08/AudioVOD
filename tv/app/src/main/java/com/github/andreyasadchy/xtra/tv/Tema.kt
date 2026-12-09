package com.github.andreyasadchy.xtra.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.github.andreyasadchy.xtra.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Los colores de la tele: los de la paleta oscura del móvil (`Reswitch.oscuro`, `docs/DISENO.md`), con el nombre que
 * usan las pantallas de la tele. No hay ningún valor aquí: la tele es siempre oscura y sale de la misma tabla.
 */
object Col {
    private val p = Reswitch.oscuro
    private val c = p.colores

    /** Fondo de pantalla. */
    val Fondo = c.background
    /** Bloques de Ajustes y lo que va encima del fondo (la pestaña abierta, el estado del servidor). */
    val Bloque = c.surfaceContainer
    /** Miniaturas vacías. */
    val Superficie = c.surfaceContainerHigh
    /** Botón secundario y pista de las barras. */
    val Boton = c.surfaceContainerHighest
    /** Separaciones finas y el borde rayado de «Próximo directo». */
    val Borde = c.outlineVariant
    val Texto = c.onSurface
    /** Texto 2, iconos y títulos de apartado. */
    val Texto2 = c.onSurfaceVariant
    /** El morado: botón principal, barras de progreso, «SEGUIR VIENDO». */
    val Acento = c.primary
    val SobreAcento = c.onPrimary
    /** Fondo morado oscuro de la insignia «Audio completo» y su texto. */
    val AcentoFondo = c.primaryContainer
    val AcentoTexto = c.onPrimaryContainer
    val Verde = p.conectado
    val Rojo = c.error
    val RojoDirecto = p.enDirecto
    val SobreDirecto = p.sobreDirecto
    val Dialogo = p.dialogo

    /** El texto 2 de lo que tiene el foco (fondo claro): el gris de las separaciones finas, como en Design. */
    val Texto2Foco = c.outlineVariant
}

// Pesos fijos generados a partir de las fuentes variables (los pesos variables no se aplican bien en todas las teles).
val Grotesk = FontFamily(
    Font(R.font.grotesk_500, FontWeight.W500),
    Font(R.font.grotesk_700, FontWeight.W700),
)

val Inter = FontFamily(
    Font(R.font.inter_400, FontWeight.W400),
    Font(R.font.inter_500, FontWeight.W500),
    Font(R.font.inter_600, FontWeight.W600),
    Font(R.font.inter_700, FontWeight.W700),
)

/**
 * Hace que la pantalla mida siempre 1280 unidades de ancho, sea cual sea la resolución de la tele,
 * para que las medidas del diseño (hecho a 1280×720) valgan tal cual.
 */
@Composable
fun Lienzo(contenido: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Col.Fondo)) {
        val escala = constraints.maxWidth / 1280f
        CompositionLocalProvider(LocalDensity provides Density(escala, 1f)) {
            Box(Modifier.fillMaxSize()) { contenido() }
        }
    }
}

@Composable
fun Texto(
    texto: String,
    modifier: Modifier = Modifier,
    tam: Int = 16,
    peso: Int = 400,
    color: Color = Col.Texto,
    fuente: FontFamily = Inter,
    lineas: Int = Int.MAX_VALUE,
    interlineado: Float = 0f,
    espaciado: Float = 0f,
    tabular: Boolean = false,
    alinear: TextAlign = TextAlign.Start,
) {
    BasicText(
        text = texto,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = tam.sp,
            fontWeight = FontWeight(peso),
            fontFamily = fuente,
            lineHeight = if (interlineado > 0f) (tam * interlineado).sp else TextUnit.Unspecified,
            letterSpacing = if (espaciado != 0f) espaciado.em else TextUnit.Unspecified,
            fontFeatureSettings = if (tabular) "tnum" else null,
            textAlign = alinear,
        ),
        maxLines = lineas,
        overflow = TextOverflow.Ellipsis,
    )
}

// ---------- Formatos ----------

/** 13087 s → «3:38:07». */
fun reloj(segundos: Long): String {
    val s = segundos.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val x = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, x) else String.format(Locale.US, "%d:%02d", m, x)
}

/** 33730 s → «9 h 22 min». */
fun duracionLarga(segundos: Long): String {
    val h = segundos / 3600
    val m = (segundos % 3600) / 60
    return when {
        h > 0 && m > 0 -> "$h h $m min"
        h > 0 -> "$h h"
        else -> "$m min"
    }
}

private val formatoDia = SimpleDateFormat("d MMM", Locale("es", "ES"))
private val formatoIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
    timeZone = java.util.TimeZone.getTimeZone("UTC")
}

/** Fecha corta en español: «22 nov». Acepta segundos desde 1970 o una fecha ISO de Twitch. */
fun diaCorto(epochSegundos: Double? = null, iso: String? = null): String {
    val fecha = when {
        epochSegundos != null && epochSegundos > 0 -> Date((epochSegundos * 1000).toLong())
        iso != null -> try {
            formatoIso.parse(iso.take(19))
        } catch (e: Exception) {
            null
        }
        else -> null
    } ?: return ""
    return formatoDia.format(fecha).trimEnd('.')
}

/** Aviso al caerse el servidor con un vídeo en marcha, o si no responde al abrirlo (tele y móvil). */
const val AVISO_SIN_SERVIDOR = "Sin conexión con tu servidor: suena el audio de Twitch"

fun resumenTramos(tramos: List<Tramo>): String {
    val total = tramos.sumOf { it.duracion }.toLong()
    return "${duracionLarga(total)} recuperados en ${tramos.size} ${if (tramos.size == 1) "tramo" else "tramos"}"
}
