package com.github.andreyasadchy.xtra.tv

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import com.github.andreyasadchy.xtra.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Una versión publicada en GitHub. */
data class Version(val numero: String, val urlApk: String, val tamano: Long, val notas: String)

/**
 * Busca versiones nuevas en las «releases» del repositorio público de Reswitch y las instala. Android solo instala
 * encima un APK con la misma firma (la de Reswitch, `docs/HERRAMIENTAS.md`).
 * La comprobación no necesita cuenta: el repositorio es público.
 */
object Actualizador {

    const val REPOSITORIO = "Mvrex/Reswitch"
    private const val ULTIMA = "https://api.github.com/repos/$REPOSITORIO/releases/latest"
    private const val ULTIMA_WEB = "https://github.com/$REPOSITORIO/releases/latest"

    /**
     * El APK de la app en cada release (lo pone `.github/workflows/publicar.yml`; el check vigila que coincidan). Solo
     * se toma este: el `AudioVOD-tv.apk` de las releases viejas es la app de antes, con otro paquete y otra firma.
     */
    const val ARCHIVO_APK = "Reswitch.apk"

    /** Versión de esta app, la misma para la app y la extensión (archivo VERSION del repositorio). */
    val actual: String get() = BuildConfig.AUDIOVOD_VERSION

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /** Para leer adónde lleva `releases/latest` sin seguirla. */
    private val sinRedirigir = http.newBuilder().followRedirects(false).followSslRedirects(false).build()

    /** «1.10.2» > «1.9.9». Lo que no sea número cuenta como 0. */
    fun esMasNueva(candidata: String, actual: String): Boolean {
        val a = candidata.removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }
        val b = actual.removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Lo que sale de mirar la última versión publicada. */
    sealed interface Busqueda {
        /** Se pudo mirar: la última versión con el APK de Reswitch (null si no hay ninguna publicada). */
        data class Hecha(val ultima: Version?) : Busqueda

        /** No se pudo mirar, con el motivo dicho para el usuario. */
        data class Fallida(val motivo: String) : Busqueda
    }

    const val MOTIVO_CUPO = "GitHub no deja mirar ahora: prueba en un rato"
    const val MOTIVO_CONEXION = "No se pudo llegar a GitHub: mira la conexión"

