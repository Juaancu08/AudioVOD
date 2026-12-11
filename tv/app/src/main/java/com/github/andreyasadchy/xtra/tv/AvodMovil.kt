package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.view.View
import androidx.core.view.isVisible
import com.github.andreyasadchy.xtra.R
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Las grabaciones del servidor: el índice, guardado unos minutos ([grabaciones], [conocidas]), que usan el Inicio de la
 * tele y del móvil, el motor del reproductor al abrir un VOD (`ReglasMotor.grabacion`) y «Servidor y aparatos»; y, en el
 * móvil, la etiqueta «Audio completo» de las tarjetas de VOD de las listas de Xtra ([etiquetar]). El audio del servidor en el reproductor lo decide el motor (`EstadoReproductor`,
 * `AudioServidor`, `EleccionAudio`), el mismo en la tele y el móvil.
 */
object AvodMovil {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** El índice del servidor, guardado unos minutos y ligado a la dirección con la que se pidió. */
    private class Indice(val servidor: String, val hora: Long, val grabaciones: List<Grabacion>)

    @Volatile
    private var indice: Indice? = null

    @Volatile
    private var pidiendo: Pair<String, Deferred<List<Grabacion>>>? = null

    /**
     * Las grabaciones del servidor. Se reutiliza lo pedido hace menos de cinco minutos salvo con [nuevo].
     * Lanza una excepción si no hay servidor o no responde.
     */
    suspend fun grabaciones(context: Context, nuevo: Boolean = false): List<Grabacion> {
        val repo = Repositorio(context.applicationContext)
        val servidor = repo.servidor
        val guardado = indice
        if (!nuevo && guardado != null && guardado.servidor == servidor && System.currentTimeMillis() - guardado.hora < 5 * 60_000) {
            return guardado.grabaciones
        }
        // Con el servidor caído, las tarjetas no lo vuelven a pedir hasta pasado un minuto.
        val caido = fallo
        if (!nuevo && caido != null && caido.first == servidor && System.currentTimeMillis() - caido.second < 60_000) {
            throw IOException("El servidor no responde")
        }
        // Varias tarjetas de una lista lo piden a la vez: se hace una sola petición.
        val enCurso = synchronized(this) {
            pidiendo?.takeIf { it.first == servidor && it.second.isActive && !nuevo }?.second
                ?: alcance.async { repo.indice() }.also { pidiendo = servidor to it }
        }
        val lista = try {
            enCurso.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fallo = servidor to System.currentTimeMillis()
            throw e
        }
        fallo = null
        indice = Indice(servidor, System.currentTimeMillis(), lista)
        return lista
    }

    @Volatile
    private var fallo: Pair<String, Long>? = null

    /** Las grabaciones ya conocidas, sin pedir nada; null si no se han pedido aún con el servidor de ahora. */
    internal fun conocidas(context: Context): List<Grabacion>? {
        val guardado = indice ?: return null
        return guardado.grabaciones.takeIf { guardado.servidor == Repositorio(context.applicationContext).servidor }
    }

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
            if (System.currentTimeMillis() - (indice?.hora ?: 0) < 5 * 60_000) return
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
