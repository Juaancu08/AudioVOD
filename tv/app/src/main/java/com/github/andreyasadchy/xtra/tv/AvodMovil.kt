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
import com.github.andreyasadchy.xtra.model.VideoQuality
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * AudioVOD en la interfaz de móvil (la de Xtra): el audio del servidor en el reproductor, la señal de qué audio suena
 * y la etiqueta «Audio completo» en las listas de vídeos.
 *
 * Xtra llama a [preparar] justo antes de cargar un VOD. Si el servidor tiene la grabación de ese directo, se devuelve
 * una dirección «avod://» con la lista de Twitch y nuestra pista de audio dentro; si no, null y Xtra sigue como siempre.
 * [fabrica] envuelve la fuente de datos de Xtra para que entienda esas direcciones. Si la grabación tiene huecos, en
 * ellos suena el audio de Twitch, igual que en la tele: [vigilar] mira el vídeo mientras avanza y, con [alAvanzar],
 * cambia de lista al entrar y al salir de cada hueco (también en «solo audio»). Si el reproductor falla con nuestro
 * audio (el servidor se ha caído), [sinServidor] dice cómo seguir con el de Twitch (también su «solo audio», con
 * [calidadesSinServidor]). Al restaurar el
 * reproductor tras cerrarse la app, [perdida] dice si lo guardado por Xtra era nuestro y hay que volver a [preparar].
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

    private fun cambiarSuena(valor: Pair<String, Suena>?) {
        _suena.value = valor
        Depuracion.modo = valor?.second?.name.orEmpty()
    }

    @Volatile
    private var actual: FuenteAvod.Contenido? = null

    /** Si la grabación del VOD preparado (su id) recupera todos los tramos silenciados. */
    @Volatile
    private var completo: Pair<String, Boolean>? = null

    /**
     * El texto de la señal del reproductor: «Audio de Twitch» si suena Twitch; «Audio completo» si suena la grabación y
     * recupera todos los tramos silenciados ([completo]); si no, ninguno (lo dice la leyenda, como en la tele).
     */
    internal fun textoSenal(suena: Suena?, completo: Boolean): String? = when (suena) {
        null -> null
        Suena.SERVIDOR -> if (completo) suena.texto else null
        Suena.TWITCH -> suena.texto
    }

    /** Una lista entera (imagen y sonido) y su variante de solo audio, si la hay. */
    private class Listas(val completa: String, val soloAudio: String?)

    /** Lo preparado para el VOD que suena: qué toca en cada momento y las listas con nuestro audio y con el de Twitch. */
    private class Preparado(val videoId: String, val eleccion: EleccionAudio, val servidor: Listas, val twitch: Listas)

    /** Un cambio de lista: [cargar] es la que se carga ahora y [completa], la lista entera del mismo audio. */
    class Cambio(val cargar: String, val completa: String)

    @Volatile
    private var preparado: Preparado? = null

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** El índice del servidor, guardado unos minutos y ligado a la dirección con la que se pidió. */
    private class Indice(val servidor: String, val hora: Long, val grabaciones: List<Grabacion>)

    @Volatile
    private var indice: Indice? = null

    @Volatile
    private var pidiendo: Pair<String, Deferred<List<Grabacion>>>? = null

    fun fabrica(base: DataSource.Factory): DataSource.Factory = FuenteAvod.Fabrica(base) { actual }

    private val principal = android.os.Handler(android.os.Looper.getMainLooper())
    private val juntador = Saltos.Juntador({ android.os.SystemClock.elapsedRealtime() }) { ms, accion ->
        val r = Runnable(accion)
        principal.postDelayed(r, ms)
        ({ principal.removeCallbacks(r) })
    }

    /** Los botones de 10 s del reproductor del móvil: los toques seguidos se juntan en un solo salto (Saltos). */
    fun saltar(player: androidx.media3.common.Player, deltaMs: Long) {
        if (!player.isCommandAvailable(androidx.media3.common.Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) return
        Depuracion.pulsacion(deltaMs)
        val video = player.currentMediaItem
        juntador.saltar(deltaMs, player.currentPosition) { destino ->
            // Si entretanto se cambió de vídeo, el salto pendiente ya no vale.
            if (player.currentMediaItem != video) return@saltar
            val fin = player.duration
            player.seekTo(if (fin > 0) destino.coerceIn(0, fin) else destino.coerceAtLeast(0))
        }
    }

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

    /**
     * Alguna de las listas [urls] que Xtra tiene guardadas para el VOD [videoId] (la cargada y las de sus calidades) es
     * nuestra, pero no hay nada preparado para él: pasa al restaurar el reproductor tras cerrarse la app, porque Xtra
     * guarda esas listas y lo nuestro solo vive en memoria. También si se cerró en un hueco: la cargada era la de Twitch,
     * pero el «solo audio» de las calidades es el nuestro. Hay que volver a pedir la de Twitch y llamar a [preparar],
     * como al abrir el vídeo.
     */
    fun perdida(videoId: String?, urls: List<String?>): Boolean =
        urls.any { it?.startsWith("${FuenteAvod.ESQUEMA}://") == true } && preparado?.videoId != videoId

    /**
     * Al preparar el VOD [videoId] el servidor no responde: se avisa solo si se sabe que tiene grabación, porque se está
     * [restaurando] uno que sonaba con ella o porque está en las grabaciones [conocidas]. Si no, puede que no la tenga y
     * suena Twitch sin más, como siempre.
     */
    internal fun avisarSinServidor(videoId: String, restaurando: Boolean, conocidas: List<Grabacion>?): Boolean =
        restaurando || conocidas?.any { it.vodId == videoId } == true

    /**
     * Prepara el VOD [videoId]. Devuelve la lista con nuestro audio, con la que hay que cargarlo en vez de la de Twitch
     * ([urlTwitch]), o null si no hay grabación. Si el servidor no responde y se sabe que el vídeo tiene grabación
     * ([avisarSinServidor]), se llama a [avisar], como en la tele.
     */
    suspend fun preparar(
        context: Context, videoId: String, urlTwitch: String,
        restaurando: Boolean = false, avisar: () -> Unit = {},
    ): String? {
        cambiarSuena(null)
        actual = null
        completo = null
        preparado = null
        val grabacion = try {
            conAudio(context, videoId, urlTwitch)
        } catch (e: Exception) {
            Log.w("AudioVOD", "sin audio del servidor para el vídeo $videoId", e)
            if (avisarSinServidor(videoId, restaurando, conocidas(context))) avisar()
            null
        }
        if (grabacion == null) {
            cambiarSuena(videoId to Suena.TWITCH)
            return null
        }
        val (huecos, soloAudioTwitch) = grabacion
        return elegir(videoId, huecos, FuenteAvod.URI_MAESTRA, FuenteAvod.URI_AUDIO, urlTwitch, soloAudioTwitch)
    }

    /**
     * Deja preparada la grabación en [actual] y devuelve sus huecos y la pista de solo audio de Twitch; null si no se
     * puede usar.
     */
    private suspend fun conAudio(context: Context, videoId: String, urlTwitch: String): Pair<List<Tramo>, String?>? {
        val repo = Repositorio(context.applicationContext)
        if (repo.servidor.isBlank()) return null
        val grabacion = grabaciones(context).firstOrNull { it.vodId == videoId } ?: return null
        val analisis = repo.analizarVod(urlTwitch)
        // El reproductor de Xtra solo admite nuestra pista dentro de la lista de Twitch (sin el modo combinado de la tele).
        if (analisis.discontinuidades) return null
        val audio = AudioServidor.preparar(repo, grabacion, analisis.duracion) ?: return null
        val maestra = audio.maestra(analisis, conSoloAudio = true) ?: return null
        actual = audio.contenido(maestra)
        // La señal «Audio completo», solo si la grabación recupera todos los tramos silenciados (como en la tele).
        completo = videoId to CaraReproductor.audioCompleto(CaraReproductor.tramos(analisis.tramos, true, audio.huecos))
        return audio.huecos to ListasHls.soloAudio(analisis.maestra)
    }

    /**
     * Apunta lo preparado y devuelve la lista con la que empezar: siempre la nuestra, para que Xtra saque de ella sus
     * calidades y su «solo audio» sea el de la grabación. Si se empieza en un hueco, [vigilar] cambia enseguida.
     */
    internal fun elegir(
        videoId: String, huecos: List<Tramo>, urlServidor: String, soloAudioServidor: String?,
        urlTwitch: String, soloAudioTwitch: String?,
    ): String {
        preparado = Preparado(videoId, EleccionAudio(huecos), Listas(urlServidor, soloAudioServidor), Listas(urlTwitch, soloAudioTwitch))
        cambiarSuena(videoId to Suena.SERVIDOR)
        return urlServidor
    }

    /**
     * Se llama mientras avanza el VOD [videoId] (también tras un salto), con la lista que está [cargada]. Si entra en un
     * hueco de la grabación devuelve la lista de Twitch, y al salir de él la nuestra, para cargarla en el mismo punto: la
     * de solo audio si es lo que suena. Si no hay que cambiar, null.
     */
    fun alAvanzar(videoId: String?, posicionMs: Long, cargada: String?): Cambio? {
        val p = preparado ?: return null
        val (video, suena) = _suena.value ?: return null
        if (video != videoId || p.videoId != videoId) return null
        // Lo decide lo mismo que en la tele (`EleccionAudio`).
        if (!p.eleccion.hayQueCambiar(posicionMs, suena == Suena.SERVIDOR)) return null
        val toca = if (suena == Suena.SERVIDOR) Suena.TWITCH else Suena.SERVIDOR
        Log.i("AudioVOD", "${if (toca == Suena.SERVIDOR) "fin del hueco" else "hueco"} en el segundo ${posicionMs / 1000}: suena ${if (toca == Suena.SERVIDOR) "la grabación" else "Twitch"}")
        cambiarSuena(video to toca)
        val destino = if (toca == Suena.SERVIDOR) p.servidor else p.twitch
        val soloAudio = cargada != null && (cargada == p.servidor.soloAudio || cargada == p.twitch.soloAudio)
        return Cambio(if (soloAudio) destino.soloAudio ?: destino.completa else destino.completa, destino.completa)
    }

    /**
     * Mientras [sigue] y el VOD [videoId] sea el preparado, cada medio segundo mira si entra o sale de un hueco de la
     * grabación y, si toca, llama a [cambiar]. No empieza hasta que el reproductor está [listo]. Null si no hay huecos.
     */
    fun vigilar(
        alcance: CoroutineScope, videoId: String?, sigue: () -> Boolean, listo: () -> Boolean,
        posicion: () -> Long?, cargada: () -> String?, cambiar: (Cambio) -> Unit,
    ): Job? {
        val p = preparado?.takeIf { it.videoId == videoId && it.eleccion.conHuecos } ?: return null
        return alcance.launch {
            while (sigue() && preparado === p) {
                delay(500)
                if (!listo()) continue
                val ms = posicion() ?: break
                alAvanzar(videoId, ms, cargada())?.let(cambiar)
            }
        }
    }

    /**
     * Seguir con Twitch tras caerse el servidor: [cargar] es lo que se carga ahora (su «solo audio» si sonaba el
     * nuestro), [completa] la lista entera, y [soloAudio] la pista de solo audio de Twitch, que pasa a ser el «Solo
     * audio» de las calidades ([calidadesSinServidor]).
     */
    class Caida(val cargar: String, val completa: String, val soloAudio: String?)

    /**
     * El reproductor ha fallado con la lista [cargada]. Si sonaba el audio del servidor, se deja hasta el final del vídeo
     * y se dice cómo seguir con el de Twitch; si no, null (el fallo no es nuestro y Xtra sigue como siempre).
     */
    fun sinServidor(videoId: String?, cargada: String?): Caida? {
        val (video, suena) = _suena.value ?: return null
        // Solo si lo preparado es el vídeo que suena ahora: si no, la lista de Twitch sería la de otro vídeo.
        val p = preparado?.takeIf { it.videoId == videoId } ?: return null
        if (video != videoId || !p.eleccion.caer(suena == Suena.SERVIDOR)) return null
        Log.w("AudioVOD", "el audio del servidor ha fallado en el vídeo $video: se sigue con el de Twitch")
        // Sin nada preparado, si Xtra restaura nuestras listas se vuelve a preparar (`perdida`) y deja de vigilar huecos.
        preparado = null
        cambiarSuena(video to Suena.TWITCH)
        val soloAudio = cargada != null && cargada == p.servidor.soloAudio
        return Caida(if (soloAudio) p.twitch.soloAudio ?: p.twitch.completa else p.twitch.completa, p.twitch.completa, p.twitch.soloAudio)
    }

    /**
     * Las calidades de Xtra salen de nuestra lista, así que su «Solo audio» es la pista de la grabación: tras la [caida]
     * pasa a ser la de Twitch (si no, elegirlo dejaba el reproductor en «Error del reproductor»). Las demás no cambian.
     */
    fun calidadesSinServidor(calidades: List<VideoQuality>?, caida: Caida): List<VideoQuality>? = calidades?.map { q ->
        if (q.name != VideoQuality.AUDIO_ONLY_QUALITY) q
        else VideoQuality(q.name, q.resolution, q.frameRate, q.bitrate, q.codecs, caida.soloAudio)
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
                        val texto = textoSenal(audio, completo?.takeIf { it.first == videoId }?.second == true)
                        vista.isVisible = texto != null
                        if (texto != null) vista.text = texto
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
