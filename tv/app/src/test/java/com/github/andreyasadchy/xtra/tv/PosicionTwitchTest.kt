package com.github.andreyasadchy.xtra.tv

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El punto donde te quedaste en un VOD, guardado en tu cuenta de Twitch: lo que se le pide, cómo se lee lo que
 * contesta y cada cuánto se le manda. Es lo mismo que guarda la web de Twitch, así que la tele, el móvil y Chrome
 * siguen por el mismo sitio.
 */
class PosicionTwitchTest {

    @Test
    fun consultaDeUnVod_llevaSuIdentificador() {
        val j = JSONObject(PosicionTwitch.consultaPosicion("2290418813"))
        assertTrue(j.getString("query").contains("viewingHistory"))
        assertEquals("2290418813", j.getJSONObject("variables").getString("id"))
    }

    @Test
    fun leePosicion_enMilisegundos_conSuHora() {
        val r = """{"data":{"video":{"id":"1","lengthSeconds":13200,"self":{"viewingHistory":{"position":7425,"updatedAt":"2026-12-07T10:00:00.123Z"}}}}}"""
        assertEquals(7_425_000L to 1796637600123L, PosicionTwitch.leerPosicion(r))
        assertTrue(JSONObject(PosicionTwitch.consultaPosicion("1")).getString("query").contains("lengthSeconds"))
    }

    @Test
    fun vistoHastaElFinalEnOtroSitio_empiezaDeNuevo() {
        // En el último minuto: desde el principio, también en el móvil, que al abrir aún no sabe la duración.
        val r = """{"data":{"video":{"id":"1","lengthSeconds":4194,"self":{"viewingHistory":{"position":4170,"updatedAt":"2026-12-07T10:00:00Z"}}}}}"""
        assertEquals(0L, PosicionTwitch.leerPosicion(r)!!.first)
    }

    @Test
    fun manda_loMasReciente_entreTwitchYElAparato() {
        val twitch = 600_000L to 2_000L
        assertEquals(600_000L, PosicionTwitch.elegir(twitch, local = 300_000L, localVisto = 1_000L))
        // Si lo del aparato es más nuevo (no llegó a Twitch), manda el aparato.
        assertEquals(300_000L, PosicionTwitch.elegir(twitch, local = 300_000L, localVisto = 3_000L))
        // Sin la hora del aparato (el móvil), manda Twitch; sin Twitch, el aparato.
        assertEquals(600_000L, PosicionTwitch.elegir(twitch, local = 300_000L, localVisto = null))
        assertEquals(300_000L, PosicionTwitch.elegir(null, local = 300_000L, localVisto = null))
        assertEquals(0L, PosicionTwitch.elegir(null, local = null, localVisto = null))
    }

    @Test
    fun sinHistorial_noHayPosicion() {
        assertNull(PosicionTwitch.leerPosicion("""{"data":{"video":{"id":"1","self":{"viewingHistory":null}}}}"""))
        assertNull(PosicionTwitch.leerPosicion("""{"data":{"video":{"id":"1","self":null}}}"""))
        assertNull(PosicionTwitch.leerPosicion("""{"data":{"video":null}}"""))
        assertNull(PosicionTwitch.leerPosicion("""{"errors":[{"message":"failed integrity check"}]}"""))
        assertNull(PosicionTwitch.leerPosicion("no es json"))
    }

    @Test
    fun errores_soloElMensaje() {
        assertEquals("failed integrity check; x", PosicionTwitch.errores("""{"errors":[{"message":"failed integrity check"},{"message":"x"}]}"""))
        assertNull(PosicionTwitch.errores("""{"data":{}}"""))
        assertNull(PosicionTwitch.errores("no es json"))
    }

    @Test
    fun guardar_mandaSegundosEnteros() {
        val j = JSONObject(PosicionTwitch.mutacionGuardar("111", "2290418813", 7_425_900L))
        assertTrue(j.getString("query").contains("updateUserViewedVideo"))
        val input = j.getJSONObject("variables").getJSONObject("input")
        assertEquals("111", input.getString("userID"))
        assertEquals("2290418813", input.getString("videoID"))
        assertEquals("VOD", input.getString("videoType"))
        assertEquals(7425, input.getInt("position"))
    }

