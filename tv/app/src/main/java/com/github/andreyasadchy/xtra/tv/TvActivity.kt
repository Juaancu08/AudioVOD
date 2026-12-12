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
import androidx.compose.runtime.compositionLocalOf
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

class Modelo(app: Application) : AndroidViewModel(app) {

    val repo = Repositorio(app)

    val pila = mutableStateListOf<Pantalla>(Pantalla.Principal)
    var pestana by mutableIntStateOf(0)

    /** Los datos del Inicio, los mismos que en el móvil (`DatosInicio`): grabaciones, servidor, «Seguir viendo» y Twitch. */
    val inicio = DatosInicio(
        repo, viewModelScope,
        // El índice, guardado unos minutos en `IndiceServidor`: el mismo que usa el reproductor al abrir un VOD.
        pedirIndice = { IndiceServidor.grabaciones(app, nuevo = true) },
        alCambiarGrabaciones = { cruzarCanales() }, alCargarTwitch = { cargarJuegos(); cargarSeguidos() },
    )

    /** Versión nueva publicada en GitHub, si la hay, y progreso de su descarga (null = sin descargar): la misma pieza que en el móvil. */
    val version = VersionNueva(
        app, viewModelScope,
        "Para actualizarse, Reswitch necesita permiso para instalar apps. Dáselo en los ajustes de la tele (Apps → Acceso especial).",
    )
    /** El número de la versión nueva que se sabe, buscada a mano (Ajustes) o sola (`ActualizacionSola`). */
    val actualizacion get() = version.nueva?.numero ?: ActualizacionSola.nueva

    /** Siguiendo: tus canales (los de las grabaciones primero). Explorar: los juegos populares. Solo la tele. */
    var canales by mutableStateOf<List<Canal>>(emptyList())
    var juegos by mutableStateOf<List<Juego>>(emptyList())

    /**
     * Los canales que sigues, pedidos una vez por recarga entera del Inicio (no por cada grabación que llega, R23). Van
     * antes de `init`, que ya los usa.
     */
    private var seguidos: List<Canal> = emptyList()
    private var trabajoSeguidos: Job? = null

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

    /**
     * «Seguir viendo» al día en cuanto el reproductor guarda por dónde vas (en segundo plano, también al cerrarlo): antes
     * se leía al volver al Inicio, a veces antes de que acabara de guardarse, y se quedaba la posición vieja (R28).
     */
    private val dejarDeEscuchar = repo.escucharRecientes { inicio.recientesDelAparato() }

    init {
        inicio.refrescar()
    }

    /**
     * Si la tele tiene el reproductor en pantalla, para `ActualizacionSola`. Con el `Modelo` y no con la actividad: un
     * objeto global que la guardara la retendría tras cerrarse (R28); al acabar el modelo, se suelta.
     */
    val viendo: () -> Boolean = { pila.lastOrNull() is Pantalla.Reproductor }

    override fun onCleared() {
        if (ActualizacionSola.teleViendo === viendo) ActualizacionSola.teleViendo = { false }
        dejarDeEscuchar()
        super.onCleared()
    }

    fun abrir(p: Pantalla) {
        pila.add(p)
    }

    fun volver() {
        if (pila.size > 1) pila.removeAt(pila.lastIndex)
        if (pila.size == 1) inicio.refrescarSiViejo()
    }

    fun reproducir(video: Video, desdeInicio: Boolean = false) {
        abrir(Pantalla.Reproductor(Medio.Vod(video, inicio.grabacionDe(video.id), desdeInicio)))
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
        inicio.alVolver()
    }

    private fun cargarJuegos() {
        viewModelScope.launch {
            juegos = DatosInicio.intento { repo.juegosPopulares() } ?: juegos
        }
    }

    private fun cargarSeguidos() {
        trabajoSeguidos?.cancel()
        val usuario = inicio.usuario
        if (usuario == null) {
            seguidos = emptyList()
            cruzarCanales()
            return
        }
        trabajoSeguidos = viewModelScope.launch {
            val l = DatosInicio.intento { repo.seguidos() } ?: return@launch
            if (inicio.usuario != usuario) return@launch
            seguidos = l
            cruzarCanales()
        }
    }

    /** Siguiendo: las grabaciones con lo que se sabe de tus canales, sin pedir nada (`ReglasInicio.canalesSiguiendo`). */
    private fun cruzarCanales() {
        canales = ReglasInicio.canalesSiguiendo(inicio.elementos, seguidos)
    }

    fun cerrarSesion() {
        viewModelScope.launch {
            repo.cerrarSesion()
            inicio.sesionCambiada()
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

/**
 * Si la pantalla es la de arriba de la pila. Mientras una se va (la animación dura unos 240 ms) sigue compuesta, y su
 * Atrás no debe actuar sobre ella (R28). En el móvil, siempre.
 */
val LocalPantallaActiva = compositionLocalOf { true }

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
        ActualizacionSola.teleViendo = modelo.viendo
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
                        CompositionLocalProvider(
                            LocalRetorno provides remember(nivel) { Retorno(modelo, nivel) },
                            LocalPantallaActiva provides (modelo.pila.lastOrNull() === p),
                        ) {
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
