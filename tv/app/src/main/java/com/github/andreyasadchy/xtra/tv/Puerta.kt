package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import com.github.andreyasadchy.xtra.tv.AccesoServidor.Estado
import com.github.andreyasadchy.xtra.tv.AccesoServidor.TrasEntrar
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.tokenPrefs
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest

/**
 * Entrar en el servidor con la sesión de Twitch de la app (la de Xtra, `GQL_TOKEN2`) y guardar el permiso de este
 * aparato (`servidor/puerta.py`). Todo lo que se pide de `/audio/…` lleva ese permiso; si ya no vale (401), se vuelve a
 * entrar una vez. Lo que tiene lógica, en `AccesoServidor` (probado en el PC); lo mismo hace la extensión en `fondo.js`.
 *
 * Guarda en las preferencias [PREFERENCIAS] (`audiovod_puerta`): `puerta_origen` (el servidor del permiso), `puerta_permiso` y `puerta_alta`
 * (cuándo se dio), `puerta_id@<origen>` (para no duplicar el aparato al volver a entrar), `puerta_huella` (huella de la sesión con la que se entró: si cambia,
 * se entra otra vez; la sesión no se guarda), `puerta_estado`, `puerta_cuenta`, `puerta_detalle` (lo que enseñan los
 * Ajustes; sin secretos), `puerta_fallo` y `puerta_limite` (cuándo falló y cuándo dijo «demasiados intentos»).
 *
 * Bloquea: se llama fuera del hilo principal (en `Dispatchers.IO` o en los hilos de carga del reproductor).
 */
object Puerta {

    /** Lo que se enseña de la entrada en Ajustes. */
    data class Acceso(val estado: Estado, val cuenta: String, val detalle: String)

    /** El 403 de la puerta: lo que se cuenta en vez de «sin conexión». */
    class SinAcceso : IOException("Tu cuenta de Twitch no tiene acceso a tu servidor")

    private val cerrojo = Any()

    /**
     * Las preferencias del permiso de este aparato: aparte de las demás para que no vayan en la copia de seguridad de
     * Google ni al pasar los datos a otro móvil (`res/xml/backup_rules.xml` y `data_extraction_rules.xml`, R17; lo
     * vigila `CopiaSeguridadTest`).
     */
    const val PREFERENCIAS = "audiovod_puerta"

    @Volatile
    private var mudadas = false

    /** Aparte de [cerrojo], que se tiene durante la entrada (una petición): la mudanza no espera a la red. */
    private val cerrojoMudanza = Any()

