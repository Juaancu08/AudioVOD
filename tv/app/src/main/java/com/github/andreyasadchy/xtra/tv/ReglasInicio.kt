package com.github.andreyasadchy.xtra.tv

/**
 * Lo que enseña el Inicio, el mismo en la tele (`Pantallas.kt`, lámina `TeleInicio`) y en el móvil (`InicioMovil.kt`,
 * lámina `MovilInicio`): qué vídeo va en la portada, qué se dice de lo recuperado, cuándo se avisa de que el servidor
 * no responde, cuándo sale la fila de grabaciones y qué aviso va en lugar de la portada. Sin Android: lo prueba
 * `ReglasInicioTest`. Los datos, en `DatosInicio`.
 */
object ReglasInicio {

    /** El vídeo de la portada, por dónde ibas ([posicion], en ms) y su grabación si la tiene ([elemento]). */
    class Portada(val video: Video, val posicion: Long, val seguir: Boolean, val elemento: Elemento?) {
        /** «SEGUIR VIENDO» si es lo último que viste; si no, la última grabación. */
        val etiqueta get() = if (seguir) "SEGUIR VIENDO" else "ÚLTIMA GRABACIÓN"

        /** Con posición, «Continuar» y «Desde el principio»; sin ella, «Reproducir». */
        val continuar get() = posicion > 0

        /** «1:12:40 de 3:38:07»; sin posición, la duración. */
        val tiempo: String
            get() = if (continuar && video.duracion > 0) "${reloj(posicion / 1000)} de ${reloj(video.duracion.toLong())}"
            else reloj(video.duracion.toLong())

        /** Lo visto, de 0 a 1; null sin posición. */
        val progreso: Float? get() = if (continuar && video.duracion > 0) posicion / 1000f / video.duracion else null
    }

    /** Lo último que viste (en este aparato o en tu cuenta de Twitch) y, si no, la última grabación con su vídeo. */
    fun portada(recientes: List<Reciente>, elementos: List<Elemento>): Portada? {
        val reciente = recientes.firstOrNull()
        val video = reciente?.video ?: elementos.firstOrNull { it.video != null }?.video ?: return null
        return Portada(video, reciente?.posicion ?: 0L, reciente != null, elementos.firstOrNull { it.grabacion.vodId == video.id })
    }

    /** Lo recuperado de la portada: la insignia «Audio completo» ([completo]) y su línea. */
    class Recuperado(val completo: Boolean, val linea: String?)

    /**
     * Contado como en el reproductor (`CaraReproductor`): solo lo que la grabación cubre de verdad. Null mientras no se
     * saben los tramos o los huecos, sin grabación o sin servidor (la portada sigue, sin insignia ni tramos).
     */
    fun recuperado(e: Elemento?, servidorOk: Boolean?): Recuperado? {
        if (e == null || servidorOk == false) return null
        val tramos = e.tramos ?: return null
        val huecos = e.huecos ?: return null
        val barra = CaraReproductor.tramos(tramos, hayGrabacion = true, huecos = huecos.lista)
        return Recuperado(CaraReproductor.audioCompleto(barra), CaraReproductor.resumenPortada(barra))
    }

    /**
     * «Sin conexión» (móvil) solo si falla el servidor que se usa: apagado en Ajustes o sin dirección no es un fallo, y
     * sin sesión de Twitch no se puede entrar en él (lo dice el aviso de entrar, como en la lámina).
     */
    fun sinConexion(sesion: Boolean, servidorEnUso: Boolean, servidorOk: Boolean?) = sesion && servidorEnUso && servidorOk == false

    /**
     * La fila «Con audio completo»: con grabaciones, o mientras se piden por primera vez; nunca con el servidor fallando
     * (pregunta 12e: sin servidor no sale), aunque se hubieran cargado antes.
     */
    fun filaGrabaciones(servidorEnUso: Boolean, elementos: List<Elemento>, cargando: Boolean, servidorOk: Boolean?) =
        servidorEnUso && servidorOk != false && (elementos.isNotEmpty() || cargando)

    /** Lo visto de un vídeo de [duracionS] segundos, de 0 a 1, para la barra de su tarjeta; null si no se ha visto. */
    fun progreso(posicionMs: Long?, duracionS: Int): Float? =
        posicionMs?.takeIf { it > 0 && duracionS > 0 }?.let { it / 1000f / duracionS }

    enum class Aviso { ENTRAR, VACIO, CARGANDO, SIN_SERVIDOR, FALLO }

