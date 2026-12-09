package com.github.andreyasadchy.xtra.tv

import org.json.JSONObject
import java.net.URI
import kotlin.math.roundToLong

/**
 * Lo que tiene lógica al entrar en el servidor con la sesión de Twitch (la puerta, `servidor/puerta.py`), sin Android:
 * lo prueba `AccesoServidorTest` en el PC. Es lo mismo que hace la extensión (`extension/servidor.js` y `fondo.js`).
 * Lo que guarda y pide, en `Puerta.kt`.
 */
object AccesoServidor {

    /**
     * Tras no poder entrar, no se vuelve a intentar hasta pasado este rato: cada intento cuenta en el límite de la
     * puerta, que es por dirección IP (la de casa, para todos los aparatos). A mano (Ajustes) sí, salvo tras un
     * «demasiados intentos».
     */
    const val ESPERA_TRAS_FALLO_MS = 10 * 60_000L

    /** Cómo ha ido la última entrada: lo que enseñan los Ajustes. */
    enum class Estado { DENTRO, SIN_SERVIDOR, SIN_SESION, SIN_ACCESO, ERROR }

    enum class Tipo { MOVIL, TELE, PC, OTRO }

    /** La dirección guardada, como origen (`https://dominio[:puerto]`): la clave vieja que llevaba detrás ya no se usa. */
    fun origen(direccion: String): String = try {
        val u = URI(direccion.trim())
        if ((u.scheme == "https" || u.scheme == "http") && !u.host.isNullOrBlank()) {
            "${u.scheme}://${u.host}${if (u.port > 0) ":${u.port}" else ""}"
        } else ""
    } catch (e: Exception) {
        ""
    }

    /**
     * La dirección del servidor que se usa: la que trae la app al compilarse ([dentro], del secreto de GitHub) salvo que
     * se haya puesto otra a mano con el enlace escondido de pruebas ([aMano], `GuardarServidorActivity`). Solo el origen.
     */
    fun direccionEnUso(aMano: String?, dentro: String): String = origen(aMano.orEmpty()).ifEmpty { origen(dentro) }

    /** Donde están las grabaciones (`/audio/…`, solo con permiso); vacía si no hay dirección. */
    fun baseAudio(direccion: String): String = origen(direccion).let { if (it.isEmpty()) "" else "$it/audio" }

    sealed class TrasEntrar {
        /** El servidor dice que no a esta sesión: se olvida el permiso que hubiera. */
        data class Rechazo(val estado: Estado) : TrasEntrar()

        /** Un fallo que puede pasar (sin red, el servidor o Twitch caídos): el permiso que hubiera puede seguir valiendo. */
        data class Pasajero(val detalle: String, val limite: Boolean) : TrasEntrar()
    }

    /** Lo que significa una respuesta de `POST /entrar` que no es 200. */
    fun trasEntrar(codigo: Int): TrasEntrar = when (codigo) {
        401 -> TrasEntrar.Rechazo(Estado.SIN_SESION)
        403 -> TrasEntrar.Rechazo(Estado.SIN_ACCESO)
        404 -> TrasEntrar.Pasajero("Tu servidor aún no deja entrar con Twitch", limite = false)
        429 -> TrasEntrar.Pasajero("Demasiados intentos: espera unos minutos", limite = true)
        else -> TrasEntrar.Pasajero("El servidor respondió $codigo", limite = false)
    }

    /** Si se puede intentar entrar ahora. [fallo] y [limite]: cuándo falló la última vez y cuándo dijo «demasiados». */
    fun puedeIntentar(fallo: Long, limite: Long, ahora: Long, forzar: Boolean): Boolean {
        if (limite > 0 && ahora - limite < ESPERA_TRAS_FALLO_MS) return false
        return forzar || fallo <= 0 || ahora - fallo >= ESPERA_TRAS_FALLO_MS
    }

    /** Qué hacer al pedir el permiso guardado (`Puerta.permiso`). */
    enum class AlPedir { USAR, ENTRAR, ENTRAR_YA, OLVIDAR }

