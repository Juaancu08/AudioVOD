@file:kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.github.andreyasadchy.xtra.tv

import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentContainerView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.ui.chat.ChatFragment
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import android.graphics.Color as ColorAndroid

/*
 * La cara del reproductor del móvil (lámina `MovilReproductor` de Design, y el reproductor pequeño de `MovilVideos`).
 * Solo pinta: lo que pasa lo dice el motor (`EstadoReproductor`), cómo se cuenta `CaraReproductor` (lo mismo que en la
 * tele) y lo de Android el fragmento (`ReproductorMovil`). Aquí, el armazón: dónde va cada cosa en cada modo, el vídeo,
 * el reproductor pequeño, el error, los avisos y el chat; los botones, en `ControlesMovil.kt`; lo de debajo del vídeo,
 * en `InfoMovil.kt`; «Calidad y opciones», en `OpcionesMovil.kt`.
 */

/** Sobre el vídeo los colores son siempre los oscuros de la lámina, en los dos temas. */
internal object SobreVideo {
    val Texto = Color(0xFFEFEFF1)
    val Texto2 = Color(0xFFADADB8)
    val Morado = Color(0xFFD1B3FF)
    val Rojo = Color(0xFFFF8280)
    val Pista = Color(0x59FFFFFF)
    val Aviso = Color(0xEB0E0E10)
    val Dialogo = Color(0xFF2A2A30)
    val SobreMorado = Color(0xFF23094E)
    /** El texto sobre el rojo de «● En directo» (el del tema oscuro, `sobreDirecto`). */
    val SobreRojo = Color(0xFF0E0E10)
}

private enum class Modo { PIE, TUMBADO, MINI, VENTANA }

/** Medidas del reproductor pequeño (`MovilVideos`, `MovilInicio`): 208 × 117, a 12 del borde y 12 por encima de la barra de abajo. */
private val MINI_ANCHO = 208.dp
private val MINI_ALTO = 117.dp

/** El chat al lado del vídeo con el móvil tumbado. */
private val CHAT_TUMBADO = 300.dp

