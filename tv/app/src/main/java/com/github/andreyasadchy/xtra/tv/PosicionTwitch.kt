package com.github.andreyasadchy.xtra.tv

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * El punto donde te quedaste en un VOD, guardado en tu cuenta de Twitch (lo mismo que guarda la web): así la tele, el
 * móvil y Chrome siguen por el mismo sitio, cada cuenta con lo suyo.
 *
 * Son consultas del GQL interno de Twitch (no documentadas; las mismas que usa XtraATV, fork AGPL de Xtra): si un día
 * fallan, la app sigue con la posición guardada en el aparato. Twitch cuenta en segundos; la app, en milisegundos.
 * Aquí solo se arman las peticiones y se leen las respuestas; las manda `Repositorio`.
 */
object PosicionTwitch {

    /** Lo que se pide para saber dónde te quedaste en un VOD. */
    fun consultaPosicion(videoId: String): String = JSONObject()
        .put("query", "query(\$id:ID!){video(id:\$id){id lengthSeconds self{viewingHistory{position updatedAt}}}}")
        .put("variables", JSONObject().put("id", videoId))
        .toString()

    /**
     * (Dónde empezar en ms, hora en que se guardó en ms), o null si Twitch no tiene nada (o contesta con un error). Lo
     * dejado en el último minuto empieza de nuevo ([alEmpezar]), con la duración que da la propia respuesta.
     */
    fun leerPosicion(respuesta: String): Pair<Long, Long>? = try {
        val v = JSONObject(respuesta).optJSONObject("data")?.optJSONObject("video")
        val h = v?.optJSONObject("self")?.optJSONObject("viewingHistory")
        if (h == null || h.isNull("position")) null
        else alEmpezar(h.getLong("position") * 1000, v.optLong("lengthSeconds") * 1000) to (texto(h, "updatedAt")?.let { hora(it) } ?: 0L)
    } catch (e: Exception) {
        null
    }

    /**
     * Dónde empezar: lo de Twitch, salvo que lo guardado en el aparato sea más nuevo (un envío que no llegó). Sin la hora
     * del aparato (el móvil, que no la guarda), manda Twitch.
     */
    fun elegir(twitch: Pair<Long, Long>?, local: Long?, localVisto: Long?): Long = when {
        twitch == null -> local ?: 0L
        local != null && localVisto != null && localVisto > twitch.second -> local
        else -> twitch.first
    }

    /** Los mensajes de error de una respuesta de Twitch, para el registro (nunca lleva datos de la cuenta), o null. */
    fun errores(respuesta: String): String? = try {
        val a = JSONObject(respuesta).optJSONArray("errors")
        if (a == null || a.length() == 0) null
        else (0 until a.length()).joinToString("; ") { a.optJSONObject(it)?.optString("message").orEmpty() }.take(200)
    } catch (e: Exception) {
        null
    }

    /** Lo que se manda para guardar [posMs] en tu cuenta (en segundos enteros). */
    fun mutacionGuardar(usuarioId: String, videoId: String, posMs: Long): String = JSONObject()
        .put("query", "mutation(\$input:UpdateUserViewedVideoInput!){updateUserViewedVideo(input:\$input){video{id}}}")
        .put(
            "variables", JSONObject().put(
                "input", JSONObject()
                    .put("userID", usuarioId)
                    .put("videoID", videoId)
                    .put("videoType", "VOD")
                    .put("position", (posMs / 1000).toInt())
            )
        )
        .toString()

    fun guardadoBien(respuesta: String): Boolean = try {
        val j = JSONObject(respuesta)
        val errores = j.optJSONArray("errors")
        (errores == null || errores.length() == 0) && j.optJSONObject("data")?.optJSONObject("updateUserViewedVideo") != null
    } catch (e: Exception) {
        false
    }

    /**
     * Dónde te quedaste en varios VOD a la vez (una petición, un alias por VOD). Es como se arma «Seguir viendo»: la lista
     * de lo visto de tu cuenta (`currentUser.viewedVideos`) llega vacía con la sesión de la app (comprobado el
     * 2026-12-08, también con la consulta guardada de la web), así que se pregunta por los VOD candidatos: los últimos
     * de tus canales seguidos y los vistos en el aparato.
     */
    fun consultaPosiciones(ids: List<String>): String {
        val partes = ids.filter { it.isNotEmpty() && it.all(Char::isDigit) }.mapIndexed { i, id ->
            "v$i:video(id:\"$id\"){id self{viewingHistory{position updatedAt}}}"
        }
        return JSONObject().put("query", "query{" + partes.joinToString(" ") + "}").toString()
    }

