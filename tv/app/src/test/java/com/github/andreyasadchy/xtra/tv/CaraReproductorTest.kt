package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lo que enseña el reproductor de la tele (lámina `TeleReproductor` de Design): los tramos silenciados en dos colores, la
 * leyenda de la línea del tiempo y los avisos.
 */
class CaraReproductorTest {

    private val tramos = listOf(Tramo(4330.0, 4480.0), Tramo(7800.0, 8100.0), Tramo(10500.0, 10800.0))

    @Test
    fun sinGrabacionTodosLosTramosVanEnRojo() {
        val t = CaraReproductor.tramos(tramos, hayGrabacion = false, huecos = emptyList())
        assertTrue(t.none { it.recuperado })
    }

    @Test
    fun conGrabacionSonMoradosSalvoLosQueCaenEnUnHueco() {
        // La grabación se cortó del segundo 10400 hasta el final: el tercer tramo no tiene grabación.
        val huecos = listOf(Tramo(10400.0, Double.MAX_VALUE))
        val t = CaraReproductor.tramos(tramos, hayGrabacion = true, huecos = huecos)
        assertEquals(listOf(true, true, false), t.map { it.recuperado })
    }

    @Test
    fun conMenosDeUnMinutoRecuperadoNoDiceCeroMinutos() {
        val corto = CaraReproductor.tramos(listOf(Tramo(100.0, 130.0)), true, emptyList())
        assertEquals("menos de 1 min recuperado en 1 tramo", CaraReproductor.resumenPortada(corto))
        val dos = CaraReproductor.tramos(listOf(Tramo(100.0, 120.0), Tramo(200.0, 220.0)), true, emptyList())
        assertEquals("menos de 1 min recuperado en 2 tramos", CaraReproductor.resumenPortada(dos))
        val uno = CaraReproductor.tramos(listOf(Tramo(100.0, 190.0)), true, emptyList())
        assertEquals("1 min recuperado en 1 tramo", CaraReproductor.resumenPortada(uno))
    }

    @Test
    fun laPortadaSoloDiceAudioCompletoSiSeRecuperanTodosLosTramos() {
        assertTrue(CaraReproductor.audioCompleto(CaraReproductor.tramos(tramos, true, emptyList())))
        assertFalse(CaraReproductor.audioCompleto(CaraReproductor.tramos(tramos, true, listOf(Tramo(10400.0, Double.MAX_VALUE)))))
        assertFalse(CaraReproductor.audioCompleto(CaraReproductor.tramos(tramos, true, null)))
        // Sin tramos silenciados no falta nada.
        assertTrue(CaraReproductor.audioCompleto(emptyList()))
    }

    @Test
    fun unaGrabacionQueNoSePuedeColocarNoRecuperaNada() {
        // Sin lista de audio (`ListasHls.audio` da null): ni la portada ni el reproductor la cuentan como recuperada.
        val t = CaraReproductor.tramos(tramos, hayGrabacion = true, huecos = null)
        assertTrue(t.none { it.recuperado })
        assertEquals("3 tramos silenciados sin grabación", CaraReproductor.resumenPortada(t))
    }

    @Test
    fun unTramoTapadoMenosDeLaMitadPorUnHuecoCuentaComoRecuperado() {
        val huecos = listOf(Tramo(4300.0, 4350.0))
        val t = CaraReproductor.tramos(tramos.take(1), hayGrabacion = true, huecos = huecos)
        assertTrue(t.single().recuperado)
        val tapado = CaraReproductor.tramos(tramos.take(1), hayGrabacion = true, huecos = listOf(Tramo(4300.0, 4450.0)))
        assertFalse(tapado.single().recuperado)
    }

    @Test
    fun laLeyendaCuentaCadaColor() {
        val dos = CaraReproductor.tramos(tramos, true, listOf(Tramo(10400.0, Double.MAX_VALUE)))
        val l = CaraReproductor.leyenda(dos)
        assertEquals("2 tramos silenciados recuperados", l.recuperados)
        assertEquals("1 sin grabación", l.sinGrabacion)

        val uno = CaraReproductor.leyenda(CaraReproductor.tramos(tramos.take(1), true, emptyList()))
        assertEquals("1 tramo silenciado recuperado", uno.recuperados)
        assertNull(uno.sinGrabacion)

        val rojos = CaraReproductor.leyenda(CaraReproductor.tramos(tramos, false, emptyList()))
        assertNull(rojos.recuperados)
        assertEquals("3 tramos silenciados sin grabación", rojos.sinGrabacion)
        assertEquals(
            "1 tramo silenciado sin grabación",
            CaraReproductor.leyenda(CaraReproductor.tramos(tramos.take(1), false, emptyList())).sinGrabacion,
        )
    }