@OptIn(UnstableApi::class)
@Composable
fun CaraMovil(f: ReproductorMovil) {
    val e = f.e
    LaunchedEffect(f.vacio) { if (f.vacio) f.cerrarDelTodo() }
    // Xtra se ha quedado el reproductor o el sistema lo ha cerrado: se sale.
    LaunchedEffect(e?.cerrado) { if (e?.cerrado == true) f.cerrarDelTodo() }

    val modo = when {
        f.enVentana -> Modo.VENTANA
        !f.maximizado -> Modo.MINI
        f.vertical -> Modo.PIE
        else -> Modo.TUMBADO
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val densidad = LocalDensity.current
    val arriba = with(densidad) { WindowInsets.statusBars.getTop(this).toDp() }
    val abajoSistema = with(densidad) { WindowInsets.navigationBars.getBottom(this).toDp() }
    // La barra de pestañas de Xtra, si la hay: el reproductor pequeño va por encima de ella. Su alto cambia al girar.
    var barraXtra by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val barra = (context as? android.app.Activity)?.findViewById<View>(R.id.navBarContainer)
        val oyente = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> barraXtra = if (v.isShown) v.height else 0 }
        barra?.addOnLayoutChangeListener(oyente)
        barraXtra = barra?.takeIf { it.isShown }?.height ?: 0
        onDispose { barra?.removeOnLayoutChangeListener(oyente) }
    }
    val abajo = if (barraXtra > 0) with(densidad) { barraXtra.toDp() } else abajoSistema

    var visibles by remember { mutableStateOf(true) }
    var hoja by remember { mutableStateOf(false) }
    // El menú ⋮ («Más opciones») y «Apagar a una hora» (`CaraMovilMas.kt`).
    var mas by remember { mutableStateOf(false) }
    var tempo by remember { mutableStateOf(false) }
    // El destello de los dos toques a un lado: el lado, los segundos (se suman si se sigue tocando) y cuándo.
    var destello by remember { mutableStateOf<Triple<Boolean, Int, Long>?>(null) }
    // Arrastrar el vídeo hacia abajo (de pie): cuánto ha bajado; al soltar, se hace pequeño o vuelve con un muelle.
    val bajada = remember { androidx.compose.animation.core.Animatable(0f) }
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    val muelleBajada = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    var bajado by remember { mutableFloatStateOf(0f) }
    var actividad by remember { mutableIntStateOf(0) }
    // El chat al lado, tumbado: se abre con su botón.
    var chatTumbado by remember { mutableStateOf(false) }
    var altoInfo by remember { mutableStateOf(0.dp) }
    var forma by remember { mutableIntStateOf(f.acciones.forma) }

    // Al abrirlo grande otra vez, los botones a la vista.
    LaunchedEffect(f.abrirGrande) { if (f.abrirGrande > 0) visibles = true }
    LaunchedEffect(modo) {
        if (modo == Modo.VENTANA || modo == Modo.MINI) {
            hoja = false
            mas = false
            tempo = false
        }
    }
    // «Igualar el volumen» como se dejó, en cuanto llega el reproductor del servicio.
    LaunchedEffect(e?.player) { if (e?.player != null) f.acciones.ponerIgualado(e) }
    // El destello dura 650 ms desde el último toque.
    LaunchedEffect(destello) {
        val d = destello ?: return@LaunchedEffect
        delay(650)
        if (destello === d) destello = null
    }
    // Los botones se esconden solos a los 5 s sin tocar, si el vídeo va.
    LaunchedEffect(actividad, visibles, hoja, mas, tempo, e?.reproduciendo) {
        if (visibles && !hoja && !mas && !tempo && e?.reproduciendo == true) {
            delay(5000)
            visibles = false
        }
    }
    // Al acabar el vídeo, los botones a la vista (para volver a verlo).
    LaunchedEffect(e?.terminado) { if (e?.terminado == true) visibles = true }
    // Cada aviso dura lo suyo, contado desde que el vídeo ya se ve (`CaraReproductor`).
    LaunchedEffect(e?.aviso, e?.cargando) {
        val a = e?.aviso ?: return@LaunchedEffect
        if (e.cargando) return@LaunchedEffect
        delay(a.ms)
        if (e.aviso === a) e.aviso = null
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().then(
            // Grande, el reproductor tapa la app y se queda los toques; pequeño, deja tocar lo de debajo.
            if (modo == Modo.MINI) Modifier else Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } }
        )
    ) {
        val ancho = maxWidth
        val alto = maxHeight
        val conChat = e != null && e.ajustes.conChat && e.medio !is Medio.Recorte
        val chatAlLado = modo == Modo.TUMBADO && chatTumbado && conChat
        val altoVideoPie = ancho * 9f / 16f

        // Dónde va el vídeo en cada modo; al minimizar o abrir, se mueve con un muelle de Material.
        val (x, y, w, h) = when (modo) {
            Modo.PIE -> listOf(0.dp, arriba, ancho, altoVideoPie)
            Modo.TUMBADO -> listOf(0.dp, 0.dp, if (chatAlLado) ancho - CHAT_TUMBADO else ancho, alto)
            Modo.MINI -> listOf(ancho - 12.dp - MINI_ANCHO, alto - abajo - 12.dp - MINI_ALTO, MINI_ANCHO, MINI_ALTO)
            Modo.VENTANA -> listOf(0.dp, 0.dp, ancho, alto)
        }
        val muelle = MaterialTheme.motionScheme.defaultSpatialSpec<Dp>()
        val ax by animateDpAsState(x, muelle, label = "x")
        val ay by animateDpAsState(y, muelle, label = "y")
        val aw by animateDpAsState(w, muelle, label = "w")
        val ah by animateDpAsState(h, muelle, label = "h")

        // Fondo: de pie, el de la app con el negro detrás de la barra de arriba; tumbado, negro.
        when (modo) {
            Modo.PIE -> {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                Box(Modifier.fillMaxWidth().height(arriba).background(Color.Black))
            }
            Modo.TUMBADO, Modo.VENTANA -> Box(Modifier.fillMaxSize().background(Color.Black))
            Modo.MINI -> {}
        }

        // De pie: el título, el canal, la insignia y la leyenda, debajo del vídeo (decisión 10b).
        if (modo == Modo.PIE && e != null) {
            Info(
                e, f.espectadoresAhora, abrirOpciones = { hoja = true; actividad++ },
                modifier = Modifier.offset(y = arriba + altoVideoPie).fillMaxWidth()
                    .onSizeChanged { altoInfo = with(densidad) { it.height.toDp() } },
            )
        }

        // El chat de Xtra: siempre en el mismo sitio del árbol, para no perderlo al girar o minimizar.
        if (conChat && e != null) {
            val (cx, cy, cw, ch) = when {
                modo == Modo.PIE -> listOf(0.dp, arriba + altoVideoPie + altoInfo, ancho, (alto - arriba - altoVideoPie - altoInfo).coerceAtLeast(0.dp))
                chatAlLado -> listOf(ancho - CHAT_TUMBADO, 0.dp, CHAT_TUMBADO, alto)
                else -> listOf(0.dp, 0.dp, 0.dp, 0.dp)
            }
            ChatMovil(
                f, e,
                Modifier.offset(cx, cy).width(cw).height(ch)
                    .background(if (chatAlLado) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent)
                    // El chat no va debajo de la barra de gestos de Android (de pie) ni de la de arriba (tumbado).
                    .then(if (chatAlLado) Modifier.padding(top = arriba) else Modifier.padding(bottom = abajoSistema)),
            )
        }

        // El vídeo con sus botones.
        Box(
            Modifier.offset { IntOffset(ax.roundToPx(), ay.roundToPx()) }.width(aw).height(ah)
                .graphicsLayer { translationY = bajada.value }
                .then(if (modo == Modo.MINI) Modifier.shadow(8.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)) else Modifier)
                .background(Color.Black)
        ) {
            Video(e, forma)
            when (modo) {
                Modo.MINI -> Pequeno(f)
                Modo.VENTANA -> {}
                else -> if (e != null) Controles(
                    f, e, vertical = modo == Modo.PIE, visibles = visibles,
                    alternarVisibles = { visibles = !visibles; actividad++ },
                    dosToques = { zona ->
                        actividad++
                        val chatConDosToques = conChat && f.acciones.chatConDosToques
                        when (BotonesMovil.dosToques(zona, modo == Modo.PIE, !e.enVivo, chatConDosToques)) {
                            BotonesMovil.DosToques.ATRAS, BotonesMovil.DosToques.ADELANTE -> {
                                val izq = zona == BotonesMovil.Zona.IZQUIERDA
                                val ms = if (izq) e.ajustes.retrocederMs else e.ajustes.avanzarMs
                                e.saltar(if (izq) -ms else ms)
                                val antes = destello?.takeIf { it.first == izq }?.second ?: 0
                                destello = Triple(izq, antes + (ms / 1000).toInt(), System.nanoTime())
                            }
                            BotonesMovil.DosToques.CHAT -> chatTumbado = !chatTumbado
                            BotonesMovil.DosToques.BOTONES -> visibles = !visibles
                        }
                    },
                    arrastrar = if (modo == Modo.PIE) { dy ->
                        // Lo bajado se cuenta aquí, al momento; el dibujo lo sigue con `snapTo`.
                        bajado = (bajado + dy).coerceAtLeast(0f)
                        val hasta = bajado
                        alcance.launch { bajada.snapTo(hasta) }
                    } else null,
                    soltar = { velocidad, altoPx ->
                        // Un arrastre cancelado (`altoPx` nulo) solo vuelve a su sitio.
                        if (altoPx != null && BotonesMovil.minimizarAlSoltar(bajado, altoPx, velocidad)) f.minimize()
                        bajado = 0f
                        alcance.launch { bajada.animateTo(0f, muelleBajada) }
                    },
                    abrirMas = { mas = true; actividad++ },
                    abrirTemporizador = {
                        actividad++
                        f.acciones.abrirTemporizador { tempo = true }
                    },
                    tocar = { actividad++ },
                    abrirOpciones = { hoja = true; actividad++ },
                    chatAbierto = chatAlLado, conChat = conChat,
                    alternarChat = { chatTumbado = !chatTumbado; actividad++ },
                    cambiarForma = {
                        forma = f.acciones.siguienteForma(forma)
                        actividad++
                    },
                )
            }
            if (e != null && modo != Modo.MINI && modo != Modo.VENTANA) {
                e.error?.let { Error(it, Modifier.align(Alignment.Center)) { e.alternar() } }
            }
            // Cargando: en el sitio del botón de reproducir (de pie, a 100 de arriba), o dentro de él si está a la vista
            // (`Controles`), como el indicador de carga de Material en lugar del icono.
            val enElBoton = e != null && visibles && (modo == Modo.PIE || modo == Modo.TUMBADO) &&
                f.acciones.botones(e, modo == Modo.PIE).pausa
            if ((e == null || (e.cargando && e.error == null)) && !enElBoton) {
                CircularWavyProgressIndicator(
                    Modifier.align(if (modo == Modo.PIE) Alignment.TopCenter else Alignment.Center)
                        .then(if (modo == Modo.PIE) Modifier.offset(y = 100.dp).graphicsLayer { translationY = -size.height / 2 } else Modifier)
                        .size(if (modo == Modo.MINI) 32.dp else 48.dp),
                    color = SobreVideo.Texto, trackColor = Color.Transparent,
                )
            }
            destello?.let { d -> if (modo == Modo.PIE || modo == Modo.TUMBADO) Destello(d.first, d.second, SobreVideo.Texto) }
        }

        // Los avisos: sobre el vídeo, o debajo de él si de pie están los botones a la vista (decisión 10e).
        if (e != null && (modo == Modo.PIE || modo == Modo.TUMBADO) && !hoja && !mas && !tempo) {
            val aviso = textoAviso(e)
            val fuera = modo == Modo.PIE && visibles
            when {
                aviso == null -> {}
                // De pie y con los botones a la vista, debajo de la raya de la información, sin tapar título, canal, insignia
                // ni leyenda (decidido por el ayudante el 2026-12-11; en la lámina, encima del título).
                fuera && e.aviso != null -> Aviso(aviso, Modifier.offset(12.dp, arriba + altoVideoPie + altoInfo + 8.dp))
                fuera -> {}
                modo == Modo.PIE -> Aviso(aviso, Modifier.offset(12.dp, arriba + altoVideoPie - 12.dp).graphicsLayer { translationY = -size.height })
                else -> Aviso(aviso, Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = if (visibles) 128.dp else 20.dp), ancho = 720.dp)
            }
        }
    }

    if (hoja && e != null) HojaOpciones(e, vertical = modo == Modo.PIE) { hoja = false; actividad++ }
    if (mas && e != null) {
        HojaMas(
            f.acciones.menu(e, modo == Modo.PIE, chatTumbado), vertical = modo == Modo.PIE,
            elegir = { id ->
                mas = false
                actividad++
                when (id) {
                    BotonesMovil.Id.CALIDAD, BotonesMovil.Id.VELOCIDAD -> hoja = true
                    BotonesMovil.Id.APAGAR -> f.acciones.abrirTemporizador { tempo = true }
                    BotonesMovil.Id.FORMA -> forma = f.acciones.siguienteForma(forma)
                    BotonesMovil.Id.CHAT -> chatTumbado = !chatTumbado
                    else -> f.acciones.hacer(id, e)
                }
            },
            cerrar = { mas = false; actividad++ },
        )
    }
    if (tempo && e != null) {
        val queda = f.acciones.quedaMs()
        DialogoTemporizador(
            inicio = BotonesMovil.inicioTemporizador(queda, f.acciones.ultimoMinutos),
            quedaMs = queda,
            bloquear = f.acciones.bloquearGuardado,
            bloqueoPermitido = f.acciones.bloqueoPermitido,
            pedirPermiso = f.acciones::pedirPermisoBloqueo,
            empezar = f.acciones::ponerTemporizador,
            parar = f.acciones::pararTemporizador,
            cerrar = { tempo = false; actividad++ },
        )
    }
}

