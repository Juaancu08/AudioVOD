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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusRestorer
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
import androidx.compose.ui.platform.LocalDensity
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
    // «Quitar el chat» (Ajustes → Chat): sin chat ni su botón.
    val conChat = e.ajustes.conChat
    var chat by remember { mutableStateOf(conChat && (directo != null || (vod != null && m.repo.chatEnVod))) }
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
    LaunchedEffect(e.terminado, e.cerrado) {
        if (e.terminado || e.cerrado) m.volver()
    }
    // Cada aviso dura lo suyo: «Sigues donde lo dejaste», 4 s; la caída del servidor, 8 s (`CaraReproductor`). Se
    // cuenta desde que el vídeo ya se ve, no mientras carga detrás de la rueda.
    LaunchedEffect(e.aviso, e.cargando) {
        val a = e.aviso ?: return@LaunchedEffect
        if (e.cargando) return@LaunchedEffect
        delay(a.ms)
        if (e.aviso === a) e.aviso = null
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
            Key.MediaPlay -> { if (abajo) e.player?.play(); return true }
            Key.MediaPause -> { if (abajo) e.player?.pause(); return true }
            Key.MediaFastForward -> { if (abajo && !e.enVivo) { e.saltar(Saltos.paso(repeticion, 30_000)); mini++ }; return true }
            Key.MediaRewind -> { if (abajo && !e.enVivo) { e.saltar(-Saltos.paso(repeticion, 30_000)); mini++ }; return true }
        }
        if (!visibles) {
            when (ev.key) {
                Key.DirectionLeft -> {
                    if (abajo) {
                        if (e.enVivo) visibles = true
                        else {
                            val paso = Saltos.paso(repeticion, e.ajustes.retrocederMs)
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
                            val paso = Saltos.paso(repeticion, e.ajustes.avanzarMs)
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
                // La pantalla solo se mantiene encendida mientras hay vídeo en marcha; en pausa puede saltar el salvapantallas,
                // salvo con «Pantalla encendida en pausa». El reproductor llega del servicio al conectarse (`EstadoReproductor`).
                update = {
                    if (it.player !== e.player) it.player = e.player
                    it.keepScreenOn = e.ajustes.pantallaEncendida(e.reproduciendo, e.cargando)
                },
                modifier = Modifier.fillMaxSize(),
            )

            androidx.compose.animation.AnimatedVisibility(
                e.cargando && e.error == null, Modifier.align(Alignment.Center),
                enter = fadeIn(tween(220, delayMillis = 250)), exit = fadeOut(tween(160)),
            ) { Rueda() }
            e.error?.let { err ->
                Column(
                    Modifier.align(Alignment.Center).background(Col.Dialogo, RoundedCornerShape(Reswitch.radioBloque))
                        .padding(horizontal = 36.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Texto(err, tam = 22, peso = 700, fuente = Grotesk, interlineado = 1.27f)
                    Texto("Pulsa OK para reintentar o Atrás para salir.", tam = 16, color = Col.Texto2)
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
                        // El degradado de la lámina: negro al 85 %, al 40 % a tres quintos y transparente abajo.
                        .background(Brush.verticalGradient(0f to Color(0xD9000000), 0.6f to Color(0x66000000), 1f to Color.Transparent))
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
                        Texto(e.titulo, tam = 24, peso = 700, fuente = Grotesk, interlineado = 1.25f, lineas = 1)
                        Texto(e.subtitulo, tam = 16, color = Col.Texto2, interlineado = 1.375f, lineas = 1)
                    }
                    if (e.enVivo) InsigniaDirecto(Modifier.padding(top = 6.dp), grande = true)
                    // «Audio completo» solo si la grabación recupera todos los tramos silenciados (`CaraReproductor.audioCompleto`).
                    else if (e.hayGrabacion && (!e.suenaServidor || CaraReproductor.audioCompleto(e.tramosBarra)))
                        InsigniaAudio(Modifier.padding(top = 6.dp), completo = e.suenaServidor)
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
                        // El de la lámina: transparente arriba, negro al 60 % a dos quintos y al 90 % abajo.
                        .background(Brush.verticalGradient(0f to Color.Transparent, 0.4f to Color(0x99000000), 1f to Color(0xE6000000)))
                        .padding(start = 56.dp, end = 56.dp, top = 70.dp, bottom = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!e.enVivo) ZonaBarra(e, vista, hojas, interactiva = true) { actividad++ }
                    else Texto(
                        directo?.let { "${cifra(it.espectadores)} personas viendo" }.orEmpty(),
                        tam = 16, color = Col.Texto2, interlineado = 1.375f, lineas = 1,
                    )
                    Spacer(Modifier.height(30.dp))
                    Box(Modifier.fillMaxWidth().height(64.dp)) {
                        Row(
                            Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            if (e.tramos.isNotEmpty()) BotonCristal(Ico.TramoAnterior, "Tramo silenciado anterior", { e.tramoAnterior() })
                            if (!e.enVivo) BotonCristal(Ico.Atrasar, "Atrás ${e.ajustes.retrocederMs / 1000} s", { e.saltar(-e.ajustes.retrocederMs) }, numero = (e.ajustes.retrocederMs / 1000).toInt())
                            BotonCristal(
                                if (e.reproduciendo) Ico.Pausa else Ico.Play, if (e.reproduciendo) "Pausa" else "Reproducir",
                                { e.alternar() }, foco = focoPausa, tam = 64,
                            )
                            if (!e.enVivo) BotonCristal(Ico.Adelantar, "Adelante ${e.ajustes.avanzarMs / 1000} s", { e.saltar(e.ajustes.avanzarMs) }, numero = (e.ajustes.avanzarMs / 1000).toInt())
                            if (e.tramos.isNotEmpty()) BotonCristal(Ico.TramoSiguiente, "Tramo silenciado siguiente", { e.tramoSiguiente() })
                        }
                        Row(
                            Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            if (conChat && (directo != null || vod != null)) {
                                BotonCristal(Ico.Chat, if (chat) "Ocultar chat" else "Mostrar chat", {
                                    chat = !chat
                                    if (vod != null) m.repo.chatEnVod = chat
                                }, activo = chat)
                            }
                            BotonCristal(Ico.Tuerca, "Calidad y opciones", { panel = true }, texto = e.calidadActual.ifBlank { null })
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
                Modifier.align(Alignment.BottomStart).padding(start = 56.dp, bottom = if (visibles) 224.dp else if (miniVisible) 100.dp else 48.dp),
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
                ChatXtra("vivo:" + directo.canalLogin, Modifier.width(330.dp).fillMaxHeight().background(Col.Panel)) {
                    ChatFragment.newInstance(directo.canalId, directo.canalLogin, directo.canalNombre, directo.id)
                }
            } else if (vod != null && extrasListos) {
                ChatXtra("vod:" + vod.id, Modifier.width(330.dp).fillMaxHeight().background(Col.Panel)) {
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
    // Como en `TeleReproductor`: aparece en 120 ms, se queda y se va a los 650, sin moverse.
    val avance = remember { Animatable(0f) }
    LaunchedEffect(d.id) {
        avance.snapTo(0f)
        avance.animateTo(1f, tween(650, easing = LinearEasing))
    }
    val v = avance.value
    Column(
        modifier.graphicsLayer {
            val t = v * 650f
            alpha = when {
                t < 120f -> t / 120f
                t > 560f -> (650f - t) / 90f
                else -> 1f
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(78.dp).background(Color(0x99000000), CircleShape), contentAlignment = Alignment.Center) {
            Icono(if (d.adelante) Ico.Adelantar else Ico.Atrasar, Col.Texto, 30)
        }
        Texto("${d.segundos} s", tam = 16, peso = 700, lineas = 1)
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

/**
 * Aviso flotante (`TeleReproductor`): uno del motor (la caída del servidor, «Sigues donde lo dejaste») o, con los
 * controles o la barra a la vista, el tramo silenciado en el que se está.
 */
@Composable
private fun AvisoTramo(e: EstadoReproductor, panel: Boolean, conControles: Boolean, modifier: Modifier) {
    val tramo = e.tramoActual()
    val delMotor = e.aviso
    androidx.compose.animation.AnimatedVisibility(
        !panel && !e.buscando && (delMotor != null || (tramo != null && conControles)),
        modifier, enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 2 }, exit = fadeOut(tween(200)),
    ) {
        Row(
            Modifier.height(44.dp)
                .background(Col.Dialogo, CircleShape)
                .border(1.dp, Col.Acento, CircleShape)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(9.dp).background(Col.Acento, CircleShape))
            if (delMotor != null) {
                Texto(delMotor.texto, tam = 16, peso = 700, lineas = 1)
            } else {
                Texto("Tramo silenciado en Twitch", tam = 16, peso = 700, lineas = 1)
                Texto(CaraReproductor.detalleTramo(e.suenaServidor, e.hayGrabacion), tam = 16, color = Col.Texto2, lineas = 1)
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
    numero: Int? = null,
) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val f = animFoco(enfocado)
    val fondo by animateColorAsState(if (enfocado) Col.Texto else if (activo) Col.AcentoFondo else Cristal, tween(140), label = "cristal")
    val tinta by animateColorAsState(if (enfocado) Col.Fondo else if (activo) Col.AcentoTexto else Col.Texto, tween(140), label = "tinta")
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
            // Como en la lámina: Pausa y Reproducir a 28, las flechas con su número a 24 y lo demás a 22.
            Crossfade(icono, animationSpec = tween(150), label = "icono") {
                Icono(it, tinta, if (tam > 56) 28 else if (numero != null) 24 else 22, numero = numero)
            }
            if (texto != null) Texto(texto, tam = 16, peso = 600, color = tinta, lineas = 1, tabular = true)
        }
        if (f > 0.01f) {
            // Su nombre, 16 por encima del botón (el crecimiento con el foco incluido).
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = (-16 - tam * 0.06f).dp).flotanteArriba()
                    .alpha(f).background(Col.Dialogo, CircleShape).padding(horizontal = 12.dp, vertical = 5.dp),
            ) { Texto(etiqueta, tam = 13, peso = 600, interlineado = 1.38f, lineas = 1) }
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // La línea del tiempo: dónde se está, cuánto dura y, a la derecha, la leyenda de los colores de los tramos. La
        // barra mínima de los saltos con los controles ocultos va sin ella.
        if (interactiva) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto(reloj(e.posicion / 1000), tam = 22, peso = 700, interlineado = 1.27f, tabular = true, lineas = 1)
            Texto("/ ${reloj(e.duracion / 1000)}", tam = 17, color = Col.Texto2, interlineado = 1.41f, tabular = true, lineas = 1)
            if (e.tramosBarra.isNotEmpty()) {
                Spacer(Modifier.weight(1f))
                val l = CaraReproductor.leyenda(e.tramosBarra)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    l.recuperados?.let { Muestra(Col.Acento, it) }
                    l.sinGrabacion?.let { Muestra(Col.RojoDirecto, it) }
                }
            }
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
                        val paso = Saltos.paso(ev.nativeKeyEvent.repeatCount, 30_000)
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
                // Los tramos silenciados: morados si la grabación los recupera, rojos si no hay grabación (`CaraReproductor`).
                for (t in e.tramosBarra) {
                    val x0 = (t.inicio * 1000 / dur).toFloat().coerceIn(0f, 1f) * size.width
                    val x1 = (t.fin * 1000 / dur).toFloat().coerceIn(0f, 1f) * size.width
                    drawRect(if (t.recuperado) Col.Acento else Col.RojoDirecto, Offset(x0, y), Size((x1 - x0).coerceAtLeast(3.dp.toPx()), alto))
                }
                // El pomo: blanco de 12; con el foco, morado de 22 con un aro blanco de 3 pegado.
                val r = (6 + 5 * f).dp.toPx()
                val centro = Offset(size.width * frac, size.height / 2)
                if (f > 0.01f) drawCircle(Col.Texto.copy(alpha = f), r + 3.dp.toPx(), centro)
                drawCircle(if (enfocado) Col.Acento else Col.Texto, r, centro)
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

/** Una línea de la leyenda: la muestra del color del tramo y lo que significa. */
@Composable
private fun Muestra(color: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(16.dp).height(6.dp).background(color, RoundedCornerShape(3.dp)))
        Texto(texto, tam = 15, color = Col.Texto2, interlineado = 1.33f, lineas = 1)
    }
}

@Composable
private fun Miniaturita(v: VistaPrevia, hojas: Map<Int, ImageBitmap>, posMs: Long, modifier: Modifier) {
    val indice = (posMs / 1000 / v.intervalo.coerceAtLeast(1)).toInt().coerceIn(0, (v.total - 1).coerceAtLeast(0))
    val porHoja = (v.columnas * v.filas).coerceAtLeast(1)
    val hoja = hojas[indice / porHoja]
    val celda = indice % porHoja
    Box(
        modifier.clip(Reswitch.formaOpcion).background(Col.Superficie).border(2.dp, Col.Texto, Reswitch.formaOpcion),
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

/** Calidad, audio y velocidad en un panel flotante sobre la tuerca (`TeleReproOpciones`). */
@kotlin.OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TarjetaOpciones(e: EstadoReproductor, foco: FocusRequester, cerrar: () -> Unit) {
    Column(
        Modifier.width(360.dp).heightIn(max = 600.dp)
            .background(Col.Dialogo, RoundedCornerShape(Reswitch.radioBloque))
            .border(1.dp, Col.Borde, RoundedCornerShape(Reswitch.radioBloque))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TituloOpciones("Calidad", arriba = 6)
        Opcion("Automática", "", e.calidadFija == null, foco) {
            e.elegirCalidad(null)
            cerrar()
        }
        // Una opción por resolución: la de más calidad de cada una.
        for (c in e.calidades.distinctBy { it.nombre }.take(7)) {
            val fija = e.calidadFija
            Opcion(c.nombre, "", fija != null && fija.nombre == c.nombre, null) {
                e.elegirCalidad(c)
                cerrar()
            }
        }
        // Calidades que existen pero no se pueden elegir, con el motivo a la vista.
        for (n in e.negadas.take(2)) {
            Column(
                Modifier.fillMaxWidth().border(1.dp, Col.Borde, Reswitch.formaOpcion).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Texto("${n.nombre} · no disponible", tam = 14, peso = 600, color = Col.Texto2, interlineado = 1.36f, lineas = 1)
                Texto(n.motivo.replaceFirstChar { it.uppercase() }, tam = 14, color = Col.Texto2, interlineado = 1.36f)
            }
        }
        if (e.hayServidor && !e.enVivo) {
            TituloOpciones("Audio")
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
            TituloOpciones("Velocidad")
            // Las que se ofrecen en Ajustes, en una sola fila como en la lámina (`TeleReproOpciones`): se ven cuatro, del
            // mismo ancho que allí, y la fila se desplaza con el foco. Al bajar a ellas, el foco cae en la elegida, no en
            // la que pille debajo, y la fila empieza enseñándola.
            val velocidades = e.ajustes.velocidades
            val focos = remember { velocidades.map { FocusRequester() } }
            val elegida = velocidades.indexOf(e.velocidad).takeIf { it >= 0 } ?: velocidades.indexOf(1f).coerceAtLeast(0)
            val desplazamiento = rememberScrollState()
            val ancho = with(LocalDensity.current) { (ANCHO_VELOCIDAD + ENTRE_VELOCIDADES).dp.roundToPx() }
            LaunchedEffect(Unit) { desplazamiento.scrollTo((elegida - 1).coerceAtLeast(0) * ancho) }
            // Al moverse, cada velocidad queda entera sin desplazar la fila si ya se ve (`MargenFila`).
            val respiro = with(LocalDensity.current) { RESPIRO_VELOCIDADES.dp.toPx() }
            CompositionLocalProvider(LocalBringIntoViewSpec provides remember(respiro) { MargenFila(respiro) }) {
            Row(
                Modifier.fillMaxWidth().focusRestorer(focos[elegida]).focusGroup().horizontalScroll(desplazamiento)
                    .padding(horizontal = RESPIRO_VELOCIDADES.dp),
                horizontalArrangement = Arrangement.spacedBy(ENTRE_VELOCIDADES.dp),
            ) {
                for ((i, v) in velocidades.withIndex()) {
                    Velocidad(AjustesReproductor.nombreVelocidad(v), e.velocidad == v, Modifier.width(ANCHO_VELOCIDAD.dp).focusRequester(focos[i])) {
                        e.elegirVelocidad(v)
                        cerrar()
                    }
                }
            }
            }
        }
    }
}

/**
 * El ancho de cada velocidad: el de las cuatro de la lámina en el panel de 360 (328 por dentro, con 6 entre ellas),
 * menos el respiro de 2 a cada lado para que la que tiene el foco no se recorte al crecer.
 */
private const val ANCHO_VELOCIDAD = 76
private const val RESPIRO_VELOCIDADES = 2
private const val ENTRE_VELOCIDADES = 6

@Composable
private fun TituloOpciones(texto: String, arriba: Int = 10) {
    Texto(texto, Modifier.padding(start = 8.dp, end = 8.dp, top = arriba.dp, bottom = 2.dp), tam = 15, peso = 700,
        color = Col.Texto2, interlineado = 1.33f, lineas = 1)
}

/** Una fila del panel: su nombre, su detalle en gris y, a la derecha, el punto morado si es la elegida. */
@Composable
private fun Opcion(titulo: String, detalle: String, elegida: Boolean, foco: FocusRequester?, onClick: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val fondo by animateColorAsState(if (enfocado) Col.Texto else Color.Transparent, tween(120), label = "opción")
    val tinta by animateColorAsState(if (enfocado) Col.Fondo else Col.Texto, tween(120), label = "tinta")
    val escala = escalaInteractiva(enfocado, fuente, 1.03f)
    Row(
        Modifier.fillMaxWidth().conFoco(foco)
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .height(44.dp)
            .background(fondo, Reswitch.formaOpcion)
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Texto(titulo, tam = 16, peso = 600, color = tinta, lineas = 1)
        if (detalle.isNotEmpty()) Texto(detalle, tam = 16, color = if (enfocado) Col.Texto2Foco else Col.Texto2, lineas = 1)
        Spacer(Modifier.weight(1f))
        if (elegida) Box(Modifier.size(10.dp).background(if (enfocado) Col.Fondo else Col.Acento, CircleShape))
    }
}

/** Una velocidad: centrada; la elegida, con un aro morado por dentro (oscuro si además tiene el foco). */
@Composable
private fun Velocidad(nombre: String, elegida: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val fondo by animateColorAsState(if (enfocado) Col.Texto else Color.Transparent, tween(120), label = "velocidad")
    val escala = escalaInteractiva(enfocado, fuente, 1.03f)
    val forma = Reswitch.formaOpcion
    Box(
        modifier
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .height(44.dp)
            .background(fondo, forma)
            .then(if (elegida) Modifier.border(2.dp, if (enfocado) Col.Fondo else Col.Acento, forma) else Modifier)
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Texto(nombre, tam = 16, peso = 600, color = if (enfocado) Col.Fondo else Col.Texto, lineas = 1) }
}
