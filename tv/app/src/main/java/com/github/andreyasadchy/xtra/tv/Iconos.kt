package com.github.andreyasadchy.xtra.tv

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Iconos de la interfaz, sobre una rejilla de 24×24: los de las láminas de Design, de trazo fino de 2. */
enum class Ico {
    Play, Pausa, Atrasar, Adelantar, TramoAnterior, TramoSiguiente, Tuerca, Chat,
    Casa, Corazon, Explorar, Atras, Reintentar,
    Servidor, Enlace, Persona, Video, Auriculares, Actualizar, Info, Siguiente, Tic,
    OjoTachado, Flotante, Candado, Altavoz, SinAuriculares, Sol, Retroceder, Avanzar, Velocidad, Calidad, VideoTachado,
    Campana, Marcador, Papelera, Movil, Mover, Barras, Senal, Botones, Descarga,
    Bocadillo, Lista, Copia, Recuperar, Buscar, Borrar,
    // Los de «Servidor y aparatos» (`PantallaAparatos.kt`).
    Tele, Ordenador, Disco, Reloj,
    // Entrar (el botón «Iniciar sesión en Twitch» de Siguiendo).
    Entrar,
    // El tema: un círculo con la mitad izquierda rellena.
    Tema,
    // El reproductor del móvil (`MovilReproductor`).
    Minimizar, FormaImagen, Recargar, PantallaCompleta, SalirPantallaCompleta, Mas,
    // Sus botones opcionales y su menú ⋮ (lámina `MovilReproductor`, «todos los botones» y «Más opciones»).
    Descargar, CorazonLleno, Luna, Capitulos, Volumen, Igualar, SoloAudio, Subtitulos, IrAlDirecto, Escribir,
    Espectadores, Guardar, Compartir, Lupa, Emotes, Salir, Menos, Sumar,
    // La barra de abajo del móvil (`MovilInicio`).
    Guardado,
}

/** La flecha circular de atrás y de adelante del reproductor (`TeleReproductor`); el número va dentro. */
private const val FLECHA_ATRAS = "M4 12a8 8 0 1 0 2.4-5.7M4 4v4h4"
private const val FLECHA_ADELANTE = "M20 12a8 8 0 1 1-2.4-5.7M20 4v4h-4"

/**
 * Iconos de línea escritos como el trazo `d` de un SVG de 24×24, copiados de las láminas de Design: se dibujan todos con
 * el mismo trazo de 2, con las puntas y las esquinas redondas.
 */
