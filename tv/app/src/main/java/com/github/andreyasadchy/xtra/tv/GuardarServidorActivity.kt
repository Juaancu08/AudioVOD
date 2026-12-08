package com.github.andreyasadchy.xtra.tv

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

/**
 * Guarda la dirección del servidor de grabaciones sin pasar por ninguna pantalla.
 *
 * - En el móvil: copiar la dirección y usar «Compartir» → «Reswitch: servidor».
 * - Desde un ordenador: `adb shell am start -a android.intent.action.VIEW -d "audiovod://servidor?url=<dirección>"`.
 *
 * En la tele también se puede escribir en Ajustes → Servidor de grabaciones.
 */
class GuardarServidorActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val texto = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.data?.getQueryParameter("url")
            else -> null
        }
        val url = texto?.let { Repositorio.normalizarServidor(it) }
        if (url == null) {
            Toast.makeText(this, "Eso no parece la dirección del servidor de Reswitch", Toast.LENGTH_LONG).show()
        } else {
            Repositorio(applicationContext).direccionServidor = url
            Toast.makeText(this, "Servidor de grabaciones guardado", Toast.LENGTH_LONG).show()
        }
        finish()
    }
}
