package com.github.andreyasadchy.xtra.tv

import android.graphics.Color as ColorAndroid
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.github.andreyasadchy.xtra.ui.chat.ChatFragment
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Cristal = Color(0x29FFFFFF)
private val Tarjeta = Col.Dialogo.copy(alpha = 0.95f)

/** Cuánto salta cada pulsación al moverse por el vídeo: al mantener la tecla, cada vez más. */
private fun pasoSalto(repeticion: Int, primero: Long): Long = when {
    repeticion == 0 -> primero
    repeticion <= 10 -> 10_000
    repeticion <= 30 -> 30_000
    repeticion <= 60 -> 60_000
    else -> 120_000
}

@OptIn(UnstableApi::class)
@Composable
fun PantallaReproductor(m: Modelo, p: Pantalla.Reproductor) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val e = remember { EstadoReproductor(context.applicationContext, m.repo, p.medio, scope) }
    val directo = (p.medio as? Medio.EnVivo)?.directo
    val vod = (p.medio as? Medio.Vod)?.video
    val logo = vod?.canalLogo ?: directo?.canalLogo

    var visibles by remember { mutableStateOf(true) }
    var panel by remember { mutableStateOf(false) }
    var chat by remember { mutableStateOf(if (directo != null) true else vod != null && m.repo.chatEnVod) }
    var actividad by remember { mutableIntStateOf(0) }
    var mini by remember { mutableIntStateOf(0) }
    var miniVisible by remember { mutableStateOf(false) }
    var destello by remember { mutableStateOf<Salto?>(null) }
    val focoRaiz = remember { FocusRequester() }
    val focoPausa = remember { FocusRequester() }
    val focoPanel = remember { FocusRequester() }

    // Datos del VOD que llegan aparte: el canal (para el chat) y las miniaturas de la barra.
    var canalId by remember { mutableStateOf(vod?.canalId) }
    var extrasListos by remember { mutableStateOf(vod == null) }
    var vista by remember { mutableStateOf<VistaPrevia?>(null) }
    val hojas = remember { mutableStateMapOf<Int, ImageBitmap>() }
    LaunchedEffect(vod?.id) {
        if (vod == null) return@LaunchedEffect
        val (canal, previa) = try {
            m.repo.extrasVideo(vod.id)
        } catch (ex: Exception) {
            null to null
        }
        if (canalId == null) canalId = canal
        extrasListos = true
        vista = previa
        if (previa != null) {
            val cargador = SingletonImageLoader.get(context)
            previa.hojas.forEachIndexed { i, url ->
                try {
                    val r = cargador.execute(ImageRequest.Builder(context).data(url).allowHardware(false).build())
                    (r as? SuccessResult)?.image?.toBitmap()?.let { hojas[i] = it.asImageBitmap() }
                } catch (ex: Exception) {
                }
            }
        }
    }

    // El chat de un VOD lo mueve el reproductor: hay que avisarle cuando arranca, salta o cambia de velocidad.
    fun chatVod(): ChatFragment? =
        (context as? FragmentActivity)?.supportFragmentManager?.findFragmentByTag("chat_tv") as? ChatFragment
    LaunchedEffect(chat, extrasListos) {
        if (vod != null && chat && extrasListos) {
            // El fragmento tarda un poco en estar listo; la orden de arrancar solo tiene efecto la primera vez que le llega.
            while (true) {
                delay(1200)
                if (!e.cargando) chatVod()?.startReplayChatLoad()
            }
        }
    }

    DisposableEffect(Unit) {
        m.alParar = { e.pausar() }
        m.reproductor = e
        e.alSaltar = { pos -> if (vod != null) chatVod()?.updatePosition(pos) }
        e.alCambiarVelocidad = { v -> if (vod != null) chatVod()?.updateSpeed(v) }
        onDispose {
            m.alParar = null
            m.reproductor = null
            e.liberar()
            m.recargarRecientes()
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            e.tic()
            delay(250)
        }
    }
    // Los controles se esconden solos a los cinco segundos sin tocar el mando.
    LaunchedEffect(actividad, visibles, panel, e.reproduciendo) {
        if (visibles && !panel && e.reproduciendo) {
            delay(5000)
            visibles = false
        }
    }
    // El foco, siempre en algo visible: al abrir y al enseñar los controles, en Pausa (Móvil nuevo 15: antes, al abrir,
    // no se veía en ningún botón hasta pulsar OK). Se reintenta mientras la pantalla aún llega y los controles aparecen.
    LaunchedEffect(visibles, panel) {
        val destino = when {
            panel -> focoPanel
            visibles -> focoPausa
            else -> focoRaiz
        }
        repeat(20) {
            delay(50)
            val hecho = try {
                destino.requestFocus()
            } catch (ex: IllegalStateException) {
                false
            }
            if (hecho) return@LaunchedEffect
        }
    }
    LaunchedEffect(mini) {
        if (mini > 0) {
            miniVisible = true
            delay(2500)
            miniVisible = false
        }
    }
    LaunchedEffect(e.terminado) {
        if (e.terminado) m.volver()
    }
    LaunchedEffect(e.aviso) {
        if (e.aviso != null) {
            delay(8000)
            e.aviso = null
        }
    }

    BackHandler {
        when {
            panel -> panel = false
            visibles && e.reproduciendo -> visibles = false
            else -> m.volver()
        }
    }

    fun tecla(ev: KeyEvent): Boolean {
        val abajo = ev.type == KeyEventType.KeyDown
        val repeticion = ev.nativeKeyEvent.repeatCount
        when (ev.key) {
            Key.MediaPlayPause -> { if (abajo && repeticion == 0) e.alternar(); return true }
            Key.MediaPlay -> { if (abajo) e.player.play(); return true }
            Key.MediaPause -> { if (abajo) e.player.pause(); return true }
            Key.MediaFastForward -> { if (abajo && !e.enVivo) { e.saltar(pasoSalto(repeticion, 30_000)); mini++ }; return true }
            Key.MediaRewind -> { if (abajo && !e.enVivo) { e.saltar(-pasoSalto(repeticion, 30_000)); mini++ }; return true }
        }
        if (!visibles) {
            when (ev.key) {
                Key.DirectionLeft -> {
                    if (abajo) {
                        if (e.enVivo) visibles = true
                        else {
                            val paso = pasoSalto(repeticion, 10_000)
                            e.saltar(-paso); mini++
                            destello = Salto(mini, false, (paso / 1000).toInt())
                        }
                    }
                    return true
                }
                Key.DirectionRight -> {
                    if (abajo) {
                        if (e.enVivo) visibles = true
                        else {
                            val paso = pasoSalto(repeticion, 10_000)
                            e.saltar(paso); mini++
                            destello = Salto(mini, true, (paso / 1000).toInt())
                        }
                    }
                    return true
                }
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    if (!abajo) {
                        e.alternar()
                        visibles = true
                    }
                    return true
                }
                Key.DirectionUp, Key.DirectionDown -> { if (abajo) visibles = true; return true }
            }
            return false
        }
        if (abajo) actividad++
        return false
    }

    Row(
        Modifier.fillMaxSize().background(Color.Black)
            .focusRequester(focoRaiz)
            // Al acabar de llegar desde la pantalla anterior, Android quita el foco a Pausa y se lo da al fondo (medido el
            // 2026-12-09: Pausa lo tenía 2 ms). Con los controles a la vista, el fondo se lo devuelve a Pausa.
            .onFocusChanged { estado ->
                if (estado.isFocused && visibles && !panel) {
                    scope.launch {
                        try {
                            focoPausa.requestFocus()
                        } catch (ex: IllegalStateException) {
                        }
                    }
                }
            }
            .onPreviewKeyEvent { tecla(it) }
            .focusable()
    ) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        isFocusable = false
                        isFocusableInTouchMode = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        setShutterBackgroundColor(ColorAndroid.BLACK)
                        player = e.player
                    }
                },
                // La pantalla solo se mantiene encendida mientras hay vídeo en marcha; en pausa puede saltar el salvapantallas.
                update = { it.keepScreenOn = e.reproduciendo || e.cargando },
                modifier = Modifier.fillMaxSize(),
            )

            androidx.compose.animation.AnimatedVisibility(
                e.cargando && e.error == null, Modifier.align(Alignment.Center),
                enter = fadeIn(tween(220, delayMillis = 250)), exit = fadeOut(tween(160)),
            ) { Rueda() }
            e.error?.let { err ->
                Column(
                    Modifier.align(Alignment.Center).background(Tarjeta, RoundedCornerShape(18.dp)).padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Texto(err, tam = 20, peso = 700, fuente = Grotesk)
                    Texto("Pulsa OK para reintentar o Atrás para salir.", tam = 15, color = Col.Texto2)
                }
            }

            val mostrar = visibles && !panel

            // Arriba: degradado, avatar del canal, título y estado del audio
            androidx.compose.animation.AnimatedVisibility(
                visibles, Modifier.align(Alignment.TopStart),
                enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { -it / 3 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { -it / 3 },
            ) {
                Row(
                    Modifier.fillMaxWidth().height(170.dp)
                        .background(Brush.verticalGradient(listOf(Color(0xD9000000), Color(0x66000000), Color.Transparent)))
                        .padding(start = 56.dp, end = 56.dp, top = 30.dp),
                    verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (!logo.isNullOrBlank()) {
                        AsyncImage(
                            model = logo, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(Col.Superficie),
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Texto(e.titulo, tam = 22, peso = 700, fuente = Grotesk, lineas = 1)
                        Texto(e.subtitulo, tam = 15, color = Col.Texto2, lineas = 1)
                    }
                    if (e.enVivo) InsigniaDirecto(Modifier.padding(top = 6.dp))
                    else if (e.hayGrabacion) InsigniaAudio(if (e.suenaServidor) "Audio completo" else "Audio de Twitch", conIcono = e.suenaServidor)
                }
            }

            // Abajo: degradado, tiempo, barra fina y botones redondos
            androidx.compose.animation.AnimatedVisibility(
                mostrar, Modifier.align(Alignment.BottomStart),
                enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 3 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 3 },
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000), Color(0xE6000000))))
                        .padding(start = 56.dp, end = 56.dp, top = 70.dp, bottom = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!e.enVivo) ZonaBarra(e, vista, hojas, interactiva = true) { actividad++ }
                    else Texto(
                        directo?.let { "${cifra(it.espectadores)} personas viendo" }.orEmpty(),
                        tam = 15, color = Col.Texto2, lineas = 1,
                    )
                    Spacer(Modifier.height(30.dp))
                    Box(Modifier.fillMaxWidth().height(64.dp)) {
                        Row(
                            Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (e.tramos.isNotEmpty()) BotonCristal(Ico.TramoAnterior, "Tramo silenciado anterior", { e.tramoAnterior() })
                            if (!e.enVivo) BotonCristal(Ico.Atrasar, "Atrás 10 s", { e.saltar(-10_000) })
                            BotonCristal(
                                if (e.reproduciendo) Ico.Pausa else Ico.Play, if (e.reproduciendo) "Pausa" else "Reproducir",
                                { e.alternar() }, foco = focoPausa, tam = 64,
                            )
                            if (!e.enVivo) BotonCristal(Ico.Adelantar, "Adelante 10 s", { e.saltar(10_000) })
                            if (e.tramos.isNotEmpty()) BotonCristal(Ico.TramoSiguiente, "Tramo silenciado siguiente", { e.tramoSiguiente() })
                        }
                        Row(
                            Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (directo != null || vod != null) {
                                BotonCristal(Ico.Chat, if (chat) "Ocultar chat" else "Mostrar chat", {
                                    chat = !chat
                                    if (vod != null) m.repo.chatEnVod = chat
                                }, activo = chat)
                            }
                            BotonCristal(Ico.Tuerca, "Calidad y opciones", { panel = true }, texto = e.calidadActual.ifBlank { null })
                        }
                        if (e.tramos.isNotEmpty()) {
                            Row(
                                Modifier.align(Alignment.CenterStart),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(Modifier.width(14.dp).height(6.dp).background(Col.Acento, RoundedCornerShape(3.dp)))
                                Texto("${e.tramos.size} tramos silenciados", tam = 14, color = Col.Texto2, lineas = 1)
                            }
                        }
                    }
                }
            }

            // Barra mínima al saltar con los controles ocultos
            androidx.compose.animation.AnimatedVisibility(
                miniVisible && !visibles && !e.enVivo, Modifier.align(Alignment.BottomStart),
                enter = fadeIn(tween(140)), exit = fadeOut(tween(240)),
            ) {
                Box(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                        .padding(start = 56.dp, end = 56.dp, top = 60.dp, bottom = 30.dp),
                ) { ZonaBarra(e, vista, hojas, interactiva = false) {} }
            }

            // Aviso de tramo silenciado y avisos de conexión
            AvisoTramo(
                e, panel, visibles || miniVisible,
                Modifier.align(Alignment.BottomStart).padding(start = 56.dp, bottom = if (visibles) 204.dp else if (miniVisible) 96.dp else 48.dp),
            )

            // Destello al saltar con los controles ocultos
            destello?.let { d -> Destello(d, Modifier.align(if (d.adelante) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 150.dp)) }

            // Opciones: tarjeta flotante sobre la tuerca
            androidx.compose.animation.AnimatedVisibility(
                panel, Modifier.align(Alignment.BottomEnd).padding(end = 56.dp, bottom = 40.dp),
                enter = fadeIn(tween(160)) + scaleIn(tween(200), initialScale = 0.92f),
                exit = fadeOut(tween(140)) + scaleOut(tween(160), targetScale = 0.92f),
            ) { TarjetaOpciones(e, focoPanel) { panel = false } }
        }

        // Chat: el de Xtra, tal cual, con sus emotes. En los VOD va sincronizado con el vídeo.
        if (chat) {
            if (directo != null) {
                ChatXtra("vivo:" + directo.canalLogin, Modifier.width(330.dp).fillMaxHeight()) {
                    ChatFragment.newInstance(directo.canalId, directo.canalLogin, directo.canalNombre, directo.id)
                }
            } else if (vod != null && extrasListos) {
                ChatXtra("vod:" + vod.id, Modifier.width(330.dp).fillMaxHeight()) {
                    // El último número es un desfase fijo (para vídeos recortados), no la posición: siempre cero.
                    ChatFragment.newInstance(canalId, vod.canalLogin, vod.id, vod.creado, 0)
                }
            }
        }
    }
}

