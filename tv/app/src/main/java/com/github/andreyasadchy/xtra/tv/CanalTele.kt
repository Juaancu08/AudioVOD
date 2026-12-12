package com.github.andreyasadchy.xtra.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

/*
 * La página de un canal en la tele (lámina `TeleCanal`): su directo, los directos anteriores y los clips del último mes.
 */

// ---------- Página de un canal: directo, clips y directos anteriores ----------

@Composable
fun PantallaCanal(m: Modelo, canal: Canal) {
    var videos by remember { mutableStateOf<List<Video>?>(null) }
    var clips by remember { mutableStateOf<List<Clip>>(emptyList()) }
    var directo by remember { mutableStateOf<Directo?>(null) }
    val foco = remember { FocusRequester() }
    val retorno = LocalRetorno.current
    LaunchedEffect(canal.login) {
        m.inicio.recargarRecientes()
        // `intento`: un fallo deja la fila vacía; salir de la pantalla (la cancelación) no se toma por un fallo (R28).
        directo = DatosInicio.intento { m.repo.directoDe(canal.login) }
        videos = DatosInicio.intento { m.repo.videosDeCanal(canal) } ?: emptyList()
        delay(80)
        if (retorno?.hayPendiente() != true) pedirFoco(foco, VECES_FOCO, 60, esperarAntes = false)
        clips = DatosInicio.intento { m.repo.clipsDeCanal(canal) } ?: emptyList()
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