    /**
     * [huellaGuardada]: la de la sesión con la que se entró (null si nunca); [huellaSesion]: la de la sesión de ahora.
     * Sin sesión tras haber entrado, se cerró la de Twitch: el permiso se olvida (si no, el aparato seguiría entrando sin
     * cuenta). Con otra cuenta, se entra ya con la nueva.
     */
    fun alPedir(permiso: String, sesion: String, huellaGuardada: String?, huellaSesion: String): AlPedir = when {
        sesion.isEmpty() && huellaGuardada != null -> AlPedir.OLVIDAR
        sesion.isNotEmpty() && huellaGuardada != null && huellaGuardada != huellaSesion -> AlPedir.ENTRAR_YA
        permiso.isNotEmpty() -> AlPedir.USAR
        else -> AlPedir.ENTRAR
    }

    /** Un 401 con un permiso dado hace menos de esto no se arregla entrando otra vez (el servidor rechaza todo): es un fallo. */
    const val PERMISO_RECIENTE_MS = 60_000L

    fun reentrarTras401(alta: Long, ahora: Long) = ahora - alta >= PERMISO_RECIENTE_MS

    /** La sesión de Twitch solo se manda cifrada (https), salvo a la puerta de pruebas del PC (`tools/puerta_local.py`). */
    fun puedeMandarSesion(origen: String): Boolean = try {
        val u = URI(origen)
        u.scheme == "https" || (u.scheme == "http" && u.host in listOf("10.0.2.2", "127.0.0.1", "localhost"))
    } catch (e: Exception) {
        false
    }

    /** Tras no poder pedir nada: si la última entrada fue buena, el fallo es de conexión. */
    fun trasFallo(ultimo: Estado): Estado = if (ultimo == Estado.DENTRO) Estado.ERROR else ultimo

    /** Lo que se dice sin dirección y con el servidor apagado (tele y móvil). */
    const val SIN_CONFIGURAR = "Esta copia de Reswitch no trae la dirección del servidor: los vídeos suenan con el audio de Twitch."
    val APAGADO = Resumen(false, "Apagado", "«Audio de mi servidor» está apagado: suena el audio de Twitch.", "Apagado · suena el audio de Twitch")

    // ---------- Los aparatos ----------

    data class Aparato(val id: String, val cuenta: String, val tipo: Tipo, val nombre: String, val uso: Long, val este: Boolean)

