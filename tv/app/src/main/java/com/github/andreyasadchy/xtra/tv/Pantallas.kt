package com.github.andreyasadchy.xtra.tv

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private class Pestana(val nombre: String, val icono: Ico)

/** Sube cada vez que el foco vuelve a la barra de pestañas: las pantallas lo usan para volver arriba del todo. */
private val LocalArriba = compositionLocalOf { 0 }

/** Estado de desplazamiento de una pestaña, que vuelve al principio cuando el foco sube a la barra. */
@Composable
internal fun desplazamiento(): ScrollState {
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

/** Lo que reintentan las pestañas y las pantallas de la tele al dar el foco ([pedirFoco]), primero sin esperar. */
internal const val VECES_FOCO = 8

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
        m.inicio.recargarRecientes()
        if (retorno?.hayPendiente() == true) {
            // Se vuelve de un vídeo o de un canal: el foco va a la tarjeta que se abrió. Si no aparece, a la pestaña.
            delay(3000)
            if (retorno.hayPendiente()) {
                retorno.hecho()
                pedirFoco(focosPestana[m.pestana], VECES_FOCO, 60, esperarAntes = false)
            }
        } else {
            delay(50)
            pedirFoco(focosPestana[m.pestana], VECES_FOCO, 60, esperarAntes = false)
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
                val hayPortada = m.inicio.portada != null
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
            val indicador = ReglasInicio.indicador(m.inicio.servidorConfigurado, m.inicio.servidorOk, m.inicio.resumenServidor)
            Estado(
                indicador.texto,
                when (indicador.tono) {
                    ReglasInicio.Tono.BIEN -> Col.Verde
                    ReglasInicio.Tono.MAL -> Col.Rojo
                    ReglasInicio.Tono.NEUTRO -> Col.Texto2
                },
            )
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
internal fun Fila(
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
internal fun TarjetaVod(m: Modelo, v: Video, foco: FocusRequester? = null, conCanal: Boolean = true, modifier: Modifier = Modifier) {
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
        progreso = ReglasInicio.progreso(m.inicio.posicionDe(v.id), v.duracion),
        audioCompleto = m.inicio.grabacionDe(v.id) != null,
        onClick = { m.reproducir(v) },
        foco = foco,
        clave = "vod:" + v.id,
    )
}

@Composable
internal fun TarjetaDirecto(m: Modelo, d: Directo, foco: FocusRequester? = null, modifier: Modifier = Modifier, fila: String = "") {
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
        // Con la fila: un canal que sigues puede salir también en Populares, y las dos tarjetas se pelearían el foco al volver.
        clave = "directo:$fila:" + d.canalLogin,
    )
}

@Composable
internal fun TarjetaElemento(m: Modelo, e: Elemento, modifier: Modifier = Modifier) {
    val v = e.video
    val dia = diaCorto(e.grabacion.inicio)
    TarjetaVideo(
        modifier = modifier,
        titulo = v?.titulo ?: if (e.grabacion.enDirecto) "En directo ahora" else "Directo del $dia",
        detalle = listOfNotNull(v?.canalNombre ?: e.grabacion.canal, dia.takeIf { it.isNotBlank() }).joinToString(" · "),
        miniatura = v?.miniatura,
        duracion = v?.duracion?.toLong() ?: 0,
        progreso = v?.let { vv -> ReglasInicio.progreso(m.inicio.posicionDe(vv.id), vv.duracion) },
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

// ---------- Siguiendo ----------

/** `TeleSiguiendo`: los directos de tus canales en una fila y tus canales en una rejilla de siete. */
@Composable
private fun Siguiendo(m: Modelo) {
    Column(
        Modifier.fillMaxSize().verticalScroll(desplazamiento()).padding(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Cabecera("Siguiendo", m.inicio.usuario?.let { "Sesión de $it" })
        if (m.inicio.usuario == null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 64.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Boton("Iniciar sesión en Twitch", { m.abrir(Pantalla.Sesion) }, principal = true, icono = Ico.Entrar)
                Texto("Para ver los canales que sigues, sus directos y la calidad 1440p", tam = 17, color = Col.Texto2)
            }
        }
        if (m.inicio.directosSeguidos.isNotEmpty()) {
            Fila("En directo ahora", separacion = 20) {
                items(m.inicio.directosSeguidos, key = { it.canalLogin }) { d -> TarjetaDirecto(m, d, modifier = Modifier.animateItem()) }
            }
        }
        if (m.canales.isNotEmpty()) {
            val enVivo = m.inicio.directosSeguidos.map { it.canalLogin.lowercase() }.toSet()
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TituloFila("Canales")
                Rejilla(m.canales, 7, separacion = 16) { c, _ ->
                    TarjetaCanal(
                        c.copy(enDirecto = c.login.lowercase() in enVivo),
                        nota = if (m.inicio.elementos.any { it.grabacion.canal.equals(c.login, true) }) "Se graba" else null,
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
        if (m.juegos.isEmpty() && m.inicio.directosPopulares.isEmpty()) {
            Texto("Cargando lo más visto de Twitch…", Modifier.padding(horizontal = 64.dp), tam = 17, color = Col.Texto2)
        }
        if (m.juegos.isNotEmpty()) {
            Fila("Categorías", separacion = 16, ancho = ANCHO_CATEGORIA) {
                items(m.juegos, key = { it.id }) { j -> TarjetaJuego(j, { m.abrir(Pantalla.PaginaJuego(j)) }) }
            }
        }
        if (m.inicio.directosPopulares.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TituloFila("Directos más vistos")
                Rejilla(m.inicio.directosPopulares, 4) { d, _ -> TarjetaDirecto(m, d) }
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
        directos = DatosInicio.intento { m.repo.directosDeJuego(juego) } ?: emptyList()
        delay(80)
        if (retorno?.hayPendiente() != true) pedirFoco(foco, VECES_FOCO, 60, esperarAntes = false)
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
