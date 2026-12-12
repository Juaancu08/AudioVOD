package com.github.andreyasadchy.xtra.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import coil3.request.crossfade
import coil3.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.interaction.collectIsPressedAsState
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.res.painterResource
import com.github.andreyasadchy.xtra.R
import java.util.Locale
import android.os.SystemClock
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

// ---------- Foco ----------

/** Cuándo se pulsó la última tecla del mando (lo apunta `TvActivity`), para no quitarle el foco al usuario. */
object Teclas {
    @Volatile
    var ultima = 0L
}

/**
 * El anillo de foco de la tele (`TeleFoco` en Design): claro y separado 4 del elemento, como el foco de Android TV, para
 * que se vea de lejos. 3 de grueso en filas y botones, 4 en las tarjetas. Aparece con un fundido.
 */
fun Modifier.anilloFoco(intensidad: Float, radio: Dp, grueso: Dp = 3.dp): Modifier =
    anilloFoco(intensidad, RoundedCornerShape(radio), grueso)

fun Modifier.conFoco(fr: FocusRequester?): Modifier = if (fr != null) this.focusRequester(fr) else this

/** De 0 a 1 según el elemento tenga o no el foco, con una transición corta. */
@Composable
fun animFoco(enfocado: Boolean): Float {
    val v by animateFloatAsState(if (enfocado) 1f else 0f, tween(140), label = "foco")
    return v
}

/** Escala de un elemento: crece con el foco y se encoge un instante mientras se pulsa. */
@Composable
fun escalaInteractiva(enfocado: Boolean, fuente: MutableInteractionSource, hasta: Float = 1.05f): Float {
    val pulsado by fuente.collectIsPressedAsState()
    val v by animateFloatAsState(
        if (pulsado) hasta - 0.09f else if (enfocado) hasta else 1f,
        spring(dampingRatio = 0.68f, stiffness = 520f), label = "escala",
    )
    return v
}

/**
 * Coloca el contenido flotando centrado encima de su punto de anclaje sin ocupar sitio en la maquetación,
 * para que al aparecer no empuje a lo que tiene alrededor.
 */
fun Modifier.flotanteArriba(): Modifier = layout { medible, _ ->
    val p = medible.measure(Constraints())
    layout(0, 0) { p.place(-p.width / 2, -p.height) }
}

/** Aparición genérica: el contenido entra con un fundido mientras sube unos píxeles. */
@Composable
fun Entrada(modifier: Modifier = Modifier, retraso: Int = 0, contenido: @Composable () -> Unit) {
    var visto by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visto = true }
    val avance by animateFloatAsState(if (visto) 1f else 0f, tween(360, delayMillis = retraso), label = "entrada")
    Box(modifier.graphicsLayer { alpha = avance; translationY = (1f - avance) * 22.dp.toPx() }) { contenido() }
}

/** Petición de imagen con fundido al cargar, para que las miniaturas no aparezcan de golpe. */
@Composable
fun imagen(url: String?): Any? {
    val contexto = LocalContext.current
    return remember(url) { url?.let { ImageRequest.Builder(contexto).data(it).crossfade(240).build() } }
}

/** Intenta dar el foco del mando a [fr]; false si aún no se puede (la pantalla todavía se está montando). */
fun intentarFoco(fr: FocusRequester): Boolean = try {
    fr.requestFocus()
} catch (e: IllegalStateException) {
    false
}

/**
 * Da el foco del mando a [fr] reintentando hasta [veces] veces, cada [cadaMs], por si la pantalla aún se está montando.
 * Con [esperarAntes] espera antes de cada intento; si no, después. Devuelve si lo consiguió.
 */
suspend fun pedirFoco(fr: FocusRequester, veces: Int, cadaMs: Long, esperarAntes: Boolean = true): Boolean {
    repeat(veces) {
        if (esperarAntes) delay(cadaMs)
        if (intentarFoco(fr)) return true
        if (!esperarAntes) delay(cadaMs)
    }
    return false
}

/**
 * Para las tarjetas: devuelve el foco que deben usar y una función que hay que llamar al pulsarlas.
 * Si al volver a la pantalla esta tarjeta era la que se abrió, recupera el foco del mando.
 */
