package com.github.andreyasadchy.xtra.tv

import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Lo que se puede reproducir. */
sealed interface Medio {
    /** [desde]: dónde empezar si se pide un punto concreto (el móvil: un enlace con su minuto o volver tras cerrarse). */
    data class Vod(val video: Video, val grabacion: Grabacion?, val desdeInicio: Boolean = false, val desde: Long? = null) : Medio
    data class EnVivo(val directo: Directo) : Medio
    data class Recorte(val clip: Clip) : Medio
}

sealed interface Pantalla {
    data object Principal : Pantalla
    data class PaginaCanal(val canal: Canal) : Pantalla
    data class PaginaJuego(val juego: Juego) : Pantalla
    data class Reproductor(val medio: Medio) : Pantalla
    data object Sesion : Pantalla
}

/** Edad a partir de la cual el índice del servidor se vuelve a pedir al volver al Inicio. */
private const val INDICE_VIEJO_MS = 2 * 60_000L

class Modelo(app: Application) : AndroidViewModel(app) {

    val repo = Repositorio(app)

    val pila = mutableStateListOf<Pantalla>(Pantalla.Principal)
    var pestana by mutableIntStateOf(0)

    var elementos by mutableStateOf<List<Elemento>>(emptyList())
    var cargando by mutableStateOf(true)
    var servidorOk by mutableStateOf<Boolean?>(null)

    /** Lo que se dice del servidor (Ajustes, cabecera e Inicio): funcionando, sin conexión, cuenta sin acceso… */
    var resumenServidor by mutableStateOf<AccesoServidor.Resumen?>(null)

    /** Hay dirección del servidor guardada en este dispositivo. */
    var servidorConfigurado by mutableStateOf(repo.servidor.isNotBlank())

    /** Versión nueva publicada en GitHub, si la hay, y progreso de su descarga (null = sin descargar): la misma pieza que en el móvil. */
    val version = VersionNueva(
        app, viewModelScope,
        "Para actualizarse, Reswitch necesita permiso para instalar apps. Dáselo en los ajustes de la tele (Apps → Acceso especial).",
    )
    /** El número de la versión nueva que se sabe, buscada a mano (Ajustes) o sola (`ActualizacionSola`). */
    val actualizacion get() = version.nueva?.numero ?: ActualizacionSola.nueva
    /**
     * Lo último que Twitch dijo que has visto con tu cuenta (en la web, la tele o el móvil). Va antes que todo lo que
     * se inicia al crear el modelo, porque `refrescar()` ya lo usa.
     */
    private var vistosTwitch: List<Reciente> = emptyList()
    var recientes by mutableStateOf(repo.recientes())
    var usuario by mutableStateOf(repo.usuario)
    var canales by mutableStateOf<List<Canal>>(emptyList())

    // Contenido de Twitch más allá de las grabaciones
    var directosSeguidos by mutableStateOf<List<Directo>>(emptyList())
    var directosPopulares by mutableStateOf<List<Directo>>(emptyList())
    var videosSeguidos by mutableStateOf<List<Video>>(emptyList())
    var juegos by mutableStateOf<List<Juego>>(emptyList())

    /**
     * Lo último buscado y los canales que salieron: al volver de un canal, Buscar los enseña ya y el foco vuelve al que
     * se abrió (sin ellos, la búsqueda se repetía y el foco caía en la pestaña).
     */
    var busqueda: Pair<String, List<Canal>>? = null

    /** Lo llama la actividad al pasar a segundo plano, para pausar el vídeo. */
    var alParar: (() -> Unit)? = null

    /** Reproductor en pantalla, si lo hay: el chat de los VOD le pregunta por dónde va el vídeo. */
    @Volatile
    var reproductor: EstadoReproductor? = null

    /** Por cada nivel de la pila de pantallas, la tarjeta que se abrió: al volver atrás recupera el foco. */
    val retorno = HashMap<Int, String>()

    init {
        refrescar()
    }

    fun abrir(p: Pantalla) {
        pila.add(p)
    }

