package com.github.andreyasadchy.xtra.tv

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import com.github.andreyasadchy.xtra.util.applyTheme
import com.github.andreyasadchy.xtra.ui.settings.SettingsViewModel

/**
 * Los Ajustes de la interfaz de móvil, nuestros (objetivo «Móvil nuevo», 3 y 10): por bloques, en Material 3 Expressive
 * (`docs/DISENO.md`), con las pantallas y filas de `CatalogoAjustes`, su barra de título y su buscador (la lupa,
 * `BarraAjustes.kt`). Están todos los ajustes de Xtra que se usan; los demás se han quitado (`AjustesMovil`). Los menús
 * de Xtra abren esta pantalla en lugar de la suya, y ningún camino lleva ya a la de Xtra.
 */
class AjustesActivity : ComponentActivity() {

    /** Sube al volver a la pantalla, para comprobar otra vez el servidor y la sesión. */
    private var vuelta by mutableIntStateOf(0)

    /** El de los ajustes de Xtra: lo que hacen sus botones (olvidar posiciones, avisos de directos, descargas, copias…). */
    private val xtra by lazy { ViewModelProvider(this, SettingsViewModel.SettingsViewModelFactory)[SettingsViewModel::class.java] }

    /** La búsqueda y descarga de versión nueva, que sigue al girar el móvil. */
    private val modelo by lazy { ViewModelProvider(this)[ModeloAjustes::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        // El fondo de la ventana, mientras se pinta la pantalla, ya en el tema que toca: el de toda la app (`applyTheme`
        // de Xtra con `TemaMovil.temaXtra`), en un solo sitio.
        applyTheme()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TemaReswitch {
                PantallaAjustes(
                    vuelta = vuelta,
                    xtra = xtra,
                    version = modelo.version,
                    alSalir = ::finish,
                    // Como Xtra al volver de sus ajustes: si algo cambió (también el servidor, que marca las tarjetas),
                    // la pantalla de debajo se vuelve a crear.
                    alCambiar = { setResult(RESULT_OK) },
                    // Al entrar o salir de la cuenta, la app empieza de cero como hace Xtra al cambiar de cuenta
                    // (`restartActivity`, al recibir este resultado): así no queda nada de la cuenta anterior (Siguiendo,
                    // un canal abierto…).
                    alCambiarCuenta = {
                        setResult(CUENTA_CAMBIADA)
                        finish()
                    },
                    abrirEnAparatos = intent.getBooleanExtra(EN_APARATOS, false),
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vuelta++
        modelo.version.alVolver()
    }

    companion object {
        /** El resultado de Ajustes al entrar o salir de la cuenta de Twitch: la app de Xtra vuelve a empezar de cero. */
        const val CUENTA_CAMBIADA = Activity.RESULT_FIRST_USER

        /** Con este extra a true, Ajustes abre ya en «Servidor y aparatos». */
        const val EN_APARATOS = "en_aparatos"

        /**
         * El enganche en `SettingsActivity.onCreate`: los menús de Xtra abren sus ajustes, y aquí se cambian siempre por
         * estos, pasándoles el encargo de devolver el resultado (así, si algo cambió, la pantalla de debajo se vuelve a
         * crear como antes). Xtra no sigue después.
         */
        fun desviar(xtra: Activity) {
            xtra.startActivity(Intent(xtra, AjustesActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT))
            xtra.finish()
        }
    }
}
