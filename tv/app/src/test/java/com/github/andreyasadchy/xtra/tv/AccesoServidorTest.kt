package com.github.andreyasadchy.xtra.tv

import com.github.andreyasadchy.xtra.tv.AccesoServidor.Estado
import com.github.andreyasadchy.xtra.tv.AccesoServidor.TrasEntrar
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Entrar en el servidor con la sesión de Twitch (la puerta): la dirección que se usa, qué hacer con cada respuesta,
 * cuándo se puede volver a intentar, la lista de aparatos y lo que se cuenta del servidor. Lo mismo que la extensión
 * (`extension/servidor.js` y `fondo.js`).
 */
class AccesoServidorTest {

    // ---------- La dirección ----------

    @Test
    fun laClaveViejaDeDetrasNoSeUsa() {
        assertEquals("https://ejemplo.org", AccesoServidor.origen("https://ejemplo.org/clave-vieja"))
        assertEquals("https://ejemplo.org/audio", AccesoServidor.baseAudio("https://ejemplo.org/clave-vieja/"))
    }

    @Test
    fun conservaElPuertoYElHttpDePruebas() {
        assertEquals("http://10.0.2.2:8787", AccesoServidor.origen("http://10.0.2.2:8787"))
    }

    @Test
    fun sinDireccionNoHayBase() {
        assertEquals("", AccesoServidor.baseAudio(""))
        assertEquals("", AccesoServidor.origen("no es una dirección"))
        assertEquals("", AccesoServidor.origen("ftp://ejemplo.org"))
    }

    @Test
    fun laDireccionDeDentroSalvoLaDePruebas() {
        // La de dentro (secreto de GitHub al compilar) manda; la puesta a mano con el enlace escondido, si la hay, la cambia
        assertEquals("https://dentro.org", AccesoServidor.direccionEnUso(null, "https://dentro.org"))
        assertEquals("https://dentro.org", AccesoServidor.direccionEnUso("", "https://dentro.org/"))
        assertEquals("http://10.0.2.2:8787", AccesoServidor.direccionEnUso("http://10.0.2.2:8787/x", "https://dentro.org"))
        // Una puesta a mano que no es una dirección no cuenta; sin ninguna, no hay servidor
        assertEquals("https://dentro.org", AccesoServidor.direccionEnUso("basura", "https://dentro.org"))
        assertEquals("", AccesoServidor.direccionEnUso(null, ""))
    }

    // ---------- Lo que dice la puerta ----------

    @Test
    fun conUn401TwitchNoAceptaLaSesionYConUn403LaCuentaNoTieneAcceso() {
        assertEquals(TrasEntrar.Rechazo(Estado.SIN_SESION), AccesoServidor.trasEntrar(401))
        assertEquals(TrasEntrar.Rechazo(Estado.SIN_ACCESO), AccesoServidor.trasEntrar(403))
    }

    @Test
    fun loDemasEsPasajeroYNoTiraElPermiso() {
        assertEquals(TrasEntrar.Pasajero("Tu servidor aún no deja entrar con Twitch", limite = false), AccesoServidor.trasEntrar(404))
        assertEquals(TrasEntrar.Pasajero("Demasiados intentos: espera unos minutos", limite = true), AccesoServidor.trasEntrar(429))
        assertEquals(TrasEntrar.Pasajero("El servidor respondió 502", limite = false), AccesoServidor.trasEntrar(502))
    }

    // ---------- Cuándo se vuelve a intentar (el límite de la puerta es por IP: la de casa, para todos) ----------

    private val diezMinutos = AccesoServidor.ESPERA_TRAS_FALLO_MS

    @Test
    fun trasUnFalloNoSeReintentaEnCadaTrozo() {
        assertFalse(AccesoServidor.puedeIntentar(fallo = 1000, limite = 0, ahora = 1000 + 5_000, forzar = false))
        assertTrue(AccesoServidor.puedeIntentar(fallo = 1000, limite = 0, ahora = 1000 + diezMinutos, forzar = false))
    }

    @Test
    fun aMano_SeReintentaEnseguidaSalvoTrasDemasiadosIntentos() {
        assertTrue(AccesoServidor.puedeIntentar(fallo = 1000, limite = 0, ahora = 2000, forzar = true))
        assertFalse(AccesoServidor.puedeIntentar(fallo = 1000, limite = 1000, ahora = 2000, forzar = true))
    }

