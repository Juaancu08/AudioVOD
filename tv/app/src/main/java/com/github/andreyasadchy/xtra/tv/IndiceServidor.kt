package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.view.View
import androidx.core.view.isVisible
import com.github.andreyasadchy.xtra.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Las grabaciones del servidor: el índice, guardado unos minutos ([grabaciones], [conocidas]; la regla, en
 * [GuardaIndice]), que usan el Inicio de la tele y del móvil, el motor del reproductor al abrir un VOD
 * (`ReglasMotor.grabacion`) y «Servidor y aparatos»; y, en el móvil, la etiqueta «Audio completo» de las tarjetas de VOD
 * de las listas de Xtra ([etiquetar]). El audio del servidor en el reproductor lo decide el motor (`EstadoReproductor`,
 * `AudioServidor`, `EleccionAudio`), el mismo en la tele y el móvil.
 */
object IndiceServidor {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val guarda = GuardaIndice(alcance)

    /**
     * Las grabaciones del servidor. Se reutiliza lo pedido hace menos de cinco minutos salvo con [nuevo].
     * Lanza una excepción si no hay servidor o no responde.
     */
    suspend fun grabaciones(context: Context, nuevo: Boolean = false): List<Grabacion> {
        val repo = Repositorio(context.applicationContext)
        return guarda.grabaciones(repo.servidor, nuevo) { repo.indice() }
    }

    /** Las grabaciones ya conocidas, sin pedir nada; null si no se han pedido aún con el servidor de ahora. */
    internal fun conocidas(context: Context): List<Grabacion>? =
        guarda.conocidas(Repositorio(context.applicationContext).servidor)

    /** En una tarjeta de la lista de vídeos: [vista] se ve si el VOD [videoId] tiene grabación en el servidor. */
    fun etiquetar(vista: View, videoId: String?) {
        vista.setTag(ETIQUETA_VIDEO, videoId)
        val context = vista.context
        if (videoId.isNullOrBlank() || Repositorio(context.applicationContext).servidor.isBlank()) {
            vista.isVisible = false
            return
        }
        val conocidas = conocidas(context)
        if (conocidas != null) {
            vista.isVisible = conocidas.any { it.vodId == videoId }
            // Si la lista guardada es vieja, se pide otra sin esperar; la tarjeta se corrige al llegar.
            if (System.currentTimeMillis() - guarda.hora < GuardaIndice.GUARDADO_MS) return
        } else {
            vista.isVisible = false
        }
        alcance.launch {
            val lista = try {
                grabaciones(context)
            } catch (e: Exception) {
                return@launch
            }
            withContext(Dispatchers.Main) {
                // La tarjeta puede haberse reutilizado para otro vídeo mientras tanto.
                if (vista.getTag(ETIQUETA_VIDEO) == videoId) vista.isVisible = lista.any { it.vodId == videoId }
            }
        }
    }

    private val ETIQUETA_VIDEO = R.id.audiovod_video
}
