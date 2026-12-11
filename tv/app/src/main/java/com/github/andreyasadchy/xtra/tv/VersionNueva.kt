package com.github.andreyasadchy.xtra.tv

import android.app.Application
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Buscar e instalar a mano una versión nueva (`Actualizador`): la misma pieza en la tele (Ajustes → Actualizaciones) y
 * en el móvil (Ajustes → Buscar versión nueva ahora). Vive en el ViewModel de cada pantalla (`alcance`), así que la
 * descarga sigue al girar el móvil.
 *
 * `sinPermiso`: qué decir si Android no deja instalar y no se ha podido abrir su ajuste (en la tele, dónde está).
 */
class VersionNueva(private val app: Application, private val alcance: CoroutineScope, private val sinPermiso: String) {

    /** La versión publicada más nueva que la instalada, si se ha encontrado. */
    var nueva by mutableStateOf<Version?>(null)
        private set

    /** De 0 a 1 mientras se descarga; null si no se está descargando. */
    var progreso by mutableStateOf<Float?>(null)
        private set

    private var descarga: Job? = null

    /** Se ha abierto el ajuste de Android para dejar instalar; al volver ([alVolver]), la instalación sigue sola. */
    private var esperandoPermiso = false

    /**
     * Mira la última versión publicada. `alAcabar` recibe la nueva (null si no hay) o, si no se pudo mirar, el motivo
     * (`Actualizador.MOTIVO_CUPO`…).
     */
    fun buscar(alAcabar: (Version?, String?) -> Unit = { _, _ -> }) {
        alcance.launch {
            when (val b = Actualizador.buscar()) {
                is Actualizador.Busqueda.Fallida -> alAcabar(null, b.motivo)
                is Actualizador.Busqueda.Hecha -> {
                    nueva = b.ultima?.takeIf { Actualizador.esMasNueva(it.numero, Actualizador.actual) }
                    alAcabar(nueva, null)
                }
            }
        }
    }

    fun instalar() {
        val v = nueva ?: return
        if (progreso != null) return
        // Android ya está instalando la descargada por `ActualizacionSola`: se dice, en vez de no hacer nada.
        if (ActualizacionSola.instalando) {
            Toast.makeText(app, "Instalando la ${ActualizacionSola.lista ?: v.numero}…", Toast.LENGTH_SHORT).show()
            return
        }
        // Ya descargada por `ActualizacionSola`: se instala sin bajarla otra vez.
        if (ActualizacionSola.lista == v.numero && ActualizacionSola.instalarYa()) return
        if (!Actualizador.puedeInstalar(app)) {
            esperandoPermiso = Actualizador.pedirPermiso(app)
            val aviso = if (esperandoPermiso) "Para actualizarse, Reswitch necesita permiso para instalar apps: actívalo y vuelve atrás."
            else sinPermiso
            Toast.makeText(app, aviso, Toast.LENGTH_LONG).show()
            return
        }
        descarga = alcance.launch {
            progreso = 0f
            try {
                Actualizador.instalar(app, v) { progreso = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("AudioVOD", "descarga de la actualización fallida", e)
                Toast.makeText(app, "No se ha podido descargar la actualización", Toast.LENGTH_LONG).show()
            } finally {
                progreso = null
            }
        }
    }

    fun cancelar() {
        descarga?.cancel()
    }

    /** Lo llama la actividad al volver a primer plano. */
    fun alVolver() {
        if (!esperandoPermiso) return
        esperandoPermiso = false
        if (Actualizador.puedeInstalar(app)) instalar()
    }
}