    @Test
    fun laPortadaDelInicioCuentaComoElReproductor() {
        // Lo visto en el lote B: grabación de los primeros 10 minutos y cuatro tramos; solo el primero cae en ella.
        val cuatro = listOf(Tramo(120.0, 420.0), Tramo(900.0, 1200.0), Tramo(1500.0, 1620.0), Tramo(2000.0, 2300.0))
        val hueco = listOf(Tramo(600.0, Double.MAX_VALUE))
        assertEquals(
            "5 min recuperados en 1 tramo · 3 sin grabación",
            CaraReproductor.resumenPortada(CaraReproductor.tramos(cuatro, true, hueco)),
        )
        assertEquals(
            "17 min recuperados en 4 tramos",
            CaraReproductor.resumenPortada(CaraReproductor.tramos(cuatro, true, emptyList())),
        )
        assertEquals(
            "4 tramos silenciados sin grabación",
            CaraReproductor.resumenPortada(CaraReproductor.tramos(cuatro, true, listOf(Tramo(0.0, Double.MAX_VALUE)))),
        )
        assertNull(CaraReproductor.resumenPortada(emptyList()))
    }

    @Test
    fun elAvisoDeUnTramoDiceQueSuena() {
        assertEquals("Suena desde tu servidor", CaraReproductor.detalleTramo(suenaServidor = true, hayGrabacion = true))
        assertEquals("Estás oyendo el audio de Twitch", CaraReproductor.detalleTramo(suenaServidor = false, hayGrabacion = true))
        assertEquals("No hay grabación de este directo", CaraReproductor.detalleTramo(suenaServidor = false, hayGrabacion = false))
    }

    @Test
    fun alSeguirPorDondeIbasAvisaCuatroSegundos() {
        val a = CaraReproductor.avisoSeguir(4_360_000)!!
        assertEquals("Sigues donde lo dejaste · 1:12:40", a.texto)
        assertEquals(4000L, a.ms)
        // Al empezar desde el principio, o casi, no hay nada que avisar.
        assertNull(CaraReproductor.avisoSeguir(0))
        assertNull(CaraReproductor.avisoSeguir(3_000))
    }

    @Test
    fun laCaidaDelServidorSeAvisaOchoSegundos() {
        val a = CaraReproductor.avisoSinServidor()
        assertEquals("Sin conexión con tu servidor: suena el audio de Twitch", a.texto)
        assertEquals(8000L, a.ms)
        // Otra caída con el aviso puesto es otro aviso: la pantalla vuelve a contar sus 8 s.
        assertTrue(a !== CaraReproductor.avisoSinServidor())
    }

    @Test
    fun elRelojDeLaBarra() {
        assertEquals("1:12:40", reloj(4360))
        assertEquals("3:38:07", reloj(13087))
        assertEquals("0:28", reloj(28))
    }

    // ----- La insignia y el interruptor de audio (tele y móvil) -----

    private val todosRecuperados = CaraReproductor.tramos(tramos, hayGrabacion = true, huecos = emptyList())
    private val faltaUno = CaraReproductor.tramos(tramos, hayGrabacion = true, huecos = listOf(Tramo(10400.0, Double.MAX_VALUE)))

    @Test
    fun laInsigniaDiceAudioCompletoSoloSiNoFaltaNingunTramo() {
        assertEquals(CaraReproductor.Insignia.COMPLETO, CaraReproductor.insignia(true, servidorEnUso = true, tramos = todosRecuperados))
        // Con el audio del servidor en uso pero algún tramo sin grabar, no hay insignia: lo dicen la barra y la leyenda.
        // También en un hueco de la grabación, donde ese momento suena Twitch: la insignia no cambia por segundos.
        assertNull(CaraReproductor.insignia(true, servidorEnUso = true, tramos = faltaUno))
        // Con el interruptor apagado o el servidor caído, «Audio de Twitch» (y la leyenda sin nada recuperado).
        assertEquals(CaraReproductor.Insignia.TWITCH, CaraReproductor.insignia(true, servidorEnUso = false, tramos = faltaUno))
        assertEquals(CaraReproductor.Insignia.TWITCH, CaraReproductor.insignia(true, servidorEnUso = false, tramos = todosRecuperados))
        // Sin grabación de este vídeo, ninguna.
        assertNull(CaraReproductor.insignia(false, servidorEnUso = false, tramos = CaraReproductor.tramos(tramos, false, emptyList())))
    }

    @Test
    fun elInterruptorDeAudioDiceLoQueSeOye() {
        assertEquals("Completo, sin silencios", CaraReproductor.detalleAudio(true, todosRecuperados))
        assertEquals("Con los tramos que se grabaron", CaraReproductor.detalleAudio(true, faltaUno))
        assertEquals("Apagado: suena el de Twitch, con silencios", CaraReproductor.detalleAudio(false, todosRecuperados))
    }

    // ----- El móvil: los avisos en dos partes y la línea del directo -----