private val TRAZOS = mapOf(
    // La cabecera de la tele (`TeleCabecera`).
    Ico.Casa to "M4 11l8-7 8 7v9h-5v-6H9v6H4z",
    Ico.Corazon to "M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z",
    Ico.Explorar to "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0M15.5 8.5l-2 5-5 2 2-5z",
    Ico.Buscar to "M10.5 4a6.5 6.5 0 1 0 0 13a6.5 6.5 0 1 0 0-13M20 20l-4.9-4.9",
    // Ajustes en la cabecera, la fila «Reproductor» y la tuerca del reproductor: el mismo «sol» con rayos.
    Ico.Tuerca to "M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0M5.5 12a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0-13 0M12 2.5v3M12 18.5v3M2.5 12h3M18.5 12h3M5.3 5.3l2.1 2.1M16.6 16.6l2.1 2.1M5.3 18.7l2.1-2.1M16.6 7.4l2.1-2.1",
    // El reproductor (`TeleReproductor`).
    Ico.Chat to "M4 5h16v11H9l-5 4z",
    Ico.Atrasar to FLECHA_ATRAS,
    Ico.Adelantar to FLECHA_ADELANTE,
    Ico.Reintentar to FLECHA_ATRAS,
    // Flechas de las filas y de «‹ Ajustes».
    Ico.Atras to "M15 6l-6 6 6 6",
    Ico.Siguiente to "M9 6l6 6-6 6",
    // Ajustes (`TeleAjustes`, `TeleAjustesRepro` y los del móvil).
    Ico.Persona to "M8 8a4 4 0 1 0 8 0a4 4 0 1 0-8 0M4 21c1.5-4 4.5-6 8-6s6.5 2 8 6",
    Ico.Info to "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0M12 11v5M12 8h.01",
    Ico.Servidor to "M4 5a8 3 0 1 0 16 0a8 3 0 1 0-16 0M4 5v6c0 1.7 3.6 3 8 3s8-1.3 8-3V5M4 11v6c0 1.7 3.6 3 8 3s8-1.3 8-3v-6",
    Ico.Enlace to "M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1",
    Ico.Actualizar to "M12 4v12M7 11l5 5 5-5M5 20h14",
    Ico.Video to "M6 5h12a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3zM10 9.5v5l4-2.5z",
    Ico.Auriculares to "M3 14v-2a9 9 0 0 1 18 0v2M4.5 14h1A1.5 1.5 0 0 1 7 15.5v3A1.5 1.5 0 0 1 5.5 20h-1A1.5 1.5 0 0 1 3 18.5v-3A1.5 1.5 0 0 1 4.5 14zM18.5 14h1a1.5 1.5 0 0 1 1.5 1.5v3a1.5 1.5 0 0 1-1.5 1.5h-1A1.5 1.5 0 0 1 17 18.5v-3a1.5 1.5 0 0 1 1.5-1.5z",
    Ico.Entrar to "M10 17l5-5-5-5M15 12H3M14 4h5a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-5",
    Ico.OjoTachado to "M3 3l18 18M10.6 5.1A10 10 0 0 1 12 5c5 0 9 4.5 10 7a13 13 0 0 1-2.6 3.6M6.6 6.6C4.4 8 2.8 10.1 2 12c1 2.5 5 7 10 7 1.8 0 3.4-.5 4.8-1.3",
    Ico.Flotante to "M5 4h14a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H5a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3zM13 12h5a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1v-3a1 1 0 0 1 1-1z",
    Ico.Candado to "M7 11h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2zM8 11V7a4 4 0 0 1 8 0v4",
    Ico.Altavoz to "M11 5L6 9H3v6h3l5 4zM15.5 8.5a5 5 0 0 1 0 7M19 5a10 10 0 0 1 0 14",
    Ico.SinAuriculares to "M3 14v-2a9 9 0 0 1 18 0v2M4.5 14h1A1.5 1.5 0 0 1 7 15.5v3A1.5 1.5 0 0 1 5.5 20h-1A1.5 1.5 0 0 1 3 18.5v-3A1.5 1.5 0 0 1 4.5 14zM17 15l4 4M21 15l-4 4",
    Ico.Sol to "M8 12a4 4 0 1 0 8 0a4 4 0 1 0-8 0M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4",
    Ico.Retroceder to "M3 12a9 9 0 1 0 3-6.7L3 8M3 3v5h5",
    Ico.Avanzar to "M21 12a9 9 0 1 1-3-6.7L21 8M21 3v5h-5",
    Ico.Velocidad to "M12 13l4-4M3.5 17a9 9 0 1 1 17 0",
    Ico.Calidad to "M6 5h12a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3zM7 15V9l2.5 3L12 9v6M15 9h2a2 2 0 0 1 0 6h-2z",
    Ico.VideoTachado to "M6 5h12a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3zM3 3l18 18",
    Ico.Campana to "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9M10.3 21a2 2 0 0 0 3.4 0",
    Ico.Marcador to "M6 3h12v18l-6-4-6 4z",
    Ico.Papelera to "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13",
    Ico.Movil to "M10 2h4a4 4 0 0 1 4 4v12a4 4 0 0 1-4 4h-4a4 4 0 0 1-4-4V6a4 4 0 0 1 4-4zM10 6h4",
    Ico.Mover to "M12 2v20M2 12h20M9 5l3-3 3 3M9 19l3 3 3-3M5 9l-3 3 3 3M19 9l3 3-3 3",
    Ico.Barras to "M4 12h16M4 6h10M4 18h7",
    Ico.Senal to "M4 20v-3M9 20v-7M14 20V9M19 20V4",
    Ico.Botones to "M5 4h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM15 4h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1h-4a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM5 14h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1zM15 14h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1h-4a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1z",
    Ico.Descarga to "M12 3v12M7 10l5 5 5-5M4 15v3a3 3 0 0 0 3 3h10a3 3 0 0 0 3-3v-3",
    Ico.Bocadillo to "M5 4h14a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3h-9l-5 4v-4a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3z",
    Ico.Lista to "M9 6h11M9 12h11M9 18h11M4 6h.01M4 12h.01M4 18h.01",
    Ico.Copia to "M12 15V3M7 8l5-5 5 5M4 15v3a3 3 0 0 0 3 3h10a3 3 0 0 0 3-3v-3",
    Ico.Recuperar to "M3 12a9 9 0 1 0 3-6.7L3 8M3 3v5h5M12 7v5l3 2",
    Ico.Borrar to "M6 6l12 12M18 6L6 18",
    Ico.Tele to "M4 4h16a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM8 21h8M12 17v4",
    Ico.Ordenador to "M6 4h12a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM2 19h20",
    Ico.Disco to "M6 5h12a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3zM7 15h4M16.5 15h.01",
    Ico.Reloj to "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0M12 7v5l3 2",
    // El reproductor del móvil (`MovilReproductor`).
    Ico.Minimizar to "M6 9l6 6 6-6",
    Ico.FormaImagen to "M5 6h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2zM7 11V9h2M17 13v2h-2",
    Ico.Recargar to "M4.5 12a7.5 7.5 0 0 1 13-5.1L20 9M20 4v5h-5M19.5 12a7.5 7.5 0 0 1-13 5.1L4 15M4 20v-5h5",
    Ico.PantallaCompleta to "M4 9V4h5M15 4h5v5M20 15v5h-5M9 20H4v-5",
    Ico.SalirPantallaCompleta to "M9 4v5H4M20 9h-5V4M15 20v-5h5M4 15h5v5",
    Ico.Descargar to "M12 4v11M7 10l5 5 5-5M5 20h14",
    Ico.Luna to "M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z",
    Ico.Capitulos to "M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01",
    Ico.Volumen to "M4 9.5v5h4l5 4v-13l-5 4zM16.5 9a4 4 0 0 1 0 6",
    Ico.Igualar to "M3 12h3l2.5-6 3.5 12 2.5-8 2 2h4.5",
    Ico.SoloAudio to "M9 18V6l10-2v12M4 18a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0M14 16a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0",
    Ico.Subtitulos to "M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2zM7 11h10M7 15h4M13 15h4",
    Ico.Escribir to "M4 20h4L19 9l-4-4L4 16z",
    // Las filas del menú ⋮.
    Ico.Espectadores to "M5.5 9a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0-7 0M3 19a6 6 0 0 1 12 0M16 5.5a3.5 3.5 0 0 1 0 7M18 19a6 6 0 0 0-2-4.5",
    Ico.Guardar to "M7 4h10v16l-5-4-5 4z",
    Ico.Compartir to "M3.5 12a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0M15.5 6a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0M15.5 18a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0M8.2 10.8l7.6-3.6M8.2 13.2l7.6 3.6",
    Ico.Lupa to "M5 11a6 6 0 1 0 12 0a6 6 0 1 0-12 0M20 20l-4.5-4.5",
    Ico.Emotes to "M4 12a8 8 0 1 0 16 0a8 8 0 1 0-16 0M9 14a4 4 0 0 0 6 0M9.5 10h.01M14.5 10h.01",
    Ico.Salir to "M14 5h5v14h-5M10 8l-4 4 4 4M6 12h9",
    // La barra de abajo del móvil (`MovilInicio`).
    Ico.Guardado to "M7 4h10v16l-5-3.5L7 20z",
)