    @Test
    fun sinFallosSeIntenta() {
        assertTrue(AccesoServidor.puedeIntentar(fallo = 0, limite = 0, ahora = 5, forzar = false))
    }

    // ---------- Los aparatos ----------

    private val lista = """{"aparatos": [
        {"id": "a", "cuenta": "yo", "tipo": "movil", "nombre": "Móvil · Pixel 8", "alta": 10, "uso": 1000, "este": true},
        {"id": "b", "cuenta": "hermano", "tipo": "pc", "nombre": "Chrome · Windows", "alta": 10, "uso": 900, "este": false},
        {"id": "c", "cuenta": "yo", "tipo": "tele", "nombre": "Chromecast", "alta": 10, "uso": 800, "este": false},
        {"id": "d", "cuenta": "yo", "tipo": "raro", "nombre": "Otro", "alta": 10, "uso": 700}
    ]}"""

    @Test
    fun losTuyosPrimeroYLuegoLosDelOtro() {
        val grupos = AccesoServidor.porCuenta(AccesoServidor.leerAparatos(lista), "yo")
        assertEquals(listOf("yo", "hermano"), grupos.map { it.first })
        assertEquals(listOf("a", "c", "d"), grupos[0].second.map { it.id })
        assertTrue(grupos[0].second[0].este)
        assertEquals(AccesoServidor.Tipo.OTRO, grupos[0].second[2].tipo)
    }

    @Test
    fun sinSaberLaCuentaSeTomaLaDeEsteAparato() {
        val grupos = AccesoServidor.porCuenta(AccesoServidor.leerAparatos(lista), "")
        assertEquals("yo", grupos[0].first)
    }

    @Test
    fun cuandoSeUsoPorUltimaVez() {
        val ahora = 10_000_000L
        assertEquals("Ahora", AccesoServidor.hace(ahora - 30, ahora))
        assertEquals("Hace 5 minutos", AccesoServidor.hace(ahora - 5 * 60, ahora))
        assertEquals("Hace 1 hora", AccesoServidor.hace(ahora - 3600, ahora))
        assertEquals("Hace 2 horas", AccesoServidor.hace(ahora - 2 * 3600, ahora))
        assertEquals("Ayer", AccesoServidor.hace(ahora - 30 * 3600, ahora))
        assertEquals("Hace 3 días", AccesoServidor.hace(ahora - 3 * 86400, ahora))
    }

    // ---------- Lo que se cuenta del servidor ----------

    private val ahora = 1_000_000L
    private fun estado(latido: Long = ahora - 20, grabando: Boolean = true) = JSONObject(
        """{"v": 1, "version": "2.0.0", "latido": $latido, "arranque": ${ahora - 3 * 86400}, "gb_libres": 38.4,
           "canales": {"illojuan": {"grabando": $grabando}}}""",
    )

    @Test
    fun funcionandoYGrabando() {
        val r = AccesoServidor.resumen(Estado.DENTRO, "", estado(), 42, ahora)
        assertTrue(r.bien)
        assertEquals("Funcionando", r.titulo)
        assertEquals("Grabando illojuan ahora · 42 grabaciones", r.detalle)
        assertEquals("Funcionando · 42 grabaciones", r.linea)
    }

    @Test
    fun funcionandoSinDirecto() {
        assertEquals("Esperando a que empiece un directo · 1 grabación",
            AccesoServidor.resumen(Estado.DENTRO, "", estado(grabando = false), 1, ahora).detalle)
    }

    @Test
    fun elGrabadorParado() {
        val r = AccesoServidor.resumen(Estado.DENTRO, "", estado(latido = ahora - 900), 3, ahora)
        assertFalse(r.bien)
        assertEquals("El grabador está parado", r.titulo)
        assertTrue(r.detalle.startsWith("Desde hace 15 minutos"))
    }

    @Test
    fun unGrabadorDeAntesSinEstado() {
        val r = AccesoServidor.resumen(Estado.DENTRO, "", null, 2, ahora)
        assertTrue(r.bien)
        assertEquals("2 grabaciones", r.detalle)
    }

