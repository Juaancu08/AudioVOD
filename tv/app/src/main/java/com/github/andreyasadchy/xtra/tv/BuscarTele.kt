package com.github.andreyasadchy.xtra.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/*
 * La pestaña Buscar de la tele (lámina `TeleBuscar`): el teclado propio para el mando y los canales encontrados.
 */

// ---------- Buscar ----------

private val teclas = "abcdefghijklmnñopqrstuvwxyz0123456789_".map { it.toString() }

@Composable
internal fun Buscar(m: Modelo) {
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
        // Salir a mitad (la cancelación) no borra lo que se había encontrado: solo un fallo de verdad (R28).
        resultados = DatosInicio.intento { m.repo.buscarCanales(buscado) } ?: emptyList()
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
