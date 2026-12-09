package com.github.andreyasadchy.xtra.tv

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import kotlinx.coroutines.launch
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.github.andreyasadchy.xtra.ui.main.MainActivity
import kotlinx.coroutines.delay

private class Pestana(val nombre: String, val icono: Ico)

/** Sube cada vez que el foco vuelve a la barra de pestañas: las pantallas lo usan para volver arriba del todo. */
private val LocalArriba = compositionLocalOf { 0 }

/** Estado de desplazamiento de una pestaña, que vuelve al principio cuando el foco sube a la barra. */
@Composable
private fun desplazamiento(): ScrollState {
    val estado = rememberScrollState()
    val arriba = LocalArriba.current
    LaunchedEffect(arriba) { if (arriba > 0) estado.animateScrollTo(0) }
    return estado
}

private val pestanas = listOf(
    Pestana("Inicio", Ico.Casa),
    Pestana("Siguiendo", Ico.Corazon),
    Pestana("Explorar", Ico.Explorar),
    Pestana("Buscar", Ico.Buscar),
    Pestana("Ajustes", Ico.Tuerca),
)

/** Da el foco del mando a un elemento; reintenta unas cuantas veces por si la pantalla aún se está montando. */
private suspend fun pedir(fr: FocusRequester): Boolean {
    repeat(8) {
        val hecho = try {
            fr.requestFocus()
        } catch (e: IllegalStateException) {
            false
        }
        if (hecho) return true
        delay(60)
    }
    return false
}

// ---------- Pantalla principal: barra superior y pestañas ----------

@Composable
fun PantallaPrincipal(m: Modelo) {
    val focosPestana = remember { List(pestanas.size) { FocusRequester() } }
    val focoContenido = remember { FocusRequester() }
    val retorno = LocalRetorno.current
    val vuelve = retorno?.hayPendiente() == true
    var focoPendiente by remember { mutableStateOf(m.pestana == 0 && !vuelve) }
    var arriba by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        m.recargarRecientes()
        if (retorno?.hayPendiente() == true) {
            // Se vuelve de un vídeo o de un canal: el foco va a la tarjeta que se abrió. Si no aparece, a la pestaña.
            delay(3000)
            if (retorno.hayPendiente()) {
                retorno.hecho()
                pedir(focosPestana[m.pestana])
            }
        } else {
            delay(50)
            pedir(focosPestana[m.pestana])
        }
    }

    Column(Modifier.fillMaxSize().padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        // La cabecera (`TeleCabecera`): la marca, las cinco pestañas, que se abren al pasar el foco, y el servidor.
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Marca(28)
            Spacer(Modifier.width(28.dp))
            Row(
                Modifier.weight(1f).focusRestorer(focosPestana[m.pestana]).focusGroup(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val hayPortada = m.recientes.isNotEmpty() || m.elementos.any { it.video != null }
                pestanas.forEachIndexed { i, p ->
                    BotonPestana(p, activa = m.pestana == i, foco = focosPestana[i], abajo = if (i == 0 && hayPortada) focoContenido else null) {
                        arriba++
                        if (m.pestana != i) {
                            focoPendiente = false
                            m.pestana = i
                        }
                    }
                }
            }
            if (m.actualizacion != null) {
                Box(
                    Modifier.padding(end = 12.dp).height(36.dp).background(Col.AcentoFondo, CircleShape).padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val numero = m.actualizacion!!
                    val texto = if (ActualizacionSola.seInstalaAlSalir() == numero) "$numero se instala al salir" else "Versión $numero en Ajustes"
                    Texto(texto, tam = 15, peso = 600, color = Col.AcentoTexto, lineas = 1)
                }
            }
            when {
                !m.servidorConfigurado -> Estado("Sin servidor", Col.Rojo)
                m.servidorOk == true && m.resumenServidor?.bien == false -> Estado(m.resumenServidor!!.linea, Col.Rojo)
                m.servidorOk == true -> Estado("Servidor conectado", Col.Verde)
                m.servidorOk == false -> Estado(m.resumenServidor?.linea ?: "Servidor sin conexión", Col.Rojo)
                else -> Estado("Conectando…", Col.Texto2)
            }
        }
        CompositionLocalProvider(LocalArriba provides arriba) {
        AnimatedContent(
            targetState = m.pestana,
            transitionSpec = {
                val sentido = if (targetState > initialState) 1 else -1
                (fadeIn(tween(240, delayMillis = 60)) + slideInHorizontally(tween(300)) { sentido * it / 14 }) togetherWith
                    (fadeOut(tween(130)) + slideOutHorizontally(tween(200)) { -sentido * it / 14 })
            },
            label = "pestaña",
        ) { pestana ->
            when (pestana) {
                0 -> Inicio(m, focoContenido, focoPendiente) { focoPendiente = false }
                1 -> Siguiendo(m)
                2 -> Explorar(m)
                3 -> Buscar(m)
                else -> AjustesDeLaTele(m)
            }
        }
        }
    }
}

