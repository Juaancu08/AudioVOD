package com.github.andreyasadchy.xtra.tv

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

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

    /**
     * Un aviso flotante y cuánto dura en pantalla: lo [principal] (en negrita en el móvil) y su [detalle]. Cada uno es
     * distinto aunque diga lo mismo (no es `data`).
     */
    class Aviso(val principal: String, val detalle: String?, val ms: Long, private val separador: String = " · ") {
        /** Todo seguido, como lo dice la tele. */
        val texto: String get() = principal + (detalle?.let { separador + it } ?: "")
    }

    /** Lo que tiene que haber avanzado un vídeo para que abrirlo por ahí se cuente como «seguir donde lo dejaste». */
    private const val MINIMO_SEGUIR_MS = 10_000L

    /** Nuevo cada vez: si el servidor vuelve a caerse con el aviso puesto, sus 8 s empiezan de nuevo. */
    fun avisoSinServidor() = Aviso("Sin conexión con tu servidor", "suena el audio de Twitch", 8000, separador = ": ")

    /**
     * Cada tramo silenciado con su color: recuperado si hay grabación y menos de la mitad del tramo cae en un hueco de
     * ella ([huecos], los de `ListaAudio`, en segundos del VOD). [huecos] null: la grabación no se puede colocar en el
     * VOD (no hay lista de audio), así que no recupera nada. La misma regla en el reproductor y en la portada del Inicio.
     */
    fun tramos(tramos: List<Tramo>, hayGrabacion: Boolean, huecos: List<Tramo>?): List<TramoBarra> = tramos.map { t ->
        val tapado = huecos?.sumOf { h -> (minOf(t.fin, h.fin) - maxOf(t.inicio, h.inicio)).coerceAtLeast(0.0) }
        TramoBarra(t.inicio, t.fin, hayGrabacion && tapado != null && tapado * 2 < t.duracion)
    }

    /**
     * Los huecos con que se pintan los tramos ([tramos]): sin el audio del servidor ([sinAudio]: no se pudo pedir o no
     * se puede colocar en el VOD), con el servidor caído o con el interruptor apagado ([servidorEnUso]), null (ninguno
     * se recupera); mientras se pide ([huecos] aún
     * null), ninguno, como si los recuperara todos.
     */
    fun huecosBarra(sinAudio: Boolean, servidorEnUso: Boolean, huecos: List<Tramo>?): List<Tramo>? =
        if (sinAudio || !servidorEnUso) null else huecos.orEmpty()

    /**
     * [grabacionApartada]: hay grabación, pero no está en uso (el interruptor apagado o el servidor caído): los tramos se
     * cuentan como silenciados, sin decir que no hay grabación (decidido por el ayudante el 2026-12-11, pregunta 10).
     */
    fun leyenda(tramos: List<TramoBarra>, grabacionApartada: Boolean = false): Leyenda {
        val rec = tramos.count { it.recuperado }
        val sin = tramos.size - rec
        return Leyenda(
            recuperados = if (rec == 0) null else "$rec " + if (rec == 1) "tramo silenciado recuperado" else "tramos silenciados recuperados",
            sinGrabacion = when {
                sin == 0 -> null
                grabacionApartada -> if (sin == 1) "1 tramo silenciado" else "$sin tramos silenciados"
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

    /** La insignia de arriba del reproductor (tele y móvil): qué audio suena, si toca decirlo. */
    enum class Insignia { COMPLETO, TWITCH }

    /**
     * «Audio completo» si el audio del servidor está en uso ([servidorEnUso]: el interruptor encendido y el servidor
     * respondiendo) y recupera todos los tramos silenciados ([audioCompleto]); «Audio de Twitch» si hay grabación pero
     * no está en uso (apagado o servidor caído: entonces la leyenda tampoco da nada por recuperado, `huecosBarra`); sin
     * grabación, o con algún tramo sin grabar, ninguna: ya lo dicen la barra y la leyenda. No cambia en los huecos de la
     * grabación, donde suena Twitch un momento: lo que dice va con la leyenda, no con cada segundo.
     */
    fun insignia(hayGrabacion: Boolean, servidorEnUso: Boolean, tramos: List<TramoBarra>): Insignia? = when {
        !hayGrabacion -> null
        !servidorEnUso -> Insignia.TWITCH
        audioCompleto(tramos) -> Insignia.COMPLETO
        else -> null
    }

    /**
     * Lo que dice la notificación del móvil junto al canal (lámina `MovilNotificacion`): en un VOD con grabación, qué
     * audio suena, como la insignia pero siempre dicho («Audio de tu servidor» aunque falte algún tramo, porque es el
     * nombre del interruptor); con el interruptor apagado o el servidor caído, «Audio de Twitch»; en un directo, «En
     * directo»; sin grabación, nada.
     */
    fun audioNotificacion(enVivo: Boolean, hayGrabacion: Boolean, servidorEnUso: Boolean): String? = when {
        enVivo -> "En directo"
        !hayGrabacion -> null
        servidorEnUso -> "Audio de tu servidor"
        else -> "Audio de Twitch"
    }

    /** La segunda línea de la notificación: «[canal] · [audio]», o lo que haya de los dos. */
    fun lineaNotificacion(canal: String?, audio: String?): String? =
        listOfNotNull(canal?.takeIf { it.isNotBlank() }, audio).joinToString(" · ").ifEmpty { null }

    /** Lo que dice el interruptor «Audio de tu servidor» de la hoja de opciones del móvil, debajo de su nombre. */
    fun detalleAudio(encendido: Boolean, tramos: List<TramoBarra>): String = when {
        !encendido -> "Apagado: suena el de Twitch, con silencios"
        audioCompleto(tramos) -> "Completo, sin silencios"
        else -> "Con los tramos que se grabaron"
    }

    /** La segunda parte del aviso «Tramo silenciado en Twitch»: qué se está oyendo. */
    fun detalleTramo(suenaServidor: Boolean, hayGrabacion: Boolean): String = when {
        suenaServidor -> "Suena desde tu servidor"
        hayGrabacion -> "Estás oyendo el audio de Twitch"
        else -> "No hay grabación de este directo"
    }

    /** Al abrir un vídeo por donde ibas, 4 s: «Sigues donde lo dejaste · 1:12:40». */
    fun avisoSeguir(posicionMs: Long): Aviso? =
        if (posicionMs < MINIMO_SEGUIR_MS) null else Aviso("Sigues donde lo dejaste", reloj(posicionMs / 1000), 4000)

    /** Debajo del vídeo de un directo (móvil): «3,1 mil personas viendo · 2:14:05» ([enDirectoS], cuánto lleva). */
    fun lineaDirecto(espectadores: Int, enDirectoS: Long?): String =
        "${cifra(espectadores)} personas viendo" + (enDirectoS?.let { " · " + reloj(it) } ?: "")
}

/** Aviso al caerse el servidor con un vídeo en marcha, o si no responde al abrirlo (tele y móvil). */
const val AVISO_SIN_SERVIDOR = "Sin conexión con tu servidor: suena el audio de Twitch"

/** Las fechas de Twitch («2026-11-22T20:00:00Z»), en hora universal. */
internal val formatoIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

/** Segundos desde la fecha de Twitch [iso] hasta [ahoraMs]; null si no hay fecha o no se entiende. */
fun segundosDesde(iso: String?, ahoraMs: Long = System.currentTimeMillis()): Long? {
    if (iso.isNullOrBlank()) return null
    val t = try {
        synchronized(formatoIso) { formatoIso.parse(iso.take(19)) }?.time
    } catch (e: Exception) {
        null
    } ?: return null
    return ((ahoraMs - t) / 1000).takeIf { it >= 0 }
}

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
