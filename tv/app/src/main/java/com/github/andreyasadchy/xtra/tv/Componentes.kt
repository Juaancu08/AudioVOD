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

// ---------- Foco ----------

/** Anillo azul separado del elemento, como el «outline» del diseño. Aparece con un fundido. */
fun Modifier.anilloFoco(intensidad: Float, radio: Dp, color: Color = Col.Acento): Modifier = drawBehind {
    if (intensidad > 0.01f) {
        val grosor = 3.dp.toPx()
        val fuera = 3.dp.toPx() + grosor / 2
        drawRoundRect(
            color = color.copy(alpha = intensidad),
            topLeft = Offset(-fuera, -fuera),
            size = Size(size.width + fuera * 2, size.height + fuera * 2),
            cornerRadius = CornerRadius(radio.toPx() + fuera),
            style = Stroke(grosor),
        )
    }
}

fun Modifier.anilloFoco(enfocado: Boolean, radio: Dp, color: Color = Col.Acento): Modifier =
    anilloFoco(if (enfocado) 1f else 0f, radio, color)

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

@Composable
fun escalaFoco(enfocado: Boolean, hasta: Float = 1.05f): Float {
    val v by animateFloatAsState(if (enfocado) hasta else 1f, spring(dampingRatio = 0.72f, stiffness = 500f), label = "escala")
    return v
}

/**
 * Para las tarjetas: devuelve el foco que deben usar y una función que hay que llamar al pulsarlas.
 * Si al volver a la pantalla esta tarjeta era la que se abrió, recupera el foco del mando.
 */
@Composable
fun focoDeRetorno(clave: String?, foco: FocusRequester?): Pair<FocusRequester, () -> Unit> {
    val retorno = LocalRetorno.current
    val fr = foco ?: remember { FocusRequester() }
    if (clave != null && retorno != null && retorno.pendiente(clave)) {
        LaunchedEffect(clave) {
            delay(140)
            repeat(20) {
                val hecho = try {
                    fr.requestFocus()
                } catch (e: IllegalStateException) {
                    false
                }
                if (hecho) {
                    retorno.hecho()
                    return@LaunchedEffect
                }
                delay(120)
            }
        }
    }
    return fr to { if (clave != null) retorno?.marcar(clave) }
}

// ---------- Marca y onda ----------

/** La marca de Reswitch (el interruptor con la onda y el nombre), la misma del cartel de la tele. */
@Composable
fun Marca(alto: Int = 26) {
    val marca = painterResource(R.drawable.marca_reswitch)
    Image(
        marca, "Reswitch",
        Modifier.height(alto.dp).aspectRatio(marca.intrinsicSize.width / marca.intrinsicSize.height),
    )
}

/** Tres barras de sonido: el símbolo de «Audio completo». */
@Composable
fun IconoOnda(tam: Int = 28, lados: Color = Col.Texto, centro: Color = Col.Acento) {
    Canvas(Modifier.size(tam.dp)) {
        val u = size.width / 24f
        val r = CornerRadius(2 * u)
        drawRoundRect(lados, Offset(3 * u, 9 * u), Size(4 * u, 10 * u), r)
        drawRoundRect(centro, Offset(10 * u, 4 * u), Size(4 * u, 15 * u), r)
        drawRoundRect(lados, Offset(17 * u, 11 * u), Size(4 * u, 8 * u), r)
    }
}

// ---------- Botones ----------

/** Botón con texto (y opcionalmente icono): oscuro en reposo; blanco con anillo azul cuando tiene el foco. */
@Composable
fun Boton(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    foco: FocusRequester? = null,
    alto: Int = 52,
    relleno: Int = 22,
    tam: Int = 16,
    radio: Int = 12,
    icono: Ico? = null,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    val fondo by animateColorAsState(if (enfocado) Col.Texto else Col.Boton, tween(140), label = "fondo")
    val tinta by animateColorAsState(if (enfocado) Col.Fondo else Col.Texto, tween(140), label = "tinta")
    val escala = escalaInteractiva(enfocado, fuente, 1.04f)
    Row(
        modifier
            .conFoco(foco)
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .height(alto.dp)
            .anilloFoco(f, radio.dp)
            .background(fondo, RoundedCornerShape(radio.dp))
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = onClick)
            .padding(horizontal = relleno.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        if (icono != null) Icono(icono, tinta, 18)
        Texto(texto, tam = tam, peso = 600, color = tinta, lineas = 1)
    }
}

