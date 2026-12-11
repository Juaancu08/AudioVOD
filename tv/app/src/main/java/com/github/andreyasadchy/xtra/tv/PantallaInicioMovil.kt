package com.github.andreyasadchy.xtra.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

/**
 * El Inicio del móvil (lámina `MovilInicio`, decisiones de la pregunta 12): la barra de arriba con la marca, «Sin
 * conexión» si falla el servidor, la lupa y Ajustes; la portada («Seguir viendo»), o en su lugar el aviso de entrar con
 * Twitch o de que no hay grabaciones; y las filas de la tele, con Populares al final en lista. Lo que se enseña lo deciden
 * `ReglasInicio` (lo mismo que la tele) y los datos, `DatosInicio`. Solo pinta.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaInicioMovil(m: ModeloInicioMovil, acciones: AccionesInicio) {
    val d = m.datos
    val c = MaterialTheme.colorScheme
    // Lo que el reproductor guarda de por dónde vas (cada poco y al cerrarlo) llega a «Seguir viendo» sin recargar nada.
    DisposableEffect(d) { onDispose(d.repo.escucharRecientes { d.recientesDelAparato() }) }
    LaunchedEffect(d.directosPopulares.firstOrNull()?.juego) { m.cargarClips(d.directosPopulares.firstOrNull()?.juego) }

    val lista = rememberLazyListState()
    LaunchedEffect(m.arriba) { if (m.arriba > 0) lista.animateScrollToItem(0) }

    val sesion = d.usuario != null
    val portada = d.portada.takeIf { sesion }
    val aviso = ReglasInicio.aviso(sesion, portada != null, d.servidorConfigurado, d.servidorOk, d.cargando)
    AlPrincipio(lista, listOf(portada?.video?.id, aviso, d.elementos.isEmpty(), d.directosSeguidos.isEmpty(), d.videosSeguidos.isEmpty()))

    Column(Modifier.fillMaxSize().background(c.background)) {
        BarraArriba(ReglasInicio.sinConexion(sesion, d.servidorConfigurado, d.servidorOk), acciones)
        PullToRefreshBox(isRefreshing = m.recargando, onRefresh = { m.recargar() }, modifier = Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), state = lista, contentPadding = PaddingValues(bottom = 24.dp)) {
                when {
                    portada != null -> item(key = "portada") { Portada(m, portada, acciones) }
                    aviso == ReglasInicio.Aviso.ENTRAR -> item(key = "entrar") {
                        Aviso(
                            "Entra con tu cuenta de Twitch",
                            "Así salen aquí tus canales, sigues por donde ibas y suena el audio recuperado de tu servidor. Mientras, suena el audio de Twitch.",
                            "Entrar con Twitch" to acciones::entrar,
                        )
                    }
                    aviso == ReglasInicio.Aviso.VACIO -> item(key = "vacio") {
                        Aviso("Todavía no hay grabaciones", "El servidor grabará el próximo directo en cuanto empiece. Aquí lo verás con el audio completo.")
                    }
                    aviso == ReglasInicio.Aviso.CARGANDO -> item(key = "cargando") {
                        Box(Modifier.fillMaxWidth().padding(16.dp, 8.dp).aspectRatio(380f / 214f), contentAlignment = Alignment.Center) {
                            CircularWavyProgressIndicator()
                        }
                    }
                }
                if (sesion) filas(m, acciones)
                populares(m, acciones)
            }
        }
    }
}

@Composable
private fun BarraArriba(sinConexion: Boolean, acciones: AccionesInicio) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(c.background).windowInsetsPadding(WindowInsets.statusBars)
            .height(64.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconoReswitchCuadrado(32)
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Reswitch.moradoIcono)) { append("Re") }
                    append("switch")
                },
                style = Reswitch.tituloPequeno, color = c.onSurface, maxLines = 1,
            )
        }
        if (sinConexion) {
            Row(
                Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(16.dp)).background(c.errorContainer)
                    .clickable { acciones.ajustes(enAparatos = true) }
                    .semantics { contentDescription = "Sin conexión con el servidor. Abre Servidor y aparatos" }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(8.dp).background(c.error, CircleShape))
                Text("Sin conexión", color = c.onErrorContainer, style = estilo(13, 600, 16), maxLines = 1)
            }
        }
        IconButton(onClick = acciones::buscar, shapes = formasBotonIcono(), modifier = Modifier.size(48.dp)) {
            Icono(Ico.Buscar, c.onSurface, 24, Modifier.semantics { contentDescription = "Buscar" })
        }
        IconButton(onClick = { acciones.ajustes() }, shapes = formasBotonIcono(), modifier = Modifier.size(48.dp)) {
            Icono(Ico.Tuerca, c.onSurface, 24, Modifier.semantics { contentDescription = "Ajustes" })
        }
    }
}

/** Inter en el tamaño, peso e interlínea de la lámina. */
private fun estilo(tam: Int, peso: Int, interlinea: Int) =
    TextStyle(fontFamily = Inter, fontWeight = FontWeight(peso), fontSize = tam.sp, lineHeight = interlinea.sp)

