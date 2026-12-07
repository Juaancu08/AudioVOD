package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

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
class VistaPrevia(
    val intervalo: Int,
    val ancho: Int,
    val alto: Int,
    val columnas: Int,
    val filas: Int,
    val total: Int,
    val hojas: List<String>,
)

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
)

data class Reciente(val video: Video, val posicion: Long, val visto: Long)

/** Grabación del servidor junto con lo que Twitch sabe de su VOD. */
data class Elemento(val grabacion: Grabacion, val video: Video?, val tramos: List<Tramo>?)

class Repositorio(private val context: Context) {

    private val xtra get() = (context.applicationContext as XtraApp).xtraModule
    private val propias = context.getSharedPreferences("audiovod_tv", Context.MODE_PRIVATE)

    private val http get() = HTTP

    /** Dirección del servidor con su clave. Se guarda solo en el dispositivo; el APK no la lleva. */
    var servidor: String
        get() = propias.getString("servidor", null)?.trim()?.trimEnd('/').orEmpty()
        set(v) = propias.edit { putString("servidor", normalizarServidor(v) ?: "") }

    /**
     * Pone [texto] como dirección del servidor solo si responde; si no, deja la que había. Devuelve null si se ha
     * guardado, o el motivo para enseñárselo al usuario. Es lo mismo en la tele y en el móvil.
     */
    suspend fun cambiarServidor(texto: String): String? {
        val url = normalizarServidor(texto) ?: return "Escribe la dirección completa, por ejemplo https://algo.duckdns.org/clave"
        val anterior = servidor
        servidor = url
        return try {
            indice()
            null
        } catch (e: CancellationException) {
            servidor = anterior
            throw e
        } catch (e: Exception) {
            servidor = anterior
            "No responde: revisa la dirección y la clave. No se ha guardado."
        }
    }

    companion object {
        // Un solo cliente para toda la app, sin el registro detallado que Xtra activa en pruebas (dejaría la dirección
        // del servidor en el registro). Así crear un Repositorio no cuesta nada.
        private val HTTP: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
        }