@Composable
fun focoDeRetorno(clave: String?, foco: FocusRequester?, enfocado: () -> Boolean): Pair<FocusRequester, () -> Unit> {
    val retorno = LocalRetorno.current
    val fr = foco ?: remember { FocusRequester() }
    if (clave != null && retorno != null && retorno.pendiente(clave)) {
        LaunchedEffect(clave) {
            delay(140)
            repeat(20) {
                if (intentarFoco(fr)) {
                    // Al acabar de irse la pantalla de la que se vuelve, Android puede quitarle el foco y dárselo a la
                    // pestaña (visto en Buscar, 2026-12-09, como en el reproductor): durante ese instante se recupera,
                    // salvo que lo haya movido el usuario con el mando.
                    val desde = SystemClock.uptimeMillis()
                    repeat(6) {
                        delay(120)
                        if (Teclas.ultima > desde) return@repeat
                        if (!enfocado()) intentarFoco(fr)
                    }
                    retorno.hecho()
                    return@LaunchedEffect
                }
                delay(120)
            }
        }
    }
    return fr to { if (clave != null) retorno?.marcar(clave) }
}

// ---------- Marca e icono redondo ----------

/** La marca de Reswitch (el icono con el nombre), la misma del cartel de la tele. */
@Composable
fun Marca(alto: Int = 26) {
    val marca = painterResource(R.drawable.marca_reswitch)
    Image(
        marca, "Reswitch",
        Modifier.height(alto.dp).aspectRatio(marca.intrinsicSize.width / marca.intrinsicSize.height),
    )
}

/**
 * El icono redondo de Reswitch, la marca de lo que tiene el audio recuperado (`docs/DISENO.md`): el dibujo real del icono
 * de la app (su primer plano sobre su fondo, como lo recorta Android en círculo), con un borde oscuro y una sombra para
 * separarlo de la miniatura. Para el lector de pantalla dice «Audio completo».
 */
@Composable
fun IconoReswitch(tam: Int, modifier: Modifier = Modifier, conSombra: Boolean = true) {
    val fondo = colorResource(R.color.ic_launcher_background)
    Box(
        modifier
            .size(tam.dp)
            .then(if (conSombra) Modifier.shadow(3.dp, CircleShape) else Modifier)
            .clip(CircleShape)
            .background(fondo)
            .border(1.5.dp, Col.Fondo, CircleShape)
            .semantics { contentDescription = "Audio completo" },
        contentAlignment = Alignment.Center,
    ) {
        // El primer plano de un icono adaptable mide 108 y Android enseña los 72 del centro: se pinta 1,5 veces mayor.
        Image(
            painterResource(R.drawable.ic_launcher_foreground), null,
            Modifier.requiredSize((tam * 1.5f).dp),
        )
    }
}

/**
 * El icono de Reswitch en su cuadrado redondeado, como en el cajón de apps (`IconoA` «cuadrado» en Design): la marca de
 * la barra de arriba del Inicio del móvil y de sus avisos. El mismo dibujo real que [IconoReswitch].
 */
@Composable
fun IconoReswitchCuadrado(tam: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(tam.dp)
            .clip(RoundedCornerShape((tam * 16f / 72f).dp))
            .background(colorResource(R.color.ic_launcher_background))
            .semantics { contentDescription = "Reswitch" },
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize((tam * 1.5f).dp))
    }
}

// ---------- Botones ----------

/**
 * Botón con texto (y opcionalmente icono), en píldora: el principal en morado y el secundario en gris; con el foco,
 * cualquiera pasa a claro con el texto oscuro y crece un poco (`TeleFoco`).
 */
@Composable
fun Boton(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    foco: FocusRequester? = null,
    principal: Boolean = false,
    icono: Ico? = null,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val fondo by animateColorAsState(
        if (enfocado) Col.Texto else if (principal) Col.Acento else Col.Boton, tween(140), label = "fondo",
    )
    val tinta by animateColorAsState(
        if (enfocado) Col.Fondo else if (principal) Col.SobreAcento else Col.Texto, tween(140), label = "tinta",
    )
    val escala = escalaInteractiva(enfocado, fuente, 1.04f)
    Row(
        modifier
            .conFoco(foco)
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .height(56.dp)
            .background(fondo, CircleShape)
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = onClick)
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        if (icono != null) Icono(icono, tinta, 20)
        Texto(texto, tam = 18, peso = 600, color = tinta, lineas = 1)
    }
}

// ---------- Etiquetas ----------

/**
 * Qué audio suena, en grande: «Audio completo», con el icono redondo sobre el morado oscuro; o, si suena el de Twitch
 * ([completo] falso), «Audio de Twitch» en gris y sin icono (`TeleReproductor`).
 */
