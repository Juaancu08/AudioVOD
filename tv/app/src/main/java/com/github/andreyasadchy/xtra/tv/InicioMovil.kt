package com.github.andreyasadchy.xtra.tv

import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.fragment.findNavController
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.ui.common.Scrollable
import com.github.andreyasadchy.xtra.ui.login.LoginActivity
import com.github.andreyasadchy.xtra.ui.main.MainActivity
import com.github.andreyasadchy.xtra.ui.search.SearchPagerFragmentDirections
import kotlinx.coroutines.launch

/**
 * Los datos del Inicio del móvil: los mismos que la tele (`DatosInicio`), con el índice del servidor guardado unos
 * minutos para las tarjetas de Xtra y el reproductor (`IndiceServidor`), y los clips populares. Vive con la actividad:
 * al ir a otra pestaña y volver, el Inicio sigue como estaba.
 */
class ModeloInicioMovil(app: Application) : AndroidViewModel(app) {

    val datos = DatosInicio(Repositorio(app), viewModelScope, pedirIndice = { IndiceServidor.grabaciones(app, nuevo = true) })

    /** Los clips más vistos de hoy del juego del directo más visto (Populares, pregunta 12c). */
    var clips by mutableStateOf<List<Clip>>(emptyList())
    private var juegoDeLosClips: String? = null

    /** Sube al tocar otra vez «Inicio» en la barra de abajo: la lista vuelve arriba. */
    var arriba by mutableIntStateOf(0)

    /** Recargando a mano (deslizar hacia abajo). */
    var recargando by mutableStateOf(false)

    init {
        datos.refrescar()
    }

    fun cargarClips(juego: String?, otraVez: Boolean = false) {
        if (juego.isNullOrBlank() || (juego == juegoDeLosClips && !otraVez)) return
        juegoDeLosClips = juego
        viewModelScope.launch {
            clips = DatosInicio.intento { datos.repo.clipsPopulares(juego) } ?: clips
        }
    }

    /** Deslizar hacia abajo: todo otra vez, también los clips. */
    fun recargar() {
        recargando = true
        val trabajo = datos.refrescar()
        cargarClips(datos.directosPopulares.firstOrNull()?.juego, otraVez = true)
        viewModelScope.launch {
            trabajo.join()
            recargando = false
        }
    }
}

/** Lo que se hace desde el Inicio del móvil con lo de Xtra: abrir vídeos con su reproductor, buscar, Ajustes y entrar. */
interface AccionesInicio {
    fun vod(v: Video, desdeInicio: Boolean = false)
    fun directo(d: Directo)
    fun clip(c: Clip)
    fun buscar()
    fun ajustes(enAparatos: Boolean = false)
    fun entrar()
    fun masPopulares()
}

/**
 * El Inicio del móvil (lámina `MovilInicio`), primera pantalla de la app en lugar de la portada de Xtra
 * (`BarraAbajoMovil.prepararGrafo`). Lo que se ve, en `PantallaInicioMovil.kt`.
 */
class InicioMovilFragment : Fragment(), Scrollable {

    private val modelo: ModeloInicioMovil by activityViewModels()

    private val acciones = object : AccionesInicio {
        private val actividad get() = activity as? MainActivity

        override fun vod(v: Video, desdeInicio: Boolean) {
            actividad?.startVideo(
                com.github.andreyasadchy.xtra.model.ui.Video(
                    id = v.id, channelId = v.canalId, channelLogin = v.canalLogin, channelName = v.canalNombre,
                    channelImageURL = v.canalLogo, gameName = v.juego, title = v.titulo, thumbnailURL = v.miniatura,
                    createdAt = v.creado, durationSeconds = v.duracion,
                ),
                // Desde el principio: el segundo 0, sin la posición guardada; si no, el reproductor decide (`Repositorio.inicio`).
                offset = if (desdeInicio) 0 else null,
                ignoreSavedPosition = desdeInicio,
            )
        }

        override fun directo(d: Directo) {
            actividad?.startStream(
                com.github.andreyasadchy.xtra.model.ui.Stream(
                    id = d.id, channelId = d.canalId, channelLogin = d.canalLogin, channelName = d.canalNombre,
                    channelImageURL = d.canalLogo, gameName = d.juego, title = d.titulo, thumbnailURL = d.miniatura,
                    createdAt = d.inicio, viewerCount = d.espectadores,
                )
            )
        }

        override fun clip(c: Clip) {
            actividad?.startClip(
                com.github.andreyasadchy.xtra.model.ui.Clip(
                    id = c.slug, channelLogin = c.canalLogin, channelName = c.canalNombre, gameName = c.juego,
                    title = c.titulo, thumbnailURL = c.miniatura, createdAt = c.creado, viewCount = c.vistas,
                    durationSeconds = c.duracion,
                )
            )
        }

        override fun buscar() {
            findNavController().navigate(SearchPagerFragmentDirections.actionGlobalSearchPagerFragment())
        }

        override fun ajustes(enAparatos: Boolean) {
            val a = actividad ?: return
            // Como abría Xtra sus ajustes: si algo cambia, la pantalla de debajo se vuelve a crear al volver.
            a.settingsResultLauncher?.launch(Intent(a, AjustesActivity::class.java).putExtra(AjustesActivity.EN_APARATOS, enAparatos))
        }

        override fun entrar() {
            val a = actividad ?: return
            a.loginResultLauncher?.launch(Intent(a, LoginActivity::class.java))
        }

        override fun masPopulares() {
            findNavController().navigate(R.id.action_global_topFragment)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        ComposeView(requireContext()).apply {
            // Con un identificador, Android guarda por dónde ibas al ir a otra pantalla (Ver más, un canal) y volver.
            id = R.id.inicio_movil
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { TemaReswitch(barras = false) { PantallaInicioMovil(modelo, acciones) } }
        }

    override fun onResume() {
        super.onResume()
        // Al volver de otra app, de otra pestaña o de Ajustes (otra cuenta, otro servidor): `DatosInicio.alVolver`.
        modelo.datos.alVolver()
    }

    override fun scrollToTop() {
        modelo.arriba++
    }
}
