package com.github.andreyasadchy.xtra.tv

import android.content.SharedPreferences
import android.graphics.Color as ColorAndroid
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.github.andreyasadchy.xtra.util.prefs

/**
 * Los colores de una de las dos paletas: los papeles de Material 3 y los propios de Reswitch, que Material no tiene.
 */
class Paleta(
    val colores: ColorScheme,
    /** Fondo de la insignia «En directo» y su texto. */
    val enDirecto: Color,
    val sobreDirecto: Color,
    /** El punto de «Conectado». */
    val conectado: Color,
    /** El fondo de los diálogos. */
    val dialogo: Color,
)

/**
 * El aspecto de Reswitch en las pantallas nuevas del móvil: Material 3 Expressive con dos paletas propias, oscura y
 * clara, sin el color del fondo de pantalla. Cuál toca lo dice `TemaMovil`. Los valores son los de `docs/DISENO.md` y
 * solo viven aquí.
 *
 * La versión estable de Material 3 que trae la app aún tiene en pruebas, sin abrir, `MaterialExpressiveTheme` y sus
 * piezas: se usa `MaterialTheme` con los mismos colores, letra y formas. Cuando se abran, se cambia aquí y nada más.
 */
object Reswitch {
    private val outline = Color(0xFF848494)

    val oscuro = Paleta(
        colores = darkColorScheme(
            primary = Color(0xFFD1B3FF),
            onPrimary = Color(0xFF23094E),
            primaryContainer = Color(0xFF330C6E),
            onPrimaryContainer = Color(0xFFE3D1FF),
            background = Color(0xFF0E0E10),
            onBackground = Color(0xFFEFEFF1),
            surface = Color(0xFF0E0E10),
            onSurface = Color(0xFFEFEFF1),
            surfaceVariant = Color(0xFF26262C),
            onSurfaceVariant = Color(0xFFADADB8),
            surfaceContainerLowest = Color(0xFF0E0E10),
            surfaceContainerLow = Color(0xFF18181B),
            surfaceContainer = Color(0xFF1F1F23),
            surfaceContainerHigh = Color(0xFF26262C),
            surfaceContainerHighest = Color(0xFF323239),
            outline = outline,
            outlineVariant = Color(0xFF3B3B44),
        ),
        enDirecto = Color(0xFFFF8280),
        sobreDirecto = Color(0xFF0E0E10),
        conectado = Color(0xFF5CFFBE),
        dialogo = Color(0xFF2A2A30),
    )

    val claro = Paleta(
        colores = lightColorScheme(
            primary = Color(0xFF772CE8),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFE3D1FF),
            onPrimaryContainer = Color(0xFF330C6E),
            background = Color(0xFFF7F7F8),
            onBackground = Color(0xFF0E0E10),
            surface = Color(0xFFF7F7F8),
            onSurface = Color(0xFF0E0E10),
            surfaceVariant = Color(0xFFE6E6EA),
            onSurfaceVariant = Color(0xFF53535F),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFEFEFF1),
            surfaceContainer = Color(0xFFFFFFFF),
            surfaceContainerHigh = Color(0xFFE6E6EA),
            surfaceContainerHighest = Color(0xFFE6E6EA),
            outline = outline,
            outlineVariant = Color(0xFFD3D3D9),
        ),
        enDirecto = Color(0xFFE91916),
        sobreDirecto = Color(0xFFFFFFFF),
        conectado = Color(0xFF00A86B),
        dialogo = Color(0xFFFFFFFF),
    )

    /** Redondeo por fuera de los bloques de Ajustes y en la unión entre filas pegadas. */
    val radioBloque = 20.dp
    val radioUnion = 4.dp
    /** Separación entre filas de un mismo bloque. */
    val separacionFilas = 2.dp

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

    /**
     * Los muelles del movimiento (la skill, «Motion»: muelles en vez de duraciones). Sin rebote en las pantallas
     * enteras, que al pasarse dejarían ver el borde; los efectos (aparecer, apagarse), rápidos.
     */
    object movimiento {
        /** Mover una pantalla entera: entrar, volver y el gesto de atrás. */
        fun <T> pantalla() = spring<T>(dampingRatio = 0.9f, stiffness = 380f)

        /** Aparecer y apagarse. */
        fun <T> efecto() = spring<T>(dampingRatio = 1f, stiffness = 1600f)
    }

    val formas = Shapes(
        small = RoundedCornerShape(radioUnion),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(radioBloque),
        extraLarge = RoundedCornerShape(28.dp),
    )
}

/** La paleta en uso, para los colores propios (`Paleta.conectado`, `Paleta.dialogo`…). */
val LocalPaleta = staticCompositionLocalOf { Reswitch.oscuro }

/**
 * Pone la paleta que toca (`TemaMovil`) y la cambia al momento si se elige otro tema o, en «Automático», si el móvil
 * pasa de claro a oscuro. También pone los iconos de la barra de arriba y la de abajo en claro u oscuro.
 */
@Composable
fun TemaReswitch(contenido: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.prefs() }
    var elegido by remember { mutableStateOf(prefs.getString(TemaMovil.CLAVE, TemaMovil.AUTOMATICO)) }
    DisposableEffect(prefs) {
        val oyente = SharedPreferences.OnSharedPreferenceChangeListener { p, clave ->
            if (clave == TemaMovil.CLAVE) elegido = p.getString(TemaMovil.CLAVE, TemaMovil.AUTOMATICO)
        }
        prefs.registerOnSharedPreferenceChangeListener(oyente)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(oyente) }
    }
    val oscuro = TemaMovil.oscuro(elegido, isSystemInDarkTheme(), remember { TemaMovil.esTele(context) })
    val paleta = if (oscuro) Reswitch.oscuro else Reswitch.claro
    val actividad = context as? ComponentActivity
    if (actividad != null) {
        SideEffect {
            val barras = if (oscuro) {
                SystemBarStyle.dark(ColorAndroid.TRANSPARENT)
            } else {
                SystemBarStyle.light(ColorAndroid.TRANSPARENT, ColorAndroid.TRANSPARENT)
            }
            actividad.enableEdgeToEdge(barras, barras)
        }
    }
    CompositionLocalProvider(LocalPaleta provides paleta) {
        MaterialTheme(
            colorScheme = paleta.colores,
            shapes = Reswitch.formas,
            typography = Reswitch.letra,
            content = contenido,
        )
    }
}