/** Un salto hecho con los controles ocultos: hacia dónde y de cuántos segundos. */
private class Salto(val id: Int, val adelante: Boolean, val segundos: Int)

/** Círculo con el icono del salto que aparece un instante en el lado hacia el que se salta. */
@Composable
private fun Destello(d: Salto, modifier: Modifier) {
    val avance = remember { Animatable(0f) }
    LaunchedEffect(d.id) {
        avance.snapTo(0f)
        avance.animateTo(1f, tween(620))
    }
    val v = avance.value
    Column(
        modifier.graphicsLayer {
            alpha = if (v < 0.6f) 1f else (1f - v) / 0.4f
            val escala = 0.85f + 0.2f * v
            scaleX = escala; scaleY = escala
            translationX = (if (d.adelante) 1 else -1) * 14.dp.toPx() * v
        },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(78.dp).background(Color(0x99000000), CircleShape), contentAlignment = Alignment.Center) {
            Icono(if (d.adelante) Ico.Adelantar else Ico.Atrasar, Col.Texto, 30)
        }
        Texto("${d.segundos} s", tam = 15, peso = 700, lineas = 1)
    }
}

/** Rueda de carga. */
@Composable
private fun Rueda() {
    val giro by rememberInfiniteTransition(label = "rueda").animateFloat(
        0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "giro",
    )
    Canvas(Modifier.size(54.dp)) {
        val grosor = 5.dp.toPx()
        drawArc(Color(0x40FFFFFF), 0f, 360f, false, Offset(grosor, grosor), Size(size.width - grosor * 2, size.height - grosor * 2), style = Stroke(grosor))
        drawArc(
            Col.Texto, giro, 96f, false, Offset(grosor, grosor), Size(size.width - grosor * 2, size.height - grosor * 2),
            style = Stroke(grosor, cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
    }
}

/** Aviso flotante: tramo silenciado en curso o un problema de conexión. */
@Composable
private fun AvisoTramo(e: EstadoReproductor, panel: Boolean, conControles: Boolean, modifier: Modifier) {
    val tramo = e.tramoActual()
    val textoAviso = e.aviso
    androidx.compose.animation.AnimatedVisibility(
        !panel && !e.buscando && (textoAviso != null || (tramo != null && conControles)),
        modifier, enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 2 }, exit = fadeOut(tween(200)),
    ) {
        Row(
            Modifier.background(Col.Dialogo.copy(alpha = 0.95f), CircleShape)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(9.dp).background(Col.Acento, CircleShape))
            if (textoAviso != null) {
                Texto(textoAviso, tam = 15, peso = 600, lineas = 1)
            } else {
                Texto("Tramo silenciado en Twitch", tam = 15, peso = 700, lineas = 1)
                Texto(
                    if (e.suenaServidor) "Suena desde tu servidor" else if (e.hayGrabacion) "Estás oyendo el audio de Twitch" else "No hay grabación de este directo",
                    tam = 15, color = Col.Texto2, lineas = 1,
                )
            }
        }
    }
}

