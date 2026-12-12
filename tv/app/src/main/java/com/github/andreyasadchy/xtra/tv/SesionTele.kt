package com.github.andreyasadchy.xtra.tv

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/*
 * Entrar con Twitch en la tele: el código de twitch.tv/activate, que se renueva solo antes de caducar.
 */

// ---------- Inicio de sesión con código ----------

/** Cuánto se usa un código de twitch.tv/activate antes de pedir otro (Twitch los da para 30 minutos). */
private const val CODIGO_VALE_MS = 25 * 60_000L

@Composable
fun PantallaSesion(m: Modelo) {
    var codigo by remember { mutableStateOf<String?>(null) }
    var fallo by remember { mutableStateOf(false) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(50)
        pedirFoco(foco, VECES_FOCO, 60, esperarAntes = false)
        // El código de twitch.tv/activate caduca a la media hora: antes de eso se pide otro y se enseña el nuevo (R28).
        while (true) {
            val par = DatosInicio.intento { m.repo.pedirCodigo() }
            if (par == null) {
                fallo = true
                return@LaunchedEffect
            }
            codigo = par.second
            val hasta = SystemClock.elapsedRealtime() + CODIGO_VALE_MS
            while (SystemClock.elapsedRealtime() < hasta) {
                delay(5000)
                if (DatosInicio.intento { m.repo.comprobarCodigo(par.first) } == true) {
                    m.inicio.sesionCambiada()
                    m.volver()
                    return@LaunchedEffect
                }
            }
        }
    }
    Column(
        Modifier.fillMaxSize().padding(64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically),
    ) {
        Texto("Iniciar sesión en Twitch", tam = 34, peso = 700, fuente = Grotesk)
        Texto(
            "En el móvil o en el ordenador, abre  twitch.tv/activate  e introduce este código:",
            tam = 19, color = Col.Texto2, alinear = TextAlign.Center,
        )
        Box(
            Modifier.background(Col.Superficie, RoundedCornerShape(18.dp)).border(1.dp, Col.Borde, RoundedCornerShape(18.dp))
                .padding(horizontal = 44.dp, vertical = 22.dp),
        ) {
            Texto(
                when {
                    fallo -> "Sin conexión"
                    codigo == null -> "········"
                    else -> codigo!!
                },
                tam = 76, peso = 700, fuente = Grotesk, espaciado = 0.12f, lineas = 1,
                color = if (fallo) Col.Rojo else Col.Texto,
            )
        }
        Texto(
            if (fallo) "No se ha podido pedir el código a Twitch. Vuelve atrás e inténtalo de nuevo."
            else "La tele lo detecta sola en unos segundos. La contraseña solo la escribes en Twitch, nunca aquí.",
            tam = 15, color = Col.Texto2, alinear = TextAlign.Center,
        )
        Boton("Cancelar", { m.volver() }, foco = foco)
    }
}
