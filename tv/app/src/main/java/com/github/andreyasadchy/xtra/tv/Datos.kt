package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import com.github.andreyasadchy.xtra.BuildConfig
import com.github.andreyasadchy.xtra.XtraApp
import com.github.andreyasadchy.xtra.graphql.type.BroadcastType
import com.github.andreyasadchy.xtra.graphql.type.ClipsPeriod
import com.github.andreyasadchy.xtra.graphql.type.Language
import com.github.andreyasadchy.xtra.graphql.type.StreamSort
import com.github.andreyasadchy.xtra.graphql.type.VideoSort
import com.github.andreyasadchy.xtra.model.VideoPosition
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.tokenPrefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Una grabación de audio guardada en el servidor de AudioVOD. */
data class Grabacion(
    val canal: String,
    val carpeta: String,
    val inicio: Double,
    val vodId: String?,
    val enDirecto: Boolean,
)

data class Trozo(val nombre: String, val marca: Double, val tramas: Int)

data class InfoGrabacion(val ancla: Double, val dt: Double, val trozos: List<Trozo>)

/** Intervalo de tiempo del VOD, en segundos. */
data class Tramo(val inicio: Double, val fin: Double) {
    val duracion get() = fin - inicio
}

/** Lista HLS generada para el audio de una grabación, alineada con el tiempo del VOD. */
class ListaAudio(val texto: String, val huecos: List<Tramo>, val marcas: Map<String, Double>) {
    /** La misma lista como dirección «data:», para cargarla como fuente independiente. */
    val uriDatos: String
        get() = "data:application/vnd.apple.mpegurl;base64," + Base64.encodeToString(texto.toByteArray(), Base64.NO_WRAP)
}

/** Lo que se saca de las listas de Twitch de un VOD antes de reproducirlo. */
class AnalisisVod(
    val maestra: String,
    val tramos: List<Tramo>,
    val discontinuidades: Boolean,
    /** Calidades que existen pero que Twitch no nos da, con el motivo. */
    val negadas: List<Negada> = emptyList(),
    /** El permiso de reproducción que ha dado Twitch va a nombre de un usuario (hay sesión válida). */
    val conSesion: Boolean = false,
    /** Duración total del VOD según la lista, en segundos. */
    val duracion: Double = 0.0,
)

/** Calidad que existe pero no se puede elegir, con el motivo en claro. */
data class Negada(val nombre: String, val motivo: String)

data class Video(
    val id: String,
    val titulo: String,
    val canalLogin: String,
    val canalNombre: String,
    val canalLogo: String?,
    val duracion: Int,
    val miniatura: String?,
    val creado: String?,
    val juego: String?,
    val canalId: String? = null,
)

/** Hojas de miniaturas que Twitch genera para un VOD: una imagen cada [intervalo] segundos, en rejilla. */
class VistaPrevia private constructor(
    val intervalo: Int,
    val ancho: Int,
    val alto: Int,
    val columnas: Int,
    val filas: Int,
    val total: Int,
    val hojas: List<String>,
) {
    private val porHoja get() = columnas * filas

    /** La miniatura del instante [posMs], entre las que hay. */
    private fun indice(posMs: Long) =
        (posMs / 1000 / intervalo).coerceIn(0L, (minOf(total, porHoja * hojas.size) - 1).toLong()).toInt()

    /** En qué hoja está la miniatura de [posMs]. */
    fun hoja(posMs: Long) = indice(posMs) / porHoja

    /** Su sitio dentro de la hoja (de izquierda a derecha y de arriba abajo). */
    fun celda(posMs: Long) = indice(posMs) % porHoja

    companion object {
        /** Null si Twitch da una rejilla sin sentido (algo en 0 o sin hojas): sin miniaturas, en vez de dividir por cero (R28). */
        fun de(intervalo: Int, ancho: Int, alto: Int, columnas: Int, filas: Int, total: Int, hojas: List<String>): VistaPrevia? =
            if (listOf(intervalo, ancho, alto, columnas, filas, total).any { it <= 0 } || hojas.isEmpty()) null
            else VistaPrevia(intervalo, ancho, alto, columnas, filas, total, hojas)
    }
}

data class Canal(val login: String, val nombre: String, val logo: String?, val ultimoDirecto: String?, val enDirecto: Boolean = false)

/** Un directo en vivo. */
data class Directo(
    val id: String?,
    val canalLogin: String,
    val canalNombre: String,
    val canalLogo: String?,
    val canalId: String?,
    val titulo: String,
    val juego: String?,
    val miniatura: String?,
    val espectadores: Int,
    val inicio: String?,
)

data class Juego(val id: String, val nombre: String, val caratula: String?, val espectadores: Int)

data class Clip(
    val slug: String,
    val titulo: String,
    val canalNombre: String,
    val miniatura: String?,
    val duracion: Int,
    val vistas: Int,
    val juego: String?,
    val creado: String?,
    /** El usuario del canal, para abrirlo en el reproductor del móvil con su chat; null si no se sabe. */
    val canalLogin: String? = null,
)

data class Reciente(val video: Video, val posicion: Long, val visto: Long)

/**
 * Grabación del servidor junto con lo que Twitch sabe de su VOD. [huecos], los de su lista de audio (como en el
 * reproductor), solo se piden para la portada del Inicio (`DatosInicio.cargarHuecos`): null hasta entonces.
 */
data class Elemento(val grabacion: Grabacion, val video: Video?, val tramos: List<Tramo>?, val huecos: Huecos? = null)