        /** Acepta la dirección con o sin «https://» y con espacios o una barra final; null si no lo parece. */
        fun normalizarServidor(texto: String): String? {
            var t = texto.trim().trimEnd('/')
            if (t.isEmpty()) return null
            if (!t.startsWith("http://") && !t.startsWith("https://")) t = "https://$t"
            val u = android.net.Uri.parse(t)
            return if (u.host.isNullOrBlank() || t.contains(' ')) null else t
        }
    }

    private suspend fun texto(url: String): String = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            r.body.string()
        }
    }

    // ---------- Servidor de AudioVOD ----------

    suspend fun indice(): List<Grabacion> {
        val base = servidor
        if (base.isBlank()) throw IOException("Sin servidor configurado")
        val a = JSONObject(texto("$base/indice.json")).optJSONArray("grabaciones") ?: JSONArray()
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

    suspend fun info(g: Grabacion): InfoGrabacion {
        val j = JSONObject(texto("$servidor/${g.canal}/${g.carpeta}/info.json"))
        val t = j.getJSONArray("trozos")
        return InfoGrabacion(
            ancla = if (j.isNull("ancla")) Double.NaN else j.optDouble("ancla", Double.NaN),
            dt = j.optDouble("dt", 1024.0 / 48000.0),
            trozos = (0 until t.length()).map { i ->
                val x = t.getJSONArray(i)
                Trozo(x.getString(0), x.getDouble(1), x.getInt(2))
            },
        )
    }

    /**
     * Construye una lista HLS con los trozos de la grabación colocados en el tiempo del VOD
     * (tiempo del VOD = marca del trozo − ancla). Devuelve null si la grabación no se puede sincronizar.
     */
    fun listaHls(g: Grabacion, info: InfoGrabacion, duracionVideo: Double): ListaAudio? {
        if (info.ancla.isNaN() || info.trozos.isEmpty()) return null
        val base = "$servidor/${g.canal}/${g.carpeta}/"
        val cuerpo = StringBuilder()
        val huecos = mutableListOf<Tramo>()
        val marcas = HashMap<String, Double>()
        var cursor = 0.0
        var maxDur = 1.0
        var alguno = false
        for (t in info.trozos) {
            val ini = t.marca - info.ancla
            val dur = t.tramas * info.dt
            if (dur <= 0 || ini < cursor - 0.05) continue // anterior al inicio del VOD o solapado
            val hueco = ini - cursor
            if (hueco > 0.02) {
                cuerpo.append("#EXT-X-GAP\n#EXTINF:").append(seg(hueco)).append(",\n").append(base).append(t.nombre).append('\n')
                huecos.add(Tramo(cursor, ini))
                maxDur = max(maxDur, hueco)
                cursor += hueco
            }
            cuerpo.append("#EXTINF:").append(seg(dur)).append(",\n").append(base).append(t.nombre).append('\n')
            marcas[t.nombre] = t.marca
            maxDur = max(maxDur, dur)
            cursor += dur
            alguno = true
        }
        if (!alguno) return null
        if (duracionVideo - cursor > 5) huecos.add(Tramo(cursor, Double.MAX_VALUE))
        val lista = buildString {
            append("#EXTM3U\n#EXT-X-VERSION:8\n#EXT-X-TARGETDURATION:").append(ceil(maxDur).toInt()).append('\n')
            append("#EXT-X-MEDIA-SEQUENCE:0\n#EXT-X-PLAYLIST-TYPE:VOD\n#EXT-X-INDEPENDENT-SEGMENTS\n")
            append(cuerpo)
            append("#EXT-X-ENDLIST\n")
        }
        return ListaAudio(lista, huecos, marcas)
    }

    private fun seg(x: Double) = String.format(Locale.US, "%.6f", x)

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

    var permitirHevc: Boolean
        get() = context.prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264") != "h264"
        set(v) = context.prefs().edit { putString(C.TOKEN_SUPPORTED_CODECS, if (v) "av1,h265,h264" else "h264") }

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
        val peticion = Request.Builder().url("https://gql.twitch.tv/gql")
            .post(cuerpo.toRequestBody("application/json".toMediaType()))
        cabeceras().forEach { (k, v) -> peticion.header(k, v) }
        val video = http.newCall(peticion.build()).execute().use { r ->
            JSONObject(r.body.string()).optJSONObject("data")?.optJSONObject("video")
        } ?: return@withContext null to null
        val canalId = video.optJSONObject("owner")?.optString("id")?.takeIf { it.isNotBlank() }
        val url = if (video.isNull("seekPreviewsURL")) null else video.optString("seekPreviewsURL").takeIf { it.isNotBlank() }
        val vista = try {
            url?.let { u ->
                val base = u.substringBeforeLast('/') + "/"
                val a = JSONArray(http.newCall(Request.Builder().url(u).build()).execute().use { it.body.string() })
                val o = (0 until a.length()).map { a.getJSONObject(it) }.let { l -> l.firstOrNull { it.optString("quality") == "high" } ?: l.firstOrNull() }
                o?.let {
                    val img = it.getJSONArray("images")
                    VistaPrevia(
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

    /** Dirección del archivo de un clip, en la mejor calidad que haya. */
    suspend fun urlClip(slug: String): String? =
        xtra.playerRepository.loadClipQualities(
            C.OKHTTP, cabeceras(), slug, context.prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264"), false
        )?.filter { !it.url.isNullOrBlank() }?.maxByOrNull { it.resolution ?: 0 }?.url

    /*
     * Las listas de Twitch se piden siempre así, en la tele y en la interfaz de móvil: directamente a Twitch, con la
     * sesión del usuario y pidiendo HEVC/AV1. Twitch solo da el 1440p con sesión: por eso el móvil no usa los
     * intermediarios contra anuncios de Xtra, que piden la lista sin ella.
     */

    /** Dirección de la lista de un directo en vivo. */
    suspend fun urlDirecto(login: String): String = xtra.playerRepository.loadStreamPlaylistUrl(
        context, C.OKHTTP, cabeceras(), login,
        context.prefs().getString(C.TOKEN_PLATFORM, "web"), context.prefs().getString(C.TOKEN_PLAYER_TYPE, "site"),
        context.prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264"),
        false, null, null, null, null, 3000, false,
    )

    /** Lista maestra del VOD en Twitch y las calidades de reserva que trae su permiso (las usa el móvil). */
    suspend fun listaVod(videoId: String): Pair<String, List<String>> = xtra.playerRepository.loadVideoPlaylistUrl(
        C.OKHTTP, cabeceras(), videoId, context.prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264"), false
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

    /**
     * Devuelve la lista maestra de Twitch con nuestra grabación declarada como su pista de audio
     * (y sin la variante de solo audio). Así el reproductor trata vídeo y audio como un único contenido.
     * Null si la lista no tiene el formato esperado.
     */
    fun maestraConAudio(maestra: String, uriAudio: String, conSoloAudio: Boolean = false): String? {
        val salida = StringBuilder()
        var variantes = 0
        var saltar = false
        for (linea in maestra.lineSequence()) {
            val l = linea.trim()
            when {
                l.startsWith("#EXTM3U") -> {
                    salida.appendLine(l)
                    salida.append("#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"avod\",NAME=\"AudioVOD\",DEFAULT=YES,AUTOSELECT=YES,CHANNELS=\"2\",URI=\"")
                        .append(uriAudio).appendLine("\"")
                }
                l.startsWith("#EXT-X-MEDIA:") && l.contains("TYPE=AUDIO") -> return null // Twitch ya declara pistas de audio: no tocamos
                l.startsWith("#EXT-X-STREAM-INF:") -> {
                    if (!l.contains("RESOLUTION=") || l.contains("AUDIO=")) {
                        saltar = true // variante de solo audio
                    } else {
                        salida.append(l).appendLine(",AUDIO=\"avod\"")
                        variantes++
                    }
                }
                l.isEmpty() -> {}
                l.startsWith("#") -> salida.appendLine(l)
                else -> {
                    if (!saltar) salida.appendLine(l)
                    saltar = false
                }
            }
        }
        if (conSoloAudio && variantes > 0) {
            // Variante de solo audio apuntando a la grabación, para el modo «solo audio» del reproductor del móvil.
            salida.appendLine("#EXT-X-STREAM-INF:BANDWIDTH=160000,CODECS=\"mp4a.40.2\",STABLE-VARIANT-ID=\"audio_only\",IVS-NAME=\"Audio Only\"")
            salida.appendLine(uriAudio)
        }
        return if (variantes > 0) salida.toString() else null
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

    suspend fun posicion(id: String): Long =
        id.toLongOrNull()?.let { xtra.playerRepository.getVideoPosition(it)?.position } ?: 0L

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
