package com.github.andreyasadchy.xtra.tv

import com.github.andreyasadchy.xtra.model.PlaybackState
import com.github.andreyasadchy.xtra.ui.player.BasePlaybackService
import com.github.andreyasadchy.xtra.util.C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El reproductor del móvil (`ReproductorMovil`) abre lo que Xtra le pide (un `PlaybackState`) con nuestro motor: un VOD
 * con su grabación y por dónde empezar, un directo o un clip. Lo descargado y el reproductor alternativo de Xtra siguen
 * con la pantalla de Xtra.
 */
class MedioMovilTest {

    private val grabacion = Grabacion("canal", "2026-12-01", 0.0, "123", enDirecto = false)

    @Test
    fun unVodSeAbreConSuGrabacionYPorDondeSePide() {
        val estado = PlaybackState(
            type = BasePlaybackService.VIDEO, videoId = "123", channelId = "9", channelLogin = "canal", channelName = "Canal",
            channelImage = "logo", gameName = "Juego", title = "Noche de juegos", thumbnail = "mini", createdAt = "2026-11-22T20:00:00Z",
            durationSeconds = 13087, position = 4_360_000,
        )
        val m = MedioMovil.de(estado, listOf(grabacion)) as Medio.Vod
        assertEquals("123", m.video.id)
        assertEquals("Noche de juegos", m.video.titulo)
        assertEquals("Canal", m.video.canalNombre)
        assertEquals("9", m.video.canalId)
        assertEquals(13087, m.video.duracion)
        assertEquals(grabacion, m.grabacion)
        assertEquals(4_360_000L, m.desde)
    }

    @Test
    fun sinPosicionPedidaEmpiezaDondeTeQuedaste() {
        val m = MedioMovil.de(PlaybackState(type = BasePlaybackService.VIDEO, videoId = "5"), listOf(grabacion)) as Medio.Vod
        assertNull(m.desde)
        assertNull(m.grabacion)
        assertEquals("", m.video.titulo)
    }

    @Test
    fun unDirectoYUnClip() {
        val d = MedioMovil.de(
            PlaybackState(type = BasePlaybackService.STREAM, streamId = "7", channelLogin = "canal", channelName = "Canal", title = "Tarde", viewerCount = 3100),
            emptyList(),
        ) as Medio.EnVivo
        assertEquals("canal", d.directo.canalLogin)
        assertEquals(3100, d.directo.espectadores)
        val c = MedioMovil.de(
            PlaybackState(type = BasePlaybackService.CLIP, clipId = "Bonito", channelName = "Canal", title = "El clip", durationSeconds = 30),
            emptyList(),
        ) as Medio.Recorte
        assertEquals("Bonito", c.clip.slug)
        assertEquals(30, c.clip.duracion)
    }

    @Test
    fun loDescargadoYElReproductorAlternativoSiguenConXtra() {
        assertNull(MedioMovil.de(PlaybackState(type = BasePlaybackService.OFFLINE_VIDEO, offlineVideoId = 1), emptyList()))
        assertNull(MedioMovil.de(PlaybackState(type = BasePlaybackService.VIDEO), emptyList()))
        assertTrue(MedioMovil.usaElNuestro(PlaybackState(type = BasePlaybackService.VIDEO, videoId = "1"), C.EXOPLAYER))
        assertTrue(MedioMovil.usaElNuestro(PlaybackState(type = BasePlaybackService.STREAM), null))
        assertFalse(MedioMovil.usaElNuestro(PlaybackState(type = BasePlaybackService.OFFLINE_VIDEO), C.EXOPLAYER))
        assertFalse(MedioMovil.usaElNuestro(PlaybackState(type = BasePlaybackService.VIDEO, videoId = "1"), C.MEDIA_PLAYER))
        // «Buscar el vídeo de este directo» abre un vídeo oculto solo con sus calidades, sin número: con el de Xtra.
        assertFalse(MedioMovil.usaElNuestro(PlaybackState(type = BasePlaybackService.VIDEO, qualities = "[...]"), C.EXOPLAYER))
    }
}