/**
 * Una pestaña de la cabecera: píldora con icono y nombre. La abierta va sobre el gris de los bloques; con el foco, clara
 * con el texto oscuro y un poco más grande (`TeleFoco`). Se abre al pasar el foco por ella.
 */
@Composable
private fun BotonPestana(p: Pestana, activa: Boolean, foco: FocusRequester, abajo: FocusRequester?, alEnfocar: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    LaunchedEffect(enfocado) {
        if (enfocado) {
            delay(130) // pasar deprisa por encima de una pestaña no llega a abrirla
            alEnfocar()
        }
    }
    val fondo by animateColorAsState(
        if (enfocado) Col.Texto else if (activa) Col.Bloque else Color.Transparent, tween(140), label = "pestaña",
    )
    val tinta by animateColorAsState(if (enfocado) Col.Fondo else if (activa) Col.Texto else Col.Texto2, tween(140), label = "tinta")
    val escala = escalaInteractiva(enfocado, fuente, 1.04f)
    Row(
        Modifier
            .focusRequester(foco)
            .focusProperties { if (abajo != null) down = abajo }
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .height(44.dp)
            .background(fondo, CircleShape)
            .onFocusChanged { enfocado = it.isFocused }
            .focusable(interactionSource = fuente)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icono(p.icono, tinta, 20)
        Texto(p.nombre, tam = 18, peso = 600, lineas = 1, color = tinta)
    }
}

// ---------- Piezas comunes de las pantallas ----------

/**
 * Fila horizontal con título: lo que más se repite en la interfaz. El título en Space Grotesk 26, 14 hasta las tarjetas
 * y las tarjetas separadas 24 (`TeleInicio`). Como en la lámina, la primera tarjeta empieza a 64 del borde y solo se ven
 * tarjetas enteras: la fila acaba tras la última que cabe entera y, al moverse el foco, avanza de una en una sin dejar
 * ninguna cortada contra los bordes. Alrededor queda sitio para el anillo de foco y el crecimiento de la tarjeta.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Fila(
    titulo: String, modifier: Modifier = Modifier, separacion: Int = 24, ancho: Int = ANCHO_TARJETA,
    contenido: LazyListScope.() -> Unit,
) {
    Entrada(modifier) {
        Column {
            TituloFila(titulo)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Cuántas tarjetas enteras caben desde el margen de 64 hasta el de 48 (el de la lámina).
                val paso = ancho + separacion
                val caben = ((maxWidth.value - MARGEN - (MARGEN - SITIO_FOCO) + separacion) / paso).toInt().coerceAtLeast(1)
                val visible = (caben * paso - separacion + 2 * SITIO_FOCO).dp
                val margen = with(LocalDensity.current) { SITIO_FOCO.dp.toPx() }
                CompositionLocalProvider(LocalBringIntoViewSpec provides remember(margen) { MargenFila(margen) }) {
                    LazyRow(
                        Modifier.padding(start = (MARGEN - SITIO_FOCO).dp).width(visible).focusRestorer()
                            // Arriba, el sitio del anillo; la fila sube para que de título a tarjetas queden 14.
                            .subir(ARRIBA_FOCO - 14),
                        contentPadding = PaddingValues(start = SITIO_FOCO.dp, end = SITIO_FOCO.dp, top = ARRIBA_FOCO.dp),
                        horizontalArrangement = Arrangement.spacedBy(separacion.dp),
                        content = contenido,
                    )
                }
            }
        }
    }
}

/** El título de una fila o de una rejilla de tarjetas: Space Grotesk 26. */
@Composable
private fun TituloFila(titulo: String, modifier: Modifier = Modifier) {
    Texto(titulo, modifier.padding(horizontal = 64.dp), tam = 26, peso = 700, fuente = Grotesk, interlineado = 1.23f, lineas = 1)
}

