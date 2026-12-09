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

    /**
     * Cuánto salta una pulsación en la tele: la primera, [primero] (el salto de Ajustes, o el de la barra); al mantener
     * la tecla ([repeticion] es la cuenta de Android), cada vez más, sin bajar nunca de [primero].
     */
    fun paso(repeticion: Int, primero: Long): Long = maxOf(
        primero,
        when {
            repeticion == 0 -> primero
            repeticion <= 10 -> 10_000
            repeticion <= 30 -> 30_000
            repeticion <= 60 -> 60_000
            else -> 120_000
        },
    )

    /** Cuánto esperar antes de aplicar un salto pedido en [ahoraMs], si el anterior se pidió en [anteriorMs]. */
    fun espera(ahoraMs: Long, anteriorMs: Long?): Long =
        if (anteriorMs == null || ahoraMs - anteriorMs >= JUNTAR_MS) 0L else JUNTAR_MS

    /**
     * Junta las pulsaciones seguidas en un solo salto: las flechas de la tele y los botones de 10 s del móvil. Medido el
     * 2026-12-09: seis toques atrás seguidos en el móvil, saltando con cada uno, reempezaban cada vez las descargas y
     * tardaban 2,05 s en volver a sonar; juntos, 1,5 s. [ahora] es el reloj; [programar] hace [accion] dentro de tantos
     * ms y devuelve cómo anularlo.
     */
    class Juntador(private val ahora: () -> Long, private val programar: (Long, () -> Unit) -> () -> Unit) {
        private var objetivo: Long? = null
        private var anterior: Long? = null
        private var cancelar: (() -> Unit)? = null

        /**
         * Salta [deltaMs] desde [posicion] (o desde el salto aún pendiente) con [aplicar]. [alPedir] recibe el destino al
         * momento, aunque el salto espere a juntarse (para enseñarlo ya en pantalla).
         */
        fun saltar(deltaMs: Long, posicion: Long, alPedir: (Long) -> Unit = {}, aplicar: (Long) -> Unit) {
            val t = ahora()
            val esperar = espera(t, anterior)
            anterior = t
            val destino = (objetivo ?: posicion) + deltaMs
            anular()
            alPedir(destino)
            if (esperar == 0L) {
                objetivo = null
                aplicar(destino)
            } else {
                objetivo = destino
                cancelar = programar(esperar) {
                    objetivo = null
                    cancelar = null
                    aplicar(destino)
                }
            }
        }

        /** Olvida el salto pendiente (otro salto directo, u otro vídeo). */
        fun anular() {
            cancelar?.invoke()
            cancelar = null
            objetivo = null
        }
    }
}