    @Test
    fun guardado_soloEsBuenoSinErrores() {
        assertTrue(PosicionTwitch.guardadoBien("""{"data":{"updateUserViewedVideo":{"video":{"id":"2290418813"}}}}"""))
        assertFalse(PosicionTwitch.guardadoBien("""{"data":{"updateUserViewedVideo":null}}"""))
        assertFalse(PosicionTwitch.guardadoBien("""{"data":{"updateUserViewedVideo":{"video":{"id":"1"}}},"errors":[{"message":"x"}]}"""))
        assertFalse(PosicionTwitch.guardadoBien("""{"errors":[{"message":"failed integrity check"}]}"""))
        assertFalse(PosicionTwitch.guardadoBien(""))
    }

    @Test
    fun consultaDeVariosVods_unaPorVod_enUnaSolaPeticion() {
        val q = JSONObject(PosicionTwitch.consultaPosiciones(listOf("222", "333"))).getString("query")
        assertTrue(q.contains("""v0:video(id:"222")"""))
        assertTrue(q.contains("""v1:video(id:"333")"""))
        assertTrue(q.contains("viewingHistory{position updatedAt}"))
    }

    @Test
    fun variosVods_enTandasDe15_elLimiteDeTwitch() {
        // Con más, Twitch contesta «The number of root field aliases 30 exceeds the root field aliases limit allowed (15)».
        val t = PosicionTwitch.tandas((1..31).map { it.toString() })
        assertEquals(listOf(15, 15, 1), t.map { it.size })
        t.forEach { assertFalse(JSONObject(PosicionTwitch.consultaPosiciones(it)).getString("query").contains("v15:")) }
    }

    @Test
    fun consultaDeVariosVods_soloIdentificadoresDeNumeros() {
        // Nada que no sea un número entra en la consulta.
        val q = JSONObject(PosicionTwitch.consultaPosiciones(listOf("1\"}x", "44"))).getString("query")
        assertFalse(q.contains("x"))
        assertTrue(q.contains("""v0:video(id:"44")"""))
    }

    @Test
    fun leeElPuntoYLaHoraDeCadaVod() {
        val r = """{"data":{
            "v0":{"id":"222","self":{"viewingHistory":{"position":11700,"updatedAt":"2026-12-07T10:00:00.123Z"}}},
            "v1":{"id":"333","self":{"viewingHistory":null}},
            "v2":null}}"""
        val m = PosicionTwitch.leerPosiciones(r)
        assertEquals(1, m.size)
        assertEquals(11_700_000L, m["222"]!!.first)
        assertEquals(1796637600123L, m["222"]!!.second)
    }

    @Test
    fun seguirViendo_conLosVodsQueTwitchSabeQueHasVisto_elMasRecientePrimero() {
        val videos = listOf(reciente("1", 0, 0).video, reciente("2", 0, 0).video, reciente("3", 0, 0).video)
        val posiciones = mapOf("1" to (60_000L to 100L), "3" to (90_000L to 300L), "9" to (1L to 1L))
        val l = PosicionTwitch.vistos(videos, posiciones)
        assertEquals(listOf("3", "1"), l.map { it.video.id })
        assertEquals(90_000L, l[0].posicion)
        assertEquals(300L, l[0].visto)
    }

    @Test
    fun conErrores_ningunPunto() {
        assertEquals(0, PosicionTwitch.leerPosiciones("""{"errors":[{"message":"x"}]}""").size)
        assertEquals(0, PosicionTwitch.leerPosiciones("no").size)
    }

    @Test
    fun ritmo_seGuardaCadaTreintaSegundos() {
        val r = PosicionTwitch.Ritmo()
        assertTrue(r.toca(60_000, ahora = 1_000_000, forzar = false))
        r.enviado(60_000, 1_000_000)
        assertFalse(r.toca(70_000, ahora = 1_010_000, forzar = false))
        assertTrue(r.toca(90_000, ahora = 1_030_000, forzar = false))
    }