/** Rejilla sencilla dentro de una columna con desplazamiento. */
@Composable
private fun <T> Rejilla(elementos: List<T>, columnas: Int, separacion: Int = 20, celda: @Composable (T, Int) -> Unit) {
    Column(Modifier.padding(horizontal = 64.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        elementos.chunked(columnas).forEachIndexed { fila, grupo ->
            // Cada fila de la rejilla entra un poco después que la anterior.
            Entrada(retraso = (fila * 50).coerceAtMost(250)) {
                Row(horizontalArrangement = Arrangement.spacedBy(separacion.dp)) {
                    grupo.forEachIndexed { i, e -> celda(e, fila * columnas + i) }
                }
            }
        }
    }
}

@Composable
private fun TarjetaVod(m: Modelo, v: Video, foco: FocusRequester? = null, conCanal: Boolean = true, modifier: Modifier = Modifier) {
    TarjetaVideo(
        modifier = modifier,
        titulo = v.titulo,
        detalle = listOfNotNull(
            v.canalNombre.takeIf { conCanal && it.isNotBlank() },
            diaCorto(iso = v.creado).takeIf { it.isNotBlank() },
            v.juego.takeIf { !conCanal },
        ).joinToString(" · "),
        miniatura = v.miniatura,
        duracion = v.duracion.toLong(),
        progreso = m.posicionDe(v.id)?.let { it / 1000f / v.duracion.coerceAtLeast(1) },
        audioCompleto = m.grabacionDe(v.id) != null,
        onClick = { m.reproducir(v) },
        foco = foco,
        clave = "vod:" + v.id,
    )
}

@Composable
private fun TarjetaDirecto(m: Modelo, d: Directo, foco: FocusRequester? = null, modifier: Modifier = Modifier) {
    TarjetaVideo(
        modifier = modifier,
        titulo = d.titulo.ifBlank { d.canalNombre },
        detalle = listOfNotNull(d.canalNombre, d.juego).joinToString(" · "),
        miniatura = d.miniatura,
        duracion = 0,
        progreso = null,
        audioCompleto = false,
        onClick = { m.reproducir(d) },
        foco = foco,
        enDirecto = true,
        pie = "${cifra(d.espectadores)} viendo",
        clave = "directo:" + d.canalLogin,
    )
}

@Composable
private fun TarjetaElemento(m: Modelo, e: Elemento, modifier: Modifier = Modifier) {
    val v = e.video
    val dia = diaCorto(e.grabacion.inicio)
    TarjetaVideo(
        modifier = modifier,
        titulo = v?.titulo ?: if (e.grabacion.enDirecto) "En directo ahora" else "Directo del $dia",
        detalle = listOfNotNull(v?.canalNombre ?: e.grabacion.canal, dia.takeIf { it.isNotBlank() }).joinToString(" · "),
        miniatura = v?.miniatura,
        duracion = v?.duracion?.toLong() ?: 0,
        progreso = v?.let { vv -> m.posicionDe(vv.id)?.let { it / 1000f / vv.duracion.coerceAtLeast(1) } },
        // La fila entera es de grabaciones: lleva el icono todo lo que ya es un vídeo, no el directo que se está grabando.
        audioCompleto = v != null && !e.grabacion.enDirecto,
        onClick = { if (v != null) m.reproducir(v) },
        clave = "grabacion:" + e.grabacion.carpeta,
    )
}

@Composable
private fun Cabecera(titulo: String, nota: String? = null) {
    Entrada {
        Row(Modifier.padding(horizontal = 64.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Texto(titulo, tam = 40, peso = 700, fuente = Grotesk, interlineado = 1.1f, espaciado = -0.01f)
            if (nota != null) Texto(nota, Modifier.padding(bottom = 6.dp), tam = 17, color = Col.Texto2)
        }
    }
}

// ---------- Inicio ----------

/** Las filas del Inicio, en el orden en que salen (para saber cuál va encima de cuál al bajar), con la portada delante. */
private val CLAVES_INICIO = listOf("portada", "audio", "seguidos", "videos", "populares")

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Inicio(m: Modelo, foco: FocusRequester, focoPendiente: Boolean, focoHecho: () -> Unit) {
    val reciente = m.recientes.firstOrNull()
    val primero = m.elementos.firstOrNull { it.video != null }
    val video = reciente?.video ?: primero?.video

    LaunchedEffect(video != null) {
        if (video != null && focoPendiente) {
            delay(80)
            pedir(foco)
            focoHecho()
        }
    }

    val desplaza = desplazamiento()
    val alcance = rememberCoroutineScope()
    // Al bajar (`TeleInicioBajar`), la fila con el foco queda la segunda: encima se ve la de antes, para no perderse. Se
    // apunta dónde empieza cada fila en el orden en que salen; la portada es la primera y vuelve arriba del todo.
    val arribaDe = remember { mutableStateMapOf<String, Int>() }
    val orden = remember { mutableStateListOf("portada") }
    fun fila(clave: String) = Modifier
        .onGloballyPositioned { arribaDe[clave] = it.positionInParent().y.toInt() }
        .onFocusChanged { estado ->
            if (estado.hasFocus) {
                val antes = orden.getOrNull(orden.indexOf(clave) - 1)
                alcance.launch { desplaza.animateScrollTo(antes?.let { arribaDe[it] } ?: 0) }
            }
        }
    @Composable
    fun Fila(clave: String, titulo: String, contenido: LazyListScope.() -> Unit) {
        DisposableEffect(clave) {
            orden.add(clave)
            orden.sortBy { CLAVES_INICIO.indexOf(it) }
            onDispose { orden.remove(clave) }
        }
        Fila(titulo, fila(clave), contenido = contenido)
    }
    // La columna no se mueve sola al cambiar el foco (lo hace la regla de arriba); las filas, de lado, sí.
    val deLado = LocalBringIntoViewSpec.current
    CompositionLocalProvider(LocalBringIntoViewSpec provides SinMoverseSolo) {
    Column(
        Modifier.fillMaxSize().verticalScroll(desplaza).padding(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
      CompositionLocalProvider(LocalBringIntoViewSpec provides deLado) {
        // De la portada a lo de debajo, 20 (`TeleInicio`); entre filas, 28.
        Entrada(Modifier.onGloballyPositioned { arribaDe["portada"] = 0 }.acortar(28 - 20)) {
            Portada(m, video, reciente?.posicion ?: 0L, esReciente = reciente != null, foco = foco) {
                alcance.launch { desplaza.animateScrollTo(0) }
            }
        }

        if (!m.servidorConfigurado) {
            // Una copia de Reswitch compilada sin la dirección del servidor (sin el secreto de GitHub). Sin vídeo que
            // enseñar, la portada ya lo dice.
            if (video != null) Column(Modifier.padding(horizontal = 64.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto("Sin servidor de grabaciones", tam = 20, peso = 600)
                Texto(AccesoServidor.SIN_CONFIGURAR, tam = 15, color = Col.Texto2)
            }
        } else if (m.servidorOk == false && m.elementos.isEmpty()) {
            // Sin vídeo que enseñar, la portada ya lo cuenta con el mismo botón. Con vídeo, una fila como las de Ajustes
            // (`TeleAjustes`): el bloque gris con su icono, lo que pasa y, a la derecha, «Reintentar»; OK reintenta.
            if (video != null) Box(Modifier.padding(horizontal = 64.dp)) {
                FilaTele(
                    Ico.Servidor,
                    m.resumenServidor?.titulo ?: "Sin conexión con el servidor de grabaciones",
                    m.resumenServidor?.detalle
                        ?: "Puedes seguir viendo vídeos, pero sonarán con el audio de Twitch (con sus silencios) hasta que vuelva la conexión.",
                    RoundedCornerShape(Reswitch.radioBloque), null, Pulsar.Tocar { m.reintentar() },
                ) {
                    val tinta = if (LocalFilaEnfocada.current) Col.Texto2Foco else Col.Texto2
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icono(Ico.Reintentar, tinta, 20)
                        Texto("Reintentar", tam = 16, peso = 600, color = tinta, lineas = 1)
                    }
                }
            }
        } else if (m.elementos.isNotEmpty() || m.cargando) {
            Fila("audio", "Con audio completo") {
                items(m.elementos, key = { it.grabacion.canal + "/" + it.grabacion.carpeta }) { e -> TarjetaElemento(m, e, Modifier.animateItem()) }
                item(key = "proximo") {
                    TarjetaProximo(m.elementos.firstOrNull()?.video?.canalNombre ?: m.elementos.firstOrNull()?.grabacion?.canal ?: "el canal")
                }
            }
        }
        if (m.directosSeguidos.isNotEmpty()) {
            Fila("seguidos", "En directo ahora · canales que sigues") {
                items(m.directosSeguidos, key = { "s" + it.canalLogin }) { d -> TarjetaDirecto(m, d, modifier = Modifier.animateItem()) }
            }
        }
        if (m.videosSeguidos.isNotEmpty()) {
            Fila("videos", "Últimos directos de tus canales") {
                items(m.videosSeguidos, key = { "v" + it.id }) { v -> TarjetaVod(m, v, modifier = Modifier.animateItem()) }
            }
        }
        if (m.directosPopulares.isNotEmpty()) {
            Fila("populares", "Populares ahora en Twitch") {
                items(m.directosPopulares, key = { "p" + it.canalLogin }) { d -> TarjetaDirecto(m, d, modifier = Modifier.animateItem()) }
            }
        }
      }
    }
    }
}

/** Un desplazamiento que no se mueve solo para enseñar lo que coge el foco: lo mueve la pantalla a su manera. */
@OptIn(ExperimentalFoundationApi::class)
private val SinMoverseSolo = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f
}

@Composable
private fun Portada(m: Modelo, video: Video?, posicion: Long, esReciente: Boolean, foco: FocusRequester, alEnfocar: () -> Unit) {
    if (video == null) {
        Box(Modifier.fillMaxWidth().height(220.dp).padding(horizontal = 64.dp), contentAlignment = Alignment.CenterStart) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when {
                    !m.servidorConfigurado -> {
                        Texto("Bienvenido a Reswitch", tam = 26, peso = 700, fuente = Grotesk)
                        Texto(AccesoServidor.SIN_CONFIGURAR, tam = 17, color = Col.Texto2)
                        Boton("Reintentar", { m.reintentar() }, foco = foco, principal = true, icono = Ico.Reintentar)
                    }
                    m.cargando -> Texto("Cargando…", tam = 22, color = Col.Texto2)
                    m.servidorOk == false -> {
                        Texto(m.resumenServidor?.titulo ?: "No se ha podido conectar con el servidor de grabaciones", tam = 26, peso = 700, fuente = Grotesk)
                        Texto(m.resumenServidor?.detalle ?: "Comprueba la conexión a internet de la tele y vuelve a intentarlo.", tam = 17, color = Col.Texto2)
                        Boton("Reintentar", { m.reintentar() }, foco = foco, principal = true, icono = Ico.Reintentar)
                    }
                    else -> {
                        Texto("Todavía no hay grabaciones", tam = 26, peso = 700, fuente = Grotesk)
                        Texto("El servidor grabará el próximo directo en cuanto empiece.", tam = 17, color = Col.Texto2)
                    }
                }
            }
        }
        return
    }
    val elemento = m.elementos.firstOrNull { it.grabacion.vodId == video.id }
    Row(
        Modifier.fillMaxWidth().height(280.dp).padding(horizontal = 64.dp),
        horizontalArrangement = Arrangement.spacedBy(44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Texto(
                if (esReciente) "SEGUIR VIENDO" else "ÚLTIMA GRABACIÓN",
                tam = 13, peso = 700, espaciado = 0.14f, color = Col.Acento,
            )
            Texto(video.titulo, tam = 40, peso = 700, fuente = Grotesk, interlineado = 1.1f, espaciado = -0.01f, lineas = 2)
            Texto(
                listOfNotNull(
                    video.canalNombre.takeIf { it.isNotBlank() },
                    video.juego,
                    diaCorto(elemento?.grabacion?.inicio, video.creado).takeIf { it.isNotBlank() },
                    duracionLarga(video.duracion.toLong()),
                ).joinToString(" · "),
                tam = 17, color = Col.Texto2, lineas = 1,
            )
            if (elemento != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    InsigniaAudio()
                    val tramos = elemento.tramos
                    if (!tramos.isNullOrEmpty()) Texto(resumenTramos(tramos), tam = 15, color = Col.Texto2, lineas = 1)
                }
            }
            if (posicion > 0 && video.duracion > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BarraProgreso(posicion / 1000f / video.duracion, Modifier.weight(1f))
                    Texto(
                        "${reloj(posicion / 1000)} de ${reloj(video.duracion.toLong())}",
                        tam = 14, color = Col.Texto2, tabular = true, lineas = 1,
                    )
                }
            }
            Row(
                // Al volver a los botones de la portada se enseña la portada entera, no solo el botón.
                Modifier.padding(top = 4.dp).onFocusChanged { if (it.hasFocus) alEnfocar() },
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (posicion > 0) {
                    Boton("Continuar", { m.reproducir(video) }, foco = foco, principal = true, icono = Ico.Play)
                    Boton("Desde el principio", { m.reproducir(video, desdeInicio = true) }, icono = Ico.Reintentar)
                } else {
                    Boton("Reproducir", { m.reproducir(video) }, foco = foco, principal = true, icono = Ico.Play)
                }
            }
        }
        Miniatura(video.miniatura, Modifier.width(464.dp).height(261.dp))
    }
}

