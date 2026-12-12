package com.github.andreyasadchy.xtra.tv

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

/**
 * Buscar versión nueva aunque la consulta de GitHub falle. La consulta de GitHub sin sesión tiene un cupo de 60 por hora
 * y por conexión, y en casa todos los aparatos salen por la misma: si se gasta, se mira la página
 * `releases/latest`, que lleva a `/releases/tag/vX.Y.Z` y no tiene ese cupo. Si tampoco, el motivo se dice.
 * Se prueba contra un GitHub de mentira servido en el PC.
 */
class BuscarVersionTest {

    private val github = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply { start() }
    private val base = "http://127.0.0.1:${github.address.port}"
    private val api = "$base/api/latest"
    private val web = "$base/Mvrex/Reswitch/releases/latest"

    @After
    fun parar() = github.stop(0)

    private fun responder(ruta: String, codigo: Int, cuerpo: String = "", destino: String? = null) {
        github.createContext(ruta) { e ->
            destino?.let { e.responseHeaders.add("Location", it) }
            val bytes = cuerpo.toByteArray()
            e.sendResponseHeaders(codigo, if (bytes.isEmpty()) -1 else bytes.size.toLong())
            if (bytes.isNotEmpty()) e.responseBody.use { it.write(bytes) }
            e.close()
        }
    }

    private val releaseConApk = """{"tag_name": "v0.4.1", "body": "Notas", "assets": [{"name": "Reswitch.apk",
        "size": 99, "browser_download_url": "https://github.com/Mvrex/Reswitch/releases/download/v0.4.1/Reswitch.apk"}]}"""

    @Test
    fun conLaConsulta_tomaLaVersionYSuApk() = runBlocking {
        responder("/api/latest", 200, releaseConApk)
        val b = Actualizador.buscar(api, web) as Actualizador.Busqueda.Hecha
        assertEquals("0.4.1", b.ultima!!.numero)
        assertEquals(99L, b.ultima!!.tamano)
    }

    @Test
    fun cupoGastado_miraLaPaginaDeLaUltima() = runBlocking {
        responder("/api/latest", 403, """{"message": "API rate limit exceeded"}""")
        responder("/Mvrex/Reswitch/releases/latest", 302, destino = "https://github.com/Mvrex/Reswitch/releases/tag/v0.4.2")
        responder("/Mvrex/Reswitch/releases/download/v0.4.2/Reswitch.apk", 302, destino = "https://objetos/Reswitch.apk")
        val b = Actualizador.buscar(api, web) as Actualizador.Busqueda.Hecha
        assertEquals("0.4.2", b.ultima!!.numero)
        assertEquals("$base/Mvrex/Reswitch/releases/download/v0.4.2/Reswitch.apk", b.ultima!!.urlApk)
    }

    @Test
    fun cupoGastadoYLaReleaseSinApk_nada() = runBlocking {
        responder("/api/latest", 403)
        responder("/Mvrex/Reswitch/releases/latest", 302, destino = "https://github.com/Mvrex/Reswitch/releases/tag/v0.4.2")
        responder("/Mvrex/Reswitch/releases/download/v0.4.2/Reswitch.apk", 404)
        assertNull((Actualizador.buscar(api, web) as Actualizador.Busqueda.Hecha).ultima)
    }

    @Test
    fun demasiadasPeticiones_tambienMiraLaPagina() = runBlocking {
        responder("/api/latest", 429)
        responder("/Mvrex/Reswitch/releases/latest", 302, destino = "/Mvrex/Reswitch/releases/tag/v0.5.0")
        responder("/Mvrex/Reswitch/releases/download/v0.5.0/Reswitch.apk", 302, destino = "https://objetos/Reswitch.apk")
        assertEquals("0.5.0", (Actualizador.buscar(api, web) as Actualizador.Busqueda.Hecha).ultima!!.numero)
    }

    @Test
    fun cupoGastadoYPaginaCaida_diceQueGithubNoDejaMirar() = runBlocking {
        responder("/api/latest", 403)
        responder("/Mvrex/Reswitch/releases/latest", 429)
        val b = Actualizador.buscar(api, web) as Actualizador.Busqueda.Fallida
        assertEquals("GitHub no deja mirar ahora: prueba en un rato", b.motivo)
    }

