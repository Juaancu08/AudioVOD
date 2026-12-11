package com.github.andreyasadchy.xtra.tv

import com.github.andreyasadchy.xtra.util.C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Los ajustes del reproductor que salen en la tele hacen de verdad lo que dicen (decidido por el usuario, `docs/PLAN.md`,
 * «Los ajustes del reproductor, de verdad en la tele»): una prueba por ajuste conectado. Los valores se guardan como los
 * guarda Xtra (textos, interruptores y la calidad que se usó).
 */
class AjustesReproductorTest {

    private val deFabrica = AjustesReproductor.de(emptyMap<String, Any?>())
    private fun con(vararg v: Pair<String, Any?>) = AjustesReproductor.de(mapOf(*v))

    // ----- Saltos -----

    @Test
    fun retrocederYAvanzarSonLosDelCatalogo() {
        assertEquals(10_000L, deFabrica.retrocederMs)
        assertEquals(10_000L, deFabrica.avanzarMs)
        val a = con(C.PLAYER_REWIND to "5", C.PLAYER_FORWARD to "30")
        assertEquals(5_000L, a.retrocederMs)
        assertEquals(30_000L, a.avanzarMs)
    }

    @Test
    fun unSaltoMalGuardadoVuelveAlDeFabrica() {
        val a = con(C.PLAYER_REWIND to "", C.PLAYER_FORWARD to "0")
        assertEquals(10_000L, a.retrocederMs)
        assertEquals(10_000L, a.avanzarMs)
    }

    @Test
    fun alMantenerLaTeclaElSaltoCreceSinBajarDelElegido() {
        assertEquals(5_000L, Saltos.paso(0, 5_000))
        assertEquals(10_000L, Saltos.paso(3, 5_000))
        assertEquals(30_000L, Saltos.paso(20, 5_000))
        assertEquals(120_000L, Saltos.paso(90, 5_000))
        // Con un salto elegido de 45 s, mantener la tecla nunca salta menos.
        assertEquals(45_000L, Saltos.paso(0, 45_000))
        assertEquals(45_000L, Saltos.paso(5, 45_000))
        assertEquals(60_000L, Saltos.paso(40, 45_000))
    }

    // ----- Velocidades -----

