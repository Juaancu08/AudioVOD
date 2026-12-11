package com.github.andreyasadchy.xtra.tv

import java.util.Locale

/**
 * Lo que enseña el reproductor (lámina `TeleReproductor` de Design), sin Android: lo lee la prueba en el PC. El motor
 * (`EstadoReproductor`, en `Reproductor.kt`) dice qué pasa; esto decide cómo se cuenta; la pantalla
 * (`PantallaReproductor.kt`) solo lo pinta. Así servirá igual para la cara de la tele y la del móvil del reproductor único.
 */
object CaraReproductor {

    /** Un tramo silenciado de la barra: morado si la grabación lo recupera, rojo si no hay grabación de ese trozo. */
    data class TramoBarra(val inicio: Double, val fin: Double, val recuperado: Boolean)

    /** La leyenda de la línea del tiempo: una línea por color, o null si no hay tramos de ese color. */
    data class Leyenda(val recuperados: String?, val sinGrabacion: String?)

    /** Un aviso flotante y cuánto dura en pantalla. Cada uno es distinto aunque diga lo mismo (no es `data`). */
    class Aviso(val texto: String, val ms: Long)

    /** Lo que tiene que haber avanzado un vídeo para que abrirlo por ahí se cuente como «seguir donde lo dejaste». */
    private const val MINIMO_SEGUIR_MS = 10_000L

    /** Nuevo cada vez: si el servidor vuelve a caerse con el aviso puesto, sus 8 s empiezan de nuevo. */
    fun avisoSinServidor() = Aviso(AVISO_SIN_SERVIDOR, 8000)

    /**
     * Cada tramo silenciado con su color: recuperado si hay grabación y menos de la mitad del tramo cae en un hueco de
     * ella ([huecos], los de `ListaAudio`, en segundos del VOD). [huecos] null: la grabación no se puede colocar en el
     * VOD (no hay lista de audio), así que no recupera nada. La misma regla en el reproductor y en la portada del Inicio.
     */
    fun tramos(tramos: List<Tramo>, hayGrabacion: Boolean, huecos: List<Tramo>?): List<TramoBarra> = tramos.map { t ->
        val tapado = huecos?.sumOf { h -> (minOf(t.fin, h.fin) - maxOf(t.inicio, h.inicio)).coerceAtLeast(0.0) }
        TramoBarra(t.inicio, t.fin, hayGrabacion && tapado != null && tapado * 2 < t.duracion)
    }

    fun leyenda(tramos: List<TramoBarra>): Leyenda {
        val rec = tramos.count { it.recuperado }
        val sin = tramos.size - rec
        return Leyenda(
            recuperados = if (rec == 0) null else "$rec " + if (rec == 1) "tramo silenciado recuperado" else "tramos silenciados recuperados",
            sinGrabacion = when {
                sin == 0 -> null
                rec > 0 -> "$sin sin grabación"
                sin == 1 -> "1 tramo silenciado sin grabación"
                else -> "$sin tramos silenciados sin grabación"
            },
        )
    }

    /**
     * La línea de la portada del Inicio, contada como la leyenda del reproductor ([tramos] ya con su color): «17 min
     * recuperados en 4 tramos», «menos de 1 min recuperado en 1 tramo», «5 min recuperados en 1 tramo · 3 sin
     * grabación» o, si la grabación no recupera
     * ninguno, «4 tramos silenciados sin grabación». Null sin tramos silenciados.
     */
    fun resumenPortada(tramos: List<TramoBarra>): String? {
        if (tramos.isEmpty()) return null
        val rec = tramos.filter { it.recuperado }
        val l = leyenda(tramos)
        if (rec.isEmpty()) return l.sinGrabacion
        val total = rec.sumOf { it.fin - it.inicio }.toLong()
        val cuanto = when {
            total < 60 -> "menos de 1 min recuperado"
            total < 120 -> "1 min recuperado"
            else -> "${duracionLarga(total)} recuperados"
        }
        val texto = "$cuanto en ${rec.size} ${if (rec.size == 1) "tramo" else "tramos"}"
        return if (l.sinGrabacion == null) texto else "$texto · ${l.sinGrabacion}"
    }

    /**
     * La insignia «Audio completo» de la portada del Inicio: solo si la grabación recupera todos los tramos silenciados
     * (sin tramos silenciados, no falta nada). Si falta alguno, la portada enseña solo [resumenPortada].
     */
    fun audioCompleto(tramos: List<TramoBarra>): Boolean = tramos.all { it.recuperado }

    /** La segunda parte del aviso «Tramo silenciado en Twitch»: qué se está oyendo. */
    fun detalleTramo(suenaServidor: Boolean, hayGrabacion: Boolean): String = when {
        suenaServidor -> "Suena desde tu servidor"
        hayGrabacion -> "Estás oyendo el audio de Twitch"
        else -> "No hay grabación de este directo"
    }

    /** Al abrir un vídeo por donde ibas, 4 s: «Sigues donde lo dejaste · 1:12:40». */
    fun avisoSeguir(posicionMs: Long): Aviso? =
        if (posicionMs < MINIMO_SEGUIR_MS) null else Aviso("Sigues donde lo dejaste · ${reloj(posicionMs / 1000)}", 4000)
}

/** Aviso al caerse el servidor con un vídeo en marcha, o si no responde al abrirlo (tele y móvil). */
const val AVISO_SIN_SERVIDOR = "Sin conexión con tu servidor: suena el audio de Twitch"

/** 13087 s → «3 h 38 min». */
fun duracionLarga(segundos: Long): String {
    val h = segundos / 3600
    val m = (segundos % 3600) / 60
    return when {
        h > 0 && m > 0 -> "$h h $m min"
        h > 0 -> "$h h"
        else -> "$m min"
    }
}

/** 13087 s → «3:38:07». */
fun reloj(segundos: Long): String {
    val s = segundos.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val x = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, x) else String.format(Locale.US, "%d:%02d", m, x)
}
