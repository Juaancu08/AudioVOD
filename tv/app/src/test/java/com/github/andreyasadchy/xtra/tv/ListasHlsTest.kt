package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * La lista de audio que la tele y el móvil arman con una grabación del servidor: cada trozo en su segundo del VOD
 * (marca − ancla) y, donde falta grabación, un hueco en el que suena el audio de Twitch.
 */
class ListasHlsTest {

    private val dt = 1024.0 / 48000.0
    private val ancla = 62.5
    private val base = "https://servidor/canal/2026-12-07/"

    /** info.json de muestra: trozos de 1500 tramas (32 s) a partir del segundo [desde] del VOD, sin los de [faltan]. */
    private fun infoJson(trozos: Int, desde: Double = 0.0, faltan: Set<Int> = emptySet(), ancla: String = this.ancla.toString()): String {
        val lista = (0 until trozos).filter { it !in faltan }.joinToString(",") { i ->
            String.format(Locale.US, "[\"%05d.aac\", %.6f, 1500]", i, this.ancla + desde + i * 32.0)
        }
        return """{"v": 1, "canal": "canal", "ancla": $ancla, "ancla_exacta": true, "dt": $dt, "trozos": [$lista]}"""
    }

    /** Lee la lista generada: segundo del VOD en que empieza cada segmento, si es hueco y su duración. */
    private data class Segmento(val inicio: Double, val duracion: Double, val hueco: Boolean, val uri: String)

    private fun segmentos(lista: String): List<Segmento> {
        val res = mutableListOf<Segmento>()
        var t = 0.0
        var hueco = false
        var dur = 0.0
        for (l in lista.lines()) {
            when {
                l == "#EXT-X-GAP" -> hueco = true
                l.startsWith("#EXTINF:") -> dur = l.substring(8).substringBefore(',').toDouble()
                l.isNotBlank() && !l.startsWith("#") -> {
                    res.add(Segmento(t, dur, hueco, l))
                    t += dur
                    hueco = false
                }
            }
        }
        return res
    }

    @Test
    fun unHuecoEnMedioQuedaEnSuSitioYLoDeDespuesEnSuSegundo() {
        val info = ListasHls.leerInfo(infoJson(5, faltan = setOf(2)))
        val lista = ListasHls.audio(base, info, duracionVideo = 160.0)!!

        assertEquals(listOf(Tramo(64.0, 96.0)), lista.huecos.map { Tramo(r(it.inicio), r(it.fin)) })
        val segs = segmentos(lista.texto)
        assertEquals(5, segs.size)
        val hueco = segs.single { it.hueco }
        assertEquals(64.0, hueco.inicio, 1e-6)
        assertEquals(32.0, hueco.duracion, 1e-6)
        // Cada trozo real empieza en el segundo del VOD que dice su marca (marca − ancla), también tras el hueco.
        for (s in segs.filter { !it.hueco }) {
            val nombre = s.uri.removePrefix(base)
            assertEquals("$nombre fuera de su sitio", lista.marcas.getValue(nombre) - ancla, s.inicio, 1e-6)
        }
        assertEquals(listOf(0.0, 32.0, 96.0, 128.0), segs.filter { !it.hueco }.map { r(it.inicio) })
        // El reproductor solo pide al servidor los trozos que existen (el hueco no lleva etiqueta de tiempo).
        assertEquals(setOf("00000.aac", "00001.aac", "00003.aac", "00004.aac"), lista.marcas.keys)
    }

    @Test
    fun sinHuecosNoHayHuecos() {
        val lista = ListasHls.audio(base, ListasHls.leerInfo(infoJson(5)), 160.0)!!
        assertTrue(lista.huecos.isEmpty())
        assertFalse(lista.texto.contains("#EXT-X-GAP"))
    }

    @Test
    fun grabacionQueEmpiezaTardeOAcabaPronto() {
        // Empieza en el segundo 10 y el VOD dura 300: hueco al principio y otro hasta el final.
        val lista = ListasHls.audio(base, ListasHls.leerInfo(infoJson(5, desde = 10.0)), 300.0)!!
        assertEquals(2, lista.huecos.size)
        assertEquals(Tramo(0.0, 10.0), lista.huecos[0].let { Tramo(r(it.inicio), r(it.fin)) })
        assertEquals(170.0, lista.huecos[1].inicio, 1e-6)
        assertEquals(Double.MAX_VALUE, lista.huecos[1].fin, 0.0)
        assertEquals(10.0, segmentos(lista.texto).first { !it.hueco }.inicio, 1e-6)
    }

