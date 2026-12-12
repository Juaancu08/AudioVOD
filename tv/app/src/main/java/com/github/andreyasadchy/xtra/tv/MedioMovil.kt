package com.github.andreyasadchy.xtra.tv

import com.github.andreyasadchy.xtra.model.PlaybackState
import com.github.andreyasadchy.xtra.ui.player.BasePlaybackService
import com.github.andreyasadchy.xtra.util.C

/**
 * Lo que el móvil abre con el reproductor nuestro (`ReproductorMovil`): Xtra pide cada vídeo con un `PlaybackState` (lo
 * que se abre y por dónde) y aquí se pasa a lo que entiende el motor (`Medio`, el mismo de la tele). Sin Android: lo lee
 * la prueba en el PC (`MedioMovilTest`).
 */
object MedioMovil {

    /**
     * Si un vídeo de [tipo] se abre con el reproductor nuestro: los VOD, los directos y los clips con el reproductor
     * normal ([reproductor], el ajuste de Xtra). Lo descargado, el reproductor alternativo y un vídeo oculto que solo
     * llega con sus calidades («Buscar el vídeo de este directo», sin número de vídeo) siguen con la pantalla de Xtra.
     */
    fun usaElNuestro(e: PlaybackState?, reproductor: String?): Boolean =
        reproductor != C.MEDIA_PLAYER &&
            e?.type in setOf(BasePlaybackService.VIDEO, BasePlaybackService.STREAM, BasePlaybackService.CLIP) &&
            !(e?.type == BasePlaybackService.VIDEO && e.videoId.isNullOrBlank() && !e.qualities.isNullOrBlank())

    /**
     * El vídeo de [e]; null si no es de los nuestros o le falta qué abrir. La grabación de un VOD la busca el motor al
     * cargarlo (`ReglasMotor.grabacion`).
     */
    fun de(e: PlaybackState): Medio? = when (e.type) {
        BasePlaybackService.VIDEO -> e.videoId?.takeIf { it.isNotBlank() }?.let { id ->
            Medio.Vod(
                Video(
                    id = id,
                    titulo = e.title.orEmpty(),
                    canalLogin = e.channelLogin.orEmpty(),
                    canalNombre = e.channelName ?: e.channelLogin.orEmpty(),
                    canalLogo = e.channelImage,
                    duracion = e.durationSeconds ?: 0,
                    miniatura = e.thumbnail,
                    creado = e.createdAt,
                    juego = e.gameName,
                    canalId = e.channelId,
                ),
                grabacion = null,
                desde = e.position,
            )
        }
        BasePlaybackService.STREAM -> e.channelLogin?.takeIf { it.isNotBlank() }?.let { login ->
            Medio.EnVivo(
                Directo(
                    id = e.streamId,
                    canalLogin = login,
                    canalNombre = e.channelName ?: login,
                    canalLogo = e.channelImage,
                    canalId = e.channelId,
                    titulo = e.title.orEmpty(),
                    juego = e.gameName,
                    miniatura = e.thumbnail,
                    espectadores = e.viewerCount ?: 0,
                    inicio = e.createdAt,
                )
            )
        }
        BasePlaybackService.CLIP -> e.clipId?.takeIf { it.isNotBlank() }?.let { slug ->
            Medio.Recorte(
                Clip(
                    slug = slug,
                    titulo = e.title.orEmpty(),
                    canalNombre = e.channelName ?: e.channelLogin.orEmpty(),
                    miniatura = e.thumbnail,
                    duracion = e.durationSeconds ?: 0,
                    vistas = 0,
                    juego = e.gameName,
                    creado = e.createdAt,
                )
            )
        }
        else -> null
    }

    /**
     * Por dónde se guarda un vídeo para volver a abrirlo tras cerrarse la app (`ReproductorMovil`): por donde va
     * ([actual]), salvo mientras carga o con el reproductor aún en 0, que dejan lo de antes ([anterior]; null, que decida
     * `Repositorio.inicio`). Un directo o un vídeo acabado, null.
     */
    fun posicionParaVolver(esVod: Boolean, terminado: Boolean, cargando: Boolean, actual: Long, anterior: Long?): Long? = when {
        !esVod || terminado -> null
        cargando || actual <= 0 -> anterior
        else -> actual
    }
}