private val tituloFila = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.W700, fontSize = 20.sp, lineHeight = 26.sp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Portada(m: ModeloInicioMovil, p: ReglasInicio.Portada, acciones: AccionesInicio) {
    val c = MaterialTheme.colorScheme
    val v = p.video
    val e = p.elemento
    if (e != null) {
        LaunchedEffect(e.grabacion, v.duracion, e.huecos == null) {
            if (e.huecos == null) m.datos.cargarHuecos(e.grabacion, v.duracion.toDouble())
        }
    }
    val r = ReglasInicio.recuperado(e, m.datos.servidorOk)
    val abrir = { acciones.vod(v) }
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(p.etiqueta, color = c.primary, style = estilo(13, 700, 16).copy(letterSpacing = 0.14.em))
        Box(
            Modifier.fillMaxWidth().aspectRatio(380f / 214f).clip(RoundedCornerShape(Reswitch.radioTarjeta))
                .background(c.surfaceContainerHigh)
                .clickable(onClick = abrir)
                .semantics { contentDescription = (if (p.continuar) "Continuar " else "Reproducir ") + v.titulo },
        ) {
            Imagen(v.miniatura)
            Pastilla(p.tiempo, Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 8.dp))
            p.progreso?.let { f ->
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Reswitch.sobreMiniatura.velo)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(f.coerceIn(0f, 1f)).background(c.primary))
                }
            }
        }
        Text(
            v.titulo, color = c.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.W700, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.01).em),
            modifier = Modifier.semantics { heading() },
        )
        Text(
            listOfNotNull(
                v.canalNombre.takeIf { it.isNotBlank() },
                v.juego?.takeIf { it.isNotBlank() },
                diaCorto(e?.grabacion?.inicio, v.creado).takeIf { it.isNotBlank() },
                duracionLarga(v.duracion.toLong()).takeIf { v.duracion > 0 },
            ).joinToString(" · "),
            color = c.onSurfaceVariant, style = estilo(14, 400, 20), maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (r != null && (r.completo || r.linea != null)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                // La misma insignia que el reproductor del móvil.
                if (r.completo) PastillaMovil("Audio completo", c.primaryContainer, c.onPrimaryContainer, conIcono = true)
                r.linea?.let { Text(it, color = c.onSurfaceVariant, style = estilo(14, 400, 20)) }
            }
        }
        FlowRow(
            Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (p.continuar) {
                BotonInicio("Continuar", Ico.Play, principal = true, onClick = abrir)
                BotonInicio("Desde el principio", Ico.Reintentar, principal = false) { acciones.vod(v, desdeInicio = true) }
            } else {
                BotonInicio("Reproducir", Ico.Play, principal = true, onClick = abrir)
            }
        }
    }
}

