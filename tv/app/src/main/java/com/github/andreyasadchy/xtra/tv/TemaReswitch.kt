package com.github.andreyasadchy.xtra.tv

import android.content.SharedPreferences
import android.graphics.Color as ColorAndroid
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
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
 * Va sobre `MaterialExpressiveTheme` (material3 1.5.0) con nuestros colores, letra y formas, y los muelles de Material
 * (`MotionScheme.expressive()`): dentro de una pantalla todo se anima con `MaterialTheme.motionScheme`.
 */
object Reswitch {
    /** Contorno; bola y borde del interruptor apagado. En claro, un punto más oscuro para llegar a 3:1 sobre la pista. */
    private val contornoOscuro = Color(0xFF848494)
    private val contornoClaro = Color(0xFF828292)

    /** El rojo de «En directo» de Twitch, que es también el de los errores: un solo rojo por tema. */
    private val rojoOscuro = Color(0xFFFF8280)
    private val rojoClaro = Color(0xFFE91916)

    /** Secundario y terciario: los grises de la paleta (texto 2 y pista apagada), sin colores nuevos. */
    private val apoyoOscuro = Color(0xFFADADB8)
    private val apoyoClaro = Color(0xFF53535F)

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
            outline = contornoOscuro,
            outlineVariant = Color(0xFF3B3B44),
            error = rojoOscuro,
            onError = Color(0xFF0E0E10),
            errorContainer = Color(0xFF4A1212),
            onErrorContainer = Color(0xFFFFC2C1),
            secondary = apoyoOscuro,
            onSecondary = Color(0xFF0E0E10),
            secondaryContainer = Color(0xFF323239),
            onSecondaryContainer = Color(0xFFEFEFF1),
            tertiary = apoyoOscuro,
            onTertiary = Color(0xFF0E0E10),
            tertiaryContainer = Color(0xFF323239),
            onTertiaryContainer = Color(0xFFEFEFF1),
        ),
        enDirecto = rojoOscuro,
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
            outline = contornoClaro,
            outlineVariant = Color(0xFFD3D3D9),
            error = rojoClaro,
            onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFE0E0),
            onErrorContainer = Color(0xFF5C0000),
            secondary = apoyoClaro,
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFE6E6EA),
            onSecondaryContainer = Color(0xFF0E0E10),
            tertiary = apoyoClaro,
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFE6E6EA),
            onTertiaryContainer = Color(0xFF0E0E10),
        ),
        enDirecto = rojoClaro,
        sobreDirecto = Color(0xFFFFFFFF),
        conectado = Color(0xFF00A86B),
        dialogo = Color(0xFFFFFFFF),
    )

    /** Redondeo por fuera de los bloques de Ajustes y en la unión entre filas pegadas. */
    val radioBloque = 20.dp
    val radioUnion = 4.dp
    /** Tarjetas y miniaturas (también la imagen de portada de la tele, como en `TeleInicio`). */
    val radioTarjeta = 16.dp
    /** La carátula pequeña de la página de una categoría en la tele (`TeleCategoria`). */
    val radioCaratula = 10.dp
    /** Separación entre filas de un mismo bloque. */
    val separacionFilas = 2.dp
    /**
     * Al pulsar, las piezas cambian de forma (Material 3 Expressive): la unión entre filas pegadas se redondea un poco
     * (`SegmentedListItem`) y los botones en píldora se cuadran un poco.
     */
    val radioPulsado = 12.dp
    /** Las opciones de una lista dentro de un diálogo (el fondo al pulsarlas). */
    val formaOpcion = RoundedCornerShape(12.dp)
    /** Píldora: botones, interruptores, pestañas e insignias. */
    val pildora = RoundedCornerShape(50)

    /** El morado del icono de la app, más intenso (`docs/DISENO.md`): la «Re» de la marca del Inicio del móvil. */
    val moradoIcono = Color(0xFFA66BFF)

    /**
     * Lo que va encima de una miniatura en el móvil (lámina `MovilInicio`), igual en claro y en oscuro: la pastilla de
     * la duración (o lo que va, o los que lo ven) con su texto, y el velo de debajo de la barra de lo visto.
     */
    object sobreMiniatura {
        val pastilla = Color(0xD90F0D13)
        val texto = Color(0xFFEFEFF1)
        val velo = Color(0x59000000)
    }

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

    /** El título de una pantalla con la barra encogida al bajar (`PantallaDeAjustes`): Space Grotesk 700, 22 con 28. */
    val tituloPequeno = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.W700, fontSize = 22.sp, lineHeight = 28.sp)

    /**
     * El paso entre pantallas (la skill, `transitions.md`): Material lo sigue haciendo con curvas y duraciones, no con
     * muelles, y sin rebote. Dentro de una pantalla, los muelles de `MaterialTheme.motionScheme`.
     */
    object transicion {
        /** Lo que llega (curva «emphasized decelerate»). */
        private val llega = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
        /** Lo que se va (curva «emphasized accelerate»). */
        private val seVa = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
        /** Al soltar el gesto de atrás completo: la curva del sistema (guía de atrás predictivo de Android). */
        private val alSoltar = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

        /** El gesto de atrás: redondeo de la pantalla de arriba al final del arrastre y velo sobre la de debajo. */
        val radioGesto = 28.dp
        const val veloGesto = 0.18f

        /** Suaviza el avance del gesto de atrás al principio («standard decelerate», guía de atrás predictivo). */
        val gesto = CubicBezierEasing(0f, 0f, 0f, 1f)

        /** Una pantalla que entra (o vuelve a su sitio). */
        fun <T> llegar(): FiniteAnimationSpec<T> = tween(400, easing = llega)

        /** Una pantalla que se aparta o se va. */
        fun <T> irse(): FiniteAnimationSpec<T> = tween(200, easing = seVa)

        /** Fundidos del paso entre pantallas. */
        fun <T> fundidoEntra(): FiniteAnimationSpec<T> = tween(200, delayMillis = 50)
        fun <T> fundidoSale(): FiniteAnimationSpec<T> = tween(100)

        /** El gesto de atrás: terminar de irse al completarlo, o volver a su sitio si se suelta antes. */
        fun <T> completarGesto(): FiniteAnimationSpec<T> = tween(300, easing = alSoltar)
        fun <T> cancelarGesto(): FiniteAnimationSpec<T> = tween(250, easing = llega)
    }

    val formas = Shapes(
        small = RoundedCornerShape(radioUnion),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(radioBloque),
        extraLarge = RoundedCornerShape(28.dp),
    )
}