/**
 * Botón solo con icono, para el reproductor. Al recibir el foco muestra encima su nombre,
 * de modo que el mando siempre sabe qué va a pulsar sin llenar la pantalla de texto.
 */
@Composable
fun BotonIcono(
    icono: Ico,
    etiqueta: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    foco: FocusRequester? = null,
    ancho: Int = 60,
    alto: Int = 52,
    texto: String? = null,
    resaltado: Boolean = false,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    val fondo by animateColorAsState(
        if (enfocado) Col.Texto else if (resaltado) Col.AcentoFondo else Col.Boton, tween(140), label = "fondo",
    )
    val tinta by animateColorAsState(
        if (enfocado) Col.Fondo else if (resaltado) Col.AcentoTexto else Col.Texto, tween(140), label = "tinta",
    )
    val escala = escalaInteractiva(enfocado, fuente, 1.08f)
    Box(modifier.conFoco(foco), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .graphicsLayer { scaleX = escala; scaleY = escala }
                .height(alto.dp)
                .then(if (texto == null) Modifier.width(ancho.dp) else Modifier)
                .anilloFoco(f, 14.dp)
                .background(fondo, RoundedCornerShape(14.dp))
                .onFocusChanged { enfocado = it.isFocused }
                .clickable(interactionSource = fuente, indication = null, onClick = onClick)
                .padding(horizontal = if (texto == null) 0.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        ) {
            Icono(icono, tinta, 22)
            if (texto != null) Texto(texto, tam = 15, peso = 600, color = tinta, lineas = 1, tabular = true)
        }
        if (f > 0.01f) {
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = (-10).dp).flotanteArriba()
                    .alpha(f)
                    .background(Color(0xF21C2029), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) { Texto(etiqueta, tam = 13, peso = 600, color = Col.Texto, lineas = 1) }
        }
    }
}

// ---------- Etiquetas ----------

@Composable
fun InsigniaAudio(texto: String = "Audio completo", grande: Boolean = false) {
    Row(
        Modifier
            .background(Col.AcentoFondo, CircleShape)
            .border(1.dp, Col.AcentoBorde, CircleShape)
            .padding(horizontal = if (grande) 14.dp else 12.dp, vertical = if (grande) 8.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconoOnda(16, Col.AcentoTexto, Col.AcentoTexto)
        Texto(texto, tam = 14, peso = 600, color = Col.AcentoTexto, lineas = 1)
    }
}

@Composable
fun InsigniaDirecto(modifier: Modifier = Modifier) {
    Row(
        modifier.background(Col.RojoDirecto, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(7.dp).background(Color.White, CircleShape))
        Texto("EN DIRECTO", tam = 11, peso = 700, espaciado = 0.08f, color = Color.White, lineas = 1)
    }
}

@Composable
fun BarraProgreso(fraccion: Float, modifier: Modifier = Modifier, alto: Int = 6) {
    Box(modifier.height(alto.dp).clip(RoundedCornerShape(50)).background(Col.Borde)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraccion.coerceIn(0f, 1f)).background(Col.Acento))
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

/** Miniatura del vídeo; si no hay imagen deja el hueco del diseño. */
@Composable
fun Miniatura(url: String?, modifier: Modifier = Modifier, radio: Int = 12) {
    Box(
        modifier
            .clip(RoundedCornerShape(radio.dp))
            .background(Col.Superficie)
            .border(1.dp, Col.Borde, RoundedCornerShape(radio.dp))
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(model = imagen(url), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

/** Tarjeta de vídeo, directo o clip de las filas y rejillas. */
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
    val escala = escalaInteractiva(enfocado, fuente)
    val (fr, marcar) = focoDeRetorno(clave, foco)
    Column(
        modifier
            .focusRequester(fr)
            .width(272.dp)
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = { marcar(); onClick() }),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(153.dp).anilloFoco(f, 12.dp)) {
            Miniatura(miniatura, Modifier.fillMaxSize())
            if (enDirecto) InsigniaDirecto(Modifier.align(Alignment.TopStart).padding(8.dp))
            if (audioCompleto) {
                Box(
                    Modifier.align(Alignment.TopStart).padding(8.dp)
                        .background(Col.AcentoFondo, RoundedCornerShape(6.dp))
                        .border(1.dp, Col.AcentoBorde, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) { IconoOnda(14, Col.AcentoTexto, Col.AcentoTexto) }
            }
            val esquina = pie ?: if (duracion > 0) reloj(duracion) else null
            if (esquina != null) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(10.dp)
                        .background(Col.Fondo, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) { Texto(esquina, tam = 13, peso = 600, tabular = true, lineas = 1) }
            }
            if (progreso != null && progreso > 0.002f) {
                Box(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp)
                        .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)).background(Col.Borde)
                ) { Box(Modifier.fillMaxHeight().fillMaxWidth(progreso.coerceIn(0f, 1f)).background(Col.Acento)) }
            }
        }
        Texto(titulo, tam = 15, peso = 600, interlineado = 1.3f, lineas = 2)
        Texto(detalle, tam = 13, color = Col.Texto3, lineas = 1)
    }
}

