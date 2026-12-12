package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * La regla de «Todos los ajustes» (objetivo «Móvil nuevo», 10): cada ajuste de las pantallas de preferencias de Xtra
 * (los `_preferences.xml` de `res/xml`) está en nuestros Ajustes (`CatalogoAjustes`) o en la lista de quitados, con el valor
 * seguro al que vuelve. Así, al traer novedades de Xtra, esta prueba avisa si Xtra añade un ajuste nuevo.
 */
class CatalogoAjustesTest {

    /** Un ajuste de Xtra: su clave, su valor de fábrica (si lo tiene), la pantalla donde está y su pieza (`SwitchPreferenceCompat`…). */
    private data class DeXtra(val clave: String, val deFabrica: String?, val archivo: String, val pieza: String)

    private val deXtra: List<DeXtra> by lazy {
        val carpeta = File("src/main/res/xml")
        val archivos = carpeta.listFiles { f -> f.name.endsWith("_preferences.xml") }.orEmpty()
        assertTrue("No se encuentran las preferencias de Xtra en ${carpeta.absolutePath}", archivos.isNotEmpty())
        archivos.sortedBy { it.name }.flatMap { archivo ->
            val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                .newDocumentBuilder().parse(archivo)
            val nodos = doc.getElementsByTagName("*")
            (0 until nodos.length).mapNotNull { i ->
                val e = nodos.item(i) as Element
                val clave = e.getAttributeNS(ANDROID, "key").ifEmpty { return@mapNotNull null }
                val deFabrica = if (e.hasAttributeNS(ANDROID, "defaultValue")) {
                    e.getAttributeNS(ANDROID, "defaultValue").replace("\\n", "\n")
                } else {
                    null
                }
                DeXtra(clave, deFabrica, archivo.name, e.tagName.substringAfterLast('.'))
            }
        }
    }

    @Test
    fun cadaAjusteDeXtraEstaEnLosNuestrosOQuitado() {
        val sinSitio = deXtra.filter { it.clave !in CatalogoAjustes.claves && it.clave !in CatalogoAjustes.DESCARTADOS }
        assertTrue(
            "Ajustes de Xtra que no están en nuestros Ajustes ni quitados (¿Xtra ha añadido alguno?): " +
                sinSitio.joinToString { "${it.clave} (${it.archivo})" },
            sinSitio.isEmpty(),
        )
    }

    @Test
    fun ningunoEstaEnDosSitios() {
        val dobles = CatalogoAjustes.claves.filter { it in CatalogoAjustes.DESCARTADOS }
        assertTrue("En nuestros Ajustes y quitados a la vez: $dobles", dobles.isEmpty())
        val repetidos = CatalogoAjustes.todas.mapNotNull { it.clave }.groupBy { it }.filterValues { it.size > 1 }.keys
        assertTrue("Ajustes que salen dos veces en nuestras pantallas: $repetidos", repetidos.isEmpty())
    }

    @Test
    fun nuestrosAjustesTienenElMismoValorDeFabricaQueXtra() {
        val deFabrica = deXtra.filter { it.deFabrica != null }.associate { it.clave to it.deFabrica }
        val distintos = CatalogoAjustes.todas.mapNotNull { ajuste ->
            val clave = ajuste.clave ?: return@mapNotNull null
            val nuestro = ajuste.deFabrica ?: return@mapNotNull null
            val suyo = deFabrica[clave] ?: return@mapNotNull null
            if (nuestro != suyo) "$clave: nuestro «$nuestro», Xtra «$suyo»" else null
        }
        assertTrue("Valores de fábrica distintos de los de Xtra: $distintos", distintos.isEmpty())
    }

    /** R29: una fila hecha a mano que guarda en una clave de Xtra lleva su valor de fábrica en el catálogo («Traducir a»). */
    @Test
    fun lasFilasHechasAManoLlevanSuValorDeFabrica() {
        val conValor = deXtra.filter { it.deFabrica != null }.map { it.clave }.toSet()
        val sinEl = CatalogoAjustes.todas.filterIsInstance<CatalogoAjustes.Propio>()
            .filter { it.clave in conValor && it.deFabrica == null }.map { it.clave }
        assertTrue("Filas hechas a mano sin su valor de fábrica: $sinEl", sinEl.isEmpty())
    }

    @Test
    fun cadaQuitadoVuelveASuValorSeguroODicePorQueNo() {
        val deFabrica = deXtra.filter { it.deFabrica != null }.associate { it.clave to it.deFabrica }
        CatalogoAjustes.DESCARTADOS.forEach { (clave, quitado) ->
            assertTrue("$clave: falta el porqué", quitado.porque.isNotBlank())
            val xtra = deFabrica[clave]
            if (quitado.valor != null && xtra != null && !quitado.loNecesitaReswitch) {
                assertEquals("$clave vuelve al valor de fábrica de Xtra", xtra, quitado.valor.toString())
            }
            if (quitado.valor == null) {
                assertTrue("$clave tiene valor de fábrica y no se fuerza: dilo en su porqué", xtra == null || quitado.sinForzar)
            }
        }
    }