    @Test
    fun lasVelocidadesSonLasQueSeOfrecen() {
        assertEquals(listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f, 4f, 8f), deFabrica.velocidades)
        assertEquals(listOf(1f, 1.5f, 2f), con(C.PLAYER_SPEED_LIST to "2.0\n1.0\n1.5\n1.5").velocidades)
    }

    @Test
    fun unaListaDeVelocidadesVaciaVuelveALaDeFabrica() {
        assertEquals(deFabrica.velocidades, con(C.PLAYER_SPEED_LIST to "\n").velocidades)
        assertEquals(deFabrica.velocidades, con(C.PLAYER_SPEED_LIST to "x\n-1").velocidades)
    }

    @Test
    fun lasVelocidadesSeEscribenComoEnAjustes() {
        assertEquals("1,25×", AjustesReproductor.nombreVelocidad(1.25f))
        assertEquals("1×", AjustesReproductor.nombreVelocidad(1f))
        assertEquals("0,5×", AjustesReproductor.nombreVelocidad(0.5f))
    }

    // ----- Calidad al empezar -----

    /** Las calidades de un directo con 1440p, de más a menos, como las ordena el reproductor (alto, fps). */
    private val calidades = listOf(1440 to 60f, 1080 to 60f, 720 to 60f, 720 to 30f, 480 to 30f, 160 to 30f)

    @Test
    fun laUltimaQueUsasteSeRecuerda() {
        // De fábrica, «La última que usaste»; sin ninguna usada aún, automática.
        assertNull(deFabrica.calidadInicial(calidades))
        assertTrue(deFabrica.guardaLaCalidad)
        assertEquals(1, con(C.PLAYER_QUALITY to "1080p60").calidadInicial(calidades))
        assertNull(con(C.PLAYER_QUALITY to "auto").calidadInicial(calidades))
        // Con otra elegida, lo que se use no se guarda.
        assertFalse(con(C.PLAYER_DEFAULT_QUALITY to "720").guardaLaCalidad)
    }

    @Test
    fun laCalidadAlEmpezarEligeLaMasParecida() {
        assertNull(con(C.PLAYER_DEFAULT_QUALITY to "auto").calidadInicial(calidades))
        assertEquals(0, con(C.PLAYER_DEFAULT_QUALITY to "Source").calidadInicial(calidades))
        assertEquals(1, con(C.PLAYER_DEFAULT_QUALITY to "1080p60").calidadInicial(calidades))
        // 720p (a 30) no coge la de 60.
        assertEquals(3, con(C.PLAYER_DEFAULT_QUALITY to "720").calidadInicial(calidades))
        // 1080p a 30, si solo hay a 60, baja a la siguiente que no pase de ahí.
        assertEquals(2, con(C.PLAYER_DEFAULT_QUALITY to "1080").calidadInicial(calidades))
        // 360p no existe: la de debajo.
        assertEquals(5, con(C.PLAYER_DEFAULT_QUALITY to "360").calidadInicial(calidades))
        // Más baja que todas: la última.
        assertEquals(5, con(C.PLAYER_DEFAULT_QUALITY to "100").calidadInicial(calidades))
        assertNull(con(C.PLAYER_DEFAULT_QUALITY to "1080p60").calidadInicial(emptyList()))
    }

    @Test
    fun soloAudioYSoloElChatNoSonDeLaTele() {
        // En la tele no se ofrecen; si venían puestas, empieza en automática.
        val calidad = CatalogoAjustes.todas.first { it.clave == C.PLAYER_DEFAULT_QUALITY } as CatalogoAjustes.Eleccion
        assertEquals(setOf("audio_only", "chat_only"), calidad.soloMovil)
        assertNull(con(C.PLAYER_DEFAULT_QUALITY to "audio_only").calidadInicial(calidades))
        assertNull(con(C.PLAYER_QUALITY to "chat_only").calidadInicial(calidades))
    }

    @Test
    fun laCalidadElegidaSeGuardaComoXtraSoloConLaUltima() {
        assertEquals("1080p60", deFabrica.calidadQueGuardar("1080p60"))
        assertEquals("auto", deFabrica.calidadQueGuardar(null))
        assertNull(con(C.PLAYER_DEFAULT_QUALITY to "720").calidadQueGuardar("1080p60"))
    }

    // ----- 1440p -----

    @Test
    fun el1440pDependeDeLosFormatosQueSePiden() {
        assertTrue(deFabrica.con1440)
        assertEquals(AjustesReproductor.CODECS_CON_1440, deFabrica.codecs)
        val sin = con(C.TOKEN_SUPPORTED_CODECS to AjustesReproductor.SOLO_H264)
        assertFalse(sin.con1440)
        assertEquals("h264", sin.codecs)
    }

    // ----- Pausar solo y pantalla -----

    @Test
    fun pausarSoloYPantallaEncendidaSonLosDelCatalogo() {
        assertFalse(deFabrica.pausarConOtraApp)
        assertTrue(deFabrica.pausarSinAuriculares)
        assertFalse(deFabrica.pantallaEnPausa)
        val a = con(
            C.PLAYER_AUDIO_FOCUS to true,
            C.PLAYER_HANDLE_AUDIO_BECOMING_NOISY to false,
            C.PLAYER_KEEP_SCREEN_ON_WHEN_PAUSED to true,
        )
        assertTrue(a.pausarConOtraApp)
        assertFalse(a.pausarSinAuriculares)
        assertTrue(a.pantallaEnPausa)
    }

    @Test
    fun laPantallaSeQuedaEncendidaEnPausaSoloSiSePide() {
        assertTrue(deFabrica.pantallaEncendida(reproduciendo = true, cargando = false))
        assertTrue(deFabrica.pantallaEncendida(reproduciendo = false, cargando = true))
        assertFalse(deFabrica.pantallaEncendida(reproduciendo = false, cargando = false))
        assertTrue(con(C.PLAYER_KEEP_SCREEN_ON_WHEN_PAUSED to true).pantallaEncendida(reproduciendo = false, cargando = false))
    }

    // ----- Dónde te quedaste -----

    @Test
    fun recordarDondeTeQuedasteSeApaga() {
        assertTrue(deFabrica.recordarPosicion)
        assertFalse(con(C.PLAYER_USE_VIDEO_POSITIONS to false).recordarPosicion)
    }

    // ----- Carga del vídeo -----

    @Test
    fun laCargaDelVideoEsLaDelCatalogo() {
        assertEquals(AjustesReproductor.Carga(15_000, 50_000, 2_000, 2_000), deFabrica.carga)
        val a = con(
            C.PLAYER_BUFFER_MIN to "20000", C.PLAYER_BUFFER_MAX to "90000",
            C.PLAYER_BUFFER_PLAYBACK to "1500", C.PLAYER_BUFFER_REBUFFER to "4000",
        )
        assertEquals(AjustesReproductor.Carga(20_000, 90_000, 1_500, 4_000), a.carga)
    }

    @Test
    fun unaCargaImposibleSeArreglaEnVezDeRomperElReproductor() {
        // El reproductor se niega (y la app se cierra) si el mínimo pasa del máximo o empezar pide más que el mínimo.
        val a = con(
            C.PLAYER_BUFFER_MIN to "30000", C.PLAYER_BUFFER_MAX to "10000",
            C.PLAYER_BUFFER_PLAYBACK to "60000", C.PLAYER_BUFFER_REBUFFER to "45000",
        )
        assertEquals(AjustesReproductor.Carga(30_000, 30_000, 30_000, 30_000), a.carga)
    }

    @Test
    fun empezarYTrasUnParonAdmitenCeroComoXtra() {
        val a = con(C.PLAYER_BUFFER_PLAYBACK to "0", C.PLAYER_BUFFER_REBUFFER to "0", C.PLAYER_BUFFER_MIN to "0")
        // El mínimo no puede ser 0: vuelve al de fábrica.
        assertEquals(AjustesReproductor.Carga(15_000, 50_000, 0, 0), a.carga)
    }

    @Test
    fun losDirectosSiguenElRetrasoYLasVelocidades() {
        assertEquals(AjustesReproductor.Directo(2_000L, null, null), deFabrica.directo)
        val a = con(C.PLAYER_LIVE_TARGET_OFFSET to "5000", C.PLAYER_LIVE_MIN_SPEED to "0.97", C.PLAYER_LIVE_MAX_SPEED to "1.03")
        assertEquals(AjustesReproductor.Directo(5_000L, 0.97f, 1.03f), a.directo)
        assertEquals(AjustesReproductor.Directo(null, null, null), con(C.PLAYER_LIVE_TARGET_OFFSET to "").directo)
    }

    // ----- Chat -----

    @Test
    fun quitarElChatLoQuitaDelReproductor() {
        assertTrue(deFabrica.conChat)
        assertFalse(con(C.CHAT_DISABLE to true).conChat)
    }

    // ----- Lo que en la tele no se puede conectar bien, escondido -----

    @Test
    fun loQueNoSeConectaNoSaleEnLaTele() {
        val escondidos = listOf(C.PLAYER_HIDE_ADS, "chatWidth", "player_keep_chat_open")
        escondidos.forEach { clave ->
            val fila = CatalogoAjustes.todas.first { it.clave == clave }
            assertFalse("«${fila.titulo}» no debería salir en la tele", CatalogoAjustes.seVeEnLaTele(fila))
        }
    }

    // ----- Al salir de la app (móvil) -----

    @Test
    fun alSalirDeLaAppSigueSonandoComoDicenLosAjustes() {
        // De fábrica: sigue al salir y con la pantalla apagada; con la ventana flotante, no al cerrarla y sí apagada.
        assertTrue(deFabrica.sigueSonando(enVentana = false, pantallaEncendida = true))
        assertTrue(deFabrica.sigueSonando(enVentana = false, pantallaEncendida = false))
        assertFalse(deFabrica.sigueSonando(enVentana = true, pantallaEncendida = true))
        assertTrue(deFabrica.sigueSonando(enVentana = true, pantallaEncendida = false))
        assertFalse(con(C.PLAYER_BACKGROUND_AUDIO to false).sigueSonando(enVentana = false, pantallaEncendida = true))
        assertFalse(con(C.PLAYER_BACKGROUND_AUDIO_LOCKED to false).sigueSonando(enVentana = false, pantallaEncendida = false))
        assertTrue(con(C.PLAYER_BACKGROUND_AUDIO_PIP_CLOSED to true).sigueSonando(enVentana = true, pantallaEncendida = true))
    }

    @Test
    fun sonandoFueraNoSePintaLaImagenSalvoQueSePida() {
        assertTrue(deFabrica.sinImagenFuera)
        assertFalse(con(C.PLAYER_DISABLE_BACKGROUND_VIDEO to false).sinImagenFuera)
    }
}