// ---------- Siguiendo ----------

/** `TeleSiguiendo`: los directos de tus canales en una fila y tus canales en una rejilla de siete. */
@Composable
private fun Siguiendo(m: Modelo) {
    Column(
        Modifier.fillMaxSize().verticalScroll(desplazamiento()).padding(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Cabecera("Siguiendo", m.usuario?.let { "Sesión de $it" })
        if (m.usuario == null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 64.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Boton("Iniciar sesión en Twitch", { m.abrir(Pantalla.Sesion) }, principal = true, icono = Ico.Entrar)
                Texto("Para ver los canales que sigues, sus directos y la calidad 1440p", tam = 17, color = Col.Texto2)
            }
        }
        if (m.directosSeguidos.isNotEmpty()) {
            Fila("En directo ahora", separacion = 20) {
                items(m.directosSeguidos, key = { it.canalLogin }) { d -> TarjetaDirecto(m, d, modifier = Modifier.animateItem()) }
            }
        }
        if (m.canales.isNotEmpty()) {
            val enVivo = m.directosSeguidos.map { it.canalLogin.lowercase() }.toSet()
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TituloFila("Canales")
                Rejilla(m.canales, 7, separacion = 16) { c, _ ->
                    TarjetaCanal(
                        c.copy(enDirecto = c.login.lowercase() in enVivo),
                        nota = if (m.elementos.any { it.grabacion.canal.equals(c.login, true) }) "Se graba" else null,
                        onClick = { m.abrir(Pantalla.PaginaCanal(c)) },
                    )
                }
            }
        }
    }
}

