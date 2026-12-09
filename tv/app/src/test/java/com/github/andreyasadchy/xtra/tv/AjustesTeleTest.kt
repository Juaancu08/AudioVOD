package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Los Ajustes de la tele (decidido por el usuario, `docs/PLAN.md`): una sola lista con los mismos ajustes que el móvil,
 * del mismo catálogo, sin los que en la tele no sirven; lo que sale es lo de las láminas aprobadas en Design
 * (`TeleAjustes` y `TeleAjustesRepro`).
 */
class AjustesTeleTest {

    /** Los bloques de una pantalla tal como salen en la tele: título del bloque y títulos de sus filas. */
    private fun enLaTele(p: CatalogoAjustes.Pantalla) = p.bloques
        .map { b -> b.titulo to b.filas.filter(CatalogoAjustes::seVeEnLaTele).map { it.titulo } }
        .filter { it.second.isNotEmpty() }

    @Test
    fun laPrincipalDeLaTeleEsLaDeDesign() {
        assertEquals(
            listOf(
                "Audio recuperado" to listOf("Audio de mi servidor"),
                "Cuenta" to listOf("Twitch"),
                "Reproducción" to listOf("Calidad al empezar", "Reproductor"),
                "Más" to listOf("Chat", "Listas y pantallas", "Descargas"),
                "Aplicación" to listOf("Actualizar sola", "Buscar versión nueva ahora", "Xtra clásico", "Acerca de Reswitch"),
            ),
            enLaTele(CatalogoAjustes.PRINCIPAL),
        )
    }

    @Test
    fun elReproductorDeLaTeleEsElDeDesign() {
        assertEquals(
            listOf(
                "Pausar solo" to listOf("Cuando otra app pone sonido", "Al quitar los auriculares", "Pantalla encendida en pausa"),
                "Saltos y velocidad" to listOf("Retroceder", "Avanzar", "Velocidades que se ofrecen"),
                // Tapar los anuncios, escondido: el reproductor de la tele aún no los reconoce (`AjustesReproductor`).
                "Directos" to listOf("1440p cuando lo haya"),
                "Dónde te quedaste" to listOf("Recordar dónde te quedaste", "Olvidarlo en todos los vídeos"),
                "Avanzado" to listOf("Carga del vídeo"),
            ),
            enLaTele(CatalogoAjustes.REPRODUCTOR),
        )
    }

    @Test
    fun soloXtraClasicoEsDeLaTele() {
        val soloTele = CatalogoAjustes.todas.filter { it.requisito == CatalogoAjustes.Requisito.TELE }.map { it.titulo }
        assertEquals(listOf("Xtra clásico"), soloTele)
    }

    @Test
    fun ningunaPantallaDeLaTeleSeQuedaVacia() {
        // Las que se abren desde la tele tienen algo que enseñar.
        CatalogoAjustes.PANTALLAS.forEach { p ->
            p.bloques.flatMap { it.filas }.filterIsInstance<CatalogoAjustes.Abrir>()
                .filter(CatalogoAjustes::seVeEnLaTele)
                .forEach { abrir -> assertTrue("«${abrir.titulo}» abre una pantalla vacía en la tele", enLaTele(abrir.pantalla).isNotEmpty()) }
        }
    }
}
