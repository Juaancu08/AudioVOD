package com.github.andreyasadchy.xtra.tv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Cuántas grabaciones se piden a Twitch a la vez al recargar el Inicio (R23). */
private const val A_LA_VEZ = 4

/** Edad a partir de la cual el índice del servidor se vuelve a pedir al volver al Inicio. */
private const val INDICE_VIEJO_MS = 2 * 60_000L

/**
 * Los datos del Inicio, los mismos en la tele (`Modelo`) y en el móvil (`ModeloInicioMovil`): las grabaciones del
 * servidor cruzadas con Twitch, lo que se dice del servidor, «Seguir viendo» y las filas de Twitch. Lo que se enseña con
 * ellos, en `ReglasInicio`.
 *
 * [pedirIndice]: cómo se pide el índice del servidor (`IndiceServidor`, que lo guarda unos minutos para las tarjetas y el
 * reproductor, en la tele y el móvil). [alCambiarGrabaciones]: llegan las grabaciones y, luego, sus vídeos (la tele
 * vuelve a cruzar sus canales, sin pedir nada).
 * [alCargarTwitch]: se recargan las filas de Twitch (la tele pide también sus juegos).
 */
class DatosInicio(
    val repo: Repositorio,
    private val alcance: CoroutineScope,
    private val pedirIndice: suspend () -> List<Grabacion>,
    private val alCambiarGrabaciones: () -> Unit = {},
    private val alCargarTwitch: () -> Unit = {},
) {
    var elementos by mutableStateOf<List<Elemento>>(emptyList())
    var cargando by mutableStateOf(true)
    var servidorOk by mutableStateOf<Boolean?>(null)

    /** Lo que se sabe del servidor (cabecera, Inicio y, en la tele, Ajustes); null mientras se pide (R22). */
    var servidor by mutableStateOf<EstadoDelServidor?>(null)
        private set

    /** Lo que se dice de él: funcionando, sin conexión, cuenta sin acceso… */
    val resumenServidor: AccesoServidor.Resumen? get() = servidor?.resumen

    /** Hay servidor en uso: con dirección y con «Audio de mi servidor» encendido. */
    var servidorConfigurado by mutableStateOf(repo.servidor.isNotBlank())

    /**
     * Lo último que Twitch dijo que has visto con tu cuenta (en la web, la tele o el móvil). Va antes que todo lo que
     * se inicia al crear los datos, porque `refrescar()` ya lo usa.
     */
    private var vistosTwitch: List<Reciente> = emptyList()
    var recientes by mutableStateOf(repo.recientes())
    var usuario by mutableStateOf(repo.usuario)

    var directosSeguidos by mutableStateOf<List<Directo>>(emptyList())
    var directosPopulares by mutableStateOf<List<Directo>>(emptyList())
    var videosSeguidos by mutableStateOf<List<Video>>(emptyList())

    fun grabacionDe(vodId: String): Grabacion? = elementos.firstOrNull { it.grabacion.vodId == vodId }?.grabacion

    fun posicionDe(vodId: String): Long? = recientes.firstOrNull { it.video.id == vodId }?.posicion

    /** La portada: lo último que viste o la última grabación (`ReglasInicio.portada`). */
    val portada: ReglasInicio.Portada? get() = ReglasInicio.portada(recientes, elementos)

    /** Cuándo se pidió el índice del servidor por última vez (milisegundos). */
    private var indicePedido = 0L

    /**
     * Las grabaciones nuevas llegan al volver al Inicio (de un vídeo o de otra app) si el índice tiene más de
     * [INDICE_VIEJO_MS]. Cada tarjeta lleva su clave y las nuevas entran por delante.
     */
    fun refrescarSiViejo() {
        if (!cargando && System.currentTimeMillis() - indicePedido > INDICE_VIEJO_MS) refrescar(alVolver = true)
    }

    /** «Reintentar»: vuelve a entrar en el servidor ya, aunque haga poco que falló, y recarga. */
    fun reintentar() {
        fallidos.clear()
        alcance.launch {
            repo.entrarAhora()
            refrescar()
        }
    }

    /**
     * Pide el índice al servidor y lo cruza con Twitch. [alVolver] (`refrescarSiViejo`): solo las grabaciones; lo que ya
     * se sabía de cada una no se vuelve a pedir, las filas de Twitch no se recargan y lo que se dice del servidor no pasa
     * por «Conectando…».
     */
    fun refrescar(alVolver: Boolean = false): Job {
        indicePedido = System.currentTimeMillis()
        servidorConfigurado = repo.servidor.isNotBlank()
        servidorPedido = repo.servidor
        if (!alVolver) servidor = null
        // Una recarga a la vez: la nueva para la anterior, para que una respuesta vieja no pise a una más nueva.
        trabajoIndice?.cancel()
        val trabajo = alcance.launch {
            cargando = true
            try {
                val indice = pedirIndice()
                servidorOk = true
                launch { servidor = servidorDentro(repo, indice.size) }
                val previos = elementos.associateBy { it.grabacion.carpeta }
                elementos = indice.map { g ->
                    val p = previos[g.carpeta]
                    // Los huecos de una grabación en directo cambian: se vuelven a pedir.
                    Elemento(g, p?.video, p?.tramos ?: repo.tramosEnCache(g.vodId), p?.huecos?.takeUnless { g.enDirecto })
                }
                alCambiarGrabaciones()
                // A Twitch, solo lo que falta (`ReglasInicio.quePedir`) y como mucho [A_LA_VEZ] grabaciones a la vez.
                val ahora = System.currentTimeMillis()
                val turnos = Semaphore(A_LA_VEZ)
                val pedidos = elementos.mapNotNull { e ->
                    val g = e.grabacion
                    val id = g.vodId ?: return@mapNotNull null
                    val antes = previos[g.carpeta]?.grabacion?.enDirecto == true
                    val pedir = ReglasInicio.quePedir(g, e.video != null, repo.tramosGuardadosEn(id), ahora, fallidos[id], antes)
                    if (!pedir.video && !pedir.tramos) return@mapNotNull null
                    launch {
                        turnos.withPermit {
                            var fallo = false
                            if (pedir.video) intento { repo.video(id) }?.let { v -> cambiar(g) { it.copy(video = v) } } ?: run { fallo = true }
                            if (pedir.tramos) intento { repo.tramos(id) }?.let { t -> cambiar(g) { it.copy(tramos = t) } } ?: run { fallo = true }
                            if (fallo) fallidos[id] = System.currentTimeMillis() else fallidos.remove(id)
                        }
                    }
                }
                if (pedidos.isNotEmpty()) launch {
                    pedidos.joinAll()
                    alCambiarGrabaciones()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                servidorOk = false
                servidor = servidorTrasFallo(repo)
                alCambiarGrabaciones()
            }
            cargando = false
        }
        trabajoIndice = trabajo
        if (!alVolver) cargarTwitch()
        return trabajo
    }

    private var trabajoIndice: Job? = null

    /** Cuándo falló lo último pedido a Twitch de cada VOD: no se repite enseguida (`ReglasInicio.quePedir`). */
    private val fallidos = HashMap<String, Long>()

    /** El servidor con el que se pidió el índice: si cambia (Ajustes), se vuelve a pedir. */
    private var servidorPedido = repo.servidor

    /**
     * Al volver al Inicio (de otra app, de otra pantalla o de Ajustes): si cambió la cuenta de Twitch, todo con la
     * nueva; si cambió el servidor (otro, encendido o apagado), las grabaciones otra vez; si no, solo si el índice es
     * viejo. «Seguir viendo» se pone al día con lo que se vio mientras tanto.
     */
    fun alVolver() {
        when {
            repo.usuario != usuario -> sesionCambiada()
            repo.servidor != servidorPedido -> refrescar()
            else -> {
                recientesDelAparato()
                refrescarSiViejo()
            }
        }
    }

    /** Directos y vídeos de Twitch: los de los canales seguidos si hay sesión, y los populares siempre. */
    fun cargarTwitch() {
        alcance.launch {
            directosPopulares = intento { repo.directosPopulares() } ?: directosPopulares
        }
        alCargarTwitch()
        if (usuario != null) {
            recargarRecientes()
            alcance.launch {
                directosSeguidos = intento { repo.directosSeguidos() } ?: directosSeguidos
            }
            alcance.launch {
                videosSeguidos = intento { repo.videosSeguidos() } ?: videosSeguidos
                // Con los últimos VOD de tus canales a mano, «Seguir viendo» ya puede preguntar por ellos.
                recargarRecientes()
            }
        } else {
            directosSeguidos = emptyList()
            videosSeguidos = emptyList()
        }
    }

    /**
     * Los huecos de la grabación [g] en su VOD de [duracionS] segundos, para que la portada cuente los tramos como el
     * reproductor (`ReglasInicio.recuperado`), con lo mismo que él (`AudioServidor.preparar`). Si el servidor no
     * responde, se queda sin huecos y la portada no dice nada.
     */
    fun cargarHuecos(g: Grabacion, duracionS: Double) {
        if (elementos.any { it.grabacion == g && it.huecos != null } || !pidiendoHuecos.add(g.carpeta)) return
        alcance.launch {
            val h = try {
                Huecos(AudioServidor.preparar(repo, g, duracionS)?.huecos)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            } finally {
                pidiendoHuecos.remove(g.carpeta)
            }
            if (h != null) cambiar(g) { it.copy(huecos = h) }
        }
    }

    /** Las grabaciones cuyos huecos se están pidiendo: no se piden dos veces a la vez. */
    private val pidiendoHuecos = HashSet<String>()

    private fun cambiar(g: Grabacion, f: (Elemento) -> Elemento) {
        elementos = elementos.map { if (it.grabacion.carpeta == g.carpeta && it.grabacion.canal == g.canal) f(it) else it }
    }

    /** Al entrar o salir de la cuenta de Twitch: todo se vuelve a pedir con la nueva. */
    fun sesionCambiada() {
        usuario = repo.usuario
        vistosTwitch = emptyList()
        recargarRecientes()
        refrescar()
    }

    /** Lo que el reproductor acaba de guardar en este aparato, sin preguntar a Twitch (el Inicio del móvil, mientras se ve). */
    fun recientesDelAparato() {
        recientes = PosicionTwitch.unir(repo.recientes(), vistosTwitch)
    }

    /** «Seguir viendo»: lo visto en este aparato y en tu cuenta de Twitch ([PosicionTwitch.unir]). */
    private var trabajoVistos: Job? = null

    fun recargarRecientes() {
        recientes = PosicionTwitch.unir(repo.recientes(), vistosTwitch)
        // Una sola consulta a la vez: la nueva cancela la anterior, para que una respuesta lenta no pise a una más nueva.
        trabajoVistos?.cancel()
        val cuenta = usuario ?: return
        trabajoVistos = alcance.launch {
            val candidatos = videosSeguidos + repo.recientes().map { it.video } + vistosTwitch.map { it.video }
            val l = repo.vistosEnTwitch(candidatos) ?: return@launch
            // Si mientras tanto cambió la cuenta, esto es de la otra: cada cuenta con lo suyo.
            if (repo.usuario != cuenta) return@launch
            vistosTwitch = l
            recientes = PosicionTwitch.unir(repo.recientes(), l)
        }
    }

    companion object {
        /** Una consulta a Twitch que puede fallar: el fallo se apunta en el registro y no rompe nada. */
        suspend fun <T> intento(f: suspend () -> T): T? = try {
            f()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("AudioVOD", "consulta a Twitch fallida", e)
            null
        }
    }
}