// ---------- Explorar ----------

/** `TeleExplorar`: las categorías en una fila y los directos más vistos en una rejilla de cuatro. */
@Composable
private fun Explorar(m: Modelo) {
    Column(
        Modifier.fillMaxSize().verticalScroll(desplazamiento()).padding(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Cabecera("Explorar", "Lo más visto ahora en Twitch")
        if (m.juegos.isEmpty() && m.directosPopulares.isEmpty()) {
            Texto("Cargando lo más visto de Twitch…", Modifier.padding(horizontal = 64.dp), tam = 17, color = Col.Texto2)
        }
        if (m.juegos.isNotEmpty()) {
            Fila("Categorías", separacion = 16, ancho = ANCHO_CATEGORIA) {
                items(m.juegos, key = { it.id }) { j -> TarjetaJuego(j, { m.abrir(Pantalla.PaginaJuego(j)) }) }
            }
        }
        if (m.directosPopulares.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TituloFila("Directos más vistos")
                Rejilla(m.directosPopulares, 4) { d, _ -> TarjetaDirecto(m, d) }
            }
        }
    }
}

@Composable
fun PantallaJuego(m: Modelo, juego: Juego) {
    var directos by remember { mutableStateOf<List<Directo>?>(null) }
    val foco = remember { FocusRequester() }
    val retorno = LocalRetorno.current
    LaunchedEffect(juego.id) {
        directos = try {
            m.repo.directosDeJuego(juego)
        } catch (e: Exception) {
            emptyList()
        }
        delay(80)
        if (retorno?.hayPendiente() != true) pedir(foco)
    }
    // `TeleCategoria`: la carátula pequeña con el nombre a 40 y, debajo, sus directos en una rejilla de cuatro.
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 40.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 64.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Miniatura(juego.caratula, Modifier.width(60.dp).height(80.dp), radio = Reswitch.radioCaratula)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texto(juego.nombre, tam = 40, peso = 700, fuente = Grotesk, interlineado = 1.1f, espaciado = -0.01f, lineas = 1)
                Texto(
                    when {
                        directos == null -> "Cargando directos…"
                        directos!!.isEmpty() -> "Ahora mismo no hay directos en esta categoría"
                        else -> "${cifra(juego.espectadores)} personas viendo esta categoría"
                    },
                    tam = 17, color = Col.Texto2, interlineado = 1.41f,
                )
            }
        }
        Rejilla(directos.orEmpty(), 4) { d, i -> TarjetaDirecto(m, d, foco = if (i == 0) foco else null) }
    }
}

