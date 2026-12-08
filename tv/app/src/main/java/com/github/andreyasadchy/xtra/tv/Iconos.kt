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
import androidx.compose.ui.unit.dp

/** Iconos de la interfaz, dibujados a mano sobre una rejilla de 24×24. */
enum class Ico {
    Play, Pausa, Atrasar, Adelantar, TramoAnterior, TramoSiguiente, Tuerca, Chat,
    Lupa, Casa, Corazon, Explorar, Grabaciones, Atras, Directo, Reintentar,
    // De línea, para las filas de Ajustes del móvil (`AjustesActivity`).
    Servidor, Enlace, Persona, Video, Auriculares, Actualizar, Info, Siguiente, Tic, Engranaje,
}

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
        }
    }
}

/** El trazo de los iconos de línea: 2 de grueso, puntas y esquinas redondas. */
private fun linea(u: Float) = Stroke(2 * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.relleno(color: Color, u: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
    drawPath(Path().apply { moveTo(x1 * u, y1 * u); lineTo(x2 * u, y2 * u); lineTo(x3 * u, y3 * u); close() }, color)
}
