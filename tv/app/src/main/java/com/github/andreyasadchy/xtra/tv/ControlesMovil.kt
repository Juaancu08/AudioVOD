@file:kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.github.andreyasadchy.xtra.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Los botones del reproductor del móvil sobre el vídeo (lámina `MovilReproductor`), de pie y tumbado: arriba, centro
 * y abajo, con la barra del tiempo y sus tramos. Solo pinta; lo monta `CaraMovil`.
 */

/** Botones sobre el vídeo, de pie ([vertical]) o tumbado, como en la lámina. */
@Composable
internal fun Controles(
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
                    if (directo != null) PastillaMovil("● En directo", SobreVideo.Rojo, SobreVideo.SobreRojo)
                    else InsigniaMovil(e, sobreVideo = true) { tocar(); abrirOpciones() }
                } else Spacer(Modifier.weight(1f))
                OpcionalesArriba(b, a, e, tocar, abrirTemporizador)
                if (b.forma) BotonVideo(Ico.FormaImagen, "Forma de la imagen", onClick = cambiarForma)
                if (b.velocidad) {
                    val vel = AjustesReproductor.nombreVelocidad(e.velocidad)
                    BotonLetras(vel, "Velocidad: $vel") { tocar(); abrirOpciones() }
                }
                // Tumbado, la calidad en letras junto a la tuerca (lámina); con el chat al lado no cabe con el título, y se
                // quita (sigue en la hoja).
                if (b.calidad) BotonVideo(Ico.Tuerca, "Calidad y opciones", texto = if (!vertical && !chatAbierto) e.calidadActual.ifBlank { null } else null) { tocar(); abrirOpciones() }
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