// ---------- Buscar ----------

private val teclas = "abcdefghijklmnñopqrstuvwxyz0123456789_".map { it.toString() }

@Composable
private fun Buscar(m: Modelo) {
    var texto by rememberSaveable { mutableStateOf("") }
    var resultados by remember { mutableStateOf(m.busqueda?.takeIf { it.first == texto.trim() }?.second.orEmpty()) }
    var buscando by remember { mutableStateOf(false) }

    LaunchedEffect(texto) {
        val buscado = texto.trim()
        if (buscado.length < 2) {
            resultados = emptyList()
            buscando = false
            return@LaunchedEffect
        }
        // Al volver de un canal, lo ya encontrado se queda (el foco vuelve a la tarjeta que se abrió).
        m.busqueda?.takeIf { it.first == buscado }?.let {
            resultados = it.second
            buscando = false
            return@LaunchedEffect
        }
        buscando = true
        delay(500) // se espera a que se deje de escribir
        resultados = try {
            m.repo.buscarCanales(buscado)
        } catch (e: Exception) {
            emptyList()
        }
        // Una búsqueda que falló o no encontró nada se vuelve a pedir la próxima vez.
        m.busqueda = if (resultados.isEmpty()) null else buscado to resultados
        buscando = false
    }

    // `TeleBuscar`: a la izquierda, el título, la caja redonda y el teclado; a la derecha, los canales encontrados.
    Row(Modifier.fillMaxSize().padding(start = 64.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
        // Teclado propio: con el mando es más cómodo y fiable que el del sistema.
        Column(Modifier.width(366.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Texto("Buscar canales", tam = 40, peso = 700, fuente = Grotesk, interlineado = 1.1f, espaciado = -0.01f, lineas = 1)
            Row(
                Modifier.fillMaxWidth().height(56.dp).background(Col.Superficie, CircleShape).padding(horizontal = 20.dp)
                    .semantics { contentDescription = "Lo que buscas" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icono(Ico.Buscar, Col.Texto2, 20)
                if (texto.isEmpty()) {
                    Texto("Escribe con el teclado de abajo", tam = 19, color = Col.Texto2, lineas = 1)
                } else {
                    Texto(texto, Modifier.weight(1f, fill = false), tam = 19, peso = 600, lineas = 1)
                    // El cursor, pegado al texto.
                    Box(Modifier.offset(x = (-10).dp).width(2.dp).height(24.dp).background(Col.Acento))
                }
            }
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                teclas.chunked(7).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        fila.forEach { t -> Tecla(t, Modifier.width(47.dp)) { if (texto.length < 25) texto += t } }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tecla("Espacio", Modifier.width(153.dp)) { if (texto.isNotEmpty() && texto.length < 25) texto += " " }
                    Tecla("Borrar", Modifier.width(101.dp)) { texto = texto.dropLast(1) }
                    Tecla("Vaciar", Modifier.width(100.dp)) { texto = "" }
                }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 14.dp, bottom = 40.dp, end = 48.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Texto(
                when {
                    texto.trim().length < 2 -> "Escribe al menos dos letras del nombre del canal"
                    buscando -> "Buscando «${texto.trim()}»…"
                    resultados.isEmpty() -> "No hay canales que se llamen así"
                    else -> "${resultados.size} canales"
                },
                tam = 17, color = Col.Texto2,
            )
            resultados.chunked(4).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    fila.forEach { c ->
                        TarjetaCanal(
                            c, nota = if (c.enDirecto) "En directo" else null, onClick = { m.abrir(Pantalla.PaginaCanal(c)) },
                            notaColor = Col.RojoDirecto,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Tecla(texto: String, modifier: Modifier, onClick: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    var enfocado by remember { mutableStateOf(false) }
    val fondo by animateColorAsState(if (enfocado) Col.Texto else Col.Boton, tween(110), label = "tecla")
    val escala = escalaInteractiva(enfocado, fuente, 1.08f)
    Box(
        modifier.graphicsLayer { scaleX = escala; scaleY = escala }.height(46.dp).background(fondo, Reswitch.formaOpcion)
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Texto(if (texto.length == 1) texto.uppercase() else texto, tam = if (texto.length == 1) 18 else 15, peso = 600,
            color = if (enfocado) Col.Fondo else Col.Texto, lineas = 1)
    }
}

// ---------- Página de un canal: directo, clips y directos anteriores ----------

@Composable
fun PantallaCanal(m: Modelo, canal: Canal) {
    var videos by remember { mutableStateOf<List<Video>?>(null) }
    var clips by remember { mutableStateOf<List<Clip>>(emptyList()) }
    var directo by remember { mutableStateOf<Directo?>(null) }
    val foco = remember { FocusRequester() }
    val retorno = LocalRetorno.current
    LaunchedEffect(canal.login) {
        m.recargarRecientes()
        directo = try {
            m.repo.directoDe(canal.login)
        } catch (e: Exception) {
            null
        }
        videos = try {
            m.repo.videosDeCanal(canal)
        } catch (e: Exception) {
            emptyList()
        }
        delay(80)
        if (retorno?.hayPendiente() != true) pedir(foco)
        clips = try {
            m.repo.clipsDeCanal(canal)
        } catch (e: Exception) {
            emptyList()
        }
    }
    // `TeleCanal`: el avatar con el nombre a 40 y si emite; debajo, su directo, los anteriores y los clips en filas.
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 40.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 64.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(Col.Superficie)) {
                if (!canal.logo.isNullOrBlank()) {
                    AsyncImage(model = imagen(canal.logo), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texto(canal.nombre, tam = 40, peso = 700, fuente = Grotesk, interlineado = 1.1f, espaciado = -0.01f, lineas = 1)
                Texto(
                    when {
                        directo != null -> "En directo ahora · ${cifra(directo!!.espectadores)} viendo"
                        videos == null -> "Cargando…"
                        else -> "No está emitiendo ahora"
                    },
                    tam = 17, interlineado = 1.41f,
                    peso = if (directo != null) 600 else 400, color = if (directo != null) Col.RojoDirecto else Col.Texto2,
                )
            }
        }
        val vivo = directo
        if (vivo != null) {
            Fila("En directo", separacion = 20) { item { TarjetaDirecto(m, vivo, foco = foco) } }
        }
        val lista = videos.orEmpty()
        if (lista.isNotEmpty()) {
            Fila("Directos anteriores", separacion = 20) {
                items(lista.size, key = { lista[it].id }) { i ->
                    TarjetaVod(m, lista[i], foco = if (i == 0 && vivo == null) foco else null, conCanal = false)
                }
            }
        } else if (videos != null) {
            Texto("Este canal no tiene directos guardados", Modifier.padding(horizontal = 64.dp), tam = 15, color = Col.Texto2)
        }
        if (clips.isNotEmpty()) {
            Fila("Clips del último mes", separacion = 20) {
                items(clips, key = { it.slug }) { c ->
                    TarjetaVideo(
                        titulo = c.titulo,
                        detalle = listOfNotNull("${cifra(c.vistas)} vistas", c.juego).joinToString(" · "),
                        miniatura = c.miniatura,
                        duracion = c.duracion.toLong(),
                        progreso = null,
                        audioCompleto = false,
                        onClick = { m.reproducir(c) },
                        clave = "clip:" + c.slug,
                    )
                }
            }
        }
    }
}

// ---------- Inicio de sesión con código ----------

@Composable
fun PantallaSesion(m: Modelo) {
    var codigo by remember { mutableStateOf<String?>(null) }
    var fallo by remember { mutableStateOf(false) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(50)
        pedir(foco)
        val par = try {
            m.repo.pedirCodigo()
        } catch (e: Exception) {
            null
        }
        if (par == null) {
            fallo = true
            return@LaunchedEffect
        }
        codigo = par.second
        while (true) {
            delay(5000)
            val hecho = try {
                m.repo.comprobarCodigo(par.first)
            } catch (e: Exception) {
                false
            }
            if (hecho) {
                m.sesionCambiada()
                m.volver()
                break
            }
        }
    }
    Column(
        Modifier.fillMaxSize().padding(64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically),
    ) {
        Texto("Iniciar sesión en Twitch", tam = 34, peso = 700, fuente = Grotesk)
        Texto(
            "En el móvil o en el ordenador, abre  twitch.tv/activate  e introduce este código:",
            tam = 19, color = Col.Texto2, alinear = TextAlign.Center,
        )
        Box(
            Modifier.background(Col.Superficie, RoundedCornerShape(18.dp)).border(1.dp, Col.Borde, RoundedCornerShape(18.dp))
                .padding(horizontal = 44.dp, vertical = 22.dp),
        ) {
            Texto(
                when {
                    fallo -> "Sin conexión"
                    codigo == null -> "········"
                    else -> codigo!!
                },
                tam = 76, peso = 700, fuente = Grotesk, espaciado = 0.12f, lineas = 1,
                color = if (fallo) Col.Rojo else Col.Texto,
            )
        }
        Texto(
            if (fallo) "No se ha podido pedir el código a Twitch. Vuelve atrás e inténtalo de nuevo."
            else "La tele lo detecta sola en unos segundos. La contraseña solo la escribes en Twitch, nunca aquí.",
            tam = 15, color = Col.Texto2, alinear = TextAlign.Center,
        )
        Boton("Cancelar", { m.volver() }, foco = foco)
    }
}
