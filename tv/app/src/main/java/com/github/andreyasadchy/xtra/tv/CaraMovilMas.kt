@file:kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.github.andreyasadchy.xtra.tv

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy

/*
 * Lo que la lámina `MovilReproductor` añade al reproductor del móvil sobre lo de `CaraMovil.kt`: la hoja «Más
 * opciones» del menú ⋮, el diálogo «Apagar a una hora» y el destello de los dos toques. Solo pinta: qué sale lo decide
 * `BotonesMovil` y lo que hace cada fila, `AccionesMovil`.
 */

/** El icono de cada fila del menú ⋮ (los de la lámina; los que vienen apagados de fábrica, con los de su botón). */
private fun icono(id: BotonesMovil.Id): Ico = when (id) {
    BotonesMovil.Id.CALIDAD -> Ico.Tuerca
    BotonesMovil.Id.VELOCIDAD -> Ico.Velocidad
    BotonesMovil.Id.ESPECTADORES -> Ico.Espectadores
    BotonesMovil.Id.CAPITULOS -> Ico.Capitulos
    BotonesMovil.Id.DESCARGAR -> Ico.Descargar
    BotonesMovil.Id.GUARDAR -> Ico.Guardar
    BotonesMovil.Id.COMPARTIR -> Ico.Compartir
    BotonesMovil.Id.BUSCAR_VIDEO -> Ico.Lupa
    BotonesMovil.Id.APAGAR -> Ico.Luna
    BotonesMovil.Id.FORMA -> Ico.FormaImagen
    BotonesMovil.Id.VOLUMEN -> Ico.Volumen
    BotonesMovil.Id.SUBTITULOS -> Ico.Subtitulos
    BotonesMovil.Id.RECARGAR -> Ico.Recargar
    BotonesMovil.Id.ESCRIBIR -> Ico.Escribir
    BotonesMovil.Id.CHAT -> Ico.Chat
    BotonesMovil.Id.EMOTES -> Ico.Emotes
    BotonesMovil.Id.SALIR_CHAT -> Ico.Salir
}

/**
 * La hoja que sube desde abajo del reproductor del móvil, la de «Calidad y opciones» y la de «Más opciones» (lámina,
 * `.hoja`): esquinas de 28 arriba, el asa, el fondo `surfaceContainerLow` y el velo del tema. De pie, a todo lo ancho y
 * hasta 660 de alto; tumbado, centrada, de 560 de ancho y hasta 380 de alto (deja ver el vídeo arriba), y sin las barras
 * de Android, como el vídeo que tapa.
 */
