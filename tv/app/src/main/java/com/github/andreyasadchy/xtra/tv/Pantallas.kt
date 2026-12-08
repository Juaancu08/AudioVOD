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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
    Pestana("Buscar", Ico.Lupa),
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

    Column(Modifier.fillMaxSize().padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(
            Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Marca()
            Spacer(Modifier.width(26.dp))
            Row(
                Modifier.weight(1f).focusRestorer(focosPestana[m.pestana]).focusGroup(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                    Modifier.padding(end = 18.dp).background(Col.AcentoFondo, RoundedCornerShape(50))
                        .border(1.dp, Col.AcentoBorde, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp),
                ) { Texto("Versión ${m.actualizacion!!.numero} en Ajustes", tam = 13, peso = 600, color = Col.AcentoTexto, lineas = 1) }
            }
            when {
                !m.servidorConfigurado -> Estado("Servidor sin configurar", Col.Rojo)
                m.servidorOk == true && m.resumenServidor?.bien == false -> Estado(m.resumenServidor!!.linea, Col.Rojo)
                m.servidorOk == true -> Estado("Servidor conectado", Col.Verde)
                m.servidorOk == false -> Estado(m.resumenServidor?.linea ?: "Servidor sin conexión", Col.Rojo)
                else -> Estado("Conectando…", Col.Texto3)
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
                else -> Ajustes(m)
            }
        }
        }
    }
}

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
    val fondo by animateColorAsState(if (enfocado) Col.Texto else Color.Transparent, tween(140), label = "pestaña")
    val raya by animateFloatAsState(if (activa && !enfocado) 1f else 0f, tween(220), label = "raya")
    val tinta by animateColorAsState(if (enfocado) Col.Fondo else if (activa) Col.Texto else Col.Texto3, tween(140), label = "tinta")
    Column(
        Modifier
            .focusRequester(foco)
            .focusProperties { if (abajo != null) down = abajo }
            .background(fondo, RoundedCornerShape(10.dp))
            .onFocusChanged { enfocado = it.isFocused }
            .focusable(interactionSource = fuente)
            .padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Icono(p.icono, tinta, 17)
            Texto(p.nombre, tam = 16, peso = 600, lineas = 1, color = tinta)
        }
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier.width((28 * raya).dp).height(3.dp)
                .background(Col.Acento.copy(alpha = raya), RoundedCornerShape(2.dp))
        )
    }
}

// ---------- Piezas comunes de las pantallas ----------

/** Fila horizontal con título: lo que más se repite en la interfaz. */
@Composable
private fun Fila(titulo: String, contenido: LazyListScope.() -> Unit) {
    Entrada {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(titulo, Modifier.padding(horizontal = 64.dp), tam = 20, peso = 600)
            LazyRow(
                Modifier.fillMaxWidth().focusRestorer(),
                contentPadding = PaddingValues(horizontal = 64.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                content = contenido,
            )
        }
    }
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
        audioCompleto = false,
        onClick = { if (v != null) m.reproducir(v) },
        clave = "grabacion:" + e.grabacion.carpeta,
    )
}