/** Botón de píldora de la lámina (48 de alto), que se cuadra un poco al pulsarlo: el principal en morado, el otro tonal. */
@Composable
private fun BotonInicio(texto: String, icono: Ico, principal: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val fondo = if (principal) c.primary else c.secondaryContainer
    val tinta = if (principal) c.onPrimary else c.onSecondaryContainer
    Button(
        onClick = onClick,
        shapes = formasBoton(),
        colors = ButtonDefaults.buttonColors(containerColor = fondo, contentColor = tinta),
        contentPadding = PaddingValues(start = 20.dp, end = 24.dp),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Icono(icono, tinta, 20)
        Spacer(Modifier.width(8.dp))
        Text(texto, style = estilo(15, 600, 20), maxLines = 1)
    }
}

@Composable
private fun Aviso(titulo: String, texto: String, boton: Pair<String, () -> Unit>? = null) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).fillMaxWidth()
            .background(c.surfaceContainer, RoundedCornerShape(Reswitch.radioBloque)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconoReswitchCuadrado(48)
        Text(titulo, color = c.onSurface, style = Reswitch.tituloPequeno, modifier = Modifier.semantics { heading() })
        Text(texto, color = c.onSurfaceVariant, style = estilo(14, 400, 20))
        boton?.let { (t, f) ->
            Button(
                onClick = f, shapes = formasBoton(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                contentPadding = PaddingValues(horizontal = 24.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(t, style = estilo(15, 600, 20), maxLines = 1) }
        }
    }
}

// ---------- Las filas ----------

/** Las filas de la tele, en su orden y con sus nombres (pregunta 12c): grabaciones, directos de tus canales y sus vídeos. */
private fun LazyListScope.filas(m: ModeloInicioMovil, acciones: AccionesInicio) {
    val d = m.datos
    if (ReglasInicio.filaGrabaciones(d.servidorConfigurado, d.elementos, d.cargando, d.servidorOk)) {
        item(key = "t-audio") { TituloFila("Con audio completo") }
        item(key = "audio") {
            Carrusel(d.elementos.firstOrNull()?.grabacion?.carpeta) {
                items(d.elementos, key = { it.grabacion.canal + "/" + it.grabacion.carpeta }) { e ->
                    val v = e.video
                    val dia = diaCorto(e.grabacion.inicio)
                    Tarjeta(
                        titulo = v?.titulo ?: if (e.grabacion.enDirecto) "En directo ahora" else "Directo del $dia",
                        detalle = listOfNotNull(v?.canalNombre ?: e.grabacion.canal, dia.takeIf { it.isNotBlank() }).joinToString(" · "),
                        miniatura = v?.miniatura,
                        pie = v?.duracion?.takeIf { it > 0 }?.let { reloj(it.toLong()) },
                        progreso = v?.let { ReglasInicio.progreso(d.posicionDe(it.id), it.duracion) },
                        // La fila entera es de grabaciones: lleva el icono todo lo que ya es un vídeo, no el directo que se graba.
                        audio = v != null && !e.grabacion.enDirecto,
                        onClick = { if (v != null) acciones.vod(v) },
                    )
                }
                item(key = "proximo") { Proximo(ReglasInicio.canalProximo(d.elementos)) }
            }
        }
    }
    if (d.directosSeguidos.isNotEmpty()) {
        item(key = "t-directos") { TituloFila("En directo ahora", "Canales que sigues") }
        item(key = "directos") {
            Carrusel(d.directosSeguidos.firstOrNull()?.canalLogin) {
                items(d.directosSeguidos, key = { "s" + it.canalLogin }) { x ->
                    Tarjeta(
                        titulo = x.titulo.ifBlank { x.canalNombre },
                        detalle = listOfNotNull(x.canalNombre, x.juego).joinToString(" · "),
                        miniatura = x.miniatura, pie = "${cifra(x.espectadores)} viendo", enDirecto = true,
                        onClick = { acciones.directo(x) },
                    )
                }
            }
        }
    }
    if (d.videosSeguidos.isNotEmpty()) {
        item(key = "t-videos") { TituloFila("Últimos directos de tus canales") }
        item(key = "videos") {
            Carrusel(d.videosSeguidos.firstOrNull()?.id) {
                items(d.videosSeguidos, key = { "v" + it.id }) { v ->
                    Tarjeta(
                        titulo = v.titulo,
                        detalle = listOfNotNull(v.canalNombre.takeIf { it.isNotBlank() }, diaCorto(iso = v.creado).takeIf { it.isNotBlank() }).joinToString(" · "),
                        miniatura = v.miniatura, pie = reloj(v.duracion.toLong()).takeIf { v.duracion > 0 },
                        progreso = ReglasInicio.progreso(d.posicionDe(v.id), v.duracion),
                        audio = d.grabacionDe(v.id) != null,
                        onClick = { acciones.vod(v) },
                    )
                }
            }
        }
    }
}

/** Cuántos directos y clips populares salen en el Inicio (en la lámina, tres y uno); el resto, en «Ver más». */
private const val POPULARES = 6
private const val CLIPS = 2

/** Populares, al final y en lista hacia abajo, con los clips del día (pregunta 12c); debajo, la lista entera de Xtra. */
private fun LazyListScope.populares(m: ModeloInicioMovil, acciones: AccionesInicio) {
    val d = m.datos
    if (d.directosPopulares.isEmpty() && m.clips.isEmpty()) return
    item(key = "t-populares") { TituloFila("Populares ahora en Twitch") }
    items(d.directosPopulares.take(POPULARES), key = { "p" + it.canalLogin }) { x ->
        FilaVideo(
            titulo = x.titulo.ifBlank { x.canalNombre },
            detalle = listOfNotNull(x.canalNombre, x.juego).joinToString(" · "),
            miniatura = x.miniatura, pie = "${cifra(x.espectadores)} viendo", enDirecto = true,
            onClick = { acciones.directo(x) },
        )
    }
    items(m.clips.take(CLIPS), key = { "c" + it.slug }) { x ->
        FilaVideo(
            titulo = x.titulo,
            detalle = listOfNotNull("Clip", x.canalNombre.takeIf { it.isNotBlank() }, diaCorto(iso = x.creado).takeIf { it.isNotBlank() }).joinToString(" · "),
            miniatura = x.miniatura, pie = reloj(x.duracion.toLong()), enDirecto = false,
            onClick = { acciones.clip(x) },
        )
    }
    item(key = "mas-populares") {
        Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            androidx.compose.material3.TextButton(onClick = acciones::masPopulares, shapes = formasBoton()) {
                Text("Ver más directos populares", style = estilo(14, 600, 20))
            }
        }
    }
}