/** El vídeo, del reproductor del servicio; con «Forma de la imagen» y la pantalla encendida mientras va. */
@OptIn(UnstableApi::class)
@Composable
private fun Video(e: EstadoReproductor?, forma: Int) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                setShutterBackgroundColor(ColorAndroid.BLACK)
            }
        },
        update = {
            if (it.player !== e?.player) it.player = e?.player
            it.keepScreenOn = e != null && e.ajustes.pantallaEncendida(e.reproduciendo, e.cargando)
            if (it.resizeMode != forma) it.resizeMode = forma
        },
        // El reproductor vive más que la vista (en el modelo): al quitarla, se suelta.
        onRelease = { it.player = null },
        modifier = Modifier.fillMaxSize(),
    )
}

/** El reproductor pequeño: tocarlo lo abre; la ✕ o deslizarlo a un lado lo cierra (decisión 10f). */
@Composable
private fun Pequeno(f: ReproductorMovil) {
    var desplazado by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                translationX = desplazado
                alpha = (1f - abs(desplazado) / size.width).coerceIn(0.2f, 1f)
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { if (abs(desplazado) > size.width * 0.4f) f.cerrarDelTodo() else desplazado = 0f },
                    onDragCancel = { desplazado = 0f },
                ) { _, d -> desplazado += d }
            }
            .pointerInput(Unit) { detectTapGestures { f.maximize() } }
            .semantics { contentDescription = "Abrir el reproductor" },
    ) {
        Box(
            Modifier.align(Alignment.TopEnd).padding(4.dp).size(32.dp).clip(CircleShape).background(Color(0x8C000000))
                .pointerInput(Unit) { detectTapGestures { f.cerrarDelTodo() } }
                .semantics { contentDescription = "Cerrar el vídeo"; role = Role.Button },
            contentAlignment = Alignment.Center,
        ) { Icono(Ico.Borrar, SobreVideo.Texto, tam = 18) }
    }
}