@Composable
fun HojaDeAbajo(vertical: Boolean, cerrar: () -> Unit, contenido: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val oscuro = TemaMovil.oscuro(LocalContext.current)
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
        // Tumbado, la ventana de la hoja tampoco enseña las barras de Android (salen al deslizar desde el borde).
        val vista = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.DisposableEffect(vertical, vista) {
            val barras = if (vertical) null else ventanaDe(vista)?.let { w -> androidx.core.view.WindowCompat.getInsetsController(w, w.decorView) }
            barras?.apply {
                systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
            // Si se pone de pie con la hoja abierta, las barras vuelven.
            onDispose { barras?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
        }
        // El alto de la lámina, con el asa (28) dentro: el contenido baja si no cabe.
        Box(Modifier.heightIn(max = (if (vertical) 660.dp else 380.dp) - 28.dp)) { contenido() }
    }
}

/** La ventana del diálogo en el que está [vista] (la de la hoja), si la hay. */
private fun ventanaDe(vista: android.view.View): android.view.Window? {
    var v: android.view.ViewParent? = vista.parent
    while (v != null) {
        if (v is androidx.compose.ui.window.DialogWindowProvider) return v.window
        v = v.parent
    }
    return null
}

/**
 * «Más opciones», la hoja del menú ⋮ (lámina, vista `mas`): las filas de 56 con su icono gris y, si lo tiene, lo que
 * dicen debajo («Quedan 25 min»). Como «Calidad y opciones»: tumbado, centrada y más estrecha.
 */
@Composable
fun HojaMas(entradas: List<BotonesMovil.Entrada>, vertical: Boolean, elegir: (BotonesMovil.Id) -> Unit, cerrar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    HojaDeAbajo(vertical, cerrar) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            entradas.forEach { m ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .selectable(false, role = Role.Button) { elegir(m.id) }
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icono(icono(m.id), c.onSurfaceVariant, tam = 22)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(m.nombre, style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W500, fontSize = 16.sp, lineHeight = 22.sp), color = c.onSurface)
                        m.detalle?.let {
                            Text(it, style = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp), color = c.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

/**
 * «Apagar a una hora» (lámina, vista `temporizador`): horas y minutos con − y +, de 5 en 5 minutos, «Bloquear la
 * pantalla al acabar» y, si ya está puesto, «Parar». [inicio]: lo que sale al abrirlo (`BotonesMovil.inicioTemporizador`).
 */
@Composable
fun DialogoTemporizador(
    inicio: Pair<Int, Int>,
    quedaMs: Long?,
    bloquear: Boolean,
    bloqueoPermitido: Boolean,
    pedirPermiso: () -> Unit,
    empezar: (horas: Int, minutos: Int, bloquear: Boolean) -> Unit,
    parar: () -> Unit,
    cerrar: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var h by remember { mutableIntStateOf(inicio.first) }
    var m by remember { mutableIntStateOf(inicio.second) }
    var bloq by remember { mutableStateOf(bloquear) }
    val activo = quedaMs != null
    Dialog(onDismissRequest = cerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.width(312.dp).clip(RoundedCornerShape(28.dp)).background(LocalPaleta.current.dialogo)
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Apagar a una hora", style = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.W700, fontSize = 24.sp, lineHeight = 32.sp), color = c.onSurface)
            Text(
                if (activo) BotonesMovil.quedan(quedaMs!!) + ". Puedes cambiar cuánto falta o pararlo." else "El vídeo se para cuando pase este tiempo.",
                style = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp), color = c.onSurfaceVariant,
            )
            // Las dos columnas caben justas en los 264 de dentro del diálogo: 40 + 44 + 40 cada una, con poco aire.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Paso("Horas", h, "Una hora menos", "Una hora más", Modifier.weight(1f), { h = (h - 1).coerceAtLeast(0) }, { h = (h + 1).coerceAtMost(23) })
                Paso("Minutos", m, "Cinco minutos menos", "Cinco minutos más", Modifier.weight(1f), { m = (m - 5).coerceAtLeast(0) }, { m = (m + 5).coerceAtMost(55) })
            }
            // Sin el permiso de Android, tocarla lo pide (como Xtra) y se cierra el diálogo.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(bloq, role = Role.Checkbox) { if (bloqueoPermitido) bloq = it else { pedirPermiso(); cerrar() } },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(20.dp).clip(RoundedCornerShape(4.dp))
                        .then(if (bloq) Modifier.background(c.primary) else Modifier.border(2.dp, c.onSurfaceVariant, RoundedCornerShape(4.dp))),
                    contentAlignment = Alignment.Center,
                ) { if (bloq) Icono(Ico.Tic, c.onPrimary, tam = 14) }
                Text("Bloquear la pantalla al acabar", style = TextStyle(fontFamily = Inter, fontSize = 15.sp, lineHeight = 20.sp), color = c.onSurface)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (activo) BotonTexto("Parar") { parar(); cerrar() }
                Box(Modifier.weight(1f))
                BotonTexto("Cancelar", cerrar)
                BotonTexto(if (activo) "Cambiar" else "Empezar") {
                    if (h > 0 || m > 0) {
                        empezar(h, m, bloq)
                        cerrar()
                    }
                }
            }
        }
    }
}

/** Una columna del temporizador: su nombre, − el número +. */
@Composable
private fun Paso(nombre: String, valor: Int, menos: String, mas: String, modifier: Modifier, bajar: () -> Unit, subir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(nombre, style = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp), color = c.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            BotonPaso(Ico.Menos, menos, bajar)
            Text(
                "$valor", Modifier.width(44.dp),
                style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W700, fontSize = 32.sp, lineHeight = 40.sp, fontFeatureSettings = "tnum", textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                color = c.onSurface,
            )
            BotonPaso(Ico.Sumar, mas, subir)
        }
    }
}

/** El − y el + de 40, sobre la pista, que se cuadran un poco al pulsarlos. */
@Composable
private fun BotonPaso(ico: Ico, etiqueta: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val fuente = remember { MutableInteractionSource() }
    val pulsado by fuente.collectIsPressedAsState()
    val radio by animateDpAsState(if (pulsado) 12.dp else 20.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "paso")
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(radio)).background(c.surfaceContainerHighest)
            .selectable(false, interactionSource = fuente, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = etiqueta },
        contentAlignment = Alignment.Center,
    ) { Icono(ico, c.onSurface, tam = 20) }
}

