package com.github.andreyasadchy.xtra.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.github.andreyasadchy.xtra.ui.chat.ChatFragment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * El chat de Xtra junto al reproductor, el mismo en la tele (`PantallaReproductor`) y el móvil (`CaraMovil`): qué chat
 * se abre para cada vídeo, los datos del VOD que llegan aparte y cómo lo mueve el reproductor en un VOD.
 */
object ChatReproductor {
    /** El chat del vídeo de [e]: el del directo o el del VOD (con su [canalId]); los clips no llevan chat. */
    fun nuevo(e: EstadoReproductor, canalId: String?): ChatFragment? = when (val m = e.medio) {
        is Medio.EnVivo -> ChatFragment.newInstance(m.directo.canalId, m.directo.canalLogin, m.directo.canalNombre, m.directo.id)
        // El último número es un desfase fijo (para vídeos recortados), no la posición: siempre cero.
        is Medio.Vod -> ChatFragment.newInstance(canalId, m.video.canalLogin, m.video.id, m.video.creado, 0)
        is Medio.Recorte -> null
    }
}

/** Lo que llega aparte de un VOD: el canal (para el chat) y las miniaturas de la barra; [listo] cuando ya se pidió. */
class ExtrasVod(canal: String?, listo: Boolean) {
    var canalId by mutableStateOf(canal)
    var listo by mutableStateOf(listo)
    var vista by mutableStateOf<VistaPrevia?>(null)
}

/** Pide a Twitch lo que falta del VOD [vod] (nada si no es un VOD). */
@Composable
fun extrasVod(repo: Repositorio, vod: Video?): ExtrasVod {
    val extras = remember(vod?.id) { ExtrasVod(vod?.canalId, vod == null) }
    LaunchedEffect(vod?.id) {
        if (vod == null) return@LaunchedEffect
        val (canal, previa) = try {
            repo.extrasVideo(vod.id)
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            null to null
        }
        if (extras.canalId == null) extras.canalId = canal
        extras.vista = previa
        extras.listo = true
    }
    return extras
}

/**
 * El chat de un VOD lo mueve el reproductor: se le avisa al saltar o cambiar de velocidad y, mientras [activo], se le
 * pide que arranque (el fragmento tarda un poco en estar listo y la orden solo vale la primera vez que le llega).
 */
@Composable
fun MoverChatVod(e: EstadoReproductor, activo: Boolean, chat: () -> ChatFragment?) {
    val esVod = e.medio is Medio.Vod
    DisposableEffect(e) {
        if (esVod) {
            e.alSaltar = { pos -> chat()?.updatePosition(pos) }
            e.alCambiarVelocidad = { v -> chat()?.updateSpeed(v) }
        }
        onDispose {
            e.alSaltar = null
            e.alCambiarVelocidad = null
        }
    }
    LaunchedEffect(activo, esVod) {
        if (esVod && activo) {
            while (true) {
                delay(1200)
                if (!e.cargando) chat()?.startReplayChatLoad()
            }
        }
    }
}
