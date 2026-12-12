package com.github.andreyasadchy.xtra.tv

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.prefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Que una versión nueva llegue sola, en la tele, el Chromecast y el móvil: la única forma de buscar versión sin que
 * nadie lo pida (a mano, `VersionNueva`).
 *
 * Mientras la app está abierta mira cada [CADA_MS] (con «Actualizar sola» encendido). Si hay una más nueva y Android
 * deja instalarla sin preguntar ([sinPreguntar]), la descarga ya y la instala **al salir de la app**, y nunca con un
 * vídeo abierto (el reproductor de la tele en pantalla, o el del móvil, también sonando en segundo plano): entonces
 * espera. Si no deja (Android 11 o menos, o sin el permiso de instalar), avisa ([nueva]: la cabecera de la tele; en el
 * móvil, un aviso una vez por versión) para instalarla desde Ajustes.
 *
 * Antes (hasta la 0.4.0) la tele solo miraba al arrancar la app y se quedaba en el aviso «Versión X en Ajustes», que
 * nadie pulsaba: el Chromecast se quedó en la 0.3.2 con cuatro versiones publicadas.
 */
object ActualizacionSola {

    /** Cada cuánto se mira, como mucho (el cupo de GitHub es de toda la conexión de casa). */
    const val CADA_MS = 6 * 3_600_000L

    /** Si no se pudo mirar, se vuelve a probar a la hora. */
    private const val REINTENTO_MS = 3_600_000L

    /** Toca mirar si han pasado [CADA_MS] desde la última vez (o el reloj ha ido hacia atrás). */
    fun tocaMirar(ultimaVez: Long, ahora: Long): Boolean = ahora < ultimaVez || ahora - ultimaVez >= CADA_MS

    /**
     * Toca descargar la versión [recordada] (la última encontrada, sin volver a preguntar a GitHub, R15) si es más nueva
     * que la [actual], no está ya [lista] y no falló su descarga hace menos de [REINTENTO_MS] ([falloEn]).
     */
    fun tocaDescargar(recordada: String?, actual: String, lista: String?, falloEn: Long, ahora: Long): Boolean =
        recordada != null && Actualizador.esMasNueva(recordada, actual) && lista != recordada &&
            (ahora < falloEn || ahora - falloEn >= REINTENTO_MS)

    /**
     * Android instala sin preguntar una app que se actualiza a sí misma desde Android 12, si tiene el permiso de
     * instalar apps y declara `UPDATE_PACKAGES_WITHOUT_USER_ACTION` (el manifiesto).
     */
    fun sinPreguntar(sdk: Int, permiso: Boolean): Boolean = sdk >= Build.VERSION_CODES.S && permiso

    /**
     * Qué hacer con la respuesta de Android a una instalación (la recibe `ReceptorInstalacion`). Todo lo que no sea
     * «hay que preguntar» ni «instalada» es un fallo (cancelada, sin espacio, APK roto…) y suelta el actualizador
     * ([alFallar]).
     */
    fun trasInstalar(estado: Int): TrasInstalar = when (estado) {
        PackageInstaller.STATUS_PENDING_USER_ACTION -> TrasInstalar.PREGUNTAR
        PackageInstaller.STATUS_SUCCESS -> TrasInstalar.ACABADA
        else -> TrasInstalar.FALLIDA
    }

    /** El número de la versión publicada más nueva que la instalada, si se sabe (se recuerda al cerrar la app). */
    var nueva by mutableStateOf<String?>(null)
        private set

    /** El número de la versión ya descargada, que se instala al salir de la app. */
    var lista by mutableStateOf<String?>(null)
        private set

    /** Hay alguna pantalla de la app a la vista. */
    var enPrimerPlano = false
        private set

    /** La pregunta de Android que llegó con la app en segundo plano: se enseña al volver. */
    var confirmacionPendiente: Intent? = null

    /** La tele dice aquí si tiene el reproductor en pantalla (el del móvil se ve por su servicio). */
    var teleViendo: () -> Boolean = { false }

    private lateinit var app: Application
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var abiertas = 0
    private var girando = 0
    private var vigilancia: Job? = null
    private var alSalir: Job? = null
    /** La descarga en marcha: va aparte de la vigilancia y sigue aunque se salga de la app (R15). */
    private var descarga: Job? = null
    /** Se ha pedido a Android que instale la versión descargada y aún no ha contestado. */
    var instalando = false
        private set

    private fun guardado(context: Context) = context.getSharedPreferences("reswitch_actualizacion", Context.MODE_PRIVATE)

