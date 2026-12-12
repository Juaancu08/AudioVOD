package com.github.andreyasadchy.xtra.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/*
 * La pestaña Inicio de la tele (lámina `TeleInicio`): la portada (o su aviso) y las filas de grabaciones, directos y
 * vídeos, con el desplazamiento que deja a la vista la fila de antes al bajar. Los datos, en `DatosInicio`.
 */

// ---------- Inicio ----------

/** Las filas del Inicio, en el orden en que salen (para saber cuál va encima de cuál al bajar), con la portada delante. */
private val CLAVES_INICIO = listOf("portada", "audio", "seguidos", "videos", "populares")

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Inicio(m: Modelo, foco: FocusRequester, focoPendiente: Boolean, focoHecho: () -> Unit) {
    val portada = m.inicio.portada
    val video = portada?.video

    LaunchedEffect(video != null) {
        if (video != null && focoPendiente) {
            delay(80)
            pedirFoco(foco, VECES_FOCO, 60, esperarAntes = false)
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
            Portada(m, portada, foco = foco) {
                alcance.launch { desplaza.animateScrollTo(0) }
            }
        }

        // Sin servidor (sin configurar o sin conexión) no hay fila de grabaciones: lo dice el indicador de la cabecera
        // (`TeleCabecera`) y, sin vídeo que enseñar, la portada, con «Reintentar». La lámina `TeleInicio` no lleva otro aviso.
        if (ReglasInicio.filaGrabaciones(m.inicio.servidorConfigurado, m.inicio.elementos, m.inicio.cargando, m.inicio.servidorOk)) {
            Fila("audio", "Con audio completo") {
                items(m.inicio.elementos, key = { it.grabacion.canal + "/" + it.grabacion.carpeta }) { e -> TarjetaElemento(m, e, Modifier.animateItem()) }
                item(key = "proximo") {
                    TarjetaProximo(ReglasInicio.canalProximo(m.inicio.elementos))
                }
            }
        }
        if (m.inicio.directosSeguidos.isNotEmpty()) {
            Fila("seguidos", "En directo ahora · canales que sigues") {
                items(m.inicio.directosSeguidos, key = { "s" + it.canalLogin }) { d -> TarjetaDirecto(m, d, modifier = Modifier.animateItem(), fila = "seguidos") }
            }
        }
        if (m.inicio.videosSeguidos.isNotEmpty()) {
            Fila("videos", "Últimos directos de tus canales") {
                items(m.inicio.videosSeguidos, key = { "v" + it.id }) { v -> TarjetaVod(m, v, modifier = Modifier.animateItem()) }
            }
        }
        if (m.inicio.directosPopulares.isNotEmpty()) {
            Fila("populares", "Populares ahora en Twitch") {
                items(m.inicio.directosPopulares, key = { "p" + it.canalLogin }) { d -> TarjetaDirecto(m, d, modifier = Modifier.animateItem(), fila = "populares") }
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
private fun Portada(m: Modelo, portada: ReglasInicio.Portada?, foco: FocusRequester, alEnfocar: () -> Unit) {
    if (portada == null) {
        Box(Modifier.fillMaxWidth().height(220.dp).padding(horizontal = 64.dp), contentAlignment = Alignment.CenterStart) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val i = m.inicio
                when (ReglasInicio.aviso(i.usuario != null, false, i.servidorConfigurado, i.servidorOk, i.cargando, tele = true)) {
                    ReglasInicio.Aviso.SIN_SERVIDOR -> {
                        Texto("Bienvenido a Reswitch", tam = 26, peso = 700, fuente = Grotesk)
                        Texto(AccesoServidor.SIN_CONFIGURAR, tam = 17, color = Col.Texto2)
                        Boton("Reintentar", { i.reintentar() }, foco = foco, principal = true, icono = Ico.Reintentar)
                    }
                    ReglasInicio.Aviso.CARGANDO -> Texto("Cargando…", tam = 22, color = Col.Texto2)
                    ReglasInicio.Aviso.FALLO -> {
                        Texto(i.resumenServidor?.titulo ?: "No se ha podido conectar con el servidor de grabaciones", tam = 26, peso = 700, fuente = Grotesk)
                        Texto(i.resumenServidor?.detalle ?: "Comprueba la conexión a internet de la tele y vuelve a intentarlo.", tam = 17, color = Col.Texto2)
                        Boton("Reintentar", { i.reintentar() }, foco = foco, principal = true, icono = Ico.Reintentar)
                    }
                    ReglasInicio.Aviso.VACIO -> {
                        Texto("Todavía no hay grabaciones", tam = 26, peso = 700, fuente = Grotesk)
                        Texto("El servidor grabará el próximo directo en cuanto empiece.", tam = 17, color = Col.Texto2)
                    }
                    ReglasInicio.Aviso.ENTRAR, null -> Unit
                }
            }
        }
        return
    }
    val video = portada.video
    val elemento = portada.elemento
    Row(
        // Como poco el alto de la lámina; con insignia, barra de progreso y título en dos líneas crece, para no aplastar
        // los botones.
        Modifier.fillMaxWidth().heightIn(min = 280.dp).padding(horizontal = 64.dp),
        horizontalArrangement = Arrangement.spacedBy(44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Texto(
                portada.etiqueta,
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
                LaunchedEffect(elemento.grabacion, video.duracion, elemento.huecos == null) {
                    if (elemento.huecos == null) m.inicio.cargarHuecos(elemento.grabacion, video.duracion.toDouble())
                }
                // Contado como en el reproductor (`ReglasInicio.recuperado`); mientras no se sabe o sin servidor, nada.
                val r = ReglasInicio.recuperado(elemento, m.inicio.servidorOk)
                // El alto de la insignia se reserva siempre: la portada no salta al llegar los datos.
                Row(Modifier.height(34.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (r?.completo == true) InsigniaAudio()
                    r?.linea?.let { Texto(it, tam = 15, color = Col.Texto2, lineas = 1) }
                }
            }
            portada.progreso?.let { progreso ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BarraProgreso(progreso, Modifier.weight(1f))
                    Texto(portada.tiempo, tam = 14, color = Col.Texto2, tabular = true, lineas = 1)
                }
            }
            Row(
                // Al volver a los botones de la portada se enseña la portada entera, no solo el botón.
                Modifier.padding(top = 4.dp).onFocusChanged { if (it.hasFocus) alEnfocar() },
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (portada.continuar) {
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