@Composable
private fun Cabecera(titulo: String, nota: String? = null) {
    Entrada {
        Row(Modifier.padding(horizontal = 64.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Texto(titulo, tam = 28, peso = 700, fuente = Grotesk)
            if (nota != null) Texto(nota, Modifier.padding(bottom = 4.dp), tam = 15, color = Col.Texto3)
        }
    }
}

// ---------- Inicio ----------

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
    Column(
        Modifier.fillMaxSize().verticalScroll(desplaza).padding(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Entrada {
            Portada(m, video, reciente?.posicion ?: 0L, esReciente = reciente != null, foco = foco) {
                alcance.launch { desplaza.animateScrollTo(0) }
            }
        }

        if (!m.servidorConfigurado) {
            // Sin vídeo que enseñar, la portada ya da la bienvenida con el mismo botón.
            if (video != null) Column(Modifier.padding(horizontal = 64.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto("Falta la dirección de tu servidor de grabaciones", tam = 20, peso = 600)
                Texto(
                    "Sin ella todo funciona, pero los vídeos suenan con el audio de Twitch y sus silencios.",
                    tam = 15, color = Col.Texto3,
                )
                Boton("Poner servidor", { m.abrir(Pantalla.Servidor) }, alto = 46, tam = 15, icono = Ico.Tuerca)
            }
        } else if (m.servidorOk == false && m.elementos.isEmpty()) {
            // Sin vídeo que enseñar, la portada ya lo cuenta con el mismo botón.
            if (video != null) Column(Modifier.padding(horizontal = 64.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto(m.resumenServidor?.titulo ?: "Sin conexión con el servidor de grabaciones", tam = 20, peso = 600)
                Texto(
                    m.resumenServidor?.detalle
                        ?: "Puedes seguir viendo vídeos, pero sonarán con el audio de Twitch (con sus silencios) hasta que vuelva la conexión.",
                    tam = 15, color = Col.Texto3,
                )
                Boton("Reintentar", { m.reintentar() }, alto = 46, tam = 15, icono = Ico.Reintentar)
            }
        } else if (m.elementos.isNotEmpty() || m.cargando) {
            Fila("Con audio completo") {
                items(m.elementos, key = { it.grabacion.canal + "/" + it.grabacion.carpeta }) { e -> TarjetaElemento(m, e, Modifier.animateItem()) }
                item(key = "proximo") {
                    TarjetaProximo(m.elementos.firstOrNull()?.video?.canalNombre ?: m.elementos.firstOrNull()?.grabacion?.canal ?: "el canal")
                }
            }
        }
        if (m.directosSeguidos.isNotEmpty()) {
            Fila("En directo ahora · canales que sigues") {
                items(m.directosSeguidos, key = { "s" + it.canalLogin }) { d -> TarjetaDirecto(m, d, modifier = Modifier.animateItem()) }
            }
        }
        if (m.videosSeguidos.isNotEmpty()) {
            Fila("Últimos directos de tus canales") {
                items(m.videosSeguidos, key = { "v" + it.id }) { v -> TarjetaVod(m, v, modifier = Modifier.animateItem()) }
            }
        }
        if (m.directosPopulares.isNotEmpty()) {
            Fila("Populares ahora en Twitch") {
                items(m.directosPopulares, key = { "p" + it.canalLogin }) { d -> TarjetaDirecto(m, d, modifier = Modifier.animateItem()) }
            }
        }
    }
}

@Composable
private fun Portada(m: Modelo, video: Video?, posicion: Long, esReciente: Boolean, foco: FocusRequester, alEnfocar: () -> Unit) {
    if (video == null) {
        Box(Modifier.fillMaxWidth().height(220.dp).padding(horizontal = 64.dp), contentAlignment = Alignment.CenterStart) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when {
                    !m.servidorConfigurado -> {
                        Texto("Bienvenido a Reswitch", tam = 26, peso = 700, fuente = Grotesk)
                        Texto("Pon la dirección de tu servidor para recuperar el audio silenciado de los VOD.", tam = 17, color = Col.Texto3)
                        Boton("Poner servidor", { m.abrir(Pantalla.Servidor) }, foco = foco, icono = Ico.Tuerca)
                    }
                    m.cargando -> Texto("Cargando…", tam = 22, color = Col.Texto3)
                    m.servidorOk == false -> {
                        Texto(m.resumenServidor?.titulo ?: "No se ha podido conectar con el servidor de grabaciones", tam = 26, peso = 700, fuente = Grotesk)
                        Texto(m.resumenServidor?.detalle ?: "Comprueba la conexión a internet de la tele y vuelve a intentarlo.", tam = 17, color = Col.Texto3)
                        Boton("Reintentar", { m.reintentar() }, foco = foco, icono = Ico.Reintentar)
                    }
                    else -> {
                        Texto("Todavía no hay grabaciones", tam = 26, peso = 700, fuente = Grotesk)
                        Texto("El servidor grabará el próximo directo en cuanto empiece.", tam = 17, color = Col.Texto3)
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
                tam = 13, peso = 700, espaciado = 0.14f, color = Col.AcentoClaro,
            )
            Texto(video.titulo, tam = 40, peso = 700, fuente = Grotesk, interlineado = 1.06f, lineas = 2)
            Texto(
                listOfNotNull(
                    video.canalNombre.takeIf { it.isNotBlank() },
                    video.juego,
                    diaCorto(elemento?.grabacion?.inicio, video.creado).takeIf { it.isNotBlank() },
                    duracionLarga(video.duracion.toLong()),
                ).joinToString(" · "),
                tam = 17, color = Col.Texto3, lineas = 1,
            )
            if (elemento != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    InsigniaAudio()
                    val tramos = elemento.tramos
                    if (!tramos.isNullOrEmpty()) Texto(resumenTramos(tramos), tam = 15, color = Col.Texto3, lineas = 1)
                }
            }
            if (posicion > 0 && video.duracion > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BarraProgreso(posicion / 1000f / video.duracion, Modifier.weight(1f))
                    Texto(
                        "${reloj(posicion / 1000)} de ${reloj(video.duracion.toLong())}",
                        tam = 14, color = Col.Texto3, tabular = true, lineas = 1,
                    )
                }
            }
            Row(
                // Al volver a los botones de la portada se enseña la portada entera, no solo el botón.
                Modifier.padding(top = 4.dp).onFocusChanged { if (it.hasFocus) alEnfocar() },
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (posicion > 0) {
                    Boton("Continuar", { m.reproducir(video) }, foco = foco, alto = 50, relleno = 28, tam = 17, radio = 10, icono = Ico.Play)
                    Boton("Desde el principio", { m.reproducir(video, desdeInicio = true) }, alto = 50, relleno = 24, tam = 17, radio = 10, icono = Ico.Reintentar)
                } else {
                    Boton("Reproducir", { m.reproducir(video) }, foco = foco, alto = 50, relleno = 28, tam = 17, radio = 10, icono = Ico.Play)
                }
            }
        }
        Miniatura(video.miniatura, Modifier.width(464.dp).height(261.dp), radio = 16)
    }
}

// ---------- Siguiendo ----------

@Composable
private fun Siguiendo(m: Modelo) {
    Column(
        Modifier.fillMaxSize().verticalScroll(desplazamiento()).padding(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Cabecera("Siguiendo", m.usuario?.let { "Sesión de $it" })
        if (m.usuario == null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 64.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Boton("Iniciar sesión en Twitch", { m.abrir(Pantalla.Sesion) }, alto = 46, tam = 15)
                Texto("Para ver los canales que sigues, sus directos y la calidad 1440p", tam = 15, color = Col.Texto3)
            }
        }
        if (m.directosSeguidos.isNotEmpty()) {
            Fila("En directo ahora") {
                items(m.directosSeguidos, key = { it.canalLogin }) { d -> TarjetaDirecto(m, d, modifier = Modifier.animateItem()) }
            }
        }
        if (m.canales.isNotEmpty()) {
            Texto("Canales", Modifier.padding(horizontal = 64.dp), tam = 20, peso = 600)
            val enVivo = m.directosSeguidos.map { it.canalLogin.lowercase() }.toSet()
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

// ---------- Explorar ----------

@Composable
private fun Explorar(m: Modelo) {
    Column(
        Modifier.fillMaxSize().verticalScroll(desplazamiento()).padding(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Cabecera("Explorar")
        if (m.juegos.isEmpty() && m.directosPopulares.isEmpty()) {
            Texto("Cargando lo más visto de Twitch…", Modifier.padding(horizontal = 64.dp), tam = 17, color = Col.Texto3)
        }
        if (m.juegos.isNotEmpty()) {
            Fila("Categorías") {
                items(m.juegos, key = { it.id }) { j -> TarjetaJuego(j, { m.abrir(Pantalla.PaginaJuego(j)) }) }
            }
        }
        if (m.directosPopulares.isNotEmpty()) {
            Texto("Directos más vistos", Modifier.padding(horizontal = 64.dp), tam = 20, peso = 600)
            Rejilla(m.directosPopulares, 4) { d, _ -> TarjetaDirecto(m, d) }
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
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 32.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 64.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Miniatura(juego.caratula, Modifier.width(60.dp).height(80.dp), radio = 8)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto(juego.nombre, tam = 28, peso = 700, fuente = Grotesk, lineas = 1)
                Texto(
                    when {
                        directos == null -> "Cargando directos…"
                        directos!!.isEmpty() -> "Ahora mismo no hay directos en esta categoría"
                        else -> "${cifra(juego.espectadores)} personas viendo esta categoría"
                    },
                    tam = 15, color = Col.Texto3,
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
    var resultados by remember { mutableStateOf<List<Canal>>(emptyList()) }
    var buscando by remember { mutableStateOf(false) }

    LaunchedEffect(texto) {
        if (texto.trim().length < 2) {
            resultados = emptyList()
            buscando = false
            return@LaunchedEffect
        }
        buscando = true
        delay(500) // se espera a que se deje de escribir
        resultados = try {
            m.repo.buscarCanales(texto.trim())
        } catch (e: Exception) {
            emptyList()
        }
        buscando = false
    }

    Row(Modifier.fillMaxSize().padding(start = 64.dp), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
        // Teclado propio: con el mando es más cómodo y fiable que el del sistema.
        Column(Modifier.width(366.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Texto("Buscar canales", tam = 28, peso = 700, fuente = Grotesk)
            Row(
                Modifier.fillMaxWidth().height(52.dp).background(Col.Superficie, RoundedCornerShape(12.dp))
                    .border(1.dp, Col.Borde, RoundedCornerShape(12.dp)).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icono(Ico.Lupa, Col.Texto3, 18)
                Texto(texto.ifEmpty { "Escribe con el teclado de abajo" }, tam = 18, peso = if (texto.isEmpty()) 400 else 600,
                    color = if (texto.isEmpty()) Col.Texto3 else Col.Texto, lineas = 1)
            }
            teclas.chunked(7).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    fila.forEach { t -> Tecla(t, Modifier.width(47.dp)) { if (texto.length < 25) texto += t } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tecla("Espacio", Modifier.width(153.dp)) { if (texto.isNotEmpty() && texto.length < 25) texto += " " }
                Tecla("Borrar", Modifier.width(100.dp)) { texto = texto.dropLast(1) }
                Tecla("Vaciar", Modifier.width(100.dp)) { texto = "" }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 40.dp, end = 48.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Texto(
                when {
                    texto.trim().length < 2 -> "Escribe al menos dos letras del nombre del canal"
                    buscando -> "Buscando «${texto.trim()}»…"
                    resultados.isEmpty() -> "No hay canales que se llamen así"
                    else -> "${resultados.size} canales"
                },
                tam = 17, color = Col.Texto3,
            )
            resultados.chunked(4).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    fila.forEach { c ->
                        TarjetaCanal(c, nota = if (c.enDirecto) "En directo" else null, onClick = { m.abrir(Pantalla.PaginaCanal(c)) })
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
    val escala = escalaInteractiva(enfocado, fuente, 1.06f)
    Box(
        modifier.graphicsLayer { scaleX = escala; scaleY = escala }.height(44.dp).background(fondo, RoundedCornerShape(9.dp))
            .onFocusChanged { enfocado = it.isFocused }
            .clickable(interactionSource = fuente, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Texto(if (texto.length == 1) texto.uppercase() else texto, tam = if (texto.length == 1) 17 else 14, peso = 600,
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
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 32.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 64.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(Col.Superficie)) {
                if (!canal.logo.isNullOrBlank()) {
                    AsyncImage(model = imagen(canal.logo), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto(canal.nombre, tam = 28, peso = 700, fuente = Grotesk, lineas = 1)
                Texto(
                    when {
                        directo != null -> "En directo ahora · ${cifra(directo!!.espectadores)} viendo"
                        videos == null -> "Cargando…"
                        else -> "No está emitiendo ahora"
                    },
                    tam = 15, color = if (directo != null) Col.RojoDirecto else Col.Texto3,
                )
            }
        }
        val vivo = directo
        if (vivo != null) {
            Fila("En directo") { item { TarjetaDirecto(m, vivo, foco = foco) } }
        }
        val lista = videos.orEmpty()
        if (lista.isNotEmpty()) {
            Fila("Directos anteriores") {
                items(lista.size, key = { lista[it].id }) { i ->
                    TarjetaVod(m, lista[i], foco = if (i == 0 && vivo == null) foco else null, conCanal = false)
                }
            }
        } else if (videos != null) {
            Texto("Este canal no tiene directos guardados", Modifier.padding(horizontal = 64.dp), tam = 15, color = Col.Texto3)
        }
        if (clips.isNotEmpty()) {
            Fila("Clips del último mes") {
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

// ---------- Ajustes ----------

@Composable
private fun Ajustes(m: Modelo) {
    val context = LocalContext.current
    var hevc by remember { mutableStateOf(m.repo.permitirHevc) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 64.dp, end = 64.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Texto("Ajustes", tam = 28, peso = 700, fuente = Grotesk)
        FilaAjuste(
            "Cuenta de Twitch",
            if (m.usuario != null) "Sesión iniciada como ${m.usuario}. Hace falta para ver en 1440p y tus canales seguidos."
            else "Sin sesión. Inicia sesión para ver en 1440p y tus canales seguidos.",
            if (m.usuario != null) "Cerrar sesión" else "Iniciar sesión",
        ) { if (m.usuario != null) m.cerrarSesion() else m.abrir(Pantalla.Sesion) }
        FilaAjuste(
            "Servidor de grabaciones",
            when {
                !m.servidorConfigurado -> AccesoServidor.SIN_CONFIGURAR
                m.servidorOk == null || m.resumenServidor == null -> "Comprobando…"
                else -> m.resumenServidor!!.let { "${it.titulo}. ${it.detalle}" }
            },
            if (m.servidorConfigurado) "Cambiar" else "Poner servidor",
        ) { m.abrir(Pantalla.Servidor) }
        val v = m.actualizacion
        val progreso = m.progresoActualizacion
        FilaAjuste(
            "Actualizaciones",
            when {
                progreso != null -> "Descargando la versión ${v?.numero}… ${(progreso * 100).toInt()} %. " +
                    "Al instalarse, Reswitch se cerrará: vuelve a abrirla desde el inicio de la tele."
                v != null -> "Hay una versión nueva: ${v.numero} (tienes la ${Actualizador.actual})."
                else -> "Tienes la versión ${Actualizador.actual}, la última publicada."
            },
            when {
                progreso != null -> "Descargando…"
                v != null -> "Actualizar"
                else -> "Comprobar"
            },
        ) { if (v != null) m.instalarActualizacion() else m.buscarActualizacion() }
        FilaAjuste(
            "Vídeo en 1440p (HEVC y AV1)",
            if (hevc) "Activado. Desactívalo solo si el vídeo va a saltos en esta tele."
            else "Desactivado: la calidad máxima es 1080p. Actívalo para ver en 1440p.",
            if (hevc) "Desactivar" else "Activar",
        ) {
            hevc = !hevc
            m.repo.permitirHevc = hevc
        }
        FilaAjuste(
            "Todos los ajustes",
            "Chat, emotes, reproductor, listas, descargas, copia de seguridad… Los ajustes completos de Reswitch.",
            "Abrir ajustes",
        ) { context.startActivity(Intent(context, AjustesActivity::class.java)) }
        FilaAjuste(
            "Xtra clásico",
            "La interfaz original de Xtra, para lo que aún no está en esta: descargas, marcadores y escribir en el chat.",
            "Abrir",
        ) { context.startActivity(Intent(context, MainActivity::class.java)) }
        Texto(
            "Reswitch ${Actualizador.actual} · basada en Xtra (AGPL-3.0) · código en github.com/${Actualizador.REPOSITORIO}",
            Modifier.padding(top = 6.dp), tam = 13, color = Col.Texto3,
        )
    }
}

@Composable
private fun FilaAjuste(titulo: String, detalle: String, accion: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Col.Superficie, RoundedCornerShape(14.dp))
            .border(1.dp, Col.Borde, RoundedCornerShape(14.dp)).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Texto(titulo, tam = 18, peso = 600)
            Texto(detalle, tam = 14, color = Col.Texto3, interlineado = 1.35f)
        }
        Boton(accion, onClick, Modifier.width(190.dp), alto = 46, tam = 15)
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
            tam = 15, color = Col.Texto3, alinear = TextAlign.Center,
        )
        Boton("Cancelar", { m.volver() }, foco = foco)
    }
}
