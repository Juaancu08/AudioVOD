@file:kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.github.andreyasadchy.xtra.tv

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentContainerView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.ui.chat.ChatFragment
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import android.graphics.Color as ColorAndroid

/*
 * La cara del reproductor del móvil (lámina `MovilReproductor` de Design, y el reproductor pequeño de `MovilVideos`).
 * Solo pinta: lo que pasa lo dice el motor (`EstadoReproductor`), cómo se cuenta `CaraReproductor` (lo mismo que en la
 * tele) y lo de Android el fragmento (`ReproductorMovil`).
 */

/** Sobre el vídeo los colores son siempre los oscuros de la lámina, en los dos temas. */
private object SobreVideo {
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

/** Medidas del reproductor pequeño (`MovilVideos`): 208 × 117, a 12 del borde y 24 por encima de la barra de abajo. */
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
    // «Forma de la imagen», guardada como la guardaba Xtra.
    var forma by remember { mutableIntStateOf(context.prefs().getInt(C.ASPECT_RATIO_LANDSCAPE, AspectRatioFrameLayout.RESIZE_MODE_FIT)) }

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
            Modo.MINI -> listOf(ancho - 12.dp - MINI_ANCHO, alto - abajo - 24.dp - MINI_ALTO, MINI_ANCHO, MINI_ALTO)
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
                        val chatConDosToques = conChat && context.prefs().getBoolean(C.PLAYER_DOUBLE_TAP, true)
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
                        if (f.acciones.conReloj) f.acciones.abrirReloj() else tempo = true
                    },
                    tocar = { actividad++ },
                    abrirOpciones = { hoja = true; actividad++ },
                    chatAbierto = chatAlLado, conChat = conChat,
                    alternarChat = { chatTumbado = !chatTumbado; actividad++ },
                    cambiarForma = {
                        forma = (forma + 1).let { if (it < 5) it else 0 }
                        context.prefs().edit().putInt(C.ASPECT_RATIO_LANDSCAPE, forma).apply()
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
                    BotonesMovil.Id.APAGAR -> if (f.acciones.conReloj) f.acciones.abrirReloj() else tempo = true
                    BotonesMovil.Id.FORMA -> {
                        forma = (forma + 1).let { if (it < 5) it else 0 }
                        context.prefs().edit().putInt(C.ASPECT_RATIO_LANDSCAPE, forma).apply()
                    }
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

/** Botones sobre el vídeo, de pie ([vertical]) o tumbado, como en la lámina. */
@Composable
private fun Controles(
    f: ReproductorMovil,
    e: EstadoReproductor,
    vertical: Boolean,
    visibles: Boolean,
    alternarVisibles: () -> Unit,
    dosToques: (BotonesMovil.Zona) -> Unit,
    /** De pie: arrastrar el vídeo hacia abajo ([arrastrar] con lo que baja cada vez; [soltar] con la velocidad y el alto). */
    arrastrar: ((Float) -> Unit)?,
    soltar: (velocidadPxS: Float, altoPx: Float?) -> Unit,
    abrirMas: () -> Unit,
    abrirTemporizador: () -> Unit,
    tocar: () -> Unit,
    abrirOpciones: () -> Unit,
    chatAbierto: Boolean,
    conChat: Boolean,
    alternarChat: () -> Unit,
    cambiarForma: () -> Unit,
) {
    val directo = (e.medio as? Medio.EnVivo)?.directo
    val hayBarra = !e.enVivo
    val a = f.acciones
    // Los botones que se ven, según «Botones del reproductor» de Ajustes (`BotonesMovil`).
    val b = a.botones(e, vertical)
    // Un toque enseña u oculta los botones; dos toques a un lado saltan, y en el centro, tumbado, abren el chat
    // (`BotonesMovil.dosToques`); de pie, arrastrar hacia abajo lo hace pequeño (Xtra lo hacía en `PlayerFragment`).
    // Los gestos se enganchan una vez: leen siempre lo último (de pie o tumbado, con chat o sin él), porque al girar el
    // móvil la cara no se rehace (la actividad atiende el giro ella misma).
    val unToque by rememberUpdatedState(alternarVisibles)
    val dos by rememberUpdatedState(dosToques)
    val arrastre by rememberUpdatedState(arrastrar)
    val suelta by rememberUpdatedState(soltar)
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { unToque() },
                    onDoubleTap = { o -> dos(BotonesMovil.zona(o.x, size.width.toFloat())) },
                )
            }
            .pointerInput(Unit) {
                val medidor = androidx.compose.ui.input.pointer.util.VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { medidor.resetTracking() },
                    onDragEnd = { if (arrastre != null) suelta(medidor.calculateVelocity().y, size.height.toFloat()) },
                    onDragCancel = { if (arrastre != null) suelta(0f, null) },
                ) { cambio, dy ->
                    medidor.addPosition(cambio.uptimeMillis, cambio.position)
                    arrastre?.invoke(dy)
                }
            }
            .then(
                Modifier
            )
            .semantics { contentDescription = if (visibles) "Ocultar los botones" else "Enseñar los botones" }
    )
    AnimatedVisibility(visibles, Modifier.fillMaxSize(), enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Box(Modifier.fillMaxSize()) {
            // El velo: negro arriba y abajo para leer los botones.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0f to Color(0xB8000000), 0.3f to Color(0x52000000), 0.6f to Color(0x52000000), 1f to Color(0xD9000000))
                )
            )
            // Arriba
            Row(
                Modifier.fillMaxWidth().height(if (vertical) 48.dp else 76.dp)
                    .padding(start = if (vertical) 4.dp else 8.dp, end = if (vertical) 4.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (vertical) 2.dp else 4.dp),
            ) {
                if (b.minimizar) BotonVideo(Ico.Minimizar, "Minimizar: reproductor pequeño", tam = 48, icono = 26) { f.minimize() }
                if (!vertical) {
                    Avatar(e)
                    Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                        Text(e.titulo, style = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.W700, fontSize = 18.sp, lineHeight = 24.sp), color = SobreVideo.Texto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(e.subtitulo, style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp), color = SobreVideo.Texto2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    // Un directo lleva «● En directo» en el sitio de la insignia (lámina, tumbado).
                    if (directo != null) Pastilla("● En directo", SobreVideo.Rojo, SobreVideo.SobreRojo)
                    else InsigniaMovil(e, sobreVideo = true) { tocar(); abrirOpciones() }
                } else Spacer(Modifier.weight(1f))
                OpcionalesArriba(b, a, e, tocar, abrirTemporizador)
                if (b.forma) BotonVideo(Ico.FormaImagen, "Forma de la imagen", onClick = cambiarForma)
                if (b.velocidad) {
                    val vel = AjustesReproductor.nombreVelocidad(e.velocidad)
                    BotonLetras(vel, "Velocidad: $vel") { tocar(); abrirOpciones() }
                }
                if (b.calidad) BotonVideo(Ico.Tuerca, "Calidad y opciones", texto = if (!vertical) e.calidadActual.ifBlank { null } else null) { tocar(); abrirOpciones() }
                if (b.menu) BotonVideo(Ico.Mas, "Más opciones") { abrirMas() }
            }
            // Centro
            Row(
                Modifier.align(if (vertical) Alignment.TopCenter else Alignment.Center)
                    .then(if (vertical) Modifier.offset(y = 100.dp).graphicsLayer { translationY = -size.height / 2 } else Modifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (vertical) 14.dp else 28.dp),
            ) {
                val chico = if (vertical) 44 else 52
                val grande = if (vertical) 60 else 68
                if (e.tramos.isNotEmpty()) BotonCentro(Ico.TramoAnterior, "Tramo silenciado anterior", chico, 20) { tocar(); e.tramoAnterior() }
                if (hayBarra) {
                    val s = (e.ajustes.retrocederMs / 1000).toInt()
                    BotonCentro(Ico.Atrasar, "Atrás $s s", chico, 24, numero = s) { tocar(); e.saltar(-e.ajustes.retrocederMs) }
                }
                if (b.pausa) {
                    BotonCentro(
                        if (e.reproduciendo) Ico.Pausa else Ico.Play, if (e.reproduciendo) "Pausa" else "Reproducir",
                        grande, 28, fondo = Color(0x2EFFFFFF), cargando = e.cargando && e.error == null,
                    ) { tocar(); e.alternar() }
                }
                if (hayBarra) {
                    val s = (e.ajustes.avanzarMs / 1000).toInt()
                    BotonCentro(Ico.Adelantar, "Adelante $s s", chico, 24, numero = s) { tocar(); e.saltar(e.ajustes.avanzarMs) }
                }
                if (e.tramos.isNotEmpty()) BotonCentro(Ico.TramoSiguiente, "Tramo silenciado siguiente", chico, 20) { tocar(); e.tramoSiguiente() }
            }
            // Abajo
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .padding(start = if (vertical) 6.dp else 16.dp, end = if (vertical) 6.dp else 16.dp, bottom = if (vertical) 0.dp else 6.dp),
            ) {
                if (hayBarra) {
                    BarraMovil(e, vertical, tocar)
                } else if (!vertical && directo != null) {
                    Text(
                        lineaDirecto(directo, f.espectadoresAhora) + " en directo", Modifier.padding(horizontal = 4.dp),
                        style = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp), color = SobreVideo.Texto2, maxLines = 1,
                    )
                }
                Row(Modifier.fillMaxWidth().height(if (vertical) 44.dp else 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    OpcionalesAbajoIzquierda(b, a, e, tocar, antesDeRecargar = true)
                    if (b.recargar) BotonVideo(Ico.Recargar, "Volver a cargar") { tocar(); e.volverACargar() }
                    OpcionalesAbajoIzquierda(b, a, e, tocar, antesDeRecargar = false)
                    Spacer(Modifier.weight(1f))
                    OpcionalesAbajoDerecha(b, a, e, tocar)
                    if (!vertical && conChat && b.chat) {
                        BotonVideo(Ico.Chat, if (chatAbierto) "Ocultar el chat" else "Ver el chat", activo = chatAbierto) { alternarChat() }
                    }
                    if (b.pantallaCompleta) BotonVideo(
                        if (vertical) Ico.PantallaCompleta else Ico.SalirPantallaCompleta,
                        if (vertical) "Pantalla completa" else "Salir de pantalla completa",
                    ) { tocar(); f.girar() }
                }
            }
        }
    }
}