/**
 * Incrusta el chat original de Xtra (un fragmento) en la pantalla de tele. Solo se lee: el foco del mando no entra.
 */
@Composable
private fun ChatXtra(clave: String, modifier: Modifier, crear: () -> ChatFragment) {
    val actividad = LocalContext.current as? FragmentActivity ?: return
    val idContenedor = remember { View.generateViewId() }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            FragmentContainerView(ctx).apply {
                id = idContenedor
                isFocusable = false
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            }
        },
    )
    DisposableEffect(clave) {
        val fm = actividad.supportFragmentManager
        val etiqueta = "chat_tv"
        val principal = Handler(Looper.getMainLooper())
        principal.post {
            if (!fm.isStateSaved && !fm.isDestroyed && actividad.findViewById<View>(idContenedor) != null) {
                fm.beginTransaction().replace(idContenedor, crear(), etiqueta).commitAllowingStateLoss()
            }
        }
        onDispose {
            principal.removeCallbacksAndMessages(null)
            if (!fm.isDestroyed) {
                fm.findFragmentByTag(etiqueta)?.let { fm.beginTransaction().remove(it).commitAllowingStateLoss() }
            }
        }
    }
}

/** Botón redondo translúcido del reproductor. Con el foco se vuelve claro con anillo, crece y enseña su nombre encima. */
@Composable
private fun BotonCristal(
    icono: Ico,
    etiqueta: String,
    onClick: () -> Unit,
    foco: FocusRequester? = null,
    tam: Int = 52,
    texto: String? = null,
    activo: Boolean = false,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    val fondo by animateColorAsState(if (enfocado) Col.Texto else if (activo) Col.Acento.copy(alpha = 0.4f) else Cristal, tween(140), label = "cristal")
    val tinta by animateColorAsState(if (enfocado) Col.Fondo else Col.Texto, tween(140), label = "tinta")
    val escala = escalaInteractiva(enfocado, fuente, 1.12f)
    Box(Modifier.conFoco(foco), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .graphicsLayer { scaleX = escala; scaleY = escala }
                .height(tam.dp)
                .then(if (texto == null) Modifier.width(tam.dp) else Modifier)
                .anilloFoco(f, (tam / 2).dp)
                .background(fondo, CircleShape)
                .onFocusChanged { enfocado = it.isFocused }
                .clickable(interactionSource = fuente, indication = null, onClick = onClick)
                .padding(horizontal = if (texto == null) 0.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        ) {
            Crossfade(icono, animationSpec = tween(150), label = "icono") { Icono(it, tinta, if (tam > 56) 26 else 22) }
            if (texto != null) Texto(texto, tam = 15, peso = 600, color = tinta, lineas = 1, tabular = true)
        }
        if (f > 0.01f) {
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = (-12).dp).flotanteArriba()
                    .alpha(f).background(Tarjeta, CircleShape).padding(horizontal = 12.dp, vertical = 5.dp),
            ) { Texto(etiqueta, tam = 13, peso = 600, lineas = 1) }
        }
    }
}