/** Las formas de un botón de texto: píldora, y algo más cuadrado mientras se pulsa (`Reswitch.radioPulsado`). */
@Composable
fun formasBoton() = ButtonDefaults.shapes(Reswitch.pildora, RoundedCornerShape(Reswitch.radioPulsado))

/** Lo mismo para un botón de icono (la flecha de volver, la lupa). */
@Composable
fun formasBotonIcono() = IconButtonDefaults.shapes(Reswitch.pildora, RoundedCornerShape(Reswitch.radioPulsado))

/** La paleta en uso, para los colores propios (`Paleta.conectado`, `Paleta.dialogo`…). */
val LocalPaleta = staticCompositionLocalOf { Reswitch.oscuro }

/**
 * Pone la paleta que toca (`TemaMovil`) y la cambia al momento si se elige otro tema o, en «Automático», si el móvil
 * pasa de claro a oscuro. También pone los iconos de la barra de arriba y la de abajo en claro u oscuro.
 */
@Composable
fun TemaReswitch(barras: Boolean = true, contenido: @Composable () -> Unit) {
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
    // El reproductor del móvil pone él sus barras (claras sobre el vídeo): con [barras] en false no se tocan.
    if (actividad != null && barras) {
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
        MaterialExpressiveTheme(
            colorScheme = paleta.colores,
            motionScheme = MotionScheme.expressive(),
            shapes = Reswitch.formas,
            typography = Reswitch.letra,
            content = contenido,
        )
    }
}