/** La línea del tiempo: el reloj (tumbado, con la leyenda a la derecha) y la barra con los tramos, que se toca o arrastra. */
@Composable
private fun BarraMovil(e: EstadoReproductor, vertical: Boolean, tocar: () -> Unit) {
    // Mientras se arrastra, la barra y el reloj enseñan el destino; al soltar, se salta.
    var arrastre by remember { mutableStateOf<Float?>(null) }
    val dur = e.duracion.coerceAtLeast(1)
    val pos = arrastre?.let { (it * dur).toLong() } ?: e.posicion
    val letra = if (vertical) 13.sp else 15.sp
    Row(
        Modifier.fillMaxWidth().padding(horizontal = if (vertical) 6.dp else 4.dp),
        verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Con una sombra suave para leerse sobre las partes claras del vídeo (el velo de la lámina deja ahí el 68 % de la luz).
        val estilo = TextStyle(
            fontFamily = Inter, fontSize = letra, lineHeight = if (vertical) 16.sp else 20.sp, fontFeatureSettings = "tnum",
            shadow = Shadow(Color(0xCC000000), blurRadius = 6f),
        )
        Text(reloj(pos / 1000), style = estilo, color = SobreVideo.Texto)
        Text("/ ${reloj(dur / 1000)}", style = estilo, color = SobreVideo.Texto2)
        if (!vertical && e.tramosBarra.isNotEmpty()) {
            Spacer(Modifier.weight(1f))
            Leyenda(e.tramosBarra, e.grabacionApartada, SobreVideo.Morado, SobreVideo.Rojo, SobreVideo.Texto2, Arrangement.spacedBy(14.dp))
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(22.dp)
            .semantics { contentDescription = "Barra de tiempo: toca para ir a ese punto" }
            .pointerInput(dur) {
                detectTapGestures { o -> tocar(); e.irA(((o.x / size.width).coerceIn(0f, 1f) * dur).toLong()) }
            }
            .pointerInput(dur) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> tocar(); arrastre = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { arrastre?.let { e.irA((it * dur).toLong()) }; arrastre = null },
                    onDragCancel = { arrastre = null },
                ) { cambio, _ -> tocar(); arrastre = (cambio.position.x / size.width).coerceIn(0f, 1f) }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val frac = (pos.toFloat() / dur).coerceIn(0f, 1f)
            val alto = 4.dp.toPx()
            val yb = 9.dp.toPx()
            val radio = CornerRadius(alto / 2)
            drawRoundRect(SobreVideo.Pista, Offset(0f, yb), Size(size.width, alto), radio)
            drawRoundRect(SobreVideo.Texto, Offset(0f, yb), Size(size.width * frac, alto), radio)
            // Los tramos silenciados: morados si la grabación los recupera, rojos si no (`CaraReproductor.tramos`).
            for (t in e.tramosBarra) {
                val x0 = (t.inicio * 1000 / dur).toFloat().coerceIn(0f, 1f) * size.width
                val x1 = (t.fin * 1000 / dur).toFloat().coerceIn(0f, 1f) * size.width
                drawRect(if (t.recuperado) SobreVideo.Morado else SobreVideo.Rojo, Offset(x0, yb), Size((x1 - x0).coerceAtLeast(3.dp.toPx()), alto))
            }
            drawCircle(SobreVideo.Texto, 7.dp.toPx(), Offset(size.width * frac, 11.dp.toPx()))
        }
    }
}