    @Test
    fun ritmo_alPausarOCerrar_seGuardaYa() {
        val r = PosicionTwitch.Ritmo()
        r.enviado(60_000, 1_000_000)
        assertTrue(r.toca(65_000, ahora = 1_005_000, forzar = true))
    }

    @Test
    fun ritmo_noRepiteElMismoSegundo() {
        val r = PosicionTwitch.Ritmo()
        r.enviado(60_000, 1_000_000)
        assertFalse(r.toca(60_400, ahora = 1_100_000, forzar = true))
    }

    @Test
    fun vistoHastaElFinal_empiezaDeNuevo() {
        val hora = 3_600_000L
        assertEquals(0L, PosicionTwitch.alEmpezar(hora - 30_000, hora))
        assertEquals(hora - 120_000, PosicionTwitch.alEmpezar(hora - 120_000, hora))
        // Sin la duración, tal cual.
        assertEquals(hora - 30_000, PosicionTwitch.alEmpezar(hora - 30_000, null))
    }

    private fun reciente(id: String, pos: Long, visto: Long) =
        Reciente(Video(id, "t$id", "canal", "Canal", null, 3600, null, null, null), pos, visto)

    @Test
    fun seguirViendo_loDejadoEnSuUltimoMinutoEstaTerminado_vengaDeDondeVenga() {
        // Revisión 18: el vídeo dura 3600 s. Lo dejado a 30 s del final sale de la fila, del aparato o de Twitch, y no
        // deja ver en su lugar una posición más vieja del mismo vídeo como si estuviera empezado.
        val fin = 3_600_000L - 30_000
        val delAparato = PosicionTwitch.unir(listOf(reciente("1", fin, 300), reciente("2", 600_000, 200)), listOf(reciente("1", 900_000, 100)))
        assertEquals(listOf("2"), delAparato.map { it.video.id })
        val deTwitch = PosicionTwitch.unir(listOf(reciente("1", 900_000, 100)), listOf(reciente("1", fin, 300)))
        assertEquals(emptyList<String>(), deTwitch.map { it.video.id })
        // Lo que llega de Twitch se queda con su posición tal cual hasta unirlo
        assertEquals(fin, PosicionTwitch.vistos(listOf(reciente("1", 0, 0).video), mapOf("1" to (fin to 300L))).single().posicion)
    }

    @Test
    fun seguirViendo_uneTwitchYElAparato_conLoMasReciente() {
        val aparato = listOf(reciente("1", 50_000, 300), reciente("2", 10_000, 100))
        val twitch = listOf(reciente("3", 70_000, 400), reciente("1", 20_000, 200), reciente("4", 5_000, 50))
        val l = PosicionTwitch.unir(aparato, twitch)
        assertEquals(listOf("3", "1", "2", "4"), l.map { it.video.id })
        // Del 1 manda lo último que se vio, aquí en el aparato.
        assertEquals(50_000L, l[1].posicion)
    }

    @Test
    fun seguirViendo_comoMucho12() {
        val l = PosicionTwitch.unir((1..10).map { reciente("a$it", 1, it.toLong()) }, (1..10).map { reciente("b$it", 1, it.toLong()) })
        assertEquals(12, l.size)
    }

    @Test
    fun ritmo_nuncaMandaElFinal() {
        // Al acabar (o en el último minuto) no se manda nada: así no se borra lo visto ni se «sigue» desde el final.
        val r = PosicionTwitch.Ritmo()
        assertFalse(r.toca(3_590_000, ahora = 1_000_000, forzar = true, duracionMs = 3_600_000))
        assertTrue(r.toca(3_500_000, ahora = 1_000_000, forzar = true, duracionMs = 3_600_000))
    }

    @Test
    fun ritmo_nuncaMandaElPrincipio_paraNoBorrarLoVisto() {
        val r = PosicionTwitch.Ritmo()
        assertFalse(r.toca(0, ahora = 1_000_000, forzar = true))
        assertFalse(r.toca(800, ahora = 1_000_000, forzar = true))
    }
}
