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
 * Guarda la dirección del servidor de grabaciones desde fuera de la app (hasta la parte 2c, en que irá dentro):
 *
 * - En el móvil: copiar la dirección y usar «Compartir» → «Reswitch: servidor».
 * - Desde un ordenador: `adb shell am start -a android.intent.action.VIEW -d "audiovod://servidor?url=<dirección>"`.
 *
 * Cualquier web o app puede abrir este enlace (S8): por eso pregunta antes de cambiar nada, diciendo que se entrará con
 * la cuenta de Twitch, y lo guarda solo si es un servidor de Reswitch que responde, con `Repositorio.cambiarServidor`
 * (lo mismo que los Ajustes). La sesión de Twitch solo viaja por https (`AccesoServidor.puedeMandarSesion`).
 */
class GuardarServidorActivity : Activity() {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val texto = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.data?.getQueryParameter("url")
            else -> null
        }
        val origen = texto?.let { Repositorio.normalizarServidor(it) }?.let { AccesoServidor.origen(it) }.orEmpty()
        if (origen.isEmpty()) {
            Toast.makeText(this, "Eso no parece la dirección del servidor de Reswitch", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("¿Cambiar tu servidor de grabaciones?")
            .setMessage(
                "Reswitch entrará en $origen con tu cuenta de Twitch para recuperar el audio. Acéptalo solo si es tu " +
                    "servidor: si no esperabas este cambio, pulsa Cancelar.",
            )
            .setPositiveButton("Cambiar") { _, _ -> guardar(origen) }
            .setNegativeButton("Cancelar") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun guardar(origen: String) {
        val repo = Repositorio(applicationContext)
        alcance.launch {
            val fallo = repo.cambiarServidor(origen)
            android.util.Log.i("AudioVOD", "servidor desde un enlace: ${fallo ?: "guardado"}")
            Toast.makeText(applicationContext, fallo ?: "Servidor de grabaciones guardado", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onDestroy() {
        alcance.cancel()
        super.onDestroy()
    }
}