@Composable
fun InsigniaAudio(modifier: Modifier = Modifier, completo: Boolean = true) {
    Row(
        modifier
            .height(34.dp)
            .background(if (completo) Col.AcentoFondo else Col.Boton, CircleShape)
            .padding(start = if (completo) 4.dp else 14.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (completo) IconoReswitch(26, conSombra = false)
        Texto(
            if (completo) "Audio completo" else "Audio de Twitch",
            tam = 15, peso = 600, color = if (completo) Col.AcentoTexto else Col.Texto, lineas = 1,
        )
    }
}

/** «● En directo», en el rojo de Twitch: pequeña en las tarjetas y [grande] arriba en el reproductor. */
@Composable
fun InsigniaDirecto(modifier: Modifier = Modifier, grande: Boolean = false) {
    Row(
        modifier.height(if (grande) 34.dp else 26.dp).background(Col.RojoDirecto, CircleShape)
            .padding(horizontal = if (grande) 14.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (grande) 6.dp else 5.dp),
    ) {
        Box(Modifier.size(if (grande) 8.dp else 7.dp).background(Col.SobreDirecto, CircleShape))
        Texto("En directo", tam = if (grande) 15 else 13, peso = 700, color = Col.SobreDirecto, lineas = 1)
    }
}

@Composable
fun BarraProgreso(fraccion: Float, modifier: Modifier = Modifier, alto: Int = 6) {
    Box(modifier.height(alto.dp).clip(CircleShape).background(Col.Boton)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraccion.coerceIn(0f, 1f)).clip(CircleShape).background(Col.Acento))
    }
}

/** 12345 → «12,3 mil». */
fun cifra(n: Int): String = when {
    n >= 1_000_000 -> String.format(Locale("es", "ES"), "%.1f M", n / 1_000_000f)
    n >= 10_000 -> String.format(Locale("es", "ES"), "%.0f mil", n / 1000f)
    n >= 1_000 -> String.format(Locale("es", "ES"), "%.1f mil", n / 1000f)
    else -> n.toString()
}

// ---------- Tarjetas ----------

/** Miniatura del vídeo; si no hay imagen deja el hueco gris del diseño. */
@Composable
fun Miniatura(url: String?, modifier: Modifier = Modifier, radio: Dp = Reswitch.radioTarjeta) {
    Box(modifier.clip(RoundedCornerShape(radio)).background(Col.Superficie)) {
        if (!url.isNullOrBlank()) {
            AsyncImage(model = imagen(url), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

/** Una pastilla oscura en la esquina de una miniatura: la duración o los que lo están viendo. */
@Composable
private fun Pastilla(texto: String, modifier: Modifier) {
    Box(
        modifier.height(24.dp).background(Col.Fondo.copy(alpha = 0.85f), CircleShape).padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Texto(texto, tam = 13, peso = 600, tabular = true, lineas = 1) }
}

/**
 * Tarjeta de vídeo, directo o clip de las filas y rejillas. Con el foco, la miniatura lleva el anillo claro y crece un
 * 6 % con un muelle corto (`TeleFoco`).
 */
@Composable
fun TarjetaVideo(
    titulo: String,
    detalle: String,
    miniatura: String?,
    duracion: Long,
    progreso: Float?,
    audioCompleto: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    foco: FocusRequester? = null,
    enDirecto: Boolean = false,
    pie: String? = null,
    clave: String? = null,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    val escala = escalaInteractiva(enfocado, fuente, 1.06f)
    val (fr, marcar) = focoDeRetorno(clave, foco) { enfocado }
    Column(
        modifier
            .focusRequester(fr)
            .width(272.dp)
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = { marcar(); onClick() }),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(153.dp)
                .graphicsLayer {
                    scaleX = escala; scaleY = escala
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .anilloFoco(f, Reswitch.radioTarjeta, 4.dp),
        ) {
            Miniatura(miniatura, Modifier.fillMaxSize())
            if (enDirecto) InsigniaDirecto(Modifier.align(Alignment.TopStart).padding(10.dp))
            if (audioCompleto) IconoReswitch(44, Modifier.align(Alignment.TopStart).padding(10.dp))
            val esquina = pie ?: if (duracion > 0) reloj(duracion) else null
            if (esquina != null) Pastilla(esquina, Modifier.align(Alignment.BottomEnd).padding(10.dp))
            if (progreso != null && progreso > 0.002f) {
                Box(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth(progreso.coerceIn(0f, 1f)).height(5.dp)
                        .clip(RoundedCornerShape(bottomStart = Reswitch.radioTarjeta)).background(Col.Acento)
                )
            }
        }
        Texto(titulo, tam = 18, peso = 600, interlineado = 1.33f, lineas = 1)
        Texto(detalle, tam = 15, color = Col.Texto2, interlineado = 1.33f, lineas = 1)
    }
}

/** El ancho de la carátula de una categoría (`TeleExplorar`). */
const val ANCHO_CATEGORIA = 150

/** Categoría (juego) con su carátula vertical. */
@Composable
fun TarjetaJuego(j: Juego, onClick: () -> Unit, modifier: Modifier = Modifier, foco: FocusRequester? = null) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    val escala = escalaInteractiva(enfocado, fuente, 1.06f)
    val (fr, marcar) = focoDeRetorno("juego:" + j.id, foco) { enfocado }
    Column(
        modifier.focusRequester(fr).width(ANCHO_CATEGORIA.dp)
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = { marcar(); onClick() }),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(200.dp)
                .graphicsLayer { scaleX = escala; scaleY = escala; transformOrigin = TransformOrigin(0.5f, 1f) }
                .anilloFoco(f, Reswitch.radioTarjeta, 4.dp),
        ) {
            Miniatura(j.caratula, Modifier.fillMaxSize())
        }
        // La categoría y cuántos la ven (`TeleExplorar`).
        Texto(j.nombre, Modifier.padding(top = 4.dp), tam = 16, peso = 600, interlineado = 1.375f, lineas = 1)
        Texto("${cifra(j.espectadores)} viendo", tam = 15, color = Col.Texto2, interlineado = 1.33f, lineas = 1)
    }
}

