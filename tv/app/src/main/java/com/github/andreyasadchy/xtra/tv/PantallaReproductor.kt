package com.github.andreyasadchy.xtra.tv

import android.graphics.Color as ColorAndroid
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlin.math.abs
import com.github.andreyasadchy.xtra.ui.chat.ChatFragment
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Cuántas hojas de miniaturas de la barra se guardan a la vez. */
private const val HOJAS_EN_MEMORIA = 4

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

    // Datos del VOD que llegan aparte: el canal (para el chat) y las miniaturas de la barra (`ChatReproductor.kt`).
    val extras = extrasVod(m.repo, vod)
    val vista = extras.vista
    // Solo la hoja del instante que se busca y la siguiente, y como mucho [HOJAS_EN_MEMORIA]: en un VOD largo son
    // decenas, y todas a la vez podían agotar la memoria de una tele modesta (R28).
    val hojas = remember { mutableStateMapOf<Int, ImageBitmap>() }
    var hojaBuscada by remember { mutableIntStateOf(-1) }
    LaunchedEffect(vista, hojaBuscada) {
        val previa = vista ?: return@LaunchedEffect
        if (hojaBuscada < 0) return@LaunchedEffect
        val cargador = SingletonImageLoader.get(context)
        for (i in listOf(hojaBuscada, hojaBuscada + 1)) {
            if (i !in previa.hojas.indices || hojas.containsKey(i)) continue
            val imagen = DatosInicio.intento {
                val r = cargador.execute(
                    ImageRequest.Builder(context).data(previa.hojas[i]).allowHardware(false)
                        .memoryCachePolicy(CachePolicy.DISABLED).build(),
                )
                (r as? SuccessResult)?.image?.toBitmap()?.asImageBitmap()
            } ?: continue
            hojas[i] = imagen
            while (hojas.size > HOJAS_EN_MEMORIA) hojas.remove(hojas.keys.maxBy { abs(it - hojaBuscada) })
        }
    }

    // El chat de un VOD lo mueve el reproductor: hay que avisarle cuando arranca, salta o cambia de velocidad.
    fun chatVod(): ChatFragment? =
        (context as? FragmentActivity)?.supportFragmentManager?.findFragmentByTag("chat_tv") as? ChatFragment
    MoverChatVod(e, activo = chat && extras.listo) { chatVod() }

    DisposableEffect(Unit) {
        m.alParar = { e.pausar() }
        m.reproductor = e
        onDispose {
            m.alParar = null
            m.reproductor = null
            e.liberar()
            // «Seguir viendo» se pone al día solo al guardarse la posición (`Modelo`) y al volver a la pantalla principal.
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
        pedirFoco(destino, veces = 20, cadaMs = 50)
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

    BackHandler(enabled = LocalPantallaActiva.current) {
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
                    scope.launch { intentarFoco(focoPausa) }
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
                    // «Audio completo» solo si la grabación recupera todos los tramos silenciados (`CaraReproductor.insignia`).
                    else CaraReproductor.insignia(e.hayGrabacion, e.servidorEnUso, e.tramosBarra)?.let {
                        InsigniaAudio(Modifier.padding(top = 6.dp), completo = it == CaraReproductor.Insignia.COMPLETO)
                    }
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
                    if (!e.enVivo) ZonaBarra(e, vista, hojas, interactiva = true, alBuscarHoja = { hojaBuscada = it }) { actividad++ }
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
                ) { ZonaBarra(e, vista, hojas, interactiva = false, alBuscarHoja = { hojaBuscada = it }) {} }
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
        if (chat && (directo != null || (vod != null && extras.listo))) {
            ChatXtra((if (directo != null) "vivo:" + directo.canalLogin else "vod:" + vod?.id), Modifier.width(330.dp).fillMaxHeight().background(Col.Panel)) {
                ChatReproductor.nuevo(e, extras.canalId)!!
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
