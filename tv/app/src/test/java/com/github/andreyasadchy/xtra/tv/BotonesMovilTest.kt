package com.github.andreyasadchy.xtra.tv

import com.github.andreyasadchy.xtra.tv.BotonesMovil.DosToques
import com.github.andreyasadchy.xtra.tv.BotonesMovil.Id
import com.github.andreyasadchy.xtra.tv.BotonesMovil.Situacion
import com.github.andreyasadchy.xtra.tv.BotonesMovil.Tipo
import com.github.andreyasadchy.xtra.tv.BotonesMovil.Zona
import com.github.andreyasadchy.xtra.model.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Los botones, el menú ⋮, «Apagar a una hora» y los gestos del reproductor del móvil (lámina `MovilReproductor`), con
 * las claves y los valores de fábrica de Xtra.
 */
class BotonesMovilTest {

    /** Lo de fábrica: cada clave con su valor por defecto. */
    private val deFabrica: (String, Boolean) -> Boolean = { _, def -> def }

    private fun con(vararg encendidas: String): (String, Boolean) -> Boolean = { k, def -> if (k in encendidas) true else def }

    @Test
    fun deFabricaSonLosDeXtra() {
        val b = BotonesMovil.botones(Situacion(Tipo.VOD, hayCapitulos = true), deFabrica)
        assertTrue(b.minimizar && b.forma && b.velocidad && b.calidad && b.menu && b.capitulos && b.recargar)
        assertTrue(b.volumen && b.igualar && b.chat && b.pantallaCompleta && b.pausa)
        assertFalse(b.descargar || b.seguir || b.temporizador || b.soloAudio || b.subtitulos || b.escribir || b.irAlDirecto)
    }

    @Test
    fun cadaBotonSaleSoloDondeTieneSentido() {
        // Sin capítulos no hay botón; en un directo, ni velocidad ni pausa (salvo «Pausa en los directos»).
        assertFalse(BotonesMovil.botones(Situacion(Tipo.VOD, hayCapitulos = false), deFabrica).capitulos)
        val vivo = BotonesMovil.botones(Situacion(Tipo.DIRECTO), deFabrica)
        assertFalse(vivo.velocidad || vivo.pausa || vivo.capitulos)
        assertTrue(BotonesMovil.botones(Situacion(Tipo.DIRECTO), con("player_pause")).pausa)
        // «Ir al directo» y «Escribir en el chat», solo en un directo; escribir, además, con sesión y con chat.
        assertTrue(BotonesMovil.botones(Situacion(Tipo.DIRECTO), con("player_seeklive")).irAlDirecto)
        assertFalse(BotonesMovil.botones(Situacion(Tipo.VOD), con("player_seeklive")).irAlDirecto)
        assertFalse(BotonesMovil.botones(Situacion(Tipo.DIRECTO), con("player_chatbartoggle")).escribir)
        assertTrue(BotonesMovil.botones(Situacion(Tipo.DIRECTO, conSesion = true), con("player_chatbartoggle")).escribir)
        assertFalse(BotonesMovil.botones(Situacion(Tipo.DIRECTO, conSesion = true, chatQuitado = true), con("player_chatbartoggle")).escribir)
        // Igualar el volumen necesita Android 9; los clips no tienen chat.
        assertFalse(BotonesMovil.botones(Situacion(Tipo.VOD, android9 = false), deFabrica).igualar)
        assertFalse(BotonesMovil.botones(Situacion(Tipo.CLIP), deFabrica).chat)
        // Subtítulos, solo si el vídeo los trae.
        assertFalse(BotonesMovil.botones(Situacion(Tipo.VOD), con("player_subtitles")).subtitulos)
        assertTrue(BotonesMovil.botones(Situacion(Tipo.VOD, haySubtitulos = true), con("player_subtitles")).subtitulos)
        // Seguir al canal, si Xtra puede guardarlo.
        assertFalse(BotonesMovil.botones(Situacion(Tipo.VOD, seguirPosible = false), con("player_follow")).seguir)
    }

    @Test
    fun apagarLosBotonesEnAjustesLosQuita() {
        val nada: (String, Boolean) -> Boolean = { _, _ -> false }
        val b = BotonesMovil.botones(Situacion(Tipo.VOD, hayCapitulos = true), nada)
        assertFalse(b.minimizar || b.forma || b.velocidad || b.calidad || b.menu || b.capitulos || b.recargar)
        assertFalse(b.volumen || b.igualar || b.chat || b.pantallaCompleta)
        // La pausa de un VOD no se quita.
        assertTrue(b.pausa)
    }

    @Test
    fun elMenuDeFabricaEsElDeLaLamina() {
        val e = BotonesMovil.Estado()
        assertEquals(
            listOf("Descargar", "Guardar", "Compartir", "Apagar a una hora", "Volver a cargar los emotes"),
            BotonesMovil.menu(Situacion(Tipo.VOD), e, deFabrica).map { it.nombre },
        )
        assertEquals(
            listOf(
                "Lista de espectadores", "Descargar", "Compartir", "Buscar el vídeo de este directo", "Apagar a una hora",
                "Ocultar la caja de escribir", "Volver a cargar los emotes", "Salir del chat",
            ),
            BotonesMovil.menu(Situacion(Tipo.DIRECTO, conSesion = true), e, deFabrica).map { it.nombre },
        )
        assertEquals(
            listOf("Descargar", "Compartir", "Apagar a una hora"),
            BotonesMovil.menu(Situacion(Tipo.CLIP), e, deFabrica).map { it.nombre },
        )
        // Sin sesión no se escribe en el chat; sin chat, nada del chat.
        assertFalse(BotonesMovil.menu(Situacion(Tipo.DIRECTO), e, deFabrica).any { it.id == Id.ESCRIBIR })
        assertFalse(BotonesMovil.menu(Situacion(Tipo.DIRECTO, chatQuitado = true), e, deFabrica).any { it.id in setOf(Id.EMOTES, Id.SALIR_CHAT) })
    }

