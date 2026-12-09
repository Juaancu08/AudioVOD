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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Iconos de la interfaz, dibujados a mano sobre una rejilla de 24×24. */
enum class Ico {
    Play, Pausa, Atrasar, Adelantar, TramoAnterior, TramoSiguiente, Tuerca, Chat,
    Lupa, Casa, Corazon, Explorar, Grabaciones, Atras, Directo, Reintentar,
    // De línea, para las filas de Ajustes del móvil (`AjustesActivity`).
    Servidor, Enlace, Persona, Video, Auriculares, Actualizar, Info, Siguiente, Tic, Engranaje,
    // Las de las demás filas de Ajustes, escritas como trazos de SVG (`TRAZOS`).
    OjoTachado, Flotante, Candado, Altavoz, SinAuriculares, Sol, Retroceder, Avanzar, Velocidad, Calidad, VideoTachado,
    Campana, Marcador, Papelera, Movil, Mover, Barras, Senal, Botones, Descarga,
    Bocadillo, Lista, Copia, Recuperar, Buscar, Borrar,
    // Los de «Servidor y aparatos» (`PantallaAparatos.kt`).
    Tele, Ordenador, Disco, Reloj,
    // Entrar (el botón «Iniciar sesión en Twitch» de Siguiendo).
    Entrar,
    // El tema: un círculo con la mitad izquierda rellena.
    Tema,
}

/**
 * Iconos de línea escritos como el trazo `d` de un SVG de 24×24 (los mismos de la propuesta en Design): se dibujan con el
 * mismo trazo que los demás iconos de línea.
 */
private val TRAZOS = mapOf(
    Ico.Entrar to "M10 17l5-5-5-5M15 12H3M14 4h5a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-5",
    Ico.OjoTachado to "M3 3l18 18M10.6 5.1A10 10 0 0 1 12 5c5 0 9 4.5 10 7a13 13 0 0 1-2.6 3.6M6.6 6.6C4.4 8 2.8 10.1 2 12c1 2.5 5 7 10 7 1.8 0 3.4-.5 4.8-1.3",
    Ico.Flotante to "M5 4h14a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H5a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3zM13 12h5a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1v-3a1 1 0 0 1 1-1z",
    Ico.Candado to "M7 11h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2zM8 11V7a4 4 0 0 1 8 0v4",
    Ico.Altavoz to "M11 5L6 9H3v6h3l5 4zM15.5 8.5a5 5 0 0 1 0 7M19 5a10 10 0 0 1 0 14",
    Ico.SinAuriculares to "M3 14v-2a9 9 0 0 1 18 0v2M4.5 14h1A1.5 1.5 0 0 1 7 15.5v3A1.5 1.5 0 0 1 5.5 20h-1A1.5 1.5 0 0 1 3 18.5v-3A1.5 1.5 0 0 1 4.5 14zM16 15l4 4M20 15l-4 4",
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
    Ico.Buscar to "M10.5 4a6.5 6.5 0 1 0 0 13a6.5 6.5 0 1 0 0-13M20 20l-4.9-4.9",
    Ico.Borrar to "M6 6l12 12M18 6L6 18",
    Ico.Tele to "M4 4h16a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM8 21h8M12 17v4",
    Ico.Ordenador to "M6 4h12a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM2 19h20",
    Ico.Disco to "M6 5h12a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3zM7 15h4M16.5 15h.01",
    Ico.Reloj to "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0M12 7v5l3 2",
)

/** Cada trazo, leído una sola vez. */
private val caminos = HashMap<Ico, Path>()

