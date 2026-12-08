package com.github.andreyasadchy.xtra.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Escribir (o pegar) la dirección del servidor de grabaciones (hasta la parte 2c). Se guarda solo en este dispositivo. */
@Composable
fun PantallaServidor(m: Modelo) {
    var texto by remember { mutableStateOf(m.repo.direccionServidor) }
    var estado by remember { mutableStateOf<String?>(null) }
    var probando by remember { mutableStateOf(false) }
    var enfocado by remember { mutableStateOf(false) }
    val focoCampo = remember { FocusRequester() }
    val alcance = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        delay(80)
        try {
            focoCampo.requestFocus()
        } catch (e: IllegalStateException) {
        }
    }

    fun guardar() {
        probando = true
        estado = "Comprobando…"
        alcance.launch {
            val error = m.repo.cambiarServidor(texto)
            probando = false
            if (error == null) {
                m.refrescar()
                m.volver()
            } else {
                estado = error
            }
        }
    }

    Column(
        // Arriba del todo: el teclado de la tele ocupa la mitad inferior de la pantalla.
        Modifier.fillMaxSize().padding(start = 160.dp, end = 160.dp, top = 56.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Entrada {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto("Servidor de grabaciones", tam = 34, peso = 700, fuente = Grotesk)
                Texto(
                    "Escribe la dirección de tu servidor. Se entra con tu cuenta de Twitch; se guarda solo en este dispositivo.",
                    tam = 17, color = Col.Texto2,
                )
            }
        }
        Box(
            Modifier.fillMaxWidth().height(64.dp)
                .anilloFoco(enfocado, 14.dp)
                .background(Col.Superficie, RoundedCornerShape(14.dp))
                .border(1.dp, Col.Borde, RoundedCornerShape(14.dp))
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (texto.isEmpty()) Texto("https://tudominio.com", tam = 20, color = Col.Texto3, lineas = 1)
            BasicTextField(
                value = texto,
                onValueChange = { texto = it.replace("\n", "") },
                singleLine = true,
                textStyle = TextStyle(color = Col.Texto, fontSize = 20.sp, fontFamily = Inter),
                cursorBrush = SolidColor(Col.Acento),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onDone = { guardar() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focoCampo).onFocusChanged { enfocado = it.isFocused },
            )
        }
        Texto(
            estado ?: "En el móvil también puedes copiar la dirección y compartirla con «Reswitch: servidor».",
            tam = 15, color = if (estado != null && !probando) Col.Rojo else Col.Texto3,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Boton(if (probando) "Comprobando…" else "Guardar", { if (!probando) guardar() }, Modifier.width(200.dp), icono = Ico.Play)
            Boton("Cancelar", { m.volver() }, Modifier.width(160.dp))
        }
    }
}