/**
 * Canal: avatar redondo de 116 con su nombre y, debajo, una nota corta («Se graba» en morado; «En directo» en rojo, con
 * [notaColor]). Si emite, un punto rojo con borde del color del fondo abajo a la derecha (`TeleSiguiendo`).
 */
@Composable
fun TarjetaCanal(
    c: Canal, nota: String?, onClick: () -> Unit, modifier: Modifier = Modifier, foco: FocusRequester? = null,
    notaColor: Color = Col.Acento,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    // Con el foco, el avatar crece un 6 %, como las tarjetas (`TeleFoco`).
    val escala = escalaInteractiva(enfocado, fuente, 1.06f)
    val (fr, marcar) = focoDeRetorno("canal:" + c.login, foco) { enfocado }
    Column(
        modifier.focusRequester(fr).width(150.dp)
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = { marcar(); onClick() }),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(116.dp).graphicsLayer { scaleX = escala; scaleY = escala }.anilloFoco(f, 58.dp, 4.dp)) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(Col.Superficie)) {
                if (!c.logo.isNullOrBlank()) {
                    AsyncImage(model = imagen(c.logo), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            if (c.enDirecto) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(4.dp).size(22.dp)
                        .background(Col.Fondo, CircleShape).padding(4.dp).background(Col.RojoDirecto, CircleShape)
                        .semantics { contentDescription = "En directo" }
                )
            }
        }
        Texto(c.nombre, tam = 16, peso = 600, interlineado = 1.375f, lineas = 1, alinear = TextAlign.Center)
        if (nota != null) Texto(nota, Modifier.offset(y = (-4).dp), tam = 14, peso = 600, color = notaColor, interlineado = 1.29f, lineas = 1)
    }
}

/** Hueco rayado «Próximo directo». */
@Composable
fun TarjetaProximo(canal: String) {
    Box(
        Modifier.width(272.dp).height(153.dp).drawBehind {
            drawRoundRect(
                Col.Borde,
                cornerRadius = CornerRadius(Reswitch.radioTarjeta.toPx()),
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
            )
        }.padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Texto("Próximo directo", tam = 16, peso = 600)
            Texto("Se grabará solo cuando $canal emita", tam = 15, color = Col.Texto2, interlineado = 1.33f, alinear = TextAlign.Center)
        }
    }
}

/** El estado del servidor en la cabecera: una píldora con su punto de color («● Servidor conectado»). */
@Composable
fun Estado(texto: String, color: Color) {
    Row(
        Modifier.height(36.dp).background(Col.Bloque, CircleShape).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Texto(texto, tam = 15, peso = 600, color = Col.Texto2, lineas = 1)
    }
}