@Composable
fun Icono(ico: Ico, color: Color, tam: Int = 22, modifier: Modifier = Modifier) {
    Canvas(modifier.size(tam.dp)) {
        val u = size.width / 24f
        when (ico) {
            Ico.Play -> relleno(color, u, 7f, 4f, 7f, 20f, 20f, 12f)
            Ico.Pausa -> {
                val r = CornerRadius(1.5f * u)
                drawRoundRect(color, Offset(5 * u, 4 * u), Size(5 * u, 16 * u), r)
                drawRoundRect(color, Offset(14 * u, 4 * u), Size(5 * u, 16 * u), r)
            }
            Ico.Adelantar -> {
                relleno(color, u, 3f, 5.5f, 3f, 18.5f, 12f, 12f)
                relleno(color, u, 12.5f, 5.5f, 12.5f, 18.5f, 21.5f, 12f)
            }
            Ico.Atrasar -> {
                relleno(color, u, 21f, 5.5f, 21f, 18.5f, 12f, 12f)
                relleno(color, u, 11.5f, 5.5f, 11.5f, 18.5f, 2.5f, 12f)
            }
            Ico.TramoSiguiente -> {
                relleno(color, u, 5f, 5f, 5f, 19f, 15.5f, 12f)
                drawRoundRect(color, Offset(16.5f * u, 5 * u), Size(3 * u, 14 * u), CornerRadius(u))
            }
            Ico.TramoAnterior -> {
                relleno(color, u, 19f, 5f, 19f, 19f, 8.5f, 12f)
                drawRoundRect(color, Offset(4.5f * u, 5 * u), Size(3 * u, 14 * u), CornerRadius(u))
            }
            Ico.Tuerca -> {
                val centro = Offset(12 * u, 12 * u)
                for (i in 0 until 8) {
                    rotate(45f * i, centro) {
                        drawRoundRect(color, Offset(10.4f * u, 1.6f * u), Size(3.2f * u, 5 * u), CornerRadius(0.9f * u))
                    }
                }
                drawCircle(color, 6.6f * u, centro, style = Stroke(3.4f * u))
            }
            Ico.Chat -> {
                drawRoundRect(color, Offset(3 * u, 4 * u), Size(18 * u, 12.5f * u), CornerRadius(3 * u))
                relleno(color, u, 7f, 15f, 7f, 21f, 13f, 15f)
            }
            Ico.Lupa -> {
                drawCircle(color, 6.3f * u, Offset(10.5f * u, 10.5f * u), style = Stroke(2.4f * u))
                drawLine(color, Offset(15.4f * u, 15.4f * u), Offset(20.5f * u, 20.5f * u), 2.8f * u, StrokeCap.Round)
            }
            Ico.Casa -> drawPath(
                Path().apply {
                    moveTo(2.5f * u, 11.5f * u); lineTo(12 * u, 3 * u); lineTo(21.5f * u, 11.5f * u)
                    lineTo(19 * u, 11.5f * u); lineTo(19 * u, 20.5f * u); lineTo(14.2f * u, 20.5f * u)
                    lineTo(14.2f * u, 14.2f * u); lineTo(9.8f * u, 14.2f * u); lineTo(9.8f * u, 20.5f * u)
                    lineTo(5 * u, 20.5f * u); lineTo(5 * u, 11.5f * u); close()
                },
                color,
            )
            Ico.Corazon -> drawPath(
                Path().apply {
                    moveTo(12 * u, 20.5f * u)
                    cubicTo(4.5f * u, 14.5f * u, 2.5f * u, 11 * u, 2.5f * u, 8 * u)
                    cubicTo(2.5f * u, 5 * u, 4.8f * u, 3.2f * u, 7.2f * u, 3.2f * u)
                    cubicTo(9.2f * u, 3.2f * u, 11 * u, 4.3f * u, 12 * u, 6 * u)
                    cubicTo(13 * u, 4.3f * u, 14.8f * u, 3.2f * u, 16.8f * u, 3.2f * u)
                    cubicTo(19.2f * u, 3.2f * u, 21.5f * u, 5 * u, 21.5f * u, 8 * u)
                    cubicTo(21.5f * u, 11 * u, 19.5f * u, 14.5f * u, 12 * u, 20.5f * u)
                    close()
                },
                color,
            )
            Ico.Explorar -> {
                drawCircle(color, 8.8f * u, Offset(12 * u, 12 * u), style = Stroke(2.2f * u))
                drawPath(
                    Path().apply {
                        moveTo(16 * u, 8 * u); lineTo(13.6f * u, 13.6f * u); lineTo(8 * u, 16 * u); lineTo(10.4f * u, 10.4f * u); close()
                    },
                    color,
                )
            }
            Ico.Grabaciones -> {
                val r = CornerRadius(2 * u)
                drawRoundRect(color, Offset(3 * u, 9 * u), Size(4 * u, 10 * u), r)
                drawRoundRect(color, Offset(10 * u, 4 * u), Size(4 * u, 15 * u), r)
                drawRoundRect(color, Offset(17 * u, 11 * u), Size(4 * u, 8 * u), r)
            }
            Ico.Atras -> drawPath(
                Path().apply { moveTo(15 * u, 5 * u); lineTo(8 * u, 12 * u); lineTo(15 * u, 19 * u) },
                color, style = Stroke(2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            Ico.Directo -> {
                drawCircle(color, 3.4f * u, Offset(12 * u, 12 * u))
                drawCircle(color, 7.2f * u, Offset(12 * u, 12 * u), style = Stroke(1.8f * u))
            }
            Ico.Servidor -> {
                val t = linea(u)
                drawOval(color, Offset(4 * u, 2 * u), Size(16 * u, 6 * u), style = t)
                drawPath(Path().apply {
                    moveTo(4 * u, 5 * u); lineTo(4 * u, 19 * u)
                    moveTo(20 * u, 5 * u); lineTo(20 * u, 19 * u)
                }, color, style = t)
                drawArc(color, 0f, 180f, false, Offset(4 * u, 8 * u), Size(16 * u, 6 * u), style = t)
                drawArc(color, 0f, 180f, false, Offset(4 * u, 16 * u), Size(16 * u, 6 * u), style = t)
            }
            Ico.Enlace -> {
                val t = linea(u)
                rotate(-45f, Offset(12 * u, 12 * u)) {
                    drawRoundRect(color, Offset(2.5f * u, 8.5f * u), Size(10 * u, 7 * u), CornerRadius(3.5f * u), style = t)
                    drawRoundRect(color, Offset(11.5f * u, 8.5f * u), Size(10 * u, 7 * u), CornerRadius(3.5f * u), style = t)
                }
            }
            Ico.Persona -> {
                val t = linea(u)
                drawCircle(color, 4 * u, Offset(12 * u, 8 * u), style = t)
                drawPath(Path().apply {
                    moveTo(4 * u, 21 * u); cubicTo(5.5f * u, 17 * u, 8.5f * u, 15 * u, 12 * u, 15 * u)
                    cubicTo(15.5f * u, 15 * u, 18.5f * u, 17 * u, 20 * u, 21 * u)
                }, color, style = t)
            }
            Ico.Video -> {
                val t = linea(u)
                drawRoundRect(color, Offset(3 * u, 5 * u), Size(18 * u, 14 * u), CornerRadius(3 * u), style = t)
                drawPath(Path().apply { moveTo(10 * u, 9.5f * u); lineTo(10 * u, 14.5f * u); lineTo(14 * u, 12 * u); close() }, color, style = t)
            }
            Ico.Auriculares -> {
                val t = linea(u)
                drawArc(color, 180f, 180f, false, Offset(3 * u, 3 * u), Size(18 * u, 18 * u), style = t)
                drawPath(Path().apply { moveTo(3 * u, 12 * u); lineTo(3 * u, 14 * u); moveTo(21 * u, 12 * u); lineTo(21 * u, 14 * u) }, color, style = t)
                drawRoundRect(color, Offset(3 * u, 14 * u), Size(4 * u, 6 * u), CornerRadius(1.5f * u), style = t)
                drawRoundRect(color, Offset(17 * u, 14 * u), Size(4 * u, 6 * u), CornerRadius(1.5f * u), style = t)
            }
            Ico.Actualizar -> drawPath(
                Path().apply {
                    moveTo(12 * u, 4 * u); lineTo(12 * u, 15 * u)
                    moveTo(7 * u, 10 * u); lineTo(12 * u, 15 * u); lineTo(17 * u, 10 * u)
                    moveTo(5 * u, 20 * u); lineTo(19 * u, 20 * u)
                },
                color, style = linea(u),
            )
            Ico.Tema -> {
                drawCircle(color, 9 * u, Offset(12 * u, 12 * u), style = linea(u))
                drawArc(color, 90f, 180f, true, Offset(3 * u, 3 * u), Size(18 * u, 18 * u))
            }
            Ico.Info -> {
                val t = linea(u)
                drawCircle(color, 9 * u, Offset(12 * u, 12 * u), style = t)
                drawLine(color, Offset(12 * u, 11 * u), Offset(12 * u, 16 * u), 2 * u, StrokeCap.Round)
                drawCircle(color, 1.2f * u, Offset(12 * u, 8 * u))
            }
            Ico.Siguiente -> drawPath(
                Path().apply { moveTo(9 * u, 6 * u); lineTo(15 * u, 12 * u); lineTo(9 * u, 18 * u) },
                color, style = linea(u),
            )
            Ico.Engranaje -> {
                val t = linea(u)
                val centro = Offset(12 * u, 12 * u)
                drawCircle(color, 3 * u, centro, style = t)
                drawCircle(color, 6.5f * u, centro, style = t)
                for (i in 0 until 8) {
                    rotate(45f * i, centro) { drawLine(color, Offset(12 * u, 5.5f * u), Offset(12 * u, 2.5f * u), 2 * u, StrokeCap.Round) }
                }
            }
            Ico.Tic -> drawPath(
                Path().apply { moveTo(5 * u, 12 * u); lineTo(10 * u, 17 * u); lineTo(19 * u, 7 * u) },
                color, style = Stroke(3 * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            Ico.Reintentar -> {
                drawArc(color, 40f, 290f, false, Offset(4.5f * u, 4.5f * u), Size(15 * u, 15 * u), style = Stroke(2.4f * u, cap = StrokeCap.Round))
                relleno(color, u, 15.5f, 2.5f, 21.5f, 5.5f, 16.5f, 9.5f)
            }
            else -> TRAZOS[ico]?.let { d ->
                val camino = caminos.getOrPut(ico) { PathParser().parsePathString(d).toPath() }
                scale(u, u, pivot = Offset.Zero) {
                    drawPath(camino, color, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

/** El trazo de los iconos de línea: 2 de grueso, puntas y esquinas redondas. */
private fun linea(u: Float) = Stroke(2 * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.relleno(color: Color, u: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
    drawPath(Path().apply { moveTo(x1 * u, y1 * u); lineTo(x2 * u, y2 * u); lineTo(x3 * u, y3 * u); close() }, color)
}