@Composable
private fun TituloFila(titulo: String, sub: String? = null) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 12.dp).semantics(mergeDescendants = true) { heading() }) {
        Text(titulo, color = c.onSurface, style = tituloFila)
        if (sub != null) Text(sub, color = c.onSurfaceVariant, style = estilo(14, 400, 20), modifier = Modifier.padding(top = 2.dp))
    }
}

/**
 * Lo que llega después (la portada, las grabaciones) entra por delante: si la lista estaba al principio, sigue al
 * principio; sin esto se quedaría en lo que se veía antes (lo que ya estaba, como «Próximo directo») y lo nuevo quedaría
 * fuera, a un lado o arriba. Si se había movido, no se mueve.
 */
@Composable
private fun AlPrincipio(estado: LazyListState, primeras: Any?) {
    // Al cambiar lo de delante ([primeras]), antes de colocar la lista: así no se ancla a lo que se veía. No al abrirse
    // la pantalla, que recupera por dónde ibas.
    val antes = remember { arrayOf(primeras) }
    if (antes[0] != primeras) {
        antes[0] = primeras
        if (!estado.canScrollBackward) estado.requestScrollToItem(0)
    }
}

/** Una fila que se desplaza de lado; [primeras]: lo que puede llegar por delante (las claves de las primeras tarjetas). */
@Composable
private fun Carrusel(primeras: Any?, contenido: LazyListScope.() -> Unit) {
    val estado = rememberLazyListState()
    AlPrincipio(estado, primeras)
    LazyRow(
        state = estado,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = contenido,
    )
}