    /** Twitch admite como mucho 15 alias por petición: los VOD se preguntan en tandas de 15. */
    fun tandas(ids: List<String>): List<List<String>> = ids.chunked(15)

    /** De cada VOD con historial: (posición en ms, hora en que se guardó en ms). */
    fun leerPosiciones(respuesta: String): Map<String, Pair<Long, Long>> = try {
        val d = JSONObject(respuesta).optJSONObject("data")
        val m = HashMap<String, Pair<Long, Long>>()
        d?.keys()?.forEach { k ->
            val v = d.optJSONObject(k) ?: return@forEach
            val id = texto(v, "id") ?: return@forEach
            val h = v.optJSONObject("self")?.optJSONObject("viewingHistory") ?: return@forEach
            if (h.isNull("position")) return@forEach
            m[id] = h.getLong("position") * 1000 to (texto(h, "updatedAt")?.let { hora(it) } ?: 0L)
        }
        m
    } catch (e: Exception) {
        emptyMap()
    }

    /** Los de [videos] que Twitch sabe que has empezado, con su punto, lo más reciente primero. */
    fun vistos(videos: List<Video>, posiciones: Map<String, Pair<Long, Long>>): List<Reciente> =
        videos.distinctBy { it.id }.mapNotNull { v ->
            val (pos, hora) = posiciones[v.id] ?: return@mapNotNull null
            if (pos <= 0) null else Reciente(v, pos, hora)
        }.sortedByDescending { it.visto }

    /** Un VOD que dejaste en su último minuto se vuelve a ver desde el principio (`ReglasMotor.cercaDelFinal`). */
    fun alEmpezar(posMs: Long, duracionMs: Long?): Long =
        if (ReglasMotor.cercaDelFinal(posMs, duracionMs)) 0L else posMs

    /**
     * La fila «Seguir viendo»: lo visto en tu cuenta de Twitch (web, tele o móvil) y lo visto en este aparato que
     * Twitch aún no sepa o no haya podido guardar, de cada VOD lo más reciente, como mucho 12. Lo dejado en su último
     * minuto (`ReglasMotor.cercaDelFinal`) está terminado y no sale, venga de donde venga; se mira después de quedarse
     * con lo más reciente, para que una posición más vieja del mismo VOD no salga en su lugar como empezada.
     */
    fun unir(aparato: List<Reciente>, twitch: List<Reciente>): List<Reciente> =
        (aparato + twitch).sortedByDescending { it.visto }.distinctBy { it.video.id }
            .filterNot { ReglasMotor.cercaDelFinal(it.posicion, it.video.duracion * 1000L) }
            .take(12)

    private fun texto(o: JSONObject, k: String): String? = if (o.isNull(k)) null else o.optString(k).takeIf { it.isNotBlank() }

    /** «2026-12-07T10:00:00.123Z» en milisegundos (Android 7 no trae `java.time`). */
    private fun hora(iso: String): Long? = try {
        val m = Regex("""^(.*T\d\d:\d\d:\d\d)(\.(\d+))?(.*)$""").find(iso) ?: return null
        val base = m.groupValues[1] + m.groupValues[4].ifEmpty { "Z" }
        val ms = m.groupValues[3].padEnd(3, '0').take(3).ifEmpty { "0" }.toLong()
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT).parse(base)!!.time + ms
    } catch (e: Exception) {
        null
    }

    /**
     * Cada cuánto se manda la posición a Twitch: cada 30 s mientras suena y en el momento al pausar o cerrar, nunca
     * dos veces el mismo segundo, nunca el principio del vídeo (borraría lo que llevas visto en otro aparato) y nunca el
     * último minuto (al acabar no se manda nada).
     */
    class Ritmo(private val intervalo: Long = 30_000) {
        private var ultimaPos = -1L
        private var ultimaHora = Long.MIN_VALUE / 2

        fun toca(posMs: Long, ahora: Long, forzar: Boolean, duracionMs: Long? = null): Boolean {
            if (posMs < 1000) return false
            if (ReglasMotor.cercaDelFinal(posMs, duracionMs)) return false
            if (ultimaPos >= 0 && posMs / 1000 == ultimaPos / 1000) return false
            return forzar || ahora - ultimaHora >= intervalo
        }

        fun enviado(posMs: Long, ahora: Long) {
            ultimaPos = posMs
            ultimaHora = ahora
        }
    }
}