    /**
     * Lo que va en lugar de la portada, en la tele y en el móvil: sin sesión de Twitch, en el móvil, «Entra con tu cuenta
     * de Twitch» (la tele entra desde Ajustes); sin nada que enseñar y con el servidor respondiendo, «Todavía no hay
     * grabaciones»; mientras se pide, la espera. La tele, que no tiene «Sin conexión» encima de las filas, dice ahí
     * también que no hay servidor ([Aviso.SIN_SERVIDOR]) o que no responde ([Aviso.FALLO], con «Reintentar»).
     */
    fun aviso(
        sesion: Boolean, hayPortada: Boolean, servidorEnUso: Boolean, servidorOk: Boolean?, cargando: Boolean,
        tele: Boolean = false,
    ): Aviso? = when {
        !sesion && !tele -> Aviso.ENTRAR
        hayPortada -> null
        !servidorEnUso -> if (tele) Aviso.SIN_SERVIDOR else null
        cargando && (servidorOk != false || tele) -> Aviso.CARGANDO
        servidorOk == false -> if (tele) Aviso.FALLO else null
        servidorOk == true -> Aviso.VACIO
        else -> null
    }

    enum class Tono { BIEN, MAL, NEUTRO }

    data class Indicador(val texto: String, val tono: Tono)

    /** El indicador del servidor de la cabecera de la tele (`TeleCabecera`), con lo mismo que la fila de Ajustes. */
    fun indicador(servidorEnUso: Boolean, servidorOk: Boolean?, resumen: AccesoServidor.Resumen?): Indicador = when {
        !servidorEnUso -> Indicador("Sin servidor", Tono.MAL)
        resumen?.bien == false -> Indicador(resumen.linea, Tono.MAL)
        servidorOk == true -> Indicador("Servidor conectado", Tono.BIEN)
        servidorOk == false -> Indicador("Servidor sin conexión", Tono.MAL)
        else -> Indicador("Conectando…", Tono.NEUTRO)
    }

    /** Qué falta pedir a Twitch de una grabación al recargar el Inicio (R23). */
    class Pedir(val video: Boolean, val tramos: Boolean)

    /** Pasado este tiempo desde el directo, Twitch ya no silencia tramos nuevos: los guardados valen para siempre. */
    const val TRAMOS_FIRMES_MS = 48 * 3_600_000L

    /** Antes de eso, los tramos guardados se vuelven a mirar como mucho cada media hora. */
    const val TRAMOS_REVISAR_MS = 30 * 60_000L

    /**
     * Solo lo que falta: el vídeo, si no se tiene; los tramos, si no están guardados o si el VOD es reciente y hace rato
     * que se miraron ([tramosGuardados], cuándo se guardaron, en ms). Una grabación en directo, todo otra vez (el vídeo
     * crece). Antes se pedía todo en cada recarga entera: unas 4 consultas por grabación, cientos al abrir. Si falló hace
     * menos de media hora ([falloEn]: un VOD que Twitch ya borró, o Twitch que no contesta), no se vuelve a pedir aún
     * (salvo con «Reintentar», que olvida los fallos).
     */
    fun quePedir(
        g: Grabacion, hayVideo: Boolean, tramosGuardados: Long?, ahoraMs: Long, falloEn: Long? = null,
        antesEnDirecto: Boolean = false,
    ): Pedir {
        if (g.vodId == null) return Pedir(video = false, tramos = false)
        if (falloEn != null && ahoraMs >= falloEn && ahoraMs - falloEn < TRAMOS_REVISAR_MS) return Pedir(video = false, tramos = false)
        // En directo, o recién terminada ([antesEnDirecto]): la duración y los tramos de lo que se tenía ya no valen.
        if (g.enDirecto || antesEnDirecto) return Pedir(video = true, tramos = true)
        val tramos = when {
            tramosGuardados == null -> true
            tramosGuardados >= (g.inicio * 1000).toLong() + TRAMOS_FIRMES_MS -> false
            else -> ahoraMs - tramosGuardados >= TRAMOS_REVISAR_MS
        }
        return Pedir(video = !hayVideo, tramos = tramos)
    }

    /**
     * Siguiendo, en la tele: los canales con grabaciones primero (aunque no haya sesión, con lo que se sepa de ellos) y
     * luego los demás que sigues, en el orden de Twitch.
     */
    fun canalesSiguiendo(elementos: List<Elemento>, seguidos: List<Canal>): List<Canal> {
        val grabados = elementos.map { it.grabacion.canal }.distinctBy { it.lowercase() }.map { login ->
            val v = elementos.firstOrNull { it.grabacion.canal.equals(login, true) && it.video != null }?.video
            seguidos.firstOrNull { it.login.equals(login, true) } ?: Canal(login, v?.canalNombre ?: login, v?.canalLogo, null)
        }
        return grabados + seguidos.filter { s -> grabados.none { it.login.equals(s.login, true) } }
    }

    /** El canal de «Próximo directo»: el de la última grabación. */
    fun canalProximo(elementos: List<Elemento>): String =
        elementos.firstOrNull()?.let { it.video?.canalNombre ?: it.grabacion.canal } ?: "el canal"
}
