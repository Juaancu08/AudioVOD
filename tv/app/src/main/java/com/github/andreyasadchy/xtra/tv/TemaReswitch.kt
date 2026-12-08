package com.github.andreyasadchy.xtra.tv

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * El aspecto de Reswitch en las pantallas nuevas del móvil: Material 3 Expressive con la paleta oscura propia y fija
 * (sin tema claro ni color del fondo de pantalla). Los valores son los de `docs/DISENO.md` y solo viven aquí.
 *
 * La versión estable de Material 3 que trae la app aún tiene en pruebas, sin abrir, `MaterialExpressiveTheme` y sus
 * piezas: se usa `MaterialTheme` con los mismos colores, letra y formas. Cuando se abran, se cambia aquí y nada más.
 */
object Reswitch {
    val primary = Color(0xFFD1B3FF)
    val onPrimary = Color(0xFF23094E)
    val primaryContainer = Color(0xFF330C6E)
    val onPrimaryContainer = Color(0xFFE3D1FF)
    val fondo = Color(0xFF0E0E10)
    val surfaceContainerLow = Color(0xFF18181B)
    val surfaceContainer = Color(0xFF1F1F23)
    val surfaceContainerHigh = Color(0xFF26262C)
    val surfaceContainerHighest = Color(0xFF323239)
    val onSurface = Color(0xFFEFEFF1)
    val onSurfaceVariant = Color(0xFFADADB8)
    val outline = Color(0xFF848494)
    val outlineVariant = Color(0xFF3B3B44)
    val enDirecto = Color(0xFFFF8280)
    val conectado = Color(0xFF5CFFBE)

    /** Redondeo por fuera de los bloques de Ajustes y en la unión entre filas pegadas. */
    val radioBloque = 20.dp
    val radioUnion = 4.dp
    /** Separación entre filas de un mismo bloque. */
    val separacionFilas = 2.dp

    val colores = darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        background = fondo,
        onBackground = onSurface,
        surface = fondo,
        onSurface = onSurface,
        surfaceVariant = surfaceContainerHigh,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = fondo,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outline = outline,
        outlineVariant = outlineVariant,
    )

    val letra = Typography(
        // Títulos de pantalla: Space Grotesk 700, 36 con 44 de interlínea.
        displaySmall = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.W700, fontSize = 36.sp, lineHeight = 44.sp, letterSpacing = (-0.01).em),
        // El ajuste principal de una pantalla.
        titleLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 18.sp, lineHeight = 24.sp),
        // El nombre de un ajuste.
        titleMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W500, fontSize = 16.sp, lineHeight = 22.sp),
        // Títulos de apartado.
        titleSmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.01.em),
        // La explicación de un ajuste (texto 2).
        bodyMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W400, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W400, fontSize = 16.sp, lineHeight = 22.sp),
        // Botones y etiquetas.
        labelLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W700, fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = 0.04.em),
        headlineSmall = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.W700, fontSize = 24.sp, lineHeight = 32.sp),
    )

    val formas = Shapes(
        small = RoundedCornerShape(radioUnion),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(radioBloque),
        extraLarge = RoundedCornerShape(28.dp),
    )
}

@Composable
fun TemaReswitch(contenido: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Reswitch.colores,
        shapes = Reswitch.formas,
        typography = Reswitch.letra,
        content = contenido,
    )
}
