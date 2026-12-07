package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import com.github.andreyasadchy.xtra.R
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * AudioVOD en la interfaz de móvil (la de Xtra): el audio del servidor en el reproductor, la señal de qué audio suena
 * y la etiqueta «Audio completo» en las listas de vídeos.
 *
 * Xtra llama a [preparar] justo antes de cargar un VOD. Si el servidor tiene la grabación completa de ese directo, se
 * devuelve una dirección «avod://» con la lista de Twitch y nuestra pista de audio dentro; si no, null y Xtra sigue
 * como siempre. [fabrica] envuelve la fuente de datos de Xtra para que entienda esas direcciones. Si el reproductor
 * falla con nuestro audio (el servidor se ha caído), [sinServidor] da la lista de Twitch para seguir con su audio.
 */
@OptIn(UnstableApi::class)
object AvodMovil {

    /** Qué audio suena en un VOD. */
    enum class Suena(val texto: String) {
        SERVIDOR("Audio completo"),
        TWITCH("Audio de Twitch"),
    }

    /** Lo que suena en el último VOD preparado (su id y el audio); null mientras se prepara. */
    private val _suena = MutableStateFlow<Pair<String, Suena>?>(null)
    val suena: StateFlow<Pair<String, Suena>?> = _suena

    @Volatile
    private var actual: FuenteAvod.Contenido? = null

    @Volatile
    private var urlTwitch: String? = null

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** El índice del servidor, guardado unos minutos y ligado a la dirección con la que se pidió. */
    private class Indice(val servidor: String, val hora: Long, val grabaciones: List<Grabacion>)

    @Volatile
    private var indice: Indice? = null

    @Volatile
    private var pidiendo: Pair<String, Deferred<List<Grabacion>>>? = null

    fun fabrica(base: DataSource.Factory): DataSource.Factory = FuenteAvod.Fabrica(base) { actual }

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
    private fun conocidas(context: Context): List<Grabacion>? {
        val guardado = indice ?: return null
        return guardado.grabaciones.takeIf { guardado.servidor == Repositorio(context.applicationContext).servidor }
    }

    suspend fun preparar(context: Context, videoId: String, urlTwitch: String): String? {
        _suena.value = null
        actual = null
        this.urlTwitch = urlTwitch
        val url = try {
            conAudio(context, videoId, urlTwitch)
        } catch (e: Exception) {
            Log.w("AudioVOD", "sin audio del servidor para el vídeo $videoId", e)
            null
        }
        _suena.value = videoId to (if (url != null) Suena.SERVIDOR else Suena.TWITCH)
        return url
    }

    private suspend fun conAudio(context: Context, videoId: String, urlTwitch: String): String? {
        val repo = Repositorio(context.applicationContext)
        if (repo.servidor.isBlank()) return null
        val grabacion = grabaciones(context).firstOrNull { it.vodId == videoId } ?: return null
        val analisis = repo.analizarVod(urlTwitch)
        if (analisis.discontinuidades) return null
        val lista = repo.listaHls(grabacion, repo.info(grabacion), analisis.duracion) ?: return null
        // En el móvil solo se usa la grabación si está entera: con huecos, mejor el audio de Twitch.
        if (lista.huecos.isNotEmpty()) return null
        val maestra = repo.maestraConAudio(analisis.maestra, FuenteAvod.URI_AUDIO, conSoloAudio = true) ?: return null
        actual = FuenteAvod.Contenido(
            mapOf("maestra.m3u8" to maestra.toByteArray(), "audio.m3u8" to lista.texto.toByteArray()),
            repo.servidor,
            lista.marcas,
        )
        return FuenteAvod.URI_MAESTRA
    }

    /**
     * El reproductor ha fallado. Si sonaba el audio del servidor, se deja y se devuelve la lista de Twitch para seguir
     * con su audio; si no, null (el fallo no es nuestro y Xtra sigue como siempre).
     */
    fun sinServidor(videoId: String?): String? {
        val (video, suena) = _suena.value ?: return null
        // Solo si lo preparado es el vídeo que suena ahora: si no, la lista de Twitch sería la de otro vídeo.
        if (suena != Suena.SERVIDOR || video != videoId) return null
        val url = urlTwitch ?: return null
        Log.w("AudioVOD", "el audio del servidor ha fallado en el vídeo $video: se sigue con el de Twitch")
        _suena.value = video to Suena.TWITCH
        return url
    }

    /** Enseña en [vista] qué audio suena en el VOD [videoId] mientras [dueno] está a la vista. */
    fun senal(vista: TextView, dueno: LifecycleOwner, videoId: String?) {
        (vista.getTag(ETIQUETA_TRABAJO) as? Job)?.cancel()
        vista.isVisible = false
        if (videoId.isNullOrBlank()) return
        vista.setTag(
            ETIQUETA_TRABAJO,
            dueno.lifecycleScope.launch {
                dueno.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    suena.collect { s ->
                        val audio = s?.takeIf { it.first == videoId }?.second
                        vista.isVisible = audio != null
                        if (audio != null) vista.text = audio.texto
                    }
                }
            },
        )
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

    private val ETIQUETA_TRABAJO = R.id.audiovod_trabajo
    private val ETIQUETA_VIDEO = R.id.audiovod_video
}