/** Un aviso: el punto morado, lo principal en negrita y el detalle en gris («Sigues donde lo dejaste · 1:12:40»). */
@Composable
private fun Aviso(texto: Pair<String, String?>, modifier: Modifier, ancho: Dp = 388.dp) {
    Row(
        modifier.widthIn(max = ancho).heightIn(min = 36.dp).clip(RoundedCornerShape(18.dp)).background(SobreVideo.Aviso)
            .border(1.dp, SobreVideo.Morado, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics { contentDescription = texto.first + (texto.second?.let { ". $it" } ?: "") },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).background(SobreVideo.Morado, CircleShape))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.W700)) { append(texto.first) }
                texto.second?.let { withStyle(SpanStyle(color = SobreVideo.Texto2)) { append(" · $it") } }
            },
            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp), color = SobreVideo.Texto,
        )
    }
}

/** Lo que dice el aviso ahora: el del motor (por donde ibas, el servidor caído) o el del tramo silenciado. */
private fun textoAviso(e: EstadoReproductor): Pair<String, String?>? {
    e.aviso?.let { return it.principal to it.detalle }
    if (e.error != null || e.tramoActual() == null) return null
    return "Tramo silenciado en Twitch" to CaraReproductor.detalleTramo(e.suenaServidor, e.hayGrabacion)
}

