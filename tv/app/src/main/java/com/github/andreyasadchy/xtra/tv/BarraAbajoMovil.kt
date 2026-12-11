package com.github.andreyasadchy.xtra.tv

import android.view.Menu
import android.view.View
import android.widget.LinearLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraph
import androidx.navigation.fragment.FragmentNavigator
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.prefs
import com.google.android.material.bottomnavigation.BottomNavigationView

/**
 * La barra de abajo del móvil (lámina `MovilInicio`): Inicio, el nuestro (`InicioMovilFragment`), y luego Siguiendo,
 * Explorar y Guardado, que siguen siendo las pantallas de Xtra, en el orden y con las que se ven de «Pestañas de abajo»
 * (`Pestanas.NAVEGACION`). Sustituye a la de Xtra: su `BottomNavigationView` se queda escondido y sigue llevando la
 * navegación (así lo de Xtra que la mueve, como abrir Descargas desde un aviso, sigue igual); esta solo lo pinta.
 * Los enganches, en `MainActivity.initNavigation` (`tv/AUDIOVOD.md`).
 */
object BarraAbajoMovil {

    /** Una pestaña: su destino en la navegación de Xtra, su nombre y su icono. */
    private class Pestana(val destino: Int, val nombre: String, val icono: Ico)

    /**
     * En el grafo de Xtra, antes de ponerlo: añade el Inicio nuestro y hace que la app abra siempre en él (pregunta 12;
     * «Abrir la app en Siguiendo» ya no está en Ajustes).
     */
    fun prepararGrafo(grafo: NavGraph, nav: NavController) {
        val fragmentos = nav.navigatorProvider.getNavigator(FragmentNavigator::class.java)
        grafo.addDestination(
            fragmentos.createDestination().apply {
                id = R.id.inicio_movil
                setClassName(InicioMovilFragment::class.java.name)
            }
        )
        grafo.setStartDestination(R.id.inicio_movil)
    }

    /** Las pestañas que tocan, con los destinos de Xtra (con o sin pestañas según sus Ajustes). */
    private fun pestanas(barra: View): List<Pestana> {
        val prefs = barra.context.prefs()
        val inicio = Pestana(R.id.inicio_movil, "Inicio", Ico.Casa)
        return listOf(inicio) + Pestanas.leer(prefs.getString(C.UI_NAVIGATION_TAB_LIST, null), Pestanas.NAVEGACION)
            .filter { it.visible }
            .mapNotNull {
                when (it.clave) {
                    "2" -> Pestana(if (prefs.getBoolean(C.UI_FOLLOW_PAGER, true)) R.id.followPagerFragment else R.id.followMediaFragment, it.nombre, Ico.Corazon)
                    "0" -> Pestana(R.id.rootGamesFragment, it.nombre, Ico.Explorar)
                    "3" -> Pestana(if (prefs.getBoolean(C.UI_SAVED_PAGER, true)) R.id.savedPagerFragment else R.id.savedMediaFragment, it.nombre, Ico.Guardado)
                    else -> null
                }
            }
    }

    /**
     * Tras montar Xtra su barra: cambia sus pestañas por las nuestras, la esconde (con su raya de encima) y pone la
     * nuestra en su sitio, dentro de su caja (`navBarContainer`), que siguen mirando el reproductor pequeño y las
     * listas de Xtra para no quedar debajo.
     */
    fun enganchar(caja: LinearLayout, xtra: BottomNavigationView, nav: NavController) {
        val lista = pestanas(xtra)
        xtra.menu.clear()
        lista.forEach { xtra.menu.add(Menu.NONE, it.destino, Menu.NONE, it.nombre) }
        caja.visibility = View.VISIBLE
        for (i in 0 until caja.childCount) caja.getChildAt(i).visibility = View.GONE
        caja.addView(
            ComposeView(caja.context).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    TemaReswitch(barras = false) {
                        // La que marca la de Xtra (también dentro de un canal abierto desde una pestaña, tras girar el móvil).
                        var elegida by remember { mutableIntStateOf(xtra.selectedItemId.takeIf { id -> lista.any { it.destino == id } } ?: R.id.inicio_movil) }
                        androidx.compose.runtime.DisposableEffect(nav) {
                            // Lo que se abre desde una pestaña (un canal, un juego) no cambia cuál está marcada.
                            val oyente = NavController.OnDestinationChangedListener { _, d, _ ->
                                if (lista.any { it.destino == d.id }) elegida = d.id
                            }
                            nav.addOnDestinationChangedListener(oyente)
                            onDispose { nav.removeOnDestinationChangedListener(oyente) }
                        }
                        // Tocar una pestaña es tocar la de Xtra: navega igual y, si ya estaba, vuelve arriba.
                        Barra(lista, elegida) { xtra.selectedItemId = it }
                    }
                }
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT),
        )
    }

    @Composable
    private fun Barra(lista: List<Pestana>, elegida: Int, alTocar: (Int) -> Unit) {
        val c = MaterialTheme.colorScheme
        Box(Modifier.fillMaxWidth().background(c.surfaceContainer).windowInsetsPadding(WindowInsets.navigationBars)) {
            // 64 de alto, como la lámina; con la letra muy grande, crece en vez de cortar los nombres.
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).height(IntrinsicSize.Min)) {
                lista.forEach { p ->
                    val sel = p.destino == elegida
                    val fuente = remember { MutableInteractionSource() }
                    val pildora by animateColorAsState(
                        if (sel) c.secondaryContainer else c.secondaryContainer.copy(alpha = 0f),
                        MaterialTheme.motionScheme.defaultEffectsSpec(), label = "pildora",
                    )
                    val tinta = if (sel) c.onSurface else c.onSurfaceVariant
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics { selected = sel }
                            .clickable(interactionSource = fuente, indication = null, role = Role.Tab) { alTocar(p.destino) }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    ) {
                        Box(
                            Modifier
                                .size(56.dp, 32.dp)
                                .background(pildora, Reswitch.pildora)
                                .clip(Reswitch.pildora)
                                .indication(fuente, ripple()),
                            contentAlignment = Alignment.Center,
                        ) { Icono(p.icono, tinta, 24) }
                        Text(
                            p.nombre, color = tinta, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.sp,
                                fontWeight = if (sel) FontWeight.W700 else FontWeight.W500,
                            ),
                        )
                    }
                }
            }
        }
    }
}