/** Los huecos de una grabación en su VOD; [lista] null si no se puede colocar en él (`CaraReproductor.tramos`). */
data class Huecos(val lista: List<Tramo>?)

class Repositorio(private val context: Context) {

    private val xtra get() = (context.applicationContext as XtraApp).xtraModule
    private val propias = context.getSharedPreferences("audiovod_tv", Context.MODE_PRIVATE)

    /** Las preferencias de Xtra: van en «Guardar una copia» (las nuestras, `audiovod_tv`, no). */
    private val ajustesXtra get() = context.prefs()

    private val http get() = HTTP

    init {
        // La dirección que guardaba cada aparato hasta la 0.3.5 (con la clave detrás): ya no se usa, va dentro de la app
        if (propias.contains("servidor")) propias.edit { remove("servidor") }
        // «Audio de mi servidor» iba en `audiovod_tv` hasta la 0.5.0: pasa a las preferencias de Xtra, que van en la copia.
        if (propias.contains(SERVIDOR_ACTIVO)) {
            val antes = propias.getBoolean(SERVIDOR_ACTIVO, true)
            if (!ajustesXtra.contains(SERVIDOR_ACTIVO)) ajustesXtra.edit { putBoolean(SERVIDOR_ACTIVO, antes) }
            propias.edit { remove(SERVIDOR_ACTIVO) }
        }
    }

    /**
     * Dirección del servidor (su origen): la que trae la app, metida al compilar desde el secreto `RESWITCH_SERVIDOR` de
     * GitHub (en este PC, de `privado/servidor.txt`), salvo que se haya puesto otra a mano con el enlace escondido de
     * pruebas (`GuardarServidorActivity`, guardada en `servidor_a_mano`). Se entra con Twitch (`Puerta`). Para usar el
     * servidor, [servidor].
     */
    val direccionServidor: String
        get() = AccesoServidor.direccionEnUso(propias.getString("servidor_a_mano", null), BuildConfig.RESWITCH_SERVIDOR)

    /** Si se usa una dirección puesta a mano (pruebas) en vez de la que trae la app. */
    val servidorAMano: Boolean get() = AccesoServidor.origen(propias.getString("servidor_a_mano", null).orEmpty()).isNotEmpty()

    /** Vuelve a la dirección que trae la app (deja de usar la puesta a mano). */
    fun volverAlServidorDeDentro() = propias.edit { remove("servidor_a_mano") }

    /**
     * El interruptor «Audio de mi servidor» (Ajustes del móvil). Apagado, todo suena con Twitch. Es un ajuste tuyo: va
     * en las preferencias de Xtra, y con ellas en la copia de seguridad.
     */
    var servidorActivo: Boolean
        get() = ajustesXtra.getBoolean(SERVIDOR_ACTIVO, true)
        set(v) = ajustesXtra.edit { putBoolean(SERVIDOR_ACTIVO, v) }

    /** Donde se piden las grabaciones (`<origen>/audio`): vacía si no hay dirección o si el servidor está apagado. */
    val servidor: String get() = servidorEnUso(direccionServidor.ifEmpty { null }?.let { "$it/audio" }.orEmpty(), servidorActivo)

    /** El servidor (sin `/audio`), para entrar y para la lista de aparatos; vacío si no se usa. */
    private val origen: String get() = servidorEnUso(direccionServidor, servidorActivo)

    /**
     * Pone [texto] como dirección del servidor a mano (el enlace escondido de pruebas) solo si es un servidor de
     * Reswitch que deja entrar con Twitch (sin permiso, sus grabaciones responden 401); si no, deja la que había.
     * Enciende el servidor y entra con la sesión de Twitch. Devuelve null si se ha guardado, o el motivo.
     */
    suspend fun cambiarServidor(texto: String): String? {
        val origen = normalizarServidor(texto)?.let { AccesoServidor.origen(it) }.orEmpty()
        if (origen.isEmpty()) return "Escribe la dirección completa, por ejemplo https://tudominio.com"
        val codigo = try {
            withContext(Dispatchers.IO) {
                http.newCall(Request.Builder().url("$origen/audio/indice.json").build()).execute().use { it.code }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("AudioVOD", "el servidor nuevo no responde: ${e.javaClass.simpleName}")
            return "No responde: revisa la dirección. No se ha guardado."
        }
        if (codigo != 401) return "Ese servidor aún no deja entrar con Twitch. No se ha guardado."
        propias.edit { putString("servidor_a_mano", origen) }
        servidorActivo = true
        withContext(Dispatchers.IO) { Puerta.entrar(context, origen, viejo = null, forzar = true) }
        return null
    }

    /** Cómo fue la última entrada en el servidor (lo que enseñan los Ajustes). */
    fun acceso(): Puerta.Acceso = Puerta.acceso(context, origen)

    /** Volver a entrar ahora con la sesión de Twitch, solo cuando lo pide el usuario («Reintentar»), salvo tras «demasiados». */
    suspend fun entrarAhora() {
        val o = origen
        if (o.isNotEmpty()) withContext(Dispatchers.IO) { Puerta.entrar(context, o, viejo = null, forzar = true) }
    }

    /** El permiso para el reproductor (`FuenteAvod`). */
    fun llave(): FuenteAvod.Llave = Puerta.llave(context, origen)

    companion object {
        /** La clave de «Audio de mi servidor», en las preferencias de Xtra ([servidorActivo]). */
        const val SERVIDOR_ACTIVO = "servidor_activo"

        // Un solo cliente para toda la app, sin el registro detallado que Xtra activa en pruebas (dejaría la dirección
        // del servidor, el permiso o la sesión en el registro). Así crear un Repositorio no cuesta nada. Lo usa también `Puerta`.
        internal val HTTP: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
        }

        // Lo que ya se mandó a Twitch de cada VOD y dónde se manda, para todo el proceso (ver avisarTwitch).
        private val RITMOS = HashMap<String, PosicionTwitch.Ritmo>()
        private val AMBITO = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val ENVIOS = Mutex()

        /** La dirección que se usa según el interruptor «Audio de mi servidor»: apagado, ninguna. */
        fun servidorEnUso(direccion: String, activo: Boolean): String = if (activo) direccion else ""

        /** Acepta la dirección con o sin «https://» y con espacios o una barra final; null si no lo parece. */
        fun normalizarServidor(texto: String): String? {
            var t = texto.trim().trimEnd('/')
            if (t.isEmpty()) return null
            if (!t.startsWith("http://") && !t.startsWith("https://")) t = "https://$t"
            val u = android.net.Uri.parse(t)
            return if (u.host.isNullOrBlank() || t.contains(' ')) null else t
        }
    }