    @Test
    fun loGrabadoAntesDelVodSeSalta() {
        // El grabador empezó 64 s antes que el VOD: los dos primeros trozos no caben.
        val lista = ListasHls.audio(base, ListasHls.leerInfo(infoJson(5, desde = -64.0)), 96.0)!!
        assertEquals(setOf("00002.aac", "00003.aac", "00004.aac"), lista.marcas.keys)
        assertTrue(lista.huecos.isEmpty())
    }

    @Test
    fun mismaReglaQueLaExtension() {
        // El mismo caso que extension-logica.test.js («los trozos se colocan con la regla de la app»): un trozo que
        // empieza 20 ms antes del segundo 0 se queda; el de antes del VOD y el que se pisa con el anterior, no.
        val trozos = listOf("00000.aac" to ancla - 64, "00001.aac" to ancla - 0.02, "00002.aac" to ancla + 31.98 - 10, "00003.aac" to ancla + 31.98)
            .joinToString(",") { (f, m) -> String.format(Locale.US, "[\"%s\", %.6f, 1500]", f, m) }
        val info = ListasHls.leerInfo("""{"v": 1, "canal": "canal", "ancla": $ancla, "ancla_exacta": true, "dt": $dt, "trozos": [$trozos]}""")
        val lista = ListasHls.audio(base, info, duracionVideo = 64.0)!!
        assertEquals(setOf("00001.aac", "00003.aac"), lista.marcas.keys)
        assertEquals(listOf("${base}00001.aac", "${base}00003.aac"), segmentos(lista.texto).filter { !it.hueco }.map { it.uri })
    }

    @Test
    fun sinAnclaNoSePuedeSincronizar() {
        assertNull(ListasHls.audio(base, ListasHls.leerInfo(infoJson(3, ancla = "null")), 96.0))
    }

    @Test
    fun enElHuecoSuenaTwitchConSusMargenes() {
        val huecos = listOf(Tramo(64.0, 96.0))
        assertFalse(ListasHls.enHueco(huecos, 60.9))
        assertTrue(ListasHls.enHueco(huecos, 61.0))
        assertTrue(ListasHls.enHueco(huecos, 80.0))
        assertTrue(ListasHls.enHueco(huecos, 96.4))
        assertFalse(ListasHls.enHueco(huecos, 96.5))
        assertFalse(ListasHls.enHueco(emptyList(), 80.0))
    }

    private val maestra = """
        #EXTM3U
        #EXT-X-TWITCH-INFO:ORIGIN="s3"
        #EXT-X-MEDIA:TYPE=VIDEO,GROUP-ID="chunked",NAME="1080p60",AUTOSELECT=NO,DEFAULT=NO
        #EXT-X-STREAM-INF:BANDWIDTH=6000000,CODECS="avc1.64002A,mp4a.40.2",RESOLUTION=1920x1080,VIDEO="chunked",FRAME-RATE=60.000
        https://twitch/chunked/index-dvr.m3u8
        #EXT-X-MEDIA:TYPE=VIDEO,GROUP-ID="720p60",NAME="720p60",AUTOSELECT=YES,DEFAULT=YES
        #EXT-X-STREAM-INF:BANDWIDTH=3000000,CODECS="avc1.4D401F,mp4a.40.2",RESOLUTION=1280x720,VIDEO="720p60",FRAME-RATE=60.000
        https://twitch/720p60/index-dvr.m3u8
        #EXT-X-MEDIA:TYPE=VIDEO,GROUP-ID="audio_only",NAME="Audio Only",AUTOSELECT=NO,DEFAULT=NO
        #EXT-X-STREAM-INF:BANDWIDTH=160000,CODECS="mp4a.40.2",VIDEO="audio_only"
        https://twitch/audio_only/index-dvr.m3u8
    """.trimIndent()

