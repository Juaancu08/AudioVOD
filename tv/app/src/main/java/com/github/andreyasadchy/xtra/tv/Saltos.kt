package com.github.andreyasadchy.xtra.tv

/**
 * Cómo se salta en el vídeo (tele y móvil), sin nada de Android: así se prueba en el PC (`app/src/test`).
 *
 * Medido el 2026-12-09 contra el servidor de verdad (docs/HISTORIAL.md): al saltar hacia atrás el reproductor no
 * guardaba nada de lo ya visto y volvía a bajar el vídeo de Twitch (unos 11 MB cada 10 s en 1440p) y el audio, de 0,8 a
 * 2,5 s. Guardando lo último visto, atrás 10 o 20 s es al momento. Y la tele esperaba siempre 300 ms antes de saltar
 * para juntar pulsaciones: ahora salta ya con la primera y solo junta las que vienen seguidas.
 */
object Saltos {
    /** Lo ya visto que se guarda para volver atrás sin bajarlo otra vez (dos pulsaciones de 10 s). */
    const val ATRAS_MS = 20_000

    /** Las pulsaciones que llegan con menos de esto entre sí se juntan en un solo salto. */
    const val JUNTAR_MS = 300L

    /** Cuánto esperar antes de aplicar un salto pedido en [ahoraMs], si el anterior se pidió en [anteriorMs]. */
    fun espera(ahoraMs: Long, anteriorMs: Long?): Long =
        if (anteriorMs == null || ahoraMs - anteriorMs >= JUNTAR_MS) 0L else JUNTAR_MS
}