    fun volver() {
        if (pila.size > 1) pila.removeAt(pila.lastIndex)
        if (pila.size == 1) refrescarSiViejo()
    }

    fun grabacionDe(vodId: String): Grabacion? = elementos.firstOrNull { it.grabacion.vodId == vodId }?.grabacion

    fun posicionDe(vodId: String): Long? = recientes.firstOrNull { it.video.id == vodId }?.posicion

    fun reproducir(video: Video, desdeInicio: Boolean = false) {
        abrir(Pantalla.Reproductor(Medio.Vod(video, grabacionDe(video.id), desdeInicio)))
    }

    fun reproducir(directo: Directo) {
        abrir(Pantalla.Reproductor(Medio.EnVivo(directo)))
    }

    fun reproducir(clip: Clip) {
        abrir(Pantalla.Reproductor(Medio.Recorte(clip)))
    }

    /** Lo llama la actividad al volver a primer plano. */
    fun alVolver() {
        version.alVolver()
        refrescarSiViejo()
    }

    /** Cuándo se pidió el índice del servidor por última vez (milisegundos). */
    private var indicePedido = 0L

    /**
     * Las grabaciones nuevas llegan al volver al Inicio (de un vídeo o de otra app) si el índice tiene más de
     * [INDICE_VIEJO_MS]. La fila «Con audio completo» se queda donde estaba, con el foco en su tarjeta: cada tarjeta
     * lleva su clave y las nuevas entran por delante, fuera de la vista si la fila ya se había movido.
     */
    private fun refrescarSiViejo() {
        if (!cargando && System.currentTimeMillis() - indicePedido > INDICE_VIEJO_MS) refrescar(alVolver = true)
    }

    /** «Reintentar» (Inicio): vuelve a entrar en el servidor ya, aunque haga poco que falló, y recarga. */
    fun reintentar() {
        viewModelScope.launch {
            repo.entrarAhora()
            refrescar()
        }
    }