/** Cada trazo, leído una sola vez. */
private val caminos = HashMap<String, Path>()

private fun camino(d: String) = caminos.getOrPut(d) { PathParser().parsePathString(d).toPath() }

/**
 * Dibuja un icono de `tam` de lado. `numero`, en la flecha de atrás y de adelante del reproductor: los segundos del salto
 * (los de Ajustes), dentro de la flecha, como en `TeleReproductor`.
 */
@Composable
fun Icono(ico: Ico, color: Color, tam: Int = 22, modifier: Modifier = Modifier, numero: Int? = null) {
    val medidor = if (numero != null) rememberTextMeasurer() else null
    Canvas(modifier.size(tam.dp)) {
        val u = size.width / 24f
        when (ico) {
            Ico.Play -> relleno(color, u, "M7 4.5v15l12-7.5z")
            Ico.Pausa -> {
                val r = CornerRadius(1.2f * u)
                drawRoundRect(color, Offset(6 * u, 5 * u), Size(4 * u, 14 * u), r)
                drawRoundRect(color, Offset(14 * u, 5 * u), Size(4 * u, 14 * u), r)
            }
            // La raya y el triángulo relleno, con el trazo algo más grueso (2,2) de la lámina.
            Ico.TramoSiguiente -> {
                trazo(color, u, "M18 5v14", 2.2f)
                relleno(color, u, "M6 6l9 6-9 6z", 2.2f)
            }
            Ico.TramoAnterior -> {
                trazo(color, u, "M6 5v14", 2.2f)
                relleno(color, u, "M18 6l-9 6 9 6z", 2.2f)
            }
            Ico.Tic -> trazo(color, u, "M5 12l5 5 9-10", 3f)
            // Los tres puntos de «Más opciones», rellenos.
            Ico.Mas -> listOf(5.5f, 12f, 18.5f).forEach { y -> drawCircle(color, 2 * u, Offset(12 * u, y * u)) }
            Ico.CorazonLleno -> relleno(color, u, TRAZOS.getValue(Ico.Corazon))
            // «Ir al directo»: el punto relleno y las dos ondas.
            Ico.IrAlDirecto -> {
                drawCircle(color, 2.5f * u, Offset(12 * u, 12 * u))
                trazo(color, u, "M7.5 7.5a6.4 6.4 0 0 0 0 9M16.5 7.5a6.4 6.4 0 0 1 0 9")
            }
            // El menos y el más de «Apagar a una hora», con el trazo de 2,4 de la lámina.
            Ico.Menos -> trazo(color, u, "M6 12h12", 2.4f)
            Ico.Sumar -> trazo(color, u, "M6 12h12M12 6v12", 2.4f)
            Ico.Tema -> {
                trazo(color, u, "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0")
                drawArc(color, 90f, 180f, true, Offset(3 * u, 3 * u), Size(18 * u, 18 * u))
            }
            else -> TRAZOS[ico]?.let { trazo(color, u, it) }
        }
        if (numero != null && medidor != null) {
            // El número, en negrita de 7,5 sobre la rejilla, centrado un poco hacia dentro de la flecha.
            val texto = numero.toString()
            val letra = (if (texto.length > 2) 6f else 7.5f) * u
            val medida = medidor.measure(
                texto,
                TextStyle(color = color, fontSize = (letra / fontScale / density).sp, fontFamily = Inter, fontWeight = FontWeight.W700),
            )
            val x = (if (ico == Ico.Adelantar) 11.5f else 12.5f) * u - medida.size.width / 2f
            val y = 15.2f * u - medida.firstBaseline
            drawText(medida, topLeft = Offset(x, y))
        }
    }
}

private fun DrawScope.trazo(color: Color, u: Float, d: String, grosor: Float = 2f) {
    scale(u, u, pivot = Offset.Zero) {
        drawPath(camino(d), color, style = Stroke(grosor, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Una forma rellena; con `borde`, además su contorno redondeado de ese grueso, como el SVG con relleno y trazo. */
private fun DrawScope.relleno(color: Color, u: Float, d: String, borde: Float = 0f) {
    scale(u, u, pivot = Offset.Zero) {
        drawPath(camino(d), color)
        if (borde > 0f) drawPath(camino(d), color, style = Stroke(borde, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