/** Tiempo, barra fina con los tramos silenciados y, al moverse por ella, la miniatura de ese instante. */
@Composable
private fun ZonaBarra(
    e: EstadoReproductor, vista: VistaPrevia?, hojas: Map<Int, ImageBitmap>, interactiva: Boolean, alTocar: () -> Unit,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto(reloj(e.posicion / 1000), tam = 20, peso = 700, tabular = true, lineas = 1)
            Texto("/ ${reloj(e.duracion / 1000)}", Modifier.padding(bottom = 1.dp), tam = 16, color = Col.Texto2, tabular = true, lineas = 1)
        }
        // Altura fija: la miniatura flota por encima sin empujar la barra.
        BoxWithConstraints(Modifier.fillMaxWidth().height(22.dp)) {
            val dur = e.duracion.coerceAtLeast(1).toFloat()
            val frac by animateFloatAsState(
                (e.posicion / dur).coerceIn(0f, 1f),
                if (e.buscando) tween(90) else tween(260, easing = LinearEasing), label = "barra",
            )
            val base = if (interactiva) {
                Modifier.fillMaxWidth()
                    .onKeyEvent { ev ->
                        if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                        // Una pulsación salta 30 s; manteniendo la tecla, el salto crece hasta ir por minutos.
                        val paso = pasoSalto(ev.nativeKeyEvent.repeatCount, 30_000)
                        when (ev.key) {
                            Key.DirectionLeft -> { e.saltar(-paso); alTocar(); true }
                            Key.DirectionRight -> { e.saltar(paso); alTocar(); true }
                            else -> false
                        }
                    }
                    .onFocusChanged { enfocado = it.isFocused }
                    .focusable(interactionSource = fuente)
            } else Modifier.fillMaxWidth()
            Canvas(base.height(22.dp)) {
                val alto = (4 + 5 * f).dp.toPx()
                val y = (size.height - alto) / 2
                val radio = CornerRadius(alto / 2)
                drawRoundRect(Color(0x59FFFFFF), Offset(0f, y), Size(size.width, alto), radio)
                drawRoundRect(Col.Texto, Offset(0f, y), Size(size.width * frac, alto), radio)
                for (t in e.tramos) {
                    val x0 = (t.inicio * 1000 / dur).toFloat().coerceIn(0f, 1f) * size.width
                    val x1 = (t.fin * 1000 / dur).toFloat().coerceIn(0f, 1f) * size.width
                    drawRect(Col.Acento, Offset(x0, y), Size((x1 - x0).coerceAtLeast(2.dp.toPx()), alto))
                }
                val r = (6 + 5 * f).dp.toPx()
                val centro = Offset(size.width * frac, size.height / 2)
                drawCircle(if (enfocado) Col.Acento else Col.Texto, r, centro)
                if (f > 0.01f) drawCircle(Col.Texto.copy(alpha = f), r + 3.dp.toPx(), centro, style = Stroke(2.dp.toPx()))
            }
            // Miniatura del instante al que se va, mientras se busca
            if (vista != null && e.buscando) {
                val ancho = 232.dp
                val x = (maxWidth * frac - ancho / 2).coerceIn(0.dp, (maxWidth - ancho).coerceAtLeast(0.dp))
                Miniaturita(vista, hojas, e.posicion, Modifier.offset(x = x, y = (-124).dp).width(ancho).requiredHeight(131.dp))
            }
        }
    }
}