    /** Lo llaman las actividades de entrada (tele y móvil) al crearse; solo hace algo la primera vez. */
    fun arrancar(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext as Application
        nueva = guardado(app).getString("nueva", null)?.takeIf { Actualizador.esMasNueva(it, Actualizador.actual) }
        limpiar()
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                // La misma pantalla, que se vuelve a crear al girar: no se ha salido de la app.
                if (girando > 0) {
                    girando--
                    return
                }
                if (abiertas++ == 0) alVolver(activity)
            }

            override fun onActivityStopped(activity: Activity) {
                if (activity.isChangingConfigurations) {
                    girando++
                    return
                }
                abiertas = (abiertas - 1).coerceAtLeast(0)
                if (abiertas == 0) alIrse()
            }

            override fun onActivityCreated(activity: Activity, estado: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, estado: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    private fun encendida() = app.prefs().getBoolean(C.UPDATE_CHECK_ENABLED, true)

    /** La versión descargada que se instalará al salir, si «Actualizar sola» sigue encendido (para las pantallas). */
    fun seInstalaAlSalir(): String? = lista?.takeIf { ::app.isInitialized && encendida() }

    /**
     * Quita las descargas que se quedaron a medias o que ya no hacen falta (la versión ya está instalada) y recupera
     * la que sigue lista. No toca las que están bajando ahora (`Actualizador.enCurso`, también la de «Actualizar»).
     */
    private fun limpiar() {
        val g = guardado(app)
        val id = g.getInt("sesion", -1)
        val numero = g.getString("numero", null)
        val vale = numero != null && Actualizador.esMasNueva(numero, Actualizador.actual)
        val instalador = app.packageManager.packageInstaller
        var sigue = false
        for (s in instalador.mySessions) {
            if (s.sessionId in Actualizador.enCurso) continue
            if (vale && s.sessionId == id && !s.isActive) sigue = true
            else runCatching { instalador.abandonSession(s.sessionId) }
        }
        lista = if (sigue) numero else null
        if (!sigue) g.edit { remove("sesion"); remove("numero") }
    }

    private fun alVolver(activity: Activity) {
        enPrimerPlano = true
        alSalir?.cancel()
        confirmacionPendiente?.let {
            confirmacionPendiente = null
            runCatching { activity.startActivity(it) }
        }
        vigilancia?.cancel()
        vigilancia = alcance.launch {
            while (isActive) {
                if (encendida()) {
                    val ultimaVez = guardado(app).getLong("ultima_vez", 0)
                    if (tocaMirar(ultimaVez, System.currentTimeMillis())) mirar()
                    descargarSiFalta()
                }
                delay(15 * 60_000L)
            }
        }
    }

    private fun alIrse() {
        enPrimerPlano = false
        vigilancia?.cancel()
        instalarAlSalir()
    }

    /**
     * Busca versión nueva (la única consulta a GitHub) y la recuerda con su enlace, para descargarla sin volver a
     * preguntar ([descargarSiFalta]). Lo mirado cuenta ya, aunque luego se salga de la app a mitad de la descarga.
     */
    private suspend fun mirar() {
        val ahora = System.currentTimeMillis()
        val v = when (val b = Actualizador.buscar()) {
            is Actualizador.Busqueda.Fallida -> {
                Log.w("AudioVOD", "actualización sola: ${b.motivo}")
                guardado(app).edit { putLong("ultima_vez", ahora - CADA_MS + REINTENTO_MS) }
                return
            }
            is Actualizador.Busqueda.Hecha -> b.ultima?.takeIf { Actualizador.esMasNueva(it.numero, Actualizador.actual) }
        }
        nueva = v?.numero
        guardado(app).edit {
            putString("nueva", v?.numero)
            putString("nueva_apk", v?.urlApk)
            putLong("nueva_tamano", v?.tamano ?: 0L)
            putLong("ultima_vez", ahora)
        }
        if (v != null && lista != v.numero) Log.i("AudioVOD", "actualización sola: hay la ${v.numero} (instalada la ${Actualizador.actual})")
        if (v != null && lista != v.numero && !sinPreguntar(Build.VERSION.SDK_INT, Actualizador.puedeInstalar(app))) {
            Log.i("AudioVOD", "actualización sola: Android no deja instalarla sin preguntar; se queda en el aviso")
            avisarUnaVez(v.numero)
        }
    }

    /** La última versión encontrada por [mirar], si se recuerda entera. */
    private fun recordada(): Version? {
        val g = guardado(app)
        val numero = g.getString("nueva", null) ?: return null
        val apk = g.getString("nueva_apk", null) ?: return null
        return Version(numero, apk, g.getLong("nueva_tamano", 0L), "")
    }

    /**
     * Descarga la versión recordada si hace falta ([tocaDescargar]) y Android deja instalarla sin preguntar. La descarga
     * no se corta al salir de la app (antes empezaba de cero cada vez, con otra consulta a GitHub): solo si se cierra el
     * proceso. Al acabar, si ya se ha salido, se instala.
     */
    private fun descargarSiFalta() {
        if (descarga?.isActive == true || Actualizador.enCurso.isNotEmpty()) return
        val v = recordada() ?: return
        val g = guardado(app)
        if (!tocaDescargar(v.numero, Actualizador.actual, lista, g.getLong("fallo_descarga", 0L), System.currentTimeMillis())) return
        if (!sinPreguntar(Build.VERSION.SDK_INT, Actualizador.puedeInstalar(app))) return
        // Una más nueva que la que ya esperaba lista: la vieja se tira (no se instala al salir ni ocupa sitio).
        if (lista != null && lista != v.numero) {
            alSalir?.cancel()
            g.edit { remove("sesion"); remove("numero") }
            lista = null
        }
        descarga = alcance.launch {
            try {
                limpiar()
                val id = Actualizador.preparar(app, v) {}
                guardado(app).edit { putInt("sesion", id); putString("numero", v.numero); remove("fallo_descarga") }
                lista = v.numero
                Log.i("AudioVOD", "actualización sola: la ${v.numero} está descargada; se instala al salir de la app")
                if (!enPrimerPlano) instalarAlSalir()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("AudioVOD", "actualización sola: no se pudo descargar la ${v.numero}", e)
                guardado(app).edit { putLong("fallo_descarga", System.currentTimeMillis()) }
            }
        }
    }

    /** Sin poder instalarla sola, se avisa una vez por versión (en la tele, además, lo dice la cabecera). */
    private fun avisarUnaVez(numero: String) {
        val g = guardado(app)
        if (g.getString("avisada", null) == numero || !enPrimerPlano) return
        g.edit { putString("avisada", numero) }
        Toast.makeText(app, "Reswitch $numero disponible: instálala en Ajustes → Buscar versión nueva ahora", Toast.LENGTH_LONG).show()
    }

    /**
     * Ya fuera de la app, instala la versión descargada. Con un vídeo abierto (la tele en el reproductor, o el móvil con
     * su reproductor, aunque esté en pausa o sonando en segundo plano), espera a que se cierre.
     */
    private fun instalarAlSalir() {
        if (lista == null || !encendida() || instalando) return
        alSalir?.cancel()
        alSalir = alcance.launch {
            while (teleViendo() || reproductorDelMovil()) delay(15_000L)
            instalarYa()
        }
    }

    /** Instala ya la versión descargada (también al pulsar «Actualizar» en Ajustes con ella lista). */
    fun instalarYa(): Boolean {
        if (instalando) return true
        val id = guardado(app).getInt("sesion", -1)
        if (lista == null || id < 0) return false
        Log.i("AudioVOD", "actualización sola: se instala la $lista")
        return try {
            Actualizador.confirmar(app, id)
            instalando = true
            true
        } catch (e: Exception) {
            Log.w("AudioVOD", "actualización sola: no se pudo instalar", e)
            limpiar()
            false
        }
    }

    /**
     * Android no ha podido instalar la versión descargada (o se canceló su pregunta): se tira la descarga, se suelta
     * «Actualizar» de Ajustes y se vuelve a probar sola dentro de una hora. Solo si la que falló es la nuestra
     * ([instalando]): el fallo de una instalación a mano (`VersionNueva`) no toca la que espera a que se salga. Si el
     * proceso es nuevo (Android cerró la app entre medias), no hay nada que soltar: `arrancar` ya limpia.
     */
    fun alFallar() {
        if (!::app.isInitialized || !instalando) return
        instalando = false
        alSalir?.cancel()
        limpiar()
        // Dentro de una hora se vuelve a mirar y a descargar (no antes: fallaría igual).
        val ahora = System.currentTimeMillis()
        guardado(app).edit { putLong("ultima_vez", ahora - CADA_MS + REINTENTO_MS); putLong("fallo_descarga", ahora) }
    }

    /** El reproductor del móvil (el de Xtra) sigue abierto: su servicio está en marcha. */
    private fun reproductorDelMovil(): Boolean {
        val am = app.getSystemService(ActivityManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        return am.getRunningServices(50).any {
            it.service.packageName == app.packageName && it.service.className.endsWith("PlayerService")
        }
    }
}

/** Lo que pide cada respuesta de Android a una instalación ([ActualizacionSola.trasInstalar]). */
enum class TrasInstalar { PREGUNTAR, ACABADA, FALLIDA }