    @Test
    fun cuentaSinAcceso() {
        val r = AccesoServidor.resumen(Estado.SIN_ACCESO, "", null, 0, ahora)
        assertFalse(r.bien)
        assertEquals("Tu cuenta no tiene acceso", r.titulo)
        assertEquals("Tu cuenta no tiene acceso", r.linea)
    }

    @Test
    fun sinConexionCuentaElMotivo() {
        val r = AccesoServidor.resumen(Estado.ERROR, "Tu servidor aún no deja entrar con Twitch", null, 0, ahora)
        assertFalse(r.bien)
        assertEquals("Sin conexión con el servidor", r.titulo)
        assertEquals("Tu servidor aún no deja entrar con Twitch. Mientras, suena el audio de Twitch.", r.detalle)
    }

    @Test
    fun sinSesionDeTwitch() {
        val r = AccesoServidor.resumen(Estado.SIN_SESION, "", null, 0, ahora)
        assertEquals("Falta entrar con Twitch", r.titulo)
    }

    @Test
    fun espacioYEncendido() {
        assertEquals("38 GB · unas 530 horas de directo", AccesoServidor.espacio(estado()))
        assertEquals("Desde hace 3 días · grabador 2.0.0", AccesoServidor.encendido(estado(), ahora))
        assertEquals(null, AccesoServidor.espacio(JSONObject("{}")))
    }

    @Test
    fun laFilaDeLaCuenta() {
        assertEquals("Entraste con Twitch" to "yo · el servidor te deja entrar", AccesoServidor.cuenta(Estado.DENTRO, "yo"))
        assertEquals("Sesión iniciada como otro", AccesoServidor.cuenta(Estado.SIN_ACCESO, "otro").first)
        assertEquals("Sin sesión de Twitch", AccesoServidor.cuenta(Estado.SIN_SESION, "").first)
    }

    // ---------- Qué hacer al pedir el permiso ----------

    @Test
    fun conPermisoYLaMismaSesionSeUsa() {
        assertEquals(AccesoServidor.AlPedir.USAR, AccesoServidor.alPedir("p", "s", "h", "h"))
    }

    @Test
    fun sinPermisoSeEntraSinPrisa() {
        assertEquals(AccesoServidor.AlPedir.ENTRAR, AccesoServidor.alPedir("", "s", null, "h"))
    }

    @Test
    fun conOtraCuentaSeEntraYa() {
        assertEquals(AccesoServidor.AlPedir.ENTRAR_YA, AccesoServidor.alPedir("p", "s", "vieja", "nueva"))
    }

    @Test
    fun alCerrarLaSesionDeTwitchSeOlvidaElPermiso() {
        assertEquals(AccesoServidor.AlPedir.OLVIDAR, AccesoServidor.alPedir("p", "", "h", ""))
        // Sin haber entrado nunca no hay nada que olvidar
        assertEquals(AccesoServidor.AlPedir.ENTRAR, AccesoServidor.alPedir("", "", null, ""))
    }

    @Test
    fun un401ConUnPermisoRecienDadoNoSeArreglaEntrandoOtraVez() {
        assertFalse(AccesoServidor.reentrarTras401(alta = 1000, ahora = 1000 + 5_000))
        assertTrue(AccesoServidor.reentrarTras401(alta = 1000, ahora = 1000 + AccesoServidor.PERMISO_RECIENTE_MS))
    }

    @Test
    fun laSesionSoloViajaCifradaSalvoALaPuertaDePruebas() {
        assertTrue(AccesoServidor.puedeMandarSesion("https://ejemplo.org"))
        assertTrue(AccesoServidor.puedeMandarSesion("http://10.0.2.2:8787"))
        assertTrue(AccesoServidor.puedeMandarSesion("http://127.0.0.1:8787"))
        assertFalse(AccesoServidor.puedeMandarSesion("http://ejemplo.org"))
        assertFalse(AccesoServidor.puedeMandarSesion(""))
    }

    @Test
    fun trasUnFalloLoQueEstabaDentroPasaASinConexion() {
        assertEquals(Estado.ERROR, AccesoServidor.trasFallo(Estado.DENTRO))
        assertEquals(Estado.SIN_ACCESO, AccesoServidor.trasFallo(Estado.SIN_ACCESO))
    }
}