    @Test
    fun lasFilasDicenComoEstan() {
        val s = Situacion(Tipo.DIRECTO, conSesion = true, vertical = false)
        val m = BotonesMovil.menu(
            s, BotonesMovil.Estado(quedaMs = 25 * 60_000L - 5_000, cajaDelChat = false, chatConectado = false, chatAbierto = true),
            con("player_menu_chat_toggle"),
        )
        assertEquals("Quedan 25 min", m.first { it.id == Id.APAGAR }.detalle)
        assertEquals("Escribir en el chat", m.first { it.id == Id.ESCRIBIR }.nombre)
        assertEquals("Volver a entrar en el chat", m.first { it.id == Id.SALIR_CHAT }.nombre)
        assertEquals("Ocultar el chat", m.first { it.id == Id.CHAT }.nombre)
        val vod = BotonesMovil.menu(Situacion(Tipo.VOD), BotonesMovil.Estado(guardado = true), deFabrica)
        assertEquals("Quitar de guardados", vod.first { it.id == Id.GUARDAR }.nombre)
        // «Forma de la imagen» y «Ver u ocultar el chat» del menú, solo tumbado (como Xtra).
        assertFalse(BotonesMovil.menu(Situacion(Tipo.VOD), BotonesMovil.Estado(), con("player_menu_aspect")).any { it.id == Id.FORMA })
        assertTrue(BotonesMovil.menu(Situacion(Tipo.VOD, vertical = false), BotonesMovil.Estado(), con("player_menu_aspect")).any { it.id == Id.FORMA })
    }

    @Test
    fun apagarAUnaHora() {
        assertEquals("1 h 30 min", BotonesMovil.tiempo(1, 30))
        assertEquals("2 h", BotonesMovil.tiempo(2, 0))
        assertEquals("30 min", BotonesMovil.tiempo(0, 30))
        assertEquals("Se para dentro de 45 min", BotonesMovil.avisoTemporizador(0, 45))
        // Nunca «Quedan 0 min» mientras corre.
        assertEquals("Quedan 1 min", BotonesMovil.quedan(10_000))
        assertEquals("Quedan 1 h 5 min", BotonesMovil.quedan(64 * 60_000L + 1))
        // Al abrirlo: lo que falta, en pasos de 5 min hacia arriba; si no está puesto, lo último que se eligió.
        assertEquals(0 to 25, BotonesMovil.inicioTemporizador(21 * 60_000L, 30))
        assertEquals(0 to 30, BotonesMovil.inicioTemporizador(null, 30))
        assertEquals(1 to 15, BotonesMovil.inicioTemporizador(null, 73))
    }

    @Test
    fun losDosToques() {
        assertEquals(Zona.IZQUIERDA, BotonesMovil.zona(30f, 400f))
        assertEquals(Zona.CENTRO, BotonesMovil.zona(200f, 400f))
        assertEquals(Zona.DERECHA, BotonesMovil.zona(380f, 400f))
        assertEquals(DosToques.ATRAS, BotonesMovil.dosToques(Zona.IZQUIERDA, vertical = true, hayBarra = true, chatConDosToques = true))
        assertEquals(DosToques.ADELANTE, BotonesMovil.dosToques(Zona.DERECHA, vertical = false, hayBarra = true, chatConDosToques = true))
        // En un directo no hay barra: los lados no saltan.
        assertEquals(DosToques.BOTONES, BotonesMovil.dosToques(Zona.DERECHA, vertical = true, hayBarra = false, chatConDosToques = true))
        // El centro abre el chat solo tumbado y con el ajuste encendido.
        assertEquals(DosToques.CHAT, BotonesMovil.dosToques(Zona.CENTRO, vertical = false, hayBarra = true, chatConDosToques = true))
        assertEquals(DosToques.BOTONES, BotonesMovil.dosToques(Zona.CENTRO, vertical = true, hayBarra = true, chatConDosToques = true))
        assertEquals(DosToques.BOTONES, BotonesMovil.dosToques(Zona.CENTRO, vertical = false, hayBarra = true, chatConDosToques = false))
    }

    @Test
    fun arrastrarHaciaAbajo() {
        assertTrue(BotonesMovil.minimizarAlSoltar(200f, 600f, 0f))
        assertFalse(BotonesMovil.minimizarAlSoltar(100f, 600f, 0f))
        assertTrue(BotonesMovil.minimizarAlSoltar(80f, 600f, 3000f))
        assertFalse(BotonesMovil.minimizarAlSoltar(20f, 600f, 3000f))
    }

    @Test
    fun lasCalidadesParaDescargar() {
        val q = BotonesMovil.ordenarCalidades(
            listOf(
                VideoQuality("audio_only", 0, 0f, 160_000, "mp4a", "a"),
                VideoQuality("480p30", 480, 30f, 1_400_000, "avc1", "c"),
                VideoQuality("chunked", 1080, 60f, 8_000_000, "avc1", "s"),
                VideoQuality("720p60", 720, 60f, 3_000_000, "avc1", "b"),
                VideoQuality("source", 1080, 60f, 9_000_000, "avc1", "x"),
            )
        )
        assertEquals(listOf(VideoQuality.SOURCE_QUALITY, "chunked", "720p60", "480p30", VideoQuality.AUDIO_ONLY_QUALITY), q.map { it.name })
        assertEquals("x", q.first().url)
        assertEquals("a", q.last().url)
    }
}