/** Categoría (juego) con su carátula vertical. */
@Composable
fun TarjetaJuego(j: Juego, onClick: () -> Unit, modifier: Modifier = Modifier, foco: FocusRequester? = null) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    val escala = escalaInteractiva(enfocado, fuente)
    val (fr, marcar) = focoDeRetorno("juego:" + j.id, foco)
    Column(
        modifier.focusRequester(fr).width(150.dp)
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = { marcar(); onClick() }),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(200.dp).anilloFoco(f, 10.dp)) {
            Miniatura(j.caratula, Modifier.fillMaxSize(), radio = 10)
        }
        Texto(j.nombre, tam = 14, peso = 600, lineas = 1)
        Texto("${cifra(j.espectadores)} viendo", tam = 12, color = Col.Texto3, lineas = 1)
    }
}

/** Canal: avatar redondo con su nombre. */
@Composable
fun TarjetaCanal(c: Canal, nota: String?, onClick: () -> Unit, modifier: Modifier = Modifier, foco: FocusRequester? = null) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    val escala = escalaInteractiva(enfocado, fuente, 1.07f)
    val (fr, marcar) = focoDeRetorno("canal:" + c.login, foco)
    Column(
        modifier.focusRequester(fr).width(150.dp)
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = { marcar(); onClick() }),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(Modifier.size(116.dp).graphicsLayer { scaleX = escala; scaleY = escala }.anilloFoco(f, 58.dp)) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(Col.Superficie).border(1.dp, Col.Borde, CircleShape)) {
                if (!c.logo.isNullOrBlank()) {
                    AsyncImage(model = imagen(c.logo), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            if (c.enDirecto) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(4.dp).size(18.dp)
                        .background(Col.Fondo, CircleShape).padding(3.dp).background(Col.RojoDirecto, CircleShape)
                )
            }
        }
        Texto(c.nombre, tam = 15, peso = 600, lineas = 1, alinear = TextAlign.Center)
        if (nota != null) Texto(nota, tam = 12, peso = 600, color = Col.AcentoTexto, lineas = 1)
    }
}

/** Hueco rayado «Próximo directo». */
@Composable
fun TarjetaProximo(canal: String) {
    Box(
        Modifier.width(272.dp).height(153.dp).drawBehind {
            drawRoundRect(
                Col.BordeSuave,
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
            )
        }.padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Texto("Próximo directo", tam = 15, peso = 600)
            Texto("Se grabará solo cuando $canal emita", tam = 13, color = Col.Texto3, interlineado = 1.35f, alinear = TextAlign.Center)
        }
    }
}

/** Punto de estado con texto: «Servidor conectado». */
@Composable
fun Estado(texto: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(9.dp).background(color, CircleShape))
        Texto(texto, tam = 14, color = Col.Texto3, lineas = 1)
    }
}