    @Test
    fun laMaestraLlevaNuestraPistaDeAudioYSinSoloAudio() {
        val m = ListasHls.maestraConAudio(maestra, FuenteAvod.URI_AUDIO)!!
        assertTrue(m.contains("#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"avod\""))
        assertTrue(m.contains("URI=\"${FuenteAvod.URI_AUDIO}\""))
        assertEquals(2, m.lines().count { it.startsWith("#EXT-X-STREAM-INF:") && it.endsWith(",AUDIO=\"avod\"") })
        assertTrue(m.contains("https://twitch/chunked/index-dvr.m3u8"))
        assertFalse(m.contains("audio_only/index-dvr.m3u8"))
    }

    @Test
    fun siTwitchYaDeclaraPistasDeAudioNoSeToca() {
        assertNull(ListasHls.maestraConAudio(maestra.replace("TYPE=VIDEO,GROUP-ID=\"720p60\"", "TYPE=AUDIO,GROUP-ID=\"a\""), FuenteAvod.URI_AUDIO))
    }

    /**
     * Tras un maratón de más de 26,5 h, el grabador guarda la marca «desenrollada» (pasa de 2^33/90000 s) y, si empezó a
     * grabar ya pasada la vuelta, el ancla queda negativa (R9). Cada trozo sigue en «marca − ancla».
     */
    @Test
    fun lasMarcasDeUnMaratonQuedanEnSuSegundo() {
        val vuelta = (1L shl 33) / 90000.0
        fun lista(ancla: Double, primera: Double): String {
            val trozos = (0 until 3).joinToString(",") { i ->
                String.format(Locale.US, "[\"%05d.aac\", %.6f, 1500]", i, primera + i * 32.0)
            }
            return String.format(Locale.US, "{\"v\": 1, \"canal\": \"canal\", \"ancla\": %.6f, \"ancla_exacta\": true, " +
                "\"dt\": $dt, \"trozos\": [$trozos]}", ancla)
        }
        // Grabado desde el principio: marcas de más de una vuelta
        val desdeElPrincipio = ListasHls.audio(base, ListasHls.leerInfo(lista(ancla, ancla + vuelta + 100.0)), vuelta + 300.0)!!
        assertEquals(vuelta + 100.0, segmentos(desdeElPrincipio.texto).first { !it.hueco }.inicio, 1e-3)
        // Empezó a grabar pasada la vuelta: marcas pequeñas, ancla negativa
        val tarde = ListasHls.audio(base, ListasHls.leerInfo(lista(ancla - vuelta, ancla + 100.0)), vuelta + 300.0)!!
        assertEquals(vuelta + 100.0, segmentos(tarde.texto).first { !it.hueco }.inicio, 1e-3)
        // Y la etiqueta de tiempo de cada trozo vuelve a los 33 bits del vídeo
        assertEquals(((ancla + 100.0) * 90000).toLong(), marca(FuenteAvod.etiquetaId3(ancla + vuelta + 100.0)))
    }

    @Test
    fun laEtiquetaDeTiempoDeCadaTrozo() {
        val e = FuenteAvod.etiquetaId3(1.0)
        assertEquals(73, e.size)
        assertEquals("ID3", String(e, 0, 3, Charsets.ISO_8859_1))
        assertEquals("PRIV", String(e, 10, 4, Charsets.ISO_8859_1))
        assertNotNull(String(e, 20, 44, Charsets.ISO_8859_1).takeIf { it == "com.apple.streaming.transportStreamTimestamp" })
        assertEquals(90000L, marca(e))
        // La marca va en 33 bits, como en el vídeo: pasado el máximo vuelve a empezar.
        assertEquals(90000L, marca(FuenteAvod.etiquetaId3(1.0 + (1L shl 33) / 90000.0)))
        assertEquals(5_625_000L, marca(FuenteAvod.etiquetaId3(62.5)))
    }

    private fun marca(e: ByteArray): Long = (e.size - 8 until e.size).fold(0L) { a, i -> (a shl 8) or (e[i].toLong() and 0xFF) }

    private fun r(x: Double) = Math.round(x * 1000) / 1000.0
}
