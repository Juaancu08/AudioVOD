package com.github.andreyasadchy.xtra.tv

import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * «Servidor de grabaciones» en los ajustes de la interfaz de móvil (la de Xtra): el estado del servidor, como en
 * Ajustes de la tele, y la dirección para ponerla, cambiarla o quitarla. Se guarda solo en este dispositivo.
 * También esconde los ajustes de Xtra que AudioVOD deja sin efecto.
 */
object AjustesMovil {

    const val CLAVE = "audiovod_servidor"

    /** Ajustes de Xtra que AudioVOD no usa: los directos se piden sin intermediarios (ver `Repositorio.urlDirecto`). */
    private val OCULTOS = listOf("player_use_custom_proxy", "custom_proxy_settings", "player_use_stream_proxy", "stream_proxy_settings")

    fun preparar(fragment: PreferenceFragmentCompat) {
        OCULTOS.forEach { fragment.findPreference<Preference>(it)?.isVisible = false }
        val pref = fragment.findPreference<Preference>(CLAVE) ?: return
        var comprobando: Job? = null

        fun refrescar() {
            val context = fragment.context ?: return
            comprobando?.cancel()
            if (Repositorio(context.applicationContext).servidor.isBlank()) {
                pref.summary = estadoServidor(false, null, 0)
                return
            }
            pref.summary = estadoServidor(true, null, 0)
            comprobando = fragment.lifecycleScope.launch {
                pref.summary = try {
                    estadoServidor(true, true, AvodMovil.grabaciones(context, nuevo = true).size)
                } catch (e: CancellationException) {
                    throw e // otra comprobación la ha sustituido, o se ha salido de Ajustes
                } catch (e: Exception) {
                    estadoServidor(true, false, 0)
                }
            }
        }

        // Al volver a Ajustes se comprueba otra vez: así se ve si el servidor se ha caído o ha vuelto.
        fragment.lifecycle.addObserver(LifecycleEventObserver { _, evento -> if (evento == Lifecycle.Event.ON_RESUME) refrescar() })
        pref.setOnPreferenceClickListener {
            dialogo(fragment, ::refrescar)
            true
        }
    }

    private fun dialogo(fragment: PreferenceFragmentCompat, alCambiar: () -> Unit) {
        val context = fragment.requireContext()
        val repo = Repositorio(context.applicationContext)
        val campo = EditText(context).apply {
            setText(repo.servidor)
            hint = "https://…duckdns.org/clave"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = true
        }
        val margen = (24 * context.resources.displayMetrics.density).toInt()
        val caja = FrameLayout(context).apply {
            setPadding(margen, margen / 3, margen, 0)
            addView(campo)
        }
        MaterialAlertDialogBuilder(context)
            .setTitle("Servidor de grabaciones")
            .setMessage("Escribe la dirección de tu servidor con su clave. Se guarda solo en este dispositivo.")
            .setView(caja)
            .setPositiveButton("Guardar") { _, _ -> guardar(fragment, campo.text.toString(), alCambiar) }
            .setNegativeButton("Cancelar", null)
            .apply {
                if (repo.servidor.isNotBlank()) {
                    setNeutralButton("Quitar") { _, _ ->
                        repo.servidor = ""
                        alCambiar()
                    }
                }
            }
            .show()
    }

    /**
     * Se guarda solo si el servidor responde, como en la tele (`Repositorio.cambiarServidor`). La comprobación sigue
     * aunque se salga de Ajustes, para que no se pierda una dirección buena.
     */
    private fun guardar(fragment: PreferenceFragmentCompat, texto: String, alCambiar: () -> Unit) {
        val context = fragment.requireContext().applicationContext
        alcance.launch {
            val error = Repositorio(context).cambiarServidor(texto)
            if (error != null) Toast.makeText(context, error, Toast.LENGTH_LONG).show()
            alCambiar()
        }
    }

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)
}
