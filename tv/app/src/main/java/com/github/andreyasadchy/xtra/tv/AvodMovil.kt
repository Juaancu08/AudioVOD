package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource

/**
 * Enganche del audio de AudioVOD en el reproductor original de Xtra (la interfaz de móvil).
 *
 * Xtra llama a [preparar] justo antes de cargar un VOD. Si el servidor tiene la grabación completa de ese
 * directo, se devuelve una dirección «avod://» con la lista de Twitch y nuestra pista de audio dentro; si no,
 * null y Xtra sigue como siempre. [fabrica] envuelve la fuente de datos de Xtra para que entienda esas direcciones.
 */
@OptIn(UnstableApi::class)
object AvodMovil {

    @Volatile
    private var actual: FuenteAvod.Contenido? = null

    @Volatile
    private var indice: Pair<Long, List<Grabacion>>? = null

    /** El último VOD preparado suena con el audio del servidor. */
    @Volatile
    var activo: Boolean = false
        private set

    fun fabrica(base: DataSource.Factory): DataSource.Factory = FuenteAvod.Fabrica(base) { actual }

    suspend fun preparar(context: Context, videoId: String, urlTwitch: String): String? {
        activo = false
        return try {
            val repo = Repositorio(context.applicationContext)
            if (repo.servidor.isBlank()) return null
            val ahora = System.currentTimeMillis()
            val grabaciones = indice?.takeIf { ahora - it.first < 5 * 60_000 }?.second
                ?: repo.indice().also { indice = ahora to it }
            val grabacion = grabaciones.firstOrNull { it.vodId == videoId } ?: return null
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
            activo = true
            FuenteAvod.URI_MAESTRA
        } catch (e: Exception) {
            Log.w("AudioVOD", "sin audio del servidor para el vídeo $videoId", e)
            null
        }
    }
}