    /**
     * Mira la última versión publicada. Primero con la consulta de GitHub ([api]), que da el tamaño y las notas; si falla
     * (el cupo de 60 consultas por hora sin sesión es de toda la conexión de casa y se gasta), con la página
     * `releases/latest` ([web]), que no tiene ese cupo y lleva a `/releases/tag/vX.Y.Z`: el APK tiene siempre el mismo
     * nombre ([ARCHIVO_APK]), así que su dirección sale del número.
     */
    suspend fun buscar(api: String = ULTIMA, web: String = ULTIMA_WEB): Busqueda = withContext(Dispatchers.IO) {
        val codigoApi = try {
            val peticion = Request.Builder().url(api).header("Accept", "application/vnd.github+json").build()
            http.newCall(peticion).execute().use { r ->
                if (r.isSuccessful) return@withContext Busqueda.Hecha(version(JSONObject(r.body.string())))
                r.code
            }
        } catch (e: Exception) {
            Log.w("AudioVOD", "no se pudo consultar la última versión en GitHub", e)
            null
        }
        Log.w("AudioVOD", "la consulta de GitHub ha fallado (${codigoApi ?: "sin respuesta"}): se mira la página de la última versión")
        try {
            sinRedirigir.newCall(Request.Builder().url(web).head().build()).execute().use { r ->
                when {
                    r.isRedirect -> Busqueda.Hecha(numeroDeEnlace(r.header("Location").orEmpty())?.let { versionSinConsulta(web, it) })
                    else -> {
                        Log.w("AudioVOD", "la página de la última versión ha respondido ${r.code}")
                        Busqueda.Fallida(MOTIVO_CUPO)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("AudioVOD", "no se pudo mirar la página de la última versión", e)
            Busqueda.Fallida(if (codigoApi == null) MOTIVO_CONEXION else MOTIVO_CUPO)
        }
    }

    /** «…/releases/tag/v0.4.1» → «0.4.1»; cualquier otra dirección (sin versiones, la lista de releases), null. */
    fun numeroDeEnlace(enlace: String): String? =
        Regex("""/releases/tag/v(\d+(?:\.\d+)*)/?$""").find(enlace)?.groupValues?.get(1)

    /**
     * La versión tal como se sabe sin la consulta: el número y la dirección fija de su APK, junto a [web]
     * (`…/releases/latest` → `…/releases/download/vX.Y.Z/Reswitch.apk`). Solo si la release lleva el APK: si no, null
     * (como `version()` con la consulta).
     */
    private fun versionSinConsulta(web: String, numero: String): Version? {
        val apk = web.removeSuffix("/latest") + "/download/v$numero/$ARCHIVO_APK"
        val existe = sinRedirigir.newCall(Request.Builder().url(apk).head().build()).execute().use { it.isSuccessful || it.isRedirect }
        if (!existe) Log.w("AudioVOD", "la $numero no lleva $ARCHIVO_APK")
        return if (existe) Version(numero = numero, urlApk = apk, tamano = 0, notas = "") else null
    }

    /** La versión que trae una release de GitHub, si lleva el APK de Reswitch ([ARCHIVO_APK]). */
    fun version(release: JSONObject): Version? {
        val activos = release.optJSONArray("assets") ?: return null
        val apk = (0 until activos.length()).map { activos.getJSONObject(it) }
            .firstOrNull { it.optString("name") == ARCHIVO_APK } ?: return null
        return Version(
            numero = release.optString("tag_name").removePrefix("v"),
            urlApk = apk.optString("browser_download_url"),
            tamano = apk.optLong("size"),
            notas = release.optString("body"),
        )
    }

    /** Android deja a AudioVOD instalar apps. Si no, la instalación se corta al pedir el permiso a mitad. */
    fun puedeInstalar(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /**
     * Abre el ajuste de Android que deja a AudioVOD instalar apps. Algunas teles no tienen esa pantalla: se prueba la
     * general y, si tampoco, devuelve false.
     */
    fun pedirPermiso(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val intentos = listOf(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")),
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
        )
        for (intent in intentos) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (e: ActivityNotFoundException) {
                Log.w("AudioVOD", "esta tele no tiene el ajuste ${intent.action}")
            }
        }
        return false
    }

    /**
     * Descarga el APK y lo entrega al instalador del sistema. Android puede pedir confirmación al usuario.
     * Antes hace falta [puedeInstalar].
     */
    suspend fun instalar(context: Context, v: Version, progreso: (Float) -> Unit) {
        confirmar(context, preparar(context, v, progreso))
    }

    /** Las sesiones del instalador que se están descargando ahora: `ActualizacionSola` no las quita al limpiar. */
    val enCurso: MutableSet<Int> = java.util.Collections.synchronizedSet(mutableSetOf())

    /**
     * Descarga el APK en una sesión del instalador de Android sin instalarlo todavía; devuelve su número, para
     * [confirmar]. Si la descarga falla o se cancela, la sesión se abandona.
     */
    suspend fun preparar(context: Context, v: Version, progreso: (Float) -> Unit): Int = withContext(Dispatchers.IO) {
        val instalador = context.packageManager.packageInstaller
        val parametros = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            // Sin preguntar solo si además la app tiene UPDATE_PACKAGES_WITHOUT_USER_ACTION (en el manifiesto) y se
            // actualiza a sí misma (`ActualizacionSola.sinPreguntar`).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            setAppPackageName(context.packageName)
        }
        val id = instalador.createSession(parametros)
        enCurso += id
        try {
            instalador.openSession(id).use { sesion ->
                http.newCall(Request.Builder().url(v.urlApk).build()).execute().use { r ->
                    if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                    val total = r.body.contentLength().takeIf { it > 0 } ?: v.tamano
                    sesion.openWrite("Reswitch.apk", 0, total.takeIf { it > 0 } ?: -1).use { salida ->
                        r.body.byteStream().use { entrada ->
                            val buf = ByteArray(64 * 1024)
                            var leido = 0L
                            while (true) {
                                ensureActive()
                                val n = entrada.read(buf)
                                if (n < 0) break
                                salida.write(buf, 0, n)
                                leido += n
                                if (total > 0) progreso((leido.toFloat() / total).coerceIn(0f, 1f))
                            }
                            sesion.fsync(salida)
                        }
                    }
                }
            }
            id
        } catch (e: Throwable) {
            runCatching { instalador.abandonSession(id) }
            throw e
        } finally {
            enCurso -= id
        }
    }

    /** Instala lo descargado con [preparar]. Al acabar, Android cierra la app. */
    fun confirmar(context: Context, id: Int) {
        val aviso = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReceptorInstalacion::class.java),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        context.packageManager.packageInstaller.openSession(id).use { it.commit(aviso.intentSender) }
    }
}

/**
 * Recibe el resultado de la instalación: si Android necesita que el usuario confirme, le enseña la pantalla (o, con la
 * app en segundo plano, al volver a ella).
 * Al acabar bien no se puede volver a abrir la app: Android no deja abrir pantallas desde segundo plano.
 */
class ReceptorInstalacion : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (ActualizacionSola.trasInstalar(intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE))) {
            TrasInstalar.PREGUNTAR -> {
                @Suppress("DEPRECATION")
                val confirmar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                Log.i("AudioVOD", "Android pide confirmar la instalación")
                val pregunta = confirmar?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return
                // Desde segundo plano Android no deja abrirla: se enseña al volver a la app.
                if (ActualizacionSola.enPrimerPlano) context.startActivity(pregunta)
                else ActualizacionSola.confirmacionPendiente = pregunta
            }
            TrasInstalar.ACABADA -> {}
            TrasInstalar.FALLIDA -> {
                val motivo = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.w("AudioVOD", "instalación fallida: $motivo")
                ActualizacionSola.alFallar()
                if (ActualizacionSola.enPrimerPlano) {
                    Toast.makeText(context, "No se ha podido instalar la actualización", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