    private fun prefs(context: Context): android.content.SharedPreferences {
        val p = context.applicationContext.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE)
        if (!mudadas) synchronized(cerrojoMudanza) {
            if (!mudadas) {
                mudar(context, p)
                mudadas = true
            }
        }
        return p
    }

    /**
     * Hasta la 0.5.0 el permiso iba en `audiovod_tv`, con los demás ajustes: al actualizar se pasa aquí una vez, con su
     * `id`. En una instalación nueva no: ese permiso viene de la copia de seguridad (o del paso de móvil) de otro aparato
     * hecha con la 0.5.0 o antes, y se tira; este aparato entra con el suyo.
     */
    private fun mudar(context: Context, p: android.content.SharedPreferences) {
        val viejas = context.applicationContext.getSharedPreferences("audiovod_tv", Context.MODE_PRIVATE)
        val claves = viejas.all.filterKeys { it.startsWith("puerta_") }
        if (claves.isEmpty()) return
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        val instalacionNueva = info != null && info.firstInstallTime == info.lastUpdateTime
        if (!instalacionNueva) p.edit {
            for ((k, v) in claves) when (v) {
                is String -> putString(k, v)
                is Long -> putLong(k, v)
                is Int -> putInt(k, v)
                is Boolean -> putBoolean(k, v)
                is Float -> putFloat(k, v)
            }
        }
        viejas.edit { claves.keys.forEach { remove(it) } }
    }

    private fun sesion(context: Context) = context.tokenPrefs().getString(C.GQL_TOKEN2, null).orEmpty()

    private fun huella(texto: String) =
        MessageDigest.getInstance("SHA-256").digest(texto.toByteArray()).joinToString("") { "%02x".format(it) }

    fun acceso(context: Context, origen: String): Acceso {
        val p = prefs(context)
        if (origen.isEmpty()) return Acceso(Estado.SIN_SERVIDOR, "", "")
        if (p.getString("puerta_origen", null) != origen) return Acceso(Estado.ERROR, "", "")
        val estado = Estado.entries.firstOrNull { it.name == p.getString("puerta_estado", null) } ?: Estado.ERROR
        return Acceso(estado, p.getString("puerta_cuenta", null).orEmpty(), p.getString("puerta_detalle", null).orEmpty())
    }

    /**
     * Lo de otro servidor no vale para este: al cambiar de dirección se empieza de cero, salvo el `id` del aparato, que se
     * guarda para cada servidor (así, volver a uno no lo duplica en su lista).
     */
    private fun deEste(context: Context, origen: String) {
        val p = prefs(context)
        if (p.getString("puerta_origen", null) == origen) return
        p.edit {
            putString("puerta_origen", origen)
            for (k in listOf("puerta_permiso", "puerta_alta", "puerta_huella", "puerta_estado", "puerta_cuenta", "puerta_detalle", "puerta_fallo", "puerta_limite")) remove(k)
        }
    }

    private fun claveId(origen: String) = "puerta_id@$origen"

    /**
     * El permiso para [origen], entrando si hace falta; "" si no se pudo (lo que pasó, en [acceso]). Si la sesión de
     * Twitch cambió desde que se entró (otra cuenta), se entra otra vez con la nueva; si se cerró, se olvida.
     */
    fun permiso(context: Context, origen: String): String {
        if (origen.isEmpty()) return ""
        synchronized(cerrojo) {
            deEste(context, origen)
            val p = prefs(context)
            val permiso = p.getString("puerta_permiso", null).orEmpty()
            val s = sesion(context)
            return when (AccesoServidor.alPedir(permiso, s, p.getString("puerta_huella", null), if (s.isEmpty()) "" else huella(s))) {
                AccesoServidor.AlPedir.USAR -> permiso
                AccesoServidor.AlPedir.ENTRAR -> entrar(context, origen, viejo = null, forzar = false)
                AccesoServidor.AlPedir.ENTRAR_YA -> entrar(context, origen, viejo = null, forzar = true)
                AccesoServidor.AlPedir.OLVIDAR -> {
                    p.edit {
                        remove("puerta_permiso"); remove("puerta_huella")
                        putString("puerta_estado", Estado.SIN_SESION.name); putString("puerta_cuenta", ""); putString("puerta_detalle", "")
                    }
                    ""
                }
            }
        }
    }

    /**
     * Entra con la sesión de Twitch. [viejo]: el permiso que acaba de fallar (si otro hilo ya trajo uno nuevo, se usa
     * ese). [forzar]: aunque haga poco que falló (a mano o con otra cuenta), salvo tras «demasiados intentos».
     */
    fun entrar(context: Context, origen: String, viejo: String?, forzar: Boolean): String = synchronized(cerrojo) {
        if (origen.isEmpty()) return ""
        deEste(context, origen)
        val p = prefs(context)
        var actual = p.getString("puerta_permiso", null).orEmpty()
        if (viejo != null && actual.isNotEmpty() && actual != viejo) return actual
        if (viejo != null && actual.isNotEmpty()) {
            // El servidor ya no lo acepta (401): no vale para nada más.
            p.edit { remove("puerta_permiso") }
            actual = ""
            // Si se acaba de dar, entrar otra vez no lo arregla (el servidor rechaza todo): cuenta como fallo, sin gastar
            // el límite de la puerta, que es el de toda la casa.
            if (!AccesoServidor.reentrarTras401(p.getLong("puerta_alta", 0), System.currentTimeMillis())) {
                p.edit {
                    putLong("puerta_fallo", System.currentTimeMillis())
                    putString("puerta_estado", Estado.ERROR.name); putString("puerta_detalle", "El servidor no acepta el permiso de este aparato")
                }
                return ""
            }
        }
        if (!AccesoServidor.puedeIntentar(p.getLong("puerta_fallo", 0), p.getLong("puerta_limite", 0), System.currentTimeMillis(), forzar)) return ""
        val s = sesion(context)
        val login = context.tokenPrefs().getString(C.USERNAME, null).orEmpty()
        if (s.isEmpty()) {
            // Sin sesión no se puede entrar; un permiso que aún vale se sigue usando.
            if (actual.isEmpty()) {
                p.edit { putString("puerta_estado", Estado.SIN_SESION.name); putString("puerta_cuenta", ""); putString("puerta_detalle", "") }
            }
            return actual
        }
        val aparato = JSONObject()
            .put("tipo", if (TemaMovil.esTele(context)) "tele" else "movil")
            .put("nombre", nombreAparato(context))
        p.getString(claveId(origen), null)?.let { aparato.put("id", it) }
        val cuerpo = JSONObject().put("twitch", s).put("aparato", aparato).toString()
        val marca = huella(s)
        // Un fallo pasajero no tira el permiso que hubiera: puede seguir valiendo. Solo un «no» a esta sesión lo olvida.
        fun pasajero(detalle: String, limite: Boolean): String {
            p.edit {
                putLong("puerta_fallo", System.currentTimeMillis())
                if (limite) putLong("puerta_limite", System.currentTimeMillis())
                if (actual.isEmpty()) {
                    putString("puerta_estado", Estado.ERROR.name); putString("puerta_cuenta", login); putString("puerta_detalle", detalle)
                }
            }
            return actual
        }
        if (!AccesoServidor.puedeMandarSesion(origen)) return pasajero("La dirección del servidor tiene que empezar por https://", false)
        val r = try {
            HTTP.newCall(
                Request.Builder().url("$origen/entrar").post(cuerpo.toRequestBody("application/json".toMediaType())).build(),
            ).execute()
        } catch (e: IOException) {
            return pasajero("No se pudo conectar con el servidor", false)
        }
        r.use {
            if (it.code == 200) {
                val d = try {
                    JSONObject(it.body.string())
                } catch (e: Exception) {
                    return pasajero("El servidor respondió algo raro", false)
                }
                val nuevo = d.optString("permiso")
                if (nuevo.isEmpty()) return pasajero("El servidor respondió algo raro", false)
                p.edit {
                    putString("puerta_permiso", nuevo)
                    putString(claveId(origen), d.optString("id"))
                    putLong("puerta_alta", System.currentTimeMillis())
                    putString("puerta_huella", marca)
                    putString("puerta_estado", Estado.DENTRO.name)
                    putString("puerta_cuenta", d.optString("cuenta").ifBlank { login })
                    putString("puerta_detalle", "")
                    remove("puerta_fallo"); remove("puerta_limite")
                }
                return nuevo
            }
            return when (val t = AccesoServidor.trasEntrar(it.code)) {
                is TrasEntrar.Rechazo -> {
                    p.edit {
                        remove("puerta_permiso")
                        putString("puerta_huella", marca)
                        putLong("puerta_fallo", System.currentTimeMillis())
                        putString("puerta_estado", t.estado.name); putString("puerta_cuenta", login); putString("puerta_detalle", "")
                    }
                    ""
                }
                is TrasEntrar.Pasajero -> pasajero(t.detalle, t.limite)
            }
        }
    }

    /** El nombre que sale en la lista de aparatos: «Móvil · Pixel 8» o, en la tele, su modelo («Chromecast»). */
    private fun nombreAparato(context: Context): String {
        val modelo = Build.MODEL.orEmpty().trim()
        return if (TemaMovil.esTele(context)) modelo.ifBlank { "Tele" } else "Móvil · ${modelo.ifBlank { "Android" }}"
    }

    /**
     * Pide [url] (de `/audio/…`, `/aparatos`…) con el permiso; si ya no vale (401), entra otra vez (una sola) y repite.
     * Sin permiso, lanza [SinAcceso] si la cuenta no tiene acceso o una IOException con el motivo.
     */
    fun pedir(context: Context, origen: String, url: String, metodo: String = "GET"): Response {
        var permiso = permiso(context, origen)
        for (intento in 0..1) {
            if (permiso.isEmpty()) break
            val r = HTTP.newCall(
                Request.Builder().url(url).header("Authorization", "Bearer $permiso").method(metodo, null).build(),
            ).execute()
            if (r.code != 401 || intento == 1) return r
            r.close()
            permiso = entrar(context, origen, viejo = permiso, forzar = false)
        }
        val a = acceso(context, origen)
        throw if (a.estado == Estado.SIN_ACCESO) SinAcceso() else IOException(a.detalle.ifBlank { "No se pudo entrar en el servidor" })
    }

    /** Para el reproductor: el permiso que se pone a cada trozo y cómo renovarlo tras un 401. */
    fun llave(context: Context, origen: String) = object : FuenteAvod.Llave {
        override fun permiso() = permiso(context, origen)
        override fun renovar(viejo: String) = entrar(context, origen, viejo, forzar = false)
    }

    // El cliente de toda la app, sin el registro detallado de Xtra (dejaría el permiso y la sesión en el registro).
    private val HTTP get() = Repositorio.HTTP
}