    @Test
    fun sinConexion_diceQueMireLaConexion() = runBlocking {
        github.stop(0)
        val b = Actualizador.buscar(api, web) as Actualizador.Busqueda.Fallida
        assertEquals("No se pudo llegar a GitHub: mira la conexión", b.motivo)
    }

    @Test
    fun sinVersionesPublicadas_nada() = runBlocking {
        responder("/api/latest", 404)
        responder("/Mvrex/Reswitch/releases/latest", 302, destino = "https://github.com/Mvrex/Reswitch/releases")
        assertNull((Actualizador.buscar(api, web) as Actualizador.Busqueda.Hecha).ultima)
    }

    @Test
    fun numeroDeLaPaginaDeLaVersion() {
        assertEquals("0.4.1", Actualizador.numeroDeEnlace("https://github.com/Mvrex/Reswitch/releases/tag/v0.4.1"))
        assertEquals("1.10.0", Actualizador.numeroDeEnlace("/Mvrex/Reswitch/releases/tag/v1.10.0"))
        assertNull(Actualizador.numeroDeEnlace("https://github.com/Mvrex/Reswitch/releases"))
        assertNull(Actualizador.numeroDeEnlace("https://github.com/Mvrex/Reswitch/releases/tag/otra-cosa"))
    }

    // ---------- Cuándo se mira y cuándo se instala sola ----------

    @Test
    fun seMiraCadaSeisHoras() {
        val h = 3_600_000L
        assertTrue(ActualizacionSola.tocaMirar(ultimaVez = 0, ahora = 100 * h))
        assertFalse(ActualizacionSola.tocaMirar(ultimaVez = 10 * h, ahora = 15 * h))
        assertTrue(ActualizacionSola.tocaMirar(ultimaVez = 10 * h, ahora = 16 * h))
        // El reloj del aparato ha ido hacia atrás: se mira.
        assertTrue(ActualizacionSola.tocaMirar(ultimaVez = 20 * h, ahora = 10 * h))
    }

    @Test
    fun seInstalaSinPreguntarDesdeAndroid12ConElPermiso() {
        assertTrue(ActualizacionSola.sinPreguntar(sdk = 31, permiso = true))
        assertTrue(ActualizacionSola.sinPreguntar(sdk = 34, permiso = true))
        assertFalse(ActualizacionSola.sinPreguntar(sdk = 34, permiso = false))
        assertFalse(ActualizacionSola.sinPreguntar(sdk = 30, permiso = true))
    }

    // ---------- R15: la versión encontrada se recuerda y su descarga no vuelve a empezar al salir ----------

    @Test
    fun laVersionEncontradaSeDescargaSinVolverAMirar() {
        val h = 3_600_000L
        // Se miró hace 1 h y se encontró la 0.6.0: al volver a la app no toca mirar, pero sí descargar lo recordado.
        assertFalse(ActualizacionSola.tocaMirar(ultimaVez = 10 * h, ahora = 11 * h))
        assertTrue(ActualizacionSola.tocaDescargar(recordada = "0.6.0", actual = "0.5.0", lista = null, falloEn = 0, ahora = 11 * h))
        // Ya descargada, o no más nueva que la instalada: nada.
        assertFalse(ActualizacionSola.tocaDescargar("0.6.0", "0.5.0", lista = "0.6.0", falloEn = 0, ahora = 11 * h))
        assertFalse(ActualizacionSola.tocaDescargar("0.5.0", "0.5.0", lista = null, falloEn = 0, ahora = 11 * h))
        assertFalse(ActualizacionSola.tocaDescargar(null, "0.5.0", lista = null, falloEn = 0, ahora = 11 * h))
    }

    @Test
    fun unaDescargaFallidaSeRepiteALaHora() {
        val h = 3_600_000L
        assertFalse(ActualizacionSola.tocaDescargar("0.6.0", "0.5.0", null, falloEn = 10 * h, ahora = 10 * h + 30 * 60_000))
        assertTrue(ActualizacionSola.tocaDescargar("0.6.0", "0.5.0", null, falloEn = 10 * h, ahora = 11 * h))
        // El reloj ha ido hacia atrás: se puede probar.
        assertTrue(ActualizacionSola.tocaDescargar("0.6.0", "0.5.0", null, falloEn = 20 * h, ahora = 11 * h))
    }
}