@Composable
private fun Miniaturita(v: VistaPrevia, hojas: Map<Int, ImageBitmap>, posMs: Long, modifier: Modifier) {
    val indice = (posMs / 1000 / v.intervalo.coerceAtLeast(1)).toInt().coerceIn(0, (v.total - 1).coerceAtLeast(0))
    val porHoja = (v.columnas * v.filas).coerceAtLeast(1)
    val hoja = hojas[indice / porHoja]
    val celda = indice % porHoja
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(Col.Superficie).border(2.dp, Col.Texto, RoundedCornerShape(12.dp)),
    ) {
        if (hoja != null) {
            Canvas(Modifier.fillMaxSize()) {
                drawImage(
                    hoja,
                    srcOffset = IntOffset((celda % v.columnas) * v.ancho, (celda / v.columnas) * v.alto),
                    srcSize = IntSize(v.ancho, v.alto),
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                )
            }
        }
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp).background(Color(0xCC000000), CircleShape)
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) { Texto(reloj(posMs / 1000), tam = 14, peso = 700, tabular = true, lineas = 1) }
    }
}

private val velocidades = listOf(1f to "1×", 1.25f to "1,25×", 1.5f to "1,5×", 2f to "2×")

/** Calidad, audio y velocidad en una tarjeta flotante sobre la tuerca. */
@Composable
private fun TarjetaOpciones(e: EstadoReproductor, foco: FocusRequester, cerrar: () -> Unit) {
    Column(
        Modifier.width(350.dp).heightIn(max = 600.dp)
            .background(Tarjeta, RoundedCornerShape(20.dp))
            .border(1.dp, Col.Borde, RoundedCornerShape(20.dp))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Texto("Calidad", Modifier.padding(start = 6.dp, bottom = 2.dp), tam = 15, peso = 700, color = Col.Texto2)
        Opcion("Automática", "", e.calidadFija == null, foco) {
            e.elegirCalidad(null)
            cerrar()
        }
        // Una opción por resolución: la de más calidad de cada una.
        for (c in e.calidades.distinctBy { it.nombre }.take(7)) {
            val fija = e.calidadFija
            Opcion(c.nombre, c.formato, fija != null && fija.nombre == c.nombre, null) {
                e.elegirCalidad(c)
                cerrar()
            }
        }
        // Calidades que existen pero no se pueden elegir, con el motivo a la vista.
        for (n in e.negadas.take(2)) {
            Column(
                Modifier.fillMaxWidth().border(1.dp, Col.Borde, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Texto("${n.nombre} · no disponible", tam = 14, peso = 600, color = Col.Texto2, lineas = 1)
                Texto(n.motivo.replaceFirstChar { it.uppercase() }, tam = 13, color = Col.Texto2, interlineado = 1.3f)
            }
        }
        if (e.hayServidor && !e.enVivo) {
            Texto("Audio", Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp), tam = 15, peso = 700, color = Col.Texto2)
            Opcion("Tu servidor", "completo", e.usarServidor, null) {
                e.elegirAudio(true)
                cerrar()
            }
            Opcion("Twitch", "con silencios", !e.usarServidor, null) {
                e.elegirAudio(false)
                cerrar()
            }
        }
        if (!e.enVivo) {
            Texto("Velocidad", Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp), tam = 15, peso = 700, color = Col.Texto2)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((v, nombre) in velocidades) {
                    Opcion(nombre, "", e.velocidad == v, null, Modifier.weight(1f), conPunto = false) {
                        e.elegirVelocidad(v)
                        cerrar()
                    }
                }
            }
        }
    }
}