/** De pie, debajo del vídeo: título, canal, la insignia y la leyenda de los tramos (o «En directo»). */
@Composable
private fun Info(e: EstadoReproductor, espectadores: Int?, abrirOpciones: () -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val paleta = LocalPaleta.current
    val directo = (e.medio as? Medio.EnVivo)?.directo
    val insignia = CaraReproductor.insignia(e.hayGrabacion, e.servidorEnUso, e.tramosBarra)
    Column(modifier.background(c.background)) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)) {
            Text(e.titulo, style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 16.sp, lineHeight = 22.sp), color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (e.subtitulo.isNotBlank()) Text(e.subtitulo, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (insignia != null || directo != null || e.tramosBarra.isNotEmpty()) {
                FlowRow(
                    Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (directo != null) {
                        Pastilla("● En directo", paleta.enDirecto, paleta.sobreDirecto)
                        Text(lineaDirecto(directo, espectadores), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    } else {
                        InsigniaMovil(e, sobreVideo = false, onClick = abrirOpciones)
                        if (e.tramosBarra.isNotEmpty()) {
                            Leyenda(e.tramosBarra, e.grabacionApartada, c.primary, paleta.enDirecto, c.onSurfaceVariant, Arrangement.spacedBy(14.dp))
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
    }
}

/**
 * La insignia: «Audio completo» con el icono de Reswitch o «Audio de Twitch» (`CaraReproductor.insignia`); tocarla abre
 * «Calidad y opciones», que también se abre siempre desde su botón (decisión 10c).
 */
@Composable
private fun InsigniaMovil(e: EstadoReproductor, sobreVideo: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    when (CaraReproductor.insignia(e.hayGrabacion, e.servidorEnUso, e.tramosBarra)) {
        CaraReproductor.Insignia.COMPLETO -> Pastilla(
            "Audio completo",
            if (sobreVideo) Color(0xFF330C6E) else c.primaryContainer,
            if (sobreVideo) Color(0xFFE3D1FF) else c.onPrimaryContainer,
            conIcono = true, descripcion = "Audio completo, de tu servidor. Cambiar", onClick = onClick,
        )
        CaraReproductor.Insignia.TWITCH -> Pastilla(
            "Audio de Twitch",
            if (sobreVideo) Color(0x2EFFFFFF) else c.surfaceContainerHighest,
            if (sobreVideo) SobreVideo.Texto else c.onSurface,
            descripcion = "Audio de Twitch. Cambiar", onClick = onClick,
        )
        null -> {}
    }
}

/** Una pastilla de 32 de alto (la insignia y «En directo»); con [onClick], se cuadra un poco al pulsarla. */
@Composable
private fun Pastilla(
    texto: String, fondo: Color, color: Color, conIcono: Boolean = false, descripcion: String? = null, onClick: (() -> Unit)? = null,
) {
    val fuente = remember { MutableInteractionSource() }
    val pulsada by fuente.collectIsPressedAsState()
    val radio by animateDpAsState(if (pulsada) 10.dp else 16.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "insignia")
    Row(
        Modifier.height(32.dp).clip(RoundedCornerShape(radio)).background(fondo)
            .then(
                if (onClick != null) Modifier.selectable(false, interactionSource = fuente, indication = null, role = Role.Button, onClick = onClick)
                    .semantics { if (descripcion != null) contentDescription = descripcion } else Modifier
            )
            .padding(start = if (conIcono) 4.dp else 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (conIcono) IconoReswitch(24, conSombra = false)
        Text(texto, style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 14.sp, lineHeight = 20.sp), color = color, maxLines = 1)
    }
}

/** La leyenda de los colores de los tramos (`CaraReproductor.leyenda`). */
@Composable
private fun Leyenda(tramos: List<CaraReproductor.TramoBarra>, apartada: Boolean, morado: Color, rojo: Color, texto: Color, separacion: Arrangement.Horizontal) {
    val l = CaraReproductor.leyenda(tramos, apartada)
    FlowRow(horizontalArrangement = separacion, verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        l.recuperados?.let { Muestra(morado, it, texto) }
        l.sinGrabacion?.let { Muestra(rojo, it, texto) }
    }
}

@Composable
private fun Muestra(color: Color, texto: String, colorTexto: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(14.dp).height(6.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(6.dp))
        Text(texto, style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp), color = colorTexto)
    }
}

/** El avatar del canal (tumbado). */
@Composable
private fun Avatar(e: EstadoReproductor) {
    val logo = when (val m = e.medio) {
        is Medio.Vod -> m.video.canalLogo
        is Medio.EnVivo -> m.directo.canalLogo
        is Medio.Recorte -> null
    }
    Box(Modifier.padding(start = 2.dp).size(36.dp).clip(CircleShape).background(Color(0xFF26262C)), contentAlignment = Alignment.Center) {
        if (!logo.isNullOrBlank()) AsyncImage(model = logo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icono(Ico.Persona, Color(0xFF3B3B44), tam = 20)
    }
}

/** «3,1 mil personas viendo · 2:14:05» (`CaraReproductor.lineaDirecto`). */
private fun lineaDirecto(d: Directo, espectadores: Int?): String =
    CaraReproductor.lineaDirecto(espectadores ?: d.espectadores, segundosDesde(d.inicio))

/** Botón redondo de 40 (o [tam]) sobre el vídeo; al pulsarlo se cuadra un poco, como en la lámina. */
@Composable
internal fun BotonVideo(ico: Ico, etiqueta: String, tam: Int = 40, icono: Int = 22, texto: String? = null, activo: Boolean = false, onClick: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    val pulsado by fuente.collectIsPressedAsState()
    val radio by animateDpAsState(if (pulsado) 12.dp else (tam / 2).dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "boton")
    Row(
        Modifier.height(tam.dp).widthIn(min = tam.dp).clip(RoundedCornerShape(radio))
            .background(if (pulsado) Color(0x38FFFFFF) else Color.Transparent)
            .selectable(false, interactionSource = fuente, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = etiqueta }
            .padding(horizontal = if (texto != null) 10.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Icono(ico, if (activo) SobreVideo.Morado else SobreVideo.Texto, tam = icono)
        if (texto != null) Text(texto, style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 14.sp, fontFeatureSettings = "tnum"), color = SobreVideo.Texto)
    }
}

/** La velocidad, en letras («1×»), que abre «Calidad y opciones». */
@Composable
private fun BotonLetras(texto: String, etiqueta: String, onClick: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    val pulsado by fuente.collectIsPressedAsState()
    val radio by animateDpAsState(if (pulsado) 12.dp else 20.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "letras")
    Box(
        Modifier.height(40.dp).clip(RoundedCornerShape(radio)).background(if (pulsado) Color(0x38FFFFFF) else Color.Transparent)
            .selectable(false, interactionSource = fuente, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = etiqueta }.padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 14.sp, fontFeatureSettings = "tnum"), color = SobreVideo.Texto)
    }
}

/** Los botones del centro: redondos sobre un velo; el de pausa, mayor y más claro. */
@Composable
private fun BotonCentro(
    ico: Ico, etiqueta: String, tam: Int, icono: Int, numero: Int? = null, fondo: Color = Color(0x59000000), cargando: Boolean = false,
    onClick: () -> Unit,
) {
    val fuente = remember { MutableInteractionSource() }
    val pulsado by fuente.collectIsPressedAsState()
    val radio by animateDpAsState(if (pulsado) (tam / 3).dp else (tam / 2).dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "centro")
    Box(
        Modifier.size(tam.dp).clip(RoundedCornerShape(radio)).background(fondo)
            .selectable(false, interactionSource = fuente, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = etiqueta },
        contentAlignment = Alignment.Center,
    ) {
        // Cargando, el indicador ondulado de Material en lugar del icono, centrado en el botón.
        if (cargando) CircularWavyProgressIndicator(Modifier.size((tam - 16).dp), color = SobreVideo.Texto, trackColor = Color.Transparent)
        else Icono(ico, SobreVideo.Texto, tam = icono, numero = numero)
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
 * «Calidad y opciones», la hoja que sube desde abajo (decisión 10c): la calidad, el audio de tu servidor con su
 * interruptor (decisión 10d) y la velocidad. Tumbado, centrada y más estrecha.
 */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HojaOpciones(e: EstadoReproductor, vertical: Boolean, cerrar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val oscuro = TemaMovil.oscuro(androidx.compose.ui.platform.LocalContext.current)
    ModalBottomSheet(
        onDismissRequest = cerrar,
        sheetState = estado,
        sheetMaxWidth = if (vertical) Dp.Unspecified else 560.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = c.surfaceContainerLow,
        contentColor = c.onSurface,
        scrimColor = if (oscuro) Color(0x99000000) else Color(0x660E0E10),
        // Encima del vídeo, los iconos de la barra de arriba, claros en los dos temas; los de abajo, los del tema.
        properties = ModalBottomSheetProperties(false, !oscuro, SecureFlagPolicy.Inherit, true, true),
        dragHandle = { Box(Modifier.padding(top = 16.dp, bottom = 8.dp).size(32.dp, 4.dp).background(c.outline, RoundedCornerShape(2.dp))) },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text("Calidad y opciones", Modifier.padding(horizontal = 24.dp, vertical = 4.dp), style = Reswitch.tituloPequeno, color = c.onSurface)
            Apartado("Calidad")
            OpcionRadio("Automática", e.calidadFija == null) { e.elegirCalidad(null); cerrar() }
            e.calidades.distinctBy { it.nombre }.forEach { q ->
                OpcionRadio(q.nombre, e.calidadFija?.nombre == q.nombre) { e.elegirCalidad(q); cerrar() }
            }
            e.negadas.forEach { n ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Radio(false, apagado = true)
                    Column(Modifier.weight(1f)) {
                        Text("${n.nombre} · no disponible", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
                        Text(n.motivo.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                }
            }
            if (e.hayGrabacion && e.hayServidor) {
                Apartado("Audio")
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp)
                        .toggleable(e.usarServidor, role = Role.Switch) { e.elegirAudio(it) }
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Audio de tu servidor", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        Text(CaraReproductor.detalleAudio(e.usarServidor, e.tramosBarra), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                    Switch(
                        checked = e.usarServidor, onCheckedChange = null,
                        thumbContent = if (e.usarServidor) ({ Icon(tic(), null, Modifier.size(SwitchDefaults.IconSize)) }) else null,
                    )
                }
            }
            if (!e.enVivo) {
                Apartado("Velocidad")
                FlowRowVelocidades(e, cerrar)
            }
        }
    }
}

/** El tic del interruptor encendido. */
@Composable
private fun tic(): androidx.compose.ui.graphics.vector.ImageVector = remember {
    androidx.compose.ui.graphics.vector.ImageVector.Builder("tic", 24.dp, 24.dp, 24f, 24f).addPath(
        androidx.compose.ui.graphics.vector.PathParser().parsePathString("M5 12.5l4.5 4.5L19 7.5").toNodes(),
        stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 3f,
        strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round, strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
    ).build()
}

@Composable
private fun FlowRowVelocidades(e: EstadoReproductor, cerrar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    FlowRow(Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        e.ajustes.velocidades.forEach { v ->
            val elegida = abs(v - e.velocidad) < 0.001f
            val fuente = remember { MutableInteractionSource() }
            val pulsado by fuente.collectIsPressedAsState()
            val radio by animateDpAsState(if (pulsado) 10.dp else 18.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "chip")
            Box(
                Modifier.height(36.dp).clip(RoundedCornerShape(radio))
                    .then(if (elegida) Modifier.background(c.primaryContainer) else Modifier.border(1.dp, c.outline, RoundedCornerShape(radio)))
                    .selectable(elegida, interactionSource = fuente, indication = null, role = Role.Button) { e.elegirVelocidad(v); cerrar() }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    AjustesReproductor.nombreVelocidad(v),
                    style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 14.sp, fontFeatureSettings = "tnum"),
                    color = if (elegida) c.onPrimaryContainer else c.onSurface,
                )
            }
        }
    }
}

@Composable
private fun Apartado(texto: String) {
    Text(texto, Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun OpcionRadio(texto: String, elegida: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(elegida, role = Role.RadioButton, onClick = onClick).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Radio(elegida)
        Text(texto, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** El círculo de una opción de la lista, como en la lámina: borde gris y, elegida, morado con su punto. */
@Composable
private fun Radio(elegida: Boolean, apagado: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(20.dp).graphicsLayer { alpha = if (apagado) 0.5f else 1f }
            .border(2.dp, if (elegida) c.primary else c.onSurfaceVariant, CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (elegida) Box(Modifier.size(10.dp).background(c.primary, CircleShape)) }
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