/** El vídeo no se puede abrir: el motivo y «Reintentar». */
@Composable
private fun Error(texto: String, modifier: Modifier, reintentar: () -> Unit) {
    Column(
        modifier.width(300.dp).clip(RoundedCornerShape(20.dp)).background(SobreVideo.Dialogo).padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(texto, style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 16.sp, lineHeight = 22.sp), color = SobreVideo.Texto, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        val fuente = remember { MutableInteractionSource() }
        val pulsado by fuente.collectIsPressedAsState()
        val radio by animateDpAsState(if (pulsado) 12.dp else 20.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "reintentar")
        Box(
            Modifier.height(40.dp).clip(RoundedCornerShape(radio)).background(SobreVideo.Morado)
                .selectable(false, interactionSource = fuente, indication = null, role = Role.Button, onClick = reintentar)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Reintentar", style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 14.sp), color = SobreVideo.SobreMorado) }
    }
}

/**
 * El chat de Xtra (`ChatFragment`) debajo del vídeo (de pie) o al lado (tumbado), dentro del reproductor: así sabe por
 * dónde va el VOD (`AnfitrionChat`). Qué chat y cómo se mueve, en `ChatReproductor.kt`, lo mismo que en la tele.
 */
@Composable
private fun ChatMovil(f: ReproductorMovil, e: EstadoReproductor, modifier: Modifier) {
    val vod = (e.medio as? Medio.Vod)?.video
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember { Repositorio(context.applicationContext) }
    val extras = extrasVod(repo, vod)
    val idContenedor = remember { View.generateViewId() }
    AndroidView(modifier = modifier, factory = { ctx -> FragmentContainerView(ctx).apply { id = idContenedor } })
    fun chat(): ChatFragment? = if (f.isAdded) f.childFragmentManager.findFragmentByTag(ReproductorMovil.ETIQUETA_CHAT) as? ChatFragment else null
    DisposableEffect(extras.listo) {
        val fm = f.childFragmentManager
        val principal = Handler(Looper.getMainLooper())
        if (extras.listo) principal.post {
            if (!fm.isStateSaved && !fm.isDestroyed && fm.findFragmentByTag(ReproductorMovil.ETIQUETA_CHAT) == null &&
                f.view?.findViewById<View>(idContenedor) != null
            ) {
                ChatReproductor.nuevo(e, extras.canalId)?.let {
                    fm.beginTransaction().replace(idContenedor, it, ReproductorMovil.ETIQUETA_CHAT).commitAllowingStateLoss()
                }
            }
        }
        onDispose { principal.removeCallbacksAndMessages(null) }
    }
    MoverChatVod(e, activo = extras.listo) { chat() }
}
