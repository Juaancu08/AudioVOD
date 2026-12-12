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

    @Test
    fun unVodSeAbrePorDondeSePideYSinGrabacionQueLaBuscaElMotor() {
        val estado = PlaybackState(
            type = BasePlaybackService.VIDEO, videoId = "123", channelId = "9", channelLogin = "canal", channelName = "Canal",
            channelImage = "logo", gameName = "Juego", title = "Noche de juegos", thumbnail = "mini", createdAt = "2026-11-22T20:00:00Z",
            durationSeconds = 13087, position = 4_360_000,
        )
        val m = MedioMovil.de(estado) as Medio.Vod
        assertEquals("123", m.video.id)
        assertEquals("Noche de juegos", m.video.titulo)
        assertEquals("Canal", m.video.canalNombre)
        assertEquals("9", m.video.canalId)
        assertEquals(13087, m.video.duracion)
        // La grabación la busca el motor al cargar (`ReglasMotor.grabacion`), igual que en la tele.
        assertNull(m.grabacion)
        assertEquals(4_360_000L, m.desde)
    }

    @Test
    fun sinPosicionPedidaEmpiezaDondeTeQuedaste() {
        val m = MedioMovil.de(PlaybackState(type = BasePlaybackService.VIDEO, videoId = "5")) as Medio.Vod
        assertNull(m.desde)
        assertNull(m.grabacion)
        assertEquals("", m.video.titulo)
    }

    @Test
    fun unDirectoYUnClip() {
        val d = MedioMovil.de(
            PlaybackState(type = BasePlaybackService.STREAM, streamId = "7", channelLogin = "canal", channelName = "Canal", title = "Tarde", viewerCount = 3100),
        ) as Medio.EnVivo
        assertEquals("canal", d.directo.canalLogin)
        assertEquals(3100, d.directo.espectadores)
        val c = MedioMovil.de(
            PlaybackState(type = BasePlaybackService.CLIP, clipId = "Bonito", channelName = "Canal", title = "El clip", durationSeconds = 30),
        ) as Medio.Recorte
        assertEquals("Bonito", c.clip.slug)
        assertEquals(30, c.clip.duracion)
    }

    @Test
    fun loDescargadoYElReproductorAlternativoSiguenConXtra() {
        assertNull(MedioMovil.de(PlaybackState(type = BasePlaybackService.OFFLINE_VIDEO, offlineVideoId = 1)))
        assertNull(MedioMovil.de(PlaybackState(type = BasePlaybackService.VIDEO)))
        assertTrue(MedioMovil.usaElNuestro(PlaybackState(type = BasePlaybackService.VIDEO, videoId = "1"), C.EXOPLAYER))
        assertTrue(MedioMovil.usaElNuestro(PlaybackState(type = BasePlaybackService.STREAM), null))
        assertFalse(MedioMovil.usaElNuestro(PlaybackState(type = BasePlaybackService.OFFLINE_VIDEO), C.EXOPLAYER))
        assertFalse(MedioMovil.usaElNuestro(PlaybackState(type = BasePlaybackService.VIDEO, videoId = "1"), C.MEDIA_PLAYER))
        // «Buscar el vídeo de este directo» abre un vídeo oculto solo con sus calidades, sin número: con el de Xtra.
        assertFalse(MedioMovil.usaElNuestro(PlaybackState(type = BasePlaybackService.VIDEO, qualities = "[...]"), C.EXOPLAYER))
    }

    /**
     * R25 (M2): lo que se guarda para volver a abrir el vídeo tras cerrarse la app no es el 0 de un reproductor que aún
     * carga (al abrir, en un hueco, al recargar): entonces se queda lo de antes, y sin nada antes, null (decide
     * `Repositorio.inicio`, que sabe dónde ibas).
     */
    @Test
    fun loGuardadoParaVolverNoEsElCeroDeUnaCarga() {
        // Recién abierto, aún sin cargar: nada (no «posición 0»).
        assertNull(MedioMovil.posicionParaVolver(esVod = true, terminado = false, cargando = true, actual = 0, anterior = null))
        // A mitad de una recarga, lo de antes.
        assertEquals(4_360_000L, MedioMovil.posicionParaVolver(esVod = true, terminado = false, cargando = true, actual = 0, anterior = 4_360_000))
        // Cargado: por donde va.
        assertEquals(4_370_000L, MedioMovil.posicionParaVolver(esVod = true, terminado = false, cargando = false, actual = 4_370_000, anterior = 4_360_000))
        // Un 0 sin carga (el reproductor vacío) tampoco vale.
        assertEquals(4_360_000L, MedioMovil.posicionParaVolver(esVod = true, terminado = false, cargando = false, actual = 0, anterior = 4_360_000))
        // Un directo o un vídeo acabado no guardan posición.
        assertNull(MedioMovil.posicionParaVolver(esVod = false, terminado = false, cargando = false, actual = 5_000, anterior = null))
        assertNull(MedioMovil.posicionParaVolver(esVod = true, terminado = true, cargando = false, actual = 9_000, anterior = 5_000))
    }
}