    internal suspend fun texto(url: String): String = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            r.body.string()
        }
    }

    /** Lo que se pide al servidor, con el permiso de este aparato (`Puerta.pedir`). */
    private suspend fun delServidor(url: String): String = withContext(Dispatchers.IO) {
        Puerta.pedir(context, origen, url).use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            r.body.string()
        }
    }

    // ---------- Servidor de AudioVOD ----------

    suspend fun indice(): List<Grabacion> {
        val base = servidor
        if (base.isBlank()) throw IOException("Sin servidor configurado")
        val a = JSONObject(delServidor("$base/indice.json")).optJSONArray("grabaciones") ?: JSONArray()
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            Grabacion(
                canal = it.getString("canal"),
                carpeta = it.getString("carpeta"),
                inicio = it.optDouble("inicio", 0.0),
                vodId = if (it.isNull("vod_id")) null else it.optString("vod_id").takeIf { s -> s.isNotBlank() },
                enDirecto = it.optBoolean("en_directo"),
            )
        }.sortedByDescending { it.inicio }
    }

    suspend fun info(g: Grabacion): InfoGrabacion = ListasHls.leerInfo(delServidor("$servidor/${g.canal}/${g.carpeta}/info.json"))

    /** `estado.json` del grabador; null si no lo tiene (uno de antes) o no se pudo leer. */
    suspend fun estadoGrabador(): JSONObject? = try {
        JSONObject(delServidor("$servidor/estado.json"))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /** Los aparatos con acceso, de las dos cuentas (`GET /aparatos`). */
    suspend fun aparatos(): List<AccesoServidor.Aparato> = AccesoServidor.leerAparatos(delServidor("$origen/aparatos"))

    /** Quita el acceso de un aparato (`DELETE /aparatos/<id>`). */
    suspend fun quitarAparato(id: String) = withContext(Dispatchers.IO) {
        Puerta.pedir(context, origen, "$origen/aparatos/" + android.net.Uri.encode(id), "DELETE").use { r ->
            if (!r.isSuccessful && r.code != 404) throw IOException("HTTP ${r.code}")
        }
    }

    /** La lista HLS del audio de [g] en el tiempo del VOD (ver [ListasHls.audio]). */
    fun listaHls(g: Grabacion, info: InfoGrabacion, duracionVideo: Double): ListaAudio? =
        ListasHls.audio("$servidor/${g.canal}/${g.carpeta}/", info, duracionVideo)

    // ---------- Twitch (a través del motor de Xtra) ----------

    private fun cabeceras() = TwitchApiHelper.getGQLHeaders(context, true)

    val usuario: String?
        get() = context.tokenPrefs().let { p ->
            if (p.getString(C.GQL_TOKEN2, null).isNullOrBlank()) null else p.getString(C.USERNAME, null)
        }

    /** Mostrar el chat al ver un VOD (se recuerda la última elección). */
    var chatEnVod: Boolean
        get() = propias.getBoolean("chat_vod", true)
        set(v) = propias.edit { putBoolean("chat_vod", v) }

    /** Los ajustes del reproductor, leídos ahora (`AjustesReproductor`): el motor los toma al abrir cada vídeo. */
    fun ajustesReproductor(): AjustesReproductor = AjustesReproductor.de(context.prefs().all)

    /** La calidad elegida en el reproductor, para «Calidad al empezar: la última que usaste» (`AjustesReproductor`). */
    fun guardarCalidad(nombre: String) = context.prefs().edit { putString(C.PLAYER_QUALITY, nombre) }

    /** «1440p cuando lo haya» (la fila de Ajustes): los formatos que se piden a Twitch. */
    var permitirHevc: Boolean
        get() = ajustesReproductor().con1440
        set(v) = context.prefs().edit { putString(C.TOKEN_SUPPORTED_CODECS, if (v) AjustesReproductor.CODECS_CON_1440 else AjustesReproductor.SOLO_H264) }

    private fun miniatura(url: String?, ancho: Int = 640, alto: Int = 360): String? = url
        ?.replace("%{width}", ancho.toString())?.replace("%{height}", alto.toString())
        ?.replace("{width}", ancho.toString())?.replace("{height}", alto.toString())

    suspend fun video(id: String): Video? {
        val v = xtra.graphQLRepository.loadQueryVideo(C.OKHTTP, cabeceras(), id).data?.video ?: return null
        val login = v.owner?.login.orEmpty()
        return Video(
            id = id,
            titulo = v.title.orEmpty(),
            canalLogin = login,
            canalNombre = v.owner?.displayName ?: login,
            canalLogo = v.owner?.profileImageURL,
            duracion = v.lengthSeconds ?: 0,
            miniatura = miniatura(v.previewThumbnailURL),
            creado = v.createdAt?.toString(),
            juego = v.game?.displayName,
            canalId = v.owner?.id,
        )
    }

    /**
     * Datos de un VOD que las consultas de Xtra no traen: el identificador del canal (lo necesita el chat)
     * y las miniaturas de vista previa para la barra de tiempo.
     */
    suspend fun extrasVideo(videoId: String): Pair<String?, VistaPrevia?> = withContext(Dispatchers.IO) {
        val cuerpo = JSONObject()
            .put("query", "query(\$id:ID!){video(id:\$id){seekPreviewsURL owner{id}}}")
            .put("variables", JSONObject().put("id", videoId))
            .toString()
        val video = JSONObject(gql(cuerpo)).optJSONObject("data")?.optJSONObject("video") ?: return@withContext null to null
        val canalId = video.optJSONObject("owner")?.optString("id")?.takeIf { it.isNotBlank() }
        val url = if (video.isNull("seekPreviewsURL")) null else video.optString("seekPreviewsURL").takeIf { it.isNotBlank() }
        val vista = try {
            url?.let { u ->
                val base = u.substringBeforeLast('/') + "/"
                val a = JSONArray(http.newCall(Request.Builder().url(u).build()).execute().use { it.body.string() })
                val o = (0 until a.length()).map { a.getJSONObject(it) }.let { l -> l.firstOrNull { it.optString("quality") == "high" } ?: l.firstOrNull() }
                o?.let {
                    val img = it.getJSONArray("images")
                    VistaPrevia.de(
                        it.getInt("interval"), it.getInt("width"), it.getInt("height"), it.getInt("cols"), it.getInt("rows"), it.getInt("count"),
                        (0 until img.length()).map { i -> base + img.getString(i) },
                    )
                }
            }
        } catch (e: Exception) {
            null
        }
        canalId to vista
    }

    suspend fun videosDeCanal(canal: Canal): List<Video> {
        val u = xtra.graphQLRepository.loadQueryUserVideos(
            C.OKHTTP, cabeceras(), null, canal.login, VideoSort.TIME, listOf(BroadcastType.ARCHIVE), 30, null
        ).data?.user ?: return emptyList()
        val nombre = u.displayName ?: canal.nombre
        return u.videos?.edges.orEmpty().mapNotNull { e ->
            val n = e?.node ?: return@mapNotNull null
            val id = n.id ?: return@mapNotNull null
            Video(
                id = id,
                titulo = n.title.orEmpty(),
                canalLogin = u.login ?: canal.login,
                canalNombre = nombre,
                canalLogo = u.profileImageURL ?: canal.logo,
                duracion = n.lengthSeconds ?: 0,
                miniatura = miniatura(n.previewThumbnailURL),
                creado = n.createdAt?.toString(),
                juego = n.game?.displayName,
            )
        }
    }

    suspend fun seguidos(): List<Canal> {
        val res = mutableListOf<Canal>()
        var cursor: String? = null
        for (pagina in 0 until 5) {
            val f = xtra.graphQLRepository.loadQueryUserFollowedUsers(C.OKHTTP, cabeceras(), 100, cursor).data?.user?.follows ?: break
            val bordes = f.edges.orEmpty()
            for (e in bordes) {
                val n = e?.node ?: continue
                val login = n.login ?: continue
                res.add(Canal(login, n.displayName ?: login, n.profileImageURL, n.lastBroadcast?.startedAt?.toString()))
            }
            cursor = bordes.lastOrNull()?.cursor?.toString()
            if (f.pageInfo?.hasNextPage != true || cursor == null) break
        }
        return res.sortedByDescending { it.ultimoDirecto.orEmpty() }
    }

    // ---------- Directos, categorías, búsqueda y clips ----------

    private fun miniaturaDirecto(url: String?): String? = when {
        url.isNullOrBlank() -> null
        url.contains("{width}") -> url.replace("{width}", "640").replace("{height}", "360")
        else -> TwitchApiHelper.getStreamThumbnail(url)
    }

    private fun directo(
        id: String?, login: String?, nombre: String?, logo: String?, canalId: String?,
        titulo: String?, juego: String?, miniatura: String?, espectadores: Int?, inicio: Any?,
    ): Directo? {
        val l = login ?: return null
        return Directo(id, l, nombre ?: l, logo, canalId, titulo.orEmpty(), juego, miniaturaDirecto(miniatura), espectadores ?: 0, inicio?.toString())
    }

    /** Canales seguidos que están emitiendo ahora (necesita sesión). */
    suspend fun directosSeguidos(): List<Directo> {
        val f = xtra.graphQLRepository.loadQueryUserFollowedStreams(C.OKHTTP, cabeceras(), 50, null).data?.user?.followedLiveUsers
        return f?.edges.orEmpty().mapNotNull { e ->
            val n = e?.node ?: return@mapNotNull null
            val s = n.stream ?: return@mapNotNull null
            directo(s.id, n.login, n.displayName, n.profileImageURL, n.id, s.broadcaster?.broadcastSettings?.title,
                s.game?.displayName, s.previewImageURL, s.viewersCount, s.createdAt)
        }.sortedByDescending { it.espectadores }
    }

    /** Directos más vistos, primero en español; si no hubiera ninguno, de cualquier idioma. */
    suspend fun directosPopulares(): List<Directo> {
        suspend fun pedir(idiomas: List<Language>?): List<Directo> {
            val f = xtra.graphQLRepository.loadQueryTopStreams(C.OKHTTP, cabeceras(), StreamSort.VIEWER_COUNT, null, idiomas, 30, null).data?.streams
            return f?.edges.orEmpty().mapNotNull { e ->
                val n = e?.node ?: return@mapNotNull null
                val b = n.broadcaster
                directo(n.id, b?.login, b?.displayName, b?.profileImageURL, b?.id, b?.broadcastSettings?.title,
                    n.game?.displayName, n.previewImageURL, n.viewersCount, n.createdAt)
            }
        }
        return pedir(listOf(Language.ES)).ifEmpty { pedir(null) }
    }

    suspend fun directosDeJuego(juego: Juego): List<Directo> {
        val f = xtra.graphQLRepository.loadQueryGameStreams(C.OKHTTP, cabeceras(), juego.id, null, null, StreamSort.VIEWER_COUNT, null, listOf(Language.ES), 30, null).data?.game?.streams
        return f?.edges.orEmpty().mapNotNull { e ->
            val n = e?.node ?: return@mapNotNull null
            val b = n.broadcaster
            directo(n.id, b?.login, b?.displayName, b?.profileImageURL, b?.id, b?.broadcastSettings?.title,
                juego.nombre, n.previewImageURL, n.viewersCount, n.createdAt)
        }
    }

    /** El directo en curso de un canal, o null si no está emitiendo. */
    suspend fun directoDe(login: String): Directo? {
        val u = xtra.graphQLRepository.loadQueryUsersStream(C.OKHTTP, cabeceras(), null, listOf(login)).data?.users?.firstOrNull() ?: return null
        val s = u.stream ?: return null
        return directo(s.id, u.login ?: login, u.displayName, u.profileImageURL, u.id, s.broadcaster?.broadcastSettings?.title,
            s.game?.displayName, s.previewImageURL, s.viewersCount, s.createdAt)
    }

    suspend fun juegosPopulares(): List<Juego> {
        val f = xtra.graphQLRepository.loadQueryTopGames(C.OKHTTP, cabeceras(), null, 40, null).data?.games
        return f?.edges.orEmpty().mapNotNull { e ->
            val n = e?.node ?: return@mapNotNull null
            val id = n.id ?: return@mapNotNull null
            Juego(id, n.displayName.orEmpty(), TwitchApiHelper.getGameBoxArt(n.boxArtURL), n.viewersCount ?: 0)
        }
    }

    suspend fun buscarCanales(texto: String): List<Canal> {
        val f = xtra.graphQLRepository.loadQuerySearchChannels(C.OKHTTP, cabeceras(), texto, 30, null).data?.searchUsers
        return f?.edges.orEmpty().mapNotNull { e ->
            val n = e?.node ?: return@mapNotNull null
            val login = n.login ?: return@mapNotNull null
            Canal(login, n.displayName ?: login, n.profileImageURL, null, enDirecto = n.stream != null)
        }
    }

    /** Últimos directos guardados de los canales seguidos (necesita sesión). */
    suspend fun videosSeguidos(): List<Video> {
        val f = xtra.graphQLRepository.loadQueryUserFollowedVideos(C.OKHTTP, cabeceras(), VideoSort.TIME, listOf(BroadcastType.ARCHIVE), 30, null)
            .data?.user?.followedVideos
        return f?.edges.orEmpty().mapNotNull { e ->
            val n = e?.node ?: return@mapNotNull null
            val id = n.id ?: return@mapNotNull null
            val login = n.owner?.login.orEmpty()
            Video(id, n.title.orEmpty(), login, n.owner?.displayName ?: login, n.owner?.profileImageURL, n.lengthSeconds ?: 0,
                miniatura(n.previewThumbnailURL), n.createdAt?.toString(), n.game?.displayName)
        }
    }

    suspend fun clipsDeCanal(canal: Canal): List<Clip> {
        val u = xtra.graphQLRepository.loadQueryUserClips(C.OKHTTP, cabeceras(), null, canal.login, ClipsPeriod.LAST_MONTH, 20, null).data?.user
        return u?.clips?.edges.orEmpty().mapNotNull { e ->
            val n = e?.node ?: return@mapNotNull null
            val slug = n.slug ?: return@mapNotNull null
            Clip(slug, n.title.orEmpty(), u?.displayName ?: canal.nombre, TwitchApiHelper.getClipThumbnail(n.thumbnailURL),
                (n.durationSeconds ?: 0).toInt(), n.viewCount ?: 0, n.game?.displayName, n.createdAt?.toString())
        }
    }

    /**
     * Los clips más vistos de hoy del juego [juego] (por su nombre), primero en español: Twitch no da los de todo el
     * sitio, así que el Inicio del móvil pide los del juego del directo más visto.
     */
    suspend fun clipsPopulares(juego: String): List<Clip> {
        suspend fun pedir(idiomas: List<Language>?): List<Clip> {
            val f = xtra.graphQLRepository.loadQueryGameClips(C.OKHTTP, cabeceras(), null, null, juego, idiomas, ClipsPeriod.LAST_DAY, 4, null)
                .data?.game?.clips
            return f?.edges.orEmpty().mapNotNull { e ->
                val n = e?.node ?: return@mapNotNull null
                val slug = n.slug ?: return@mapNotNull null
                Clip(slug, n.title.orEmpty(), n.broadcaster?.displayName ?: n.broadcaster?.login.orEmpty(),
                    TwitchApiHelper.getClipThumbnail(n.thumbnailURL), (n.durationSeconds ?: 0).toInt(), n.viewCount ?: 0, juego,
                    n.createdAt?.toString(), n.broadcaster?.login)
            }
        }
        return pedir(listOf(Language.ES)).ifEmpty { pedir(null) }
    }

    /** Las calidades de un clip, con la dirección de cada archivo (las que tienen). */
    suspend fun calidadesClip(slug: String): List<com.github.andreyasadchy.xtra.model.VideoQuality> =
        xtra.playerRepository.loadClipQualities(
            C.OKHTTP, cabeceras(), slug, ajustesReproductor().codecs, false
        )?.filter { !it.url.isNullOrBlank() }.orEmpty()

    /** Dirección del archivo de un clip, en la mejor calidad que haya. */
    suspend fun urlClip(slug: String): String? = calidadesClip(slug).maxByOrNull { it.resolution ?: 0 }?.url

    /*
     * Las listas de Twitch se piden siempre así, en la tele y en la interfaz de móvil: directamente a Twitch, con la
     * sesión del usuario y pidiendo HEVC/AV1. Twitch solo da el 1440p con sesión: por eso el móvil no usa los
     * intermediarios contra anuncios de Xtra, que piden la lista sin ella.
     */

    /** Dirección de la lista de un directo en vivo. */
    suspend fun urlDirecto(login: String): String = xtra.playerRepository.loadStreamPlaylistUrl(
        context, C.OKHTTP, cabeceras(), login,
        context.prefs().getString(C.TOKEN_PLATFORM, "web"), context.prefs().getString(C.TOKEN_PLAYER_TYPE, "site"),
        ajustesReproductor().codecs,
        false, null, null, null, null, 3000, false,
    )

    /** Lista maestra del VOD en Twitch y las calidades de reserva que trae su permiso (las usa el móvil). */
    suspend fun listaVod(videoId: String): Pair<String, List<String>> = xtra.playerRepository.loadVideoPlaylistUrl(
        C.OKHTTP, cabeceras(), videoId, ajustesReproductor().codecs, false
    )

    /** Dirección de la lista maestra del VOD en Twitch. */
    suspend fun urlLista(videoId: String): String = listaVod(videoId).first

    /**
     * Descarga la lista maestra del VOD y una de sus listas de segmentos para saber:
     * qué tramos ha silenciado Twitch (sus segmentos llevan «muted» en el nombre) y si hay discontinuidades.
     */
    suspend fun analizarVod(urlMaestra: String): AnalisisVod {
        val maestra = texto(urlMaestra)
        val variante = maestra.lineSequence().map { it.trim() }
            .lastOrNull { it.isNotEmpty() && !it.startsWith("#") } ?: return AnalisisVod(maestra, emptyList(), false)
        val negadas = calidadesNegadas(maestra)
        val conSesion = permisoConSesion(urlMaestra)
        val res = mutableListOf<Tramo>()
        var discontinuidades = false
        var t = 0.0
        var dur = 0.0
        for (l in texto(variante).lineSequence()) {
            if (l.startsWith("#EXTINF:")) {
                dur = l.substring(8).substringBefore(',').toDoubleOrNull() ?: 0.0
            } else if (l.startsWith("#EXT-X-DISCONTINUITY")) {
                discontinuidades = true
            } else if (l.isNotBlank() && !l.startsWith("#")) {
                val nombre = l.substringBefore('?').substringAfterLast('/')
                if (nombre.contains("muted") && !nombre.contains("unmuted")) {
                    val ult = res.lastOrNull()
                    if (ult != null && abs(ult.fin - t) < 0.01) res[res.size - 1] = ult.copy(fin = t + dur) else res.add(Tramo(t, t + dur))
                }
                t += dur
                dur = 0.0
            }
        }
        return AnalisisVod(maestra, res, discontinuidades, negadas, conSesion, t)
    }

    /** Twitch lista en la propia lista maestra las calidades que no entrega y por qué (p. ej. 1440p sin sesión). */
    private fun calidadesNegadas(maestra: String): List<Negada> {
        val linea = maestra.lineSequence().firstOrNull { it.contains("com.amazon.ivs.unavailable-media") } ?: return emptyList()
        val valor = linea.substringAfter("VALUE=\"", "").substringBefore('"')
        return try {
            val a = JSONArray(String(Base64.decode(valor, Base64.DEFAULT)))
            (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
                val motivos = ArrayList<String>()
                for (clave in listOf("AUTHORIZATION_REASONS", "FILTER_REASONS")) {
                    val m = o.optJSONArray(clave) ?: continue
                    for (i in 0 until m.length()) motivos.add(m.optString(i))
                }
                val motivo = when {
                    motivos.contains("AUTHZ_NOT_LOGGED_IN") -> "inicia sesión en Twitch"
                    motivos.contains("FR_CODEC_NOT_REQUESTED") -> "activa «Vídeo en 1440p» en Ajustes"
                    motivos.isEmpty() -> "Twitch no la entrega"
                    else -> motivos.joinToString(", ") { it.removePrefix("AUTHZ_").lowercase().replace('_', ' ') }
                }
                Negada(o.optString("IVS_NAME").ifBlank { o.optString("STABLE-VARIANT-ID") }, motivo)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun permisoConSesion(urlMaestra: String): Boolean = try {
        val permiso = android.net.Uri.parse(urlMaestra).getQueryParameter("token")
        permiso != null && !JSONObject(permiso).isNull("user_id")
    } catch (e: Exception) {
        false
    }

    fun tramosEnCache(vodId: String?): List<Tramo>? {
        val j = propias.getString("tramos_$vodId", null) ?: return null
        return try {
            val o = JSONObject(j)
            val a = o.getJSONArray("d")
            (0 until a.length()).map { a.getJSONArray(it).let { x -> Tramo(x.getDouble(0), x.getDouble(1)) } }
        } catch (e: Exception) {
            null
        }
    }

    /** Cuándo se guardaron los tramos de [vodId] (ms), o null si no lo están (`ReglasInicio.quePedir`). */
    fun tramosGuardadosEn(vodId: String?): Long? {
        val j = propias.getString("tramos_$vodId", null) ?: return null
        return try {
            JSONObject(j).optLong("t", 0L)
        } catch (e: Exception) {
            null
        }
    }

    fun guardarTramos(vodId: String, tramos: List<Tramo>) {
        val a = JSONArray()
        tramos.forEach { a.put(JSONArray().put(it.inicio).put(it.fin)) }
        propias.edit { putString("tramos_$vodId", JSONObject().put("t", System.currentTimeMillis()).put("d", a).toString()) }
    }

    suspend fun tramos(vodId: String): List<Tramo> {
        val t = analizarVod(urlLista(vodId)).tramos
        guardarTramos(vodId, t)
        return t
    }

    // ---------- Inicio de sesión con código (se hace en el móvil, en twitch.tv/activate) ----------

    private val clienteTv = "ue6666qo983tsx6so1t0vnawi233wa"

    /** Devuelve (código interno, código que escribe el usuario). */
    suspend fun pedirCodigo(): Pair<String, String>? {
        val r = xtra.authRepository.getDeviceCode(
            C.OKHTTP,
            "client_id=$clienteTv&scopes=channel_read+chat%3Aread+user_blocks_edit+user_blocks_read+user_follows_edit+user_read"
        )
        val interno = r.deviceCode ?: return null
        val visible = r.userCode ?: return null
        return interno to visible
    }

    suspend fun comprobarCodigo(interno: String): Boolean {
        val token = try {
            xtra.authRepository.getToken(
                C.OKHTTP,
                "client_id=$clienteTv&device_code=$interno&grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Adevice_code"
            ).token
        } catch (e: Exception) {
            null
        }
        if (token.isNullOrBlank()) return false
        val v = xtra.authRepository.validate(C.OKHTTP, TwitchApiHelper.addTokenPrefixGQL(token))
        if (v.clientId != clienteTv) return false
        context.prefs().edit { putString(C.GQL_CLIENT_ID2, clienteTv) }
        context.tokenPrefs().edit {
            putString(C.GQL_TOKEN2, token)
            putString(C.USER_ID, v.userId)
            putString(C.USERNAME, v.login)
        }
        TwitchApiHelper.checkedValidation = true
        return true
    }

    suspend fun cerrarSesion() {
        val p = context.tokenPrefs()
        val token = p.getString(C.GQL_TOKEN2, null)
        val cliente = context.prefs().getString(C.GQL_CLIENT_ID2, null)
        p.edit {
            remove(C.GQL_TOKEN2)
            remove(C.USER_ID)
            remove(C.USERNAME)
        }
        if (!token.isNullOrBlank() && !cliente.isNullOrBlank()) {
            try {
                xtra.authRepository.revoke(C.OKHTTP, "client_id=$cliente&token=$token")
            } catch (e: Exception) {
            }
        }
    }

    // ---------- Posiciones y vistos recientemente ----------

    /**
     * Dónde empieza el VOD [id] al abrirlo, en la tele y en el móvil: por donde ibas ([posicion]) o por el principio si
     * se pide [desdeInicio] o «Recordar dónde te quedaste» está apagado ([ajustes]).
     */
    suspend fun inicio(id: String, ajustes: AjustesReproductor, desdeInicio: Boolean = false): Long =
        if (desdeInicio || !ajustes.recordarPosicion) 0L else posicion(id)

    /**
     * Por dónde ibas en un VOD: lo que diga tu cuenta de Twitch (lo que dejaste en la web, la tele o el móvil) y, sin
     * sesión o si Twitch no responde, lo guardado en este aparato. Ver [PosicionTwitch].
     */

    suspend fun posicion(id: String): Long {
        // Como mucho 3 s esperando a Twitch: si va lento o no hay red, el vídeo no se queda en negro.
        val enTwitch = withTimeoutOrNull(3_000) { posicionTwitch(id) }
        val local = id.toLongOrNull()?.let { xtra.playerRepository.getVideoPosition(it)?.position }
        val localVisto = recientes().firstOrNull { it.video.id == id }?.visto
        return PosicionTwitch.elegir(enTwitch, local, localVisto)
    }

    private suspend fun gql(cuerpo: String): String = withContext(Dispatchers.IO) {
        val peticion = Request.Builder().url("https://gql.twitch.tv/gql").post(cuerpo.toRequestBody("application/json".toMediaType()))
        cabeceras().forEach { (k, v) -> peticion.header(k, v) }
        http.newCall(peticion.build()).execute().use { it.body.string() }
    }

    private suspend fun posicionTwitch(id: String): Pair<Long, Long>? {
        if (usuario == null) return null
        return try {
            val r = gql(PosicionTwitch.consultaPosicion(id))
            PosicionTwitch.leerPosicion(r).also {
                android.util.Log.i("AudioVOD", "Twitch: el VOD $id va por ${it?.first?.div(1000)} s${PosicionTwitch.errores(r)?.let { e -> " ($e)" } ?: ""}")
            }
        } catch (e: Exception) {
            android.util.Log.w("AudioVOD", "Twitch: no se pudo leer la posición del VOD $id: ${e.javaClass.simpleName}")
            null
        }
    }

    /**
     * De [candidatos] (los últimos VOD de tus canales seguidos y los vistos en el aparato), los que tu cuenta de Twitch
     * sabe que has empezado, con su punto (ver [PosicionTwitch.consultaPosiciones]). Null sin sesión o si Twitch no
     * responde.
     */
    suspend fun vistosEnTwitch(candidatos: List<Video>): List<Reciente>? {
        if (usuario == null) return null
        val videos = candidatos.distinctBy { it.id }.take(40)
        if (videos.isEmpty()) return emptyList()
        return try {
            val respuestas = coroutineScope {
                PosicionTwitch.tandas(videos.map { it.id }).map { async { gql(PosicionTwitch.consultaPosiciones(it)) } }.awaitAll()
            }
            val posiciones = respuestas.flatMap { PosicionTwitch.leerPosiciones(it).entries }.associate { it.key to it.value }
            PosicionTwitch.vistos(videos, posiciones).also { l ->
                val errores = respuestas.mapNotNull { PosicionTwitch.errores(it) }.distinct().joinToString("; ")
                android.util.Log.i(
                    "AudioVOD",
                    "Twitch: ${l.size} de ${videos.size} VOD empezados en tu cuenta${if (errores.isEmpty()) "" else " ($errores)"}",
                )
            }
        } catch (e: Exception) {
            android.util.Log.w("AudioVOD", "Twitch: no se pudo leer «Seguir viendo»: ${e.javaClass.simpleName}")
            null
        }
    }

    /**
     * Manda a tu cuenta de Twitch por dónde vas en el VOD [id], al ritmo de [PosicionTwitch.Ritmo]: cada 30 s mientras
     * suena y ya mismo con [forzar] (al pausar o cerrar). La tele y el móvil lo llaman al guardar la posición.
     */
    fun avisarTwitch(id: String, posMs: Long, forzar: Boolean, duracionMs: Long? = null) {
        val usuarioId = context.tokenPrefs().getString(C.USER_ID, null)
        if (usuario == null || usuarioId.isNullOrBlank()) return
        val ahora = System.currentTimeMillis()
        val ritmo = synchronized(RITMOS) {
            val r = RITMOS.getOrPut(id) { PosicionTwitch.Ritmo() }
            if (!r.toca(posMs, ahora, forzar, duracionMs)) return
            r.enviado(posMs, ahora)
            r
        }
        // De uno en uno y en orden: un envío viejo nunca llega después de uno nuevo.
        AMBITO.launch {
            ENVIOS.withLock { enviarTwitch(usuarioId, id, posMs, ritmo) }
        }
    }

    private suspend fun enviarTwitch(usuarioId: String, id: String, posMs: Long, ritmo: PosicionTwitch.Ritmo) {
        val respuesta = try {
            gql(PosicionTwitch.mutacionGuardar(usuarioId, id, posMs))
        } catch (e: Exception) {
            ""
        }
        val bien = PosicionTwitch.guardadoBien(respuesta)
        android.util.Log.i(
            "AudioVOD",
            "Twitch: posición ${posMs / 1000} s del VOD $id ${if (bien) "guardada" else "NO guardada"}${PosicionTwitch.errores(respuesta)?.let { " ($it)" } ?: ""}",
        )
        if (!bien) synchronized(RITMOS) { if (RITMOS[id] === ritmo) RITMOS.remove(id) }
    }

    suspend fun guardarPosicion(v: Video, pos: Long) {
        v.id.toLongOrNull()?.let { xtra.playerRepository.saveVideoPosition(VideoPosition(it, pos)) }
        val lista = recientes().filter { it.video.id != v.id }.toMutableList()
        lista.add(0, Reciente(v, pos, System.currentTimeMillis()))
        val a = JSONArray()
        lista.take(12).forEach { r ->
            a.put(
                JSONObject()
                    .put("id", r.video.id).put("titulo", r.video.titulo).put("login", r.video.canalLogin)
                    .put("nombre", r.video.canalNombre).put("logo", r.video.canalLogo ?: JSONObject.NULL)
                    .put("dur", r.video.duracion).put("mini", r.video.miniatura ?: JSONObject.NULL)
                    .put("creado", r.video.creado ?: JSONObject.NULL).put("juego", r.video.juego ?: JSONObject.NULL)
                    .put("pos", r.posicion).put("visto", r.visto)
            )
        }
        propias.edit { putString("recientes", a.toString()) }
    }

    /**
     * Avisa con [alCambiar] cada vez que se guarda por dónde vas en un vídeo ([recientes]); devuelve cómo dejar de
     * escuchar. Lo usa el Inicio del móvil para tener «Seguir viendo» al día mientras suena un vídeo.
     */
    fun escucharRecientes(alCambiar: () -> Unit): () -> Unit {
        val oyente = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, clave -> if (clave == "recientes") alCambiar() }
        propias.registerOnSharedPreferenceChangeListener(oyente)
        return { propias.unregisterOnSharedPreferenceChangeListener(oyente) }
    }

    fun recientes(): List<Reciente> = try {
        val a = JSONArray(propias.getString("recientes", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            fun s(k: String) = if (o.isNull(k)) null else o.optString(k)
            Reciente(
                Video(o.getString("id"), o.optString("titulo"), o.optString("login"), o.optString("nombre"), s("logo"),
                    o.optInt("dur"), s("mini"), s("creado"), s("juego")),
                o.optLong("pos"), o.optLong("visto"),
            )
        }
    } catch (e: Exception) {
        emptyList()
    }
}
