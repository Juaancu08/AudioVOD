package com.github.andreyasadchy.xtra.tv

import com.github.andreyasadchy.xtra.util.C

/**
 * Las pestañas de cada pantalla de la interfaz de móvil (en «Listas y pantallas»): en qué orden salen, cuál se abre
 * primero y cuáles se ven. Se guardan como las guarda Xtra, en su misma clave («clave:inicio:visible» separadas por
 * comas), para que su motor las siga leyendo. Sin nada de Android: lo prueba `PestanasTest`.
 */
object Pestanas {

    /** Una lista de pestañas: su clave de Xtra, el nombre de la fila, las de fábrica y el nombre de cada pestaña. */
    class Lista(
        val clave: String,
        val titulo: String,
        val definicion: String,
        val nombres: Map<String, String>,
        /** Si se elige cuál se abre primero (la de abajo del móvil, no: abre siempre en el Inicio). */
        val conPrimera: Boolean = true,
    )

    data class Pestana(val clave: String, val nombre: String, val inicio: Boolean, val visible: Boolean)

    // Las claves y los valores de fábrica son los de Xtra; los nombres, sus textos en español (los que salen en la app).
    /**
     * La barra de abajo del móvil (`BarraAbajoMovil`): Inicio va siempre el primero y no está aquí; luego Siguiendo,
     * Explorar (la «Juegos» de Xtra) y Guardado, en la misma clave de Xtra. «Popular» ya no es pestaña (sus directos
     * salen en el Inicio, pregunta 12b): fuera de la lista, lo que tuviera guardado se olvida al guardar.
     */
    val NAVEGACION = Lista(
        C.UI_NAVIGATION_TAB_LIST, "Pestañas de abajo", "2:0:1,0:0:1,3:0:1",
        mapOf("0" to "Explorar", "2" to "Siguiendo", "3" to "Guardado"),
        conPrimera = false,
    )
    val SIGUIENDO = Lista(
        C.UI_FOLLOWING_TABS, "Pestañas de «Siguiendo»", C.DEFAULT_FOLLOWING_TABS,
        mapOf("0" to "Juegos", "1" to "Directos", "2" to "Videos", "3" to "Canales"),
    )
    val GUARDADO = Lista(
        C.UI_SAVED_TABS, "Pestañas de «Guardado»", C.DEFAULT_SAVED_TABS,
        mapOf("0" to "Marcadores", "1" to "Descargas", "2" to "Filtros"),
    )
    val CANAL = Lista(
        C.UI_CHANNEL_TABS, "Pestañas de un canal", C.DEFAULT_CHANNEL_TABS,
        mapOf("0" to "Sugeridos", "1" to "Videos", "2" to "Clips", "3" to "Chat", "4" to "Acerca de"),
    )
    val JUEGO = Lista(
        C.UI_GAME_TABS, "Pestañas de un juego", C.DEFAULT_GAME_TABS,
        mapOf("0" to "Videos", "1" to "Directos", "2" to "Clips"),
    )
    val BUSQUEDA = Lista(
        C.UI_SEARCH_TABS, "Pestañas de la búsqueda", C.DEFAULT_SEARCH_TABS,
        mapOf("0" to "Videos", "1" to "Transmisiones", "2" to "Canales", "3" to "Juegos"),
    )

    val TODAS = listOf(NAVEGACION, SIGUIENDO, GUARDADO, CANAL, JUEGO, BUSQUEDA)

    fun porClave(clave: String) = TODAS.firstOrNull { it.clave == clave }

    /**
     * Lo guardado, como lo lee Xtra: lo que no conoce se quita y lo que falta entra en el puesto que tiene en las de
     * fábrica (`SettingsActivity.UiSettingsFragment`, `MainActivity.initNavigation`).
     */
    fun leer(guardado: String?, lista: Lista): List<Pestana> {
        val deFabrica = lista.definicion.split(',')
        val partes = if (guardado == null) {
            deFabrica
        } else {
            val l = guardado.split(',').filter { p -> deFabrica.any { it.first() == p.firstOrNull() } }.toMutableList()
            deFabrica.forEachIndexed { i, p -> if (l.none { it.first() == p.first() }) l.add(i.coerceAtMost(l.size), p) }
            l
        }
        return partes.map {
            val t = it.split(':')
            val clave = t[0]
            Pestana(clave, lista.nombres[clave] ?: clave, t.getOrNull(1) != "0", t.getOrNull(2) != "0")
        }
    }

    fun guardar(l: List<Pestana>) =
        l.joinToString(",") { "${it.clave}:${if (it.inicio) "1" else "0"}:${if (it.visible) "1" else "0"}" }

    /** Sube (-1) o baja (+1) la pestaña del puesto `i`; en los extremos no cambia nada. */
    fun mover(l: List<Pestana>, i: Int, paso: Int): List<Pestana> {
        val j = i + paso
        if (i !in l.indices || j !in l.indices) return l
        return l.toMutableList().apply { add(j, removeAt(i)) }
    }

    fun deInicio(l: List<Pestana>, clave: String) = l.map { it.copy(inicio = it.clave == clave) }

    fun visible(l: List<Pestana>, clave: String, si: Boolean) = l.map { if (it.clave == clave) it.copy(visible = si) else it }
}