@Composable
private fun Opcion(
    titulo: String, detalle: String, elegida: Boolean, foco: FocusRequester?,
    modifier: Modifier = Modifier.fillMaxWidth(), conPunto: Boolean = true, onClick: () -> Unit,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val tinta = if (enfocado) Col.Fondo else if (elegida && !conPunto) Col.AcentoTexto else Col.Texto
    val fondo by animateColorAsState(
        if (enfocado) Col.Texto else if (elegida && !conPunto) Col.AcentoFondo else Color(0x14FFFFFF), tween(110), label = "opción",
    )
    Row(
        modifier.conFoco(foco).height(42.dp)
            .background(fondo, RoundedCornerShape(12.dp))
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = onClick)
            .padding(horizontal = if (conPunto) 14.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, if (conPunto) Alignment.Start else Alignment.CenterHorizontally),
    ) {
        if (conPunto) {
            Box(Modifier.size(9.dp).background(if (elegida) (if (enfocado) Col.Fondo else Col.Acento) else Color.Transparent, CircleShape))
        }
        Texto(titulo, tam = 16, peso = 600, color = tinta, lineas = 1)
        if (conPunto) {
            Spacer(Modifier.weight(1f))
            Texto(detalle, tam = 13, color = if (enfocado) Col.Fondo else Col.Texto2, lineas = 1)
        }
    }
}