/** Un botón de texto de los diálogos (en el morado del tema), que se cuadra un poco al pulsarlo. */
@Composable
private fun BotonTexto(texto: String, onClick: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    val pulsado by fuente.collectIsPressedAsState()
    val radio by animateDpAsState(if (pulsado) 12.dp else 20.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "texto")
    Box(
        Modifier.height(40.dp).clip(RoundedCornerShape(radio))
            .background(if (pulsado) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent)
            .selectable(false, interactionSource = fuente, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W600, fontSize = 14.sp), color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * El destello de dos toques a un lado del vídeo (lámina, `dest`): el 36 % del ancho, con el borde de dentro redondo,
 * la flecha y los segundos que salta.
 */
@Composable
fun Destello(izquierda: Boolean, segundos: Int, color: Color, modifier: Modifier = Modifier) {
    val forma = if (izquierda) RoundedCornerShape(topEnd = 999.dp, bottomEnd = 999.dp) else RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp)
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier.align(if (izquierda) Alignment.CenterStart else Alignment.CenterEnd)
                .fillMaxWidth(0.36f).fillMaxHeight().clip(forma).background(Color(0x24FFFFFF))
                .semantics { contentDescription = (if (izquierda) "Atrás " else "Adelante ") + "$segundos s" },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            Icono(if (izquierda) Ico.Atrasar else Ico.Adelantar, color, tam = 26)
            Text("$segundos s", style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.W700, fontSize = 14.sp), color = color)
        }
    }
}

/*
 * Los botones que se eligen en «Botones del reproductor» (lámina, `botones = todos`), en su sitio de las filas de
 * `Controles` (`CaraMovil.kt`): arriba, a la izquierda de los fijos; abajo, a los dos lados de «Volver a cargar».
 */

@Composable
internal fun OpcionalesArriba(b: BotonesMovil.Botones, a: AccionesMovil, e: EstadoReproductor, tocar: () -> Unit, abrirTemporizador: () -> Unit) {
    if (b.descargar) BotonVideo(Ico.Descargar, "Descargar") { tocar(); a.hacer(BotonesMovil.Id.DESCARGAR, e) }
    if (b.seguir) {
        val sigues = a.siguiendo == true
        BotonVideo(if (sigues) Ico.CorazonLleno else Ico.Corazon, if (sigues) "Dejar de seguir al canal" else "Seguir al canal", activo = sigues) { tocar(); a.seguir() }
    }
    // Morada mientras corre (`finTemporizador` vuelve a 0 sola al pasar la hora).
    if (b.temporizador) BotonVideo(Ico.Luna, "Apagar a una hora", activo = a.finTemporizador > 0) { abrirTemporizador() }
}

/** Abajo a la izquierda: «Ir al directo» antes de «Volver a cargar» ([antesDeRecargar]); los demás, después. */
@Composable
internal fun OpcionalesAbajoIzquierda(b: BotonesMovil.Botones, a: AccionesMovil, e: EstadoReproductor, tocar: () -> Unit, antesDeRecargar: Boolean) {
    if (antesDeRecargar) {
        if (b.irAlDirecto) BotonVideo(Ico.IrAlDirecto, "Ir al directo") { tocar(); e.irAlDirecto() }
        return
    }
    if (b.capitulos) BotonVideo(Ico.Capitulos, "Capítulos") { tocar(); a.capitulosDialogo() }
    if (b.volumen) BotonVideo(Ico.Volumen, "Volumen") { tocar(); a.volumen(e) }
    if (b.igualar) BotonVideo(Ico.Igualar, if (a.igualado) "Dejar de igualar el volumen" else "Igualar el volumen", activo = a.igualado) { tocar(); a.igualar(e) }
    if (b.soloAudio) BotonVideo(Ico.SoloAudio, if (a.soloAudio) "Ver la imagen" else "Solo audio", activo = a.soloAudio) { tocar(); a.alternarSoloAudio(e) }
}

@Composable
internal fun OpcionalesAbajoDerecha(b: BotonesMovil.Botones, a: AccionesMovil, e: EstadoReproductor, tocar: () -> Unit) {
    if (b.subtitulos) BotonVideo(Ico.Subtitulos, if (e.subtitulosPuestos) "Quitar los subtítulos" else "Ver los subtítulos", activo = e.subtitulosPuestos) { tocar(); a.subtitulos(e) }
    if (b.escribir) BotonVideo(Ico.Escribir, "Escribir en el chat", activo = a.cajaDelChat) { tocar(); a.hacer(BotonesMovil.Id.ESCRIBIR, e) }
}