/** Una tarjeta de las filas (240 × 135): miniatura con el icono de Reswitch o «● En directo», la duración y lo visto. */
@Composable
private fun Tarjeta(
    titulo: String,
    detalle: String,
    miniatura: String?,
    pie: String?,
    progreso: Float? = null,
    audio: Boolean = false,
    enDirecto: Boolean = false,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Column(
        // Sin recortar la tarjeta entera: la esquina redondeada se comería la primera letra de la última línea.
        Modifier.width(240.dp).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MiniaturaInicio(miniatura, Modifier.size(240.dp, 135.dp), pie, progreso, audio, enDirecto, iconoAudio = 28)
        Text(titulo, color = c.onSurface, style = estilo(15, 600, 20), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(detalle, color = c.onSurfaceVariant, style = estilo(13, 400, 18), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Una fila de Populares: miniatura de 168 × 94 a la izquierda y el texto al lado. */
@Composable
private fun FilaVideo(titulo: String, detalle: String, miniatura: String?, pie: String?, enDirecto: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.padding(horizontal = 8.dp, vertical = 2.dp).fillMaxWidth().clip(RoundedCornerShape(Reswitch.radioTarjeta))
            .clickable(onClick = onClick).padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MiniaturaInicio(miniatura, Modifier.size(168.dp, 94.dp), pie, null, false, enDirecto, iconoAudio = 24)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(titulo, color = c.onSurface, style = estilo(15, 600, 20), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(detalle, color = c.onSurfaceVariant, style = estilo(13, 400, 18), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MiniaturaInicio(
    url: String?,
    modifier: Modifier,
    pie: String?,
    progreso: Float?,
    audio: Boolean,
    enDirecto: Boolean,
    iconoAudio: Int,
) {
    val c = MaterialTheme.colorScheme
    Box(modifier.clip(RoundedCornerShape(Reswitch.radioTarjeta)).background(c.surfaceContainerHigh)) {
        Imagen(url)
        when {
            enDirecto -> EnDirecto(Modifier.align(Alignment.TopStart).padding(6.dp))
            audio -> IconoReswitch(iconoAudio, Modifier.align(Alignment.TopStart).padding(6.dp))
        }
        if (pie != null) Pastilla(pie, Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 8.dp))
        progreso?.let { f ->
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(f.coerceIn(0f, 1f)).height(4.dp).background(c.primary))
        }
    }
}

@Composable
private fun BoxScope.Imagen(url: String?) {
    if (!url.isNullOrBlank()) {
        AsyncImage(model = imagen(url), contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
    }
}

/** La duración, lo que va o los que lo ven, sobre la miniatura. */
@Composable
private fun Pastilla(texto: String, modifier: Modifier) {
    Box(modifier.heightIn(min = 20.dp).background(Reswitch.sobreMiniatura.pastilla, RoundedCornerShape(10.dp)).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) {
        Text(texto, color = Reswitch.sobreMiniatura.texto, style = estilo(12, 600, 16).copy(fontFeatureSettings = "tnum"), maxLines = 1)
    }
}

@Composable
private fun EnDirecto(modifier: Modifier) {
    val p = LocalPaleta.current
    Box(modifier.heightIn(min = 22.dp).background(p.enDirecto, RoundedCornerShape(11.dp)).padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
        Text("● En directo", color = p.sobreDirecto, style = estilo(12, 700, 16), maxLines = 1)
    }
}

/** «Próximo directo»: la tarjeta de borde discontinuo al final de las grabaciones. */
@Composable
private fun Proximo(canal: String) {
    val c = MaterialTheme.colorScheme
    val borde = c.outlineVariant
    Box(
        Modifier.size(240.dp, 135.dp).drawWithContent {
            drawContent()
            val g = 2.dp.toPx()
            drawRoundRect(
                borde, topLeft = androidx.compose.ui.geometry.Offset(g / 2, g / 2),
                size = androidx.compose.ui.geometry.Size(size.width - g, size.height - g),
                cornerRadius = CornerRadius(16.dp.toPx() - g / 2),
                style = Stroke(g, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
            )
        }.padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Próximo directo", color = c.onSurface, style = estilo(15, 600, 20), textAlign = TextAlign.Center)
            Text("Se grabará solo cuando $canal emita", color = c.onSurfaceVariant, style = estilo(13, 400, 18), textAlign = TextAlign.Center)
        }
    }
}