    /**
     * Pide el índice al servidor y lo cruza con Twitch. [alVolver] (`refrescarSiViejo`): solo las grabaciones; lo que ya
     * se sabía de cada una no se vuelve a pedir, las filas de Twitch no se recargan y la cabecera no pasa por «Conectando…».
     */
    fun refrescar(alVolver: Boolean = false) {
        indicePedido = System.currentTimeMillis()
        servidorConfigurado = repo.servidor.isNotBlank()
        if (!alVolver) resumenServidor = null
        viewModelScope.launch {
            cargando = true
            try {
                val indice = repo.indice()
                servidorOk = true
                launch {
                    resumenServidor = AccesoServidor.resumen(
                        AccesoServidor.Estado.DENTRO, "", repo.estadoGrabador(), indice.size, System.currentTimeMillis() / 1000,
                    )
                }
                val previos = elementos.associateBy { it.grabacion.carpeta }
                elementos = indice.map { g ->
                    val p = previos[g.carpeta]
                    // Los huecos de una grabación en directo cambian: se vuelven a pedir.
                    Elemento(g, p?.video, p?.tramos ?: repo.tramosEnCache(g.vodId), p?.huecos?.takeUnless { g.enDirecto })
                }
                for (g in indice) {
                    val id = g.vodId ?: continue
                    // Al volver al Inicio, lo ya sabido de un vídeo terminado no cambia: solo se piden las nuevas.
                    val p = previos[g.carpeta]
                    if (alVolver && !g.enDirecto && p?.video != null && p.tramos != null) continue
                    launch {
                        val v = try {
                            repo.video(id)
                        } catch (e: Exception) {
                            null
                        }
                        if (v != null) {
                            cambiar(g) { it.copy(video = v) }
                            cargarCanales()
                        }
                        val t = try {
                            repo.tramos(id)
                        } catch (e: Exception) {
                            null
                        }
                        if (t != null) cambiar(g) { it.copy(tramos = t) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                servidorOk = false
                val a = repo.acceso()
                val estado = AccesoServidor.trasFallo(a.estado)
                resumenServidor = AccesoServidor.resumen(estado, a.detalle, null, 0, System.currentTimeMillis() / 1000)
            }
            cargando = false
            cargarCanales()
        }
        if (!alVolver) cargarTwitch()
    }

    /** Directos y vídeos de Twitch: los de los canales seguidos si hay sesión, y los populares siempre. */
    fun cargarTwitch() {
        viewModelScope.launch {
            directosPopulares = intento { repo.directosPopulares() } ?: directosPopulares
        }
        viewModelScope.launch {
            juegos = intento { repo.juegosPopulares() } ?: juegos
        }
        if (usuario != null) {
            recargarRecientes()
            viewModelScope.launch {
                directosSeguidos = intento { repo.directosSeguidos() } ?: directosSeguidos
            }
            viewModelScope.launch {
                videosSeguidos = intento { repo.videosSeguidos() } ?: videosSeguidos
                // Con los últimos VOD de tus canales a mano, «Seguir viendo» ya puede preguntar por ellos.
                recargarRecientes()
            }
        } else {
            directosSeguidos = emptyList()
            videosSeguidos = emptyList()
        }
    }

    private suspend fun <T> intento(f: suspend () -> T): T? = try {
        f()
    } catch (e: Exception) {
        android.util.Log.w("AudioVOD", "consulta a Twitch fallida", e)
        null
    }

    /**
     * Los huecos de la grabación [g] en su VOD de [duracionS] segundos, para que la portada del Inicio cuente los tramos
     * como el reproductor (`CaraReproductor.resumenPortada`), con lo mismo que él (`AudioServidor.preparar`). Si el
     * servidor no responde, se queda sin huecos y la portada no dice nada.
     */
    fun cargarHuecos(g: Grabacion, duracionS: Double) {
        if (elementos.any { it.grabacion == g && it.huecos != null } || !pidiendoHuecos.add(g.carpeta)) return
        viewModelScope.launch {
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

    fun cargarCanales() {
        viewModelScope.launch {
            val seguidos = if (usuario != null) intento { repo.seguidos() } ?: emptyList() else emptyList()
            // Los canales con grabaciones van siempre, aunque no haya sesión iniciada.
            val grabados = elementos.map { it.grabacion.canal }.distinct().map { login ->
                val v = elementos.firstOrNull { it.grabacion.canal == login && it.video != null }?.video
                seguidos.firstOrNull { it.login.equals(login, true) } ?: Canal(login, v?.canalNombre ?: login, v?.canalLogo, null)
            }
            canales = grabados + seguidos.filter { s -> grabados.none { it.login.equals(s.login, true) } }
        }
    }

    fun sesionCambiada() {
        usuario = repo.usuario
        vistosTwitch = emptyList()
        recargarRecientes()
        refrescar()
    }

    fun cerrarSesion() {
        viewModelScope.launch {
            repo.cerrarSesion()
            sesionCambiada()
        }
    }

    /** «Seguir viendo»: lo visto en este aparato y en tu cuenta de Twitch ([PosicionTwitch.unir]). */
    private var trabajoVistos: Job? = null

    fun recargarRecientes() {
        recientes = PosicionTwitch.unir(repo.recientes(), vistosTwitch)
        // Una sola consulta a la vez: la nueva cancela la anterior, para que una respuesta lenta no pise a una más nueva.
        trabajoVistos?.cancel()
        val cuenta = usuario ?: return
        trabajoVistos = viewModelScope.launch {
            val candidatos = videosSeguidos + repo.recientes().map { it.video } + vistosTwitch.map { it.video }
            val l = repo.vistosEnTwitch(candidatos) ?: return@launch
            // Si mientras tanto cambió la cuenta, esto es de la otra: cada cuenta con lo suyo.
            if (repo.usuario != cuenta) return@launch
            vistosTwitch = l
            recientes = PosicionTwitch.unir(repo.recientes(), l)
        }
    }
}

/** Lo implementa la actividad de tele para que el chat de Xtra sepa por dónde va el vídeo. */
interface AnfitrionChat {
    fun posicionChat(): Long?
    fun velocidadChat(): Float?
}

/** Recuerda qué tarjeta se abrió en una pantalla para devolverle el foco al volver. */
class Retorno(private val m: Modelo, private val nivel: Int) {
    fun marcar(clave: String) {
        m.retorno[nivel] = clave
    }

    fun pendiente(clave: String) = m.retorno[nivel] == clave
    fun hayPendiente() = m.retorno.containsKey(nivel)
    fun hecho() {
        m.retorno.remove(nivel)
    }
}

val LocalRetorno = staticCompositionLocalOf<Retorno?> { null }

class TvActivity : AppCompatActivity(), AnfitrionChat {

    private val modelo: Modelo by viewModels()

    override fun posicionChat(): Long? = modelo.reproductor?.posicionChat

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) Teclas.ultima = SystemClock.uptimeMillis()
        return super.dispatchKeyEvent(event)
    }

    override fun velocidadChat(): Float? = modelo.reproductor?.velocidad

    override fun onCreate(savedInstanceState: Bundle?) {
        // No se restaura el estado: el chat incrustado es un fragmento de Xtra que se vuelve a crear al entrar.
        super.onCreate(null)
        // Nuestras pantallas son en español; lo que pone Xtra (los avisos del chat, como «Conectado a …») también, salvo
        // que en el aparato se haya elegido otro idioma para la app. Va tras `super.onCreate`: antes, AppCompat aún no
        // sabe de la actividad y no lo guarda. Android lo guarda y vuelve a crear la actividad ya en español.
        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("es"))
        }
        ActualizacionSola.arrancar(this)
        ActualizacionSola.teleViendo = { modelo.pila.lastOrNull() is Pantalla.Reproductor }
        setContent {
            Lienzo {
                BackHandler(enabled = modelo.pila.size > 1) { modelo.volver() }
                // Cada pantalla guarda su estado (desplazamientos) mientras siga en la pila, para encontrarla igual al volver.
                val guardado = rememberSaveableStateHolder()
                var maximo by remember { mutableIntStateOf(1) }
                val tamano = modelo.pila.size
                LaunchedEffect(tamano) {
                    for (n in tamano until maximo) {
                        guardado.removeState("nivel$n")
                        modelo.retorno.remove(n)
                    }
                    maximo = tamano
                }
                AnimatedContent(
                    targetState = modelo.pila.last(),
                    transitionSpec = {
                        // Al entrar en algo, la pantalla nueva llega desde la derecha; al volver, se va por ahí.
                        val avanza = modelo.pila.contains(initialState)
                        val sentido = if (avanza) 1 else -1
                        (fadeIn(tween(260, delayMillis = 70)) + slideInHorizontally(tween(320)) { sentido * it / 12 } +
                            scaleIn(tween(320), initialScale = 0.985f)) togetherWith
                            (fadeOut(tween(150)) + slideOutHorizontally(tween(240)) { -sentido * it / 12 })
                    },
                    label = "pantalla",
                ) { p ->
                    val nivel = modelo.pila.lastIndexOf(p).let { if (it >= 0) it else modelo.pila.size }
                    guardado.SaveableStateProvider("nivel$nivel") {
                        CompositionLocalProvider(LocalRetorno provides remember(nivel) { Retorno(modelo, nivel) }) {
                            when (p) {
                                Pantalla.Principal -> PantallaPrincipal(modelo)
                                is Pantalla.PaginaCanal -> PantallaCanal(modelo, p.canal)
                                is Pantalla.PaginaJuego -> PantallaJuego(modelo, p.juego)
                                is Pantalla.Reproductor -> PantallaReproductor(modelo, p)
                                Pantalla.Sesion -> PantallaSesion(modelo)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        modelo.alVolver()
    }

    override fun onStop() {
        modelo.alParar?.invoke()
        super.onStop()
    }
}