    /** La respuesta de `GET /aparatos`. */
    fun leerAparatos(texto: String): List<Aparato> {
        val a = JSONObject(texto).optJSONArray("aparatos") ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            Aparato(
                id = it.getString("id"),
                cuenta = it.optString("cuenta"),
                tipo = when (it.optString("tipo")) {
                    "movil" -> Tipo.MOVIL
                    "tele" -> Tipo.TELE
                    "pc" -> Tipo.PC
                    else -> Tipo.OTRO
                },
                nombre = it.optString("nombre").ifBlank { "Sin nombre" },
                uso = it.optLong("uso"),
                este = it.optBoolean("este"),
            )
        }
    }

    /** Los aparatos por cuenta: los de [miCuenta] (o, sin saberla, la de este aparato) primero; dentro, como vienen. */
    fun porCuenta(aparatos: List<Aparato>, miCuenta: String): List<Pair<String, List<Aparato>>> {
        val mia = miCuenta.ifBlank { aparatos.firstOrNull { it.este }?.cuenta.orEmpty() }
        return aparatos.groupBy { it.cuenta }.toList().sortedBy { if (it.first.equals(mia, ignoreCase = true)) 0 else 1 }
    }

    /** Cuándo se usó por última vez, en palabras. Los dos en segundos. */
    fun hace(cuando: Long, ahora: Long): String {
        val s = ahora - cuando
        return when {
            s < 120 -> "Ahora"
            s < 3600 -> "Hace ${s / 60} minutos"
            s < 2 * 3600 -> "Hace 1 hora"
            s < 24 * 3600 -> "Hace ${s / 3600} horas"
            s < 48 * 3600 -> "Ayer"
            else -> "Hace ${s / 86400} días"
        }
    }

    // ---------- Lo que se cuenta del servidor ----------

    /** [linea]: lo mismo en una línea corta, para una fila de Ajustes. */
    data class Resumen(val bien: Boolean, val titulo: String, val detalle: String, val linea: String)

    private fun grabaciones(n: Int) = "$n ${if (n == 1) "grabación" else "grabaciones"}"

    /**
     * Lo que se dice del servidor según la última entrada ([estado], con su [detalle] si falló), `estado.json` (null si
     * el grabador es de antes o no se pudo leer) y cuántas grabaciones hay. [ahora], en segundos.
     */
    fun resumen(estado: Estado, detalle: String, estadoJson: JSONObject?, grabaciones: Int, ahora: Long): Resumen = when (estado) {
        Estado.SIN_SERVIDOR -> Resumen(false, "Sin servidor", SIN_CONFIGURAR, "Sin configurar")
        Estado.SIN_ACCESO -> Resumen(
            false, "Tu cuenta no tiene acceso",
            "Este servidor solo deja entrar a dos cuentas de Twitch. Suena el audio de Twitch.", "Tu cuenta no tiene acceso",
        )
        Estado.SIN_SESION -> Resumen(
            false, "Falta entrar con Twitch",
            "Inicia sesión con tu cuenta de Twitch en Ajustes → Cuenta. Mientras, suena el audio de Twitch.", "Falta entrar con Twitch",
        )
        Estado.ERROR -> Resumen(
            false, "Sin conexión con el servidor",
            (detalle.ifBlank { "No responde" }).trimEnd('.') + ". Mientras, suena el audio de Twitch.", "Sin conexión",
        )
        Estado.DENTRO -> dentro(estadoJson, grabaciones, ahora)
    }

    private fun dentro(e: JSONObject?, n: Int, ahora: Long): Resumen {
        if (e == null) return Resumen(true, "Funcionando", grabaciones(n), "Funcionando · ${grabaciones(n)}")
        val quieto = ahora - e.optLong("latido")
        if (quieto > 300) {
            return Resumen(
                false, "El grabador está parado",
                "Desde hace ${(quieto / 60.0).roundToLong()} minutos: no se graba nada nuevo. Lo grabado sigue sonando.",
                "El grabador está parado",
            )
        }
        val canales = e.optJSONObject("canales")
        val vivos = canales?.keys()?.asSequence()?.filter { canales.optJSONObject(it)?.optBoolean("grabando") == true }?.toList().orEmpty()
        val que = if (vivos.isNotEmpty()) "Grabando ${vivos.joinToString(", ")} ahora" else "Esperando a que empiece un directo"
        return Resumen(true, "Funcionando", "$que · ${grabaciones(n)}", "Funcionando · ${grabaciones(n)}")
    }

    /** La fila «Tu cuenta»: con qué cuenta se entró y si el servidor la deja entrar. */
    fun cuenta(estado: Estado, cuenta: String): Pair<String, String> = when (estado) {
        Estado.DENTRO -> "Entraste con Twitch" to "${cuenta.ifBlank { "Tu cuenta" }} · el servidor te deja entrar"
        Estado.SIN_ACCESO -> (if (cuenta.isBlank()) "Sesión iniciada" else "Sesión iniciada como $cuenta") to
            "Para usar tu servidor, entra en Ajustes → Cuenta con la tuya"
        Estado.SIN_SESION -> "Sin sesión de Twitch" to "Entra en Ajustes → Cuenta con tu cuenta de Twitch"
        Estado.ERROR, Estado.SIN_SERVIDOR -> "Cuenta de Twitch" to cuenta.ifBlank { "Sin comprobar todavía" }
    }

    /** El espacio libre y cuánto directo cabe (el audio de Twitch va a unos 160 kbit/s: 72 MB por hora); null sin dato. */
    fun espacio(e: JSONObject): String? {
        if (!e.has("gb_libres")) return null
        val gb = e.optDouble("gb_libres")
        val horas = ((gb * 1e9 / 72e6) / 10).roundToLong() * 10
        return "${gb.toLong()} GB · unas $horas horas de directo"
    }

    /** Cuánto lleva encendido el grabador y su versión; null sin dato. [ahora], en segundos. */
    fun encendido(e: JSONObject, ahora: Long): String? {
        val arranque = e.optLong("arranque")
        if (arranque <= 0) return null
        val desde = hace(arranque, ahora).let { if (it == "Ahora") "Desde hace un momento" else "Desde " + it.replaceFirstChar { c -> c.lowercase() } }
        val version = e.optString("version")
        return if (version.isBlank()) desde else "$desde · grabador $version"
    }
}
