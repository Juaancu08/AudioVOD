package com.github.andreyasadchy.xtra.tv

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * El modo escondido de pruebas: cambiar a mano la dirección del servidor, que la app ya trae dentro (`Repositorio
 * .direccionServidor`). Solo con un enlace, que no sale en ninguna pantalla; por ejemplo, desde el PC:
 *
 * - Otra dirección: `adb shell am start -a android.intent.action.VIEW -d "audiovod://servidor?url=<dirección>"`.
 * - Volver a la de la app: `adb shell am start -a android.intent.action.VIEW -d "audiovod://servidor"`.
 *
 * Una web no puede abrir el enlace (no es BROWSABLE), pero otra app instalada sí (S8): por eso pregunta antes de cambiar
 * nada, diciendo que se entrará con la cuenta de Twitch, y guarda la dirección solo si es un servidor de Reswitch que responde (`Repositorio
 * .cambiarServidor`). La sesión de Twitch solo viaja por https (`AccesoServidor.puedeMandarSesion`).
 */
class GuardarServidorActivity : Activity() {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val datos = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data
        if (datos == null) {
            finish()
            return
        }
        val texto = datos.getQueryParameter("url").orEmpty()
        if (texto.isBlank()) return preguntarVolver()
        val origen = Repositorio.normalizarServidor(texto)?.let { AccesoServidor.origen(it) }.orEmpty()
        if (origen.isEmpty()) {
            Toast.makeText(this, "Eso no parece la dirección de un servidor de Reswitch", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        preguntar(
            "¿Usar otro servidor de grabaciones?",
            "Reswitch entrará en $origen con tu cuenta de Twitch para recuperar el audio, en lugar de en el suyo. " +
                "Acéptalo solo si es tu servidor de pruebas: si no esperabas este cambio, pulsa Cancelar.",
            "Cambiar",
        ) { guardar(origen) }
    }

    private fun preguntarVolver() {
        val repo = Repositorio(applicationContext)
        if (!repo.servidorAMano) {
            Toast.makeText(this, "Ya se usa el servidor de Reswitch", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        preguntar("¿Volver al servidor de Reswitch?", "Deja de usar ${repo.direccionServidor}.", "Volver") {
            repo.volverAlServidorDeDentro()
            Toast.makeText(applicationContext, "De vuelta en el servidor de Reswitch", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun preguntar(titulo: String, texto: String, si: String, alAceptar: () -> Unit) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(titulo)
            .setMessage(texto)
            .setPositiveButton(si) { _, _ -> alAceptar() }
            .setNegativeButton("Cancelar") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun guardar(origen: String) {
        val repo = Repositorio(applicationContext)
        alcance.launch {
            val fallo = repo.cambiarServidor(origen)
            android.util.Log.i("AudioVOD", "servidor desde un enlace: ${fallo ?: "guardado"}")
            Toast.makeText(applicationContext, fallo ?: "Servidor de grabaciones cambiado", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onDestroy() {
        alcance.cancel()
        super.onDestroy()
    }
}