    /** Cada pieza de Xtra guarda un tipo (sí/no, texto o número): leerlo con otro tira la app. */
    @Test
    fun guardamosElMismoTipoQueXtra() {
        // Una clave puede salir en dos pantallas de Xtra (`player_settings`: la fila que abría una pantalla y el botón).
        val piezas = deXtra.groupBy({ it.clave }, { it.pieza })
        val mal = mutableListOf<String>()
        CatalogoAjustes.todas.forEach { a ->
            val suyas = piezas[a.clave ?: return@forEach] ?: return@forEach
            val esperada = when (a) {
                is CatalogoAjustes.Interruptor -> "SwitchPreferenceCompat"
                is CatalogoAjustes.Eleccion -> "ListPreference"
                is CatalogoAjustes.Numero -> if (a.entero) "SeekBarPreference" else "EditTextPreference"
                is CatalogoAjustes.Velocidades -> "EditTextPreference"
                else -> return@forEach
            }
            if (esperada !in suyas) mal += "${a.clave}: nuestro $esperada, Xtra $suyas"
        }
        CatalogoAjustes.DESCARTADOS.forEach { (clave, q) ->
            val suya = piezas[clave]?.single() ?: return@forEach
            when (q.valor) {
                is Boolean -> if (suya != "SwitchPreferenceCompat") mal += "$clave: forzado a sí/no, Xtra $suya"
                is String -> if (suya == "SwitchPreferenceCompat" || suya == "SeekBarPreference") mal += "$clave: forzado a texto, Xtra $suya"
            }
        }
        assertTrue("Tipos distintos de los de Xtra: $mal", mal.isEmpty())
    }

    @Test
    fun losQueQuitanElAudioRecuperadoVuelvenAlValorDeReswitch() {
        assertEquals("ExoPlayer", CatalogoAjustes.DESCARTADOS.getValue("player").valor)
        assertEquals(false, CatalogoAjustes.DESCARTADOS.getValue("player_use_custom_proxy").valor)
        assertEquals(false, CatalogoAjustes.DESCARTADOS.getValue("player_use_stream_proxy").valor)
        assertEquals(false, CatalogoAjustes.DESCARTADOS.getValue("player_use_video_swap").valor)
    }

    @Test
    fun laSesionDeTwitchNoSeToca() {
        listOf("user_id", "username", "token", "gql_token2", "gql_token_web", "gql_client_id2", "gql_headers").forEach {
            assertEquals("$it es de la sesión y no se fuerza", null, CatalogoAjustes.DESCARTADOS.getValue(it).valor)
        }
    }

    // ----- El buscador (la lupa de Ajustes) -----

    @Test
    fun elBuscadorEncuentraPorElNombreSinMirarTildesNiMayusculas() {
        val r = CatalogoAjustes.buscar("DONDE te")
        assertTrue(r.any { it.fila.titulo == "Recordar dónde te quedaste" && it.pantalla == CatalogoAjustes.REPRODUCTOR })
    }

    @Test
    fun elBuscadorMiraTambienLaExplicacionYDiceDondeEsta() {
        val r = CatalogoAjustes.buscar("auriculares")
        val f = r.single { it.fila.titulo == "Al quitar los auriculares" }
        assertEquals("Reproductor · Pausar solo", f.donde)
    }

    @Test
    fun elBuscadorEncuentraLasFilasHechasAMano() {
        assertTrue(CatalogoAjustes.buscar("servidor").any { it.fila is CatalogoAjustes.Propio })
    }

    @Test
    fun elBuscadorEncuentraLoDelChatYLasPestanas() {
        assertTrue(CatalogoAjustes.buscar("emotes").any { it.pantalla == CatalogoAjustes.CHAT })
        assertTrue(CatalogoAjustes.buscar("pestañas").any { it.pantalla == CatalogoAjustes.LISTAS })
    }

    @Test
    fun sinTextoNoBuscaNada() {
        assertTrue(CatalogoAjustes.buscar("  ").isEmpty())
    }

    @Test
    fun cadaFilaSeEncuentraPorSuNombre() {
        CatalogoAjustes.todas.filter { it.titulo.isNotBlank() }.forEach { a ->
            assertTrue("«${a.titulo}» no sale al buscarlo", CatalogoAjustes.buscar(a.titulo).any { it.fila === a })
        }
    }

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"
    }
}