    @Test
    fun losAvisosVanEnDosPartesSinCambiarSuTexto() {
        val seguir = CaraReproductor.avisoSeguir(4_360_000)!!
        assertEquals("Sigues donde lo dejaste", seguir.principal)
        assertEquals("1:12:40", seguir.detalle)
        assertEquals("Sigues donde lo dejaste · 1:12:40", seguir.texto)
        val caido = CaraReproductor.avisoSinServidor()
        assertEquals("Sin conexión con tu servidor", caido.principal)
        assertEquals("suena el audio de Twitch", caido.detalle)
        assertEquals("Sin conexión con tu servidor: suena el audio de Twitch", caido.texto)
    }

    @Test
    fun laLineaDelDirectoDiceCuantosLoVenYDesdeCuando() {
        val ahora = java.util.TimeZone.getTimeZone("UTC").let {
            java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US).apply { timeZone = it }.parse("2026-12-11T07:14:05")!!.time
        }
        assertEquals(8045L, segundosDesde("2026-12-11T05:00:00Z", ahora))
        assertNull(segundosDesde(null, ahora))
        assertNull(segundosDesde("no es una fecha", ahora))
        assertEquals("3,1 mil personas viendo · 2:14:05", CaraReproductor.lineaDirecto(3100, 8045))
        assertEquals("12 personas viendo", CaraReproductor.lineaDirecto(12, null))
    }

    @Test
    fun conLaGrabacionApartadaLaLeyendaNoDiceSinGrabacion() {
        // Interruptor apagado o servidor caído: la grabación existe, pero no suena. La leyenda cuenta los tramos
        // silenciados sin decir que no hay grabación (decidido por el ayudante el 2026-12-11).
        val t = CaraReproductor.tramos(tramos, hayGrabacion = true, huecos = null)
        val l = CaraReproductor.leyenda(t, grabacionApartada = true)
        assertEquals("3 tramos silenciados", l.sinGrabacion)
        assertNull(l.recuperados)
        val uno = CaraReproductor.leyenda(CaraReproductor.tramos(tramos.take(1), true, null), grabacionApartada = true)
        assertEquals("1 tramo silenciado", uno.sinGrabacion)
        // Sin grabación de verdad, como siempre.
        assertEquals("3 tramos silenciados sin grabación", CaraReproductor.leyenda(t).sinGrabacion)
    }

    @Test
    fun sinElAudioDelServidorNingunTramoSeRecupera() {
        // El motor pasa los huecos sin saber (null) si el servidor no responde o se cae: todos sin grabación.
        val t = CaraReproductor.tramos(tramos, hayGrabacion = true, huecos = null)
        assertTrue(t.none { it.recuperado })
        assertEquals("3 tramos silenciados sin grabación", CaraReproductor.leyenda(t).sinGrabacion)
        assertNull(CaraReproductor.leyenda(t).recuperados)
    }

    @Test
    fun losHuecosDeLaBarraSegunElServidor() {
        val h = listOf(Tramo(70.0, 110.0))
        // Con el audio del servidor, sus huecos; mientras se pide, ninguno (todos recuperados, provisional).
        assertEquals(h, CaraReproductor.huecosBarra(sinAudio = false, servidorEnUso = true, huecos = h))
        assertEquals(emptyList<Tramo>(), CaraReproductor.huecosBarra(sinAudio = false, servidorEnUso = true, huecos = null))
        // Sin el audio (no se pudo pedir o no se coloca), con el servidor caído o con el interruptor apagado: ninguno
        // recuperado, igual que dice la insignia («Audio de Twitch»).
        assertNull(CaraReproductor.huecosBarra(sinAudio = true, servidorEnUso = true, huecos = h))
        assertNull(CaraReproductor.huecosBarra(sinAudio = false, servidorEnUso = false, huecos = h))
    }

    @Test
    fun laNotificacionDiceQueAudioSuenaJuntoAlCanal() {
        // Un VOD con grabación: lo mismo que la insignia, pero siempre dicho (también si falta algún tramo).
        assertEquals("Audio de tu servidor", CaraReproductor.audioNotificacion(enVivo = false, hayGrabacion = true, servidorEnUso = true))
        // Con el interruptor apagado o el servidor caído suena Twitch.
        assertEquals("Audio de Twitch", CaraReproductor.audioNotificacion(enVivo = false, hayGrabacion = true, servidorEnUso = false))
        // Sin grabación no hay nada que decir; un directo lo dice (como la lámina `MovilNotificacion`).
        assertNull(CaraReproductor.audioNotificacion(enVivo = false, hayGrabacion = false, servidorEnUso = false))
        assertEquals("En directo", CaraReproductor.audioNotificacion(enVivo = true, hayGrabacion = false, servidorEnUso = false))
        assertEquals("canal · Audio de Twitch", CaraReproductor.lineaNotificacion("canal", "Audio de Twitch"))
        assertEquals("canal", CaraReproductor.lineaNotificacion("canal", null))
        assertEquals("En directo", CaraReproductor.lineaNotificacion(" ", "En directo"))
        assertNull(CaraReproductor.lineaNotificacion(null, null))
    }
}
