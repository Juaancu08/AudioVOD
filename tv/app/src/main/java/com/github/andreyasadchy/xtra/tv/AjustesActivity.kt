package com.github.andreyasadchy.xtra.tv

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.net.toUri
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.ui.login.LoginActivity
import com.github.andreyasadchy.xtra.ui.settings.SettingsActivity
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.tokenPrefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Los Ajustes de la interfaz de móvil, nuestros (objetivo «Móvil nuevo», 3): por bloques, en Material 3 Expressive
 * (`docs/DISENO.md`). Lo que no está aquí sigue en los ajustes de Xtra, en «Todos los ajustes». Los menús de Xtra abren
 * esta pantalla en lugar de la suya; lo que se ha traído aquí se esconde allí (`AjustesMovil`).
 */
class AjustesActivity : ComponentActivity() {

    /** Sube al volver a la pantalla, para comprobar otra vez el servidor y la sesión. */
    private var vuelta by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TemaReswitch {
                PantallaAjustes(
                    vuelta = vuelta,
                    alSalir = ::finish,
                    // Como Xtra al volver de sus ajustes: si algo cambió (también el servidor, que marca las tarjetas),
                    // la pantalla de debajo se vuelve a crear.
                    alCambiar = { setResult(RESULT_OK) },
                    // Al entrar o salir de la cuenta, la pantalla principal de Xtra se vuelve a crear (lo hace al recibir
                    // este resultado), sin tocar lo que haya debajo, como la tele.
                    alCambiarCuenta = {
                        setResult(RESULT_OK)
                        finish()
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vuelta++
    }

    companion object {
        /** Abre los ajustes de Xtra, los completos, sin pasar por esta pantalla. */
        fun todosLosDeXtra(context: Context) = Intent(context, SettingsActivity::class.java).putExtra(TODOS, true)

        private const val TODOS = "audiovod_todos_los_ajustes"

        /**
         * El enganche en `SettingsActivity.onCreate` (los demás, en `AjustesMovil`): los menús de Xtra abren sus ajustes, y aquí se
         * cambian por estos, pasándoles el encargo de devolver el resultado (así, si algo cambió, la pantalla de debajo
         * se vuelve a crear como antes). Devuelve true si se ha desviado y Xtra no debe seguir.
         */
        fun desviar(xtra: Activity): Boolean {
            if (xtra.intent.getBooleanExtra(TODOS, false)) return false
            xtra.startActivity(Intent(xtra, AjustesActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT))
            xtra.finish()
            return true
        }
    }
}

@Composable
private fun PantallaAjustes(vuelta: Int, alSalir: () -> Unit, alCambiar: () -> Unit, alCambiarCuenta: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { Repositorio(context.applicationContext) }
    val prefs = remember { context.prefs() }
    var dialogo by rememberSaveable { mutableStateOf<Dialogo?>(null) }

    // ----- Servidor -----
    var direccion by remember { mutableStateOf(repo.direccionServidor) }
    var activo by remember { mutableStateOf(repo.servidorActivo) }
    var conectado by remember { mutableStateOf<Boolean?>(null) }
    var grabaciones by remember { mutableIntStateOf(0) }
    LaunchedEffect(direccion, activo, vuelta) {
        // vuelta es 0 hasta el primer onResume, que llega enseguida: se comprueba una sola vez al abrir.
        if (vuelta == 0 || direccion.isBlank() || !activo) return@LaunchedEffect
        conectado = null
        conectado = try {
            grabaciones = AvodMovil.grabaciones(context, nuevo = true).size
            true
        } catch (e: CancellationException) {
            throw e // otra comprobación la ha sustituido, o se ha salido de Ajustes
        } catch (e: Exception) {
            false
        }
    }
    val hayDireccion = direccion.isNotBlank()
    val encendido = activo && hayDireccion
    val estado = when {
        !hayDireccion -> estadoServidor(false, null, 0)
        !activo -> "Apagado · suena el audio de Twitch"
        else -> estadoServidor(true, conectado, grabaciones)
    }

    // ----- Cuenta de Twitch -----
    val sesion = remember(vuelta) {
        !TwitchApiHelper.getGQLHeaders(context, true)[C.HEADER_TOKEN].isNullOrBlank() ||
            !TwitchApiHelper.getHelixHeaders(context)[C.HEADER_TOKEN].isNullOrBlank()
    }
    val usuario = remember(vuelta) { context.tokenPrefs().getString(C.USERNAME, null) }
    val entrar = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) alCambiarCuenta()
    }
    val salir = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { alCambiarCuenta() }

    // ----- Reproducción y aplicación (los mismos ajustes de Xtra) -----
    val calidades = remember { context.resources.getStringArray(R.array.playerQualityEntries).toList() }
    val valoresCalidad = remember { context.resources.getStringArray(R.array.playerQualityValues).toList() }
    var calidad by remember { mutableStateOf(prefs.getString(C.PLAYER_DEFAULT_QUALITY, "saved") ?: "saved") }
    var bloqueada by remember { mutableStateOf(prefs.getBoolean(C.PLAYER_BACKGROUND_AUDIO_LOCKED, true)) }
    var actualizarSola by remember { mutableStateOf(prefs.getBoolean(C.UPDATE_CHECK_ENABLED, true)) }
    val todos = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) alCambiar()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp),
    ) {
        Box(Modifier.height(64.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
            IconButton(onClick = alSalir, modifier = Modifier.size(48.dp)) {
                Icono(Ico.Atras, MaterialTheme.colorScheme.onSurface, 24)
            }
        }
        Text(
            "Ajustes",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp).semantics { heading() },
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            Bloque(
                "Audio recuperado",
                { forma ->
                    Fila(
                        Ico.Servidor, "Audio de mi servidor", estado, forma,
                        principal = true,
                        punto = if (encendido && conectado == true) Reswitch.conectado else MaterialTheme.colorScheme.outline,
                        accion = Modifier.toggleable(encendido, role = Role.Switch) { quiere ->
                            if (quiere && !hayDireccion) {
                                dialogo = Dialogo.Direccion
                            } else {
                                repo.servidorActivo = quiere
                                activo = quiere
                                alCambiar()
                            }
                        },
                    ) { Interruptor(encendido) }
                },
                { forma ->
                    Fila(
                        Ico.Enlace, "Dirección del servidor",
                        if (hayDireccion) "Guardada · se mantiene aunque lo apagues" else "Sin poner · toca para escribirla",
                        forma,
                        accion = Modifier.clickable { dialogo = Dialogo.Direccion },
                    ) { Flecha() }
                },
            )
            Bloque(
                "Cuenta",
                { forma ->
                    Fila(
                        Ico.Persona, "Twitch",
                        when {
                            sesion && usuario != null -> "Sesión iniciada como $usuario"
                            sesion -> "Sesión iniciada"
                            else -> "Sin iniciar sesión · toca para entrar"
                        },
                        forma,
                        accion = Modifier.clickable {
                            if (sesion) dialogo = Dialogo.CerrarSesion
                            else entrar.launch(Intent(context, LoginActivity::class.java))
                        },
                    ) { Flecha() }
                },
            )
            Bloque(
                "Reproducción",
                { forma ->
                    Fila(
                        Ico.Video, "Calidad al empezar",
                        calidades.getOrNull(valoresCalidad.indexOf(calidad)) ?: calidad,
                        forma,
                        accion = Modifier.clickable { dialogo = Dialogo.Calidad },
                    ) { Flecha() }
                },
                { forma ->
                    Fila(
                        Ico.Auriculares, "Seguir sonando con la pantalla apagada", null, forma,
                        accion = Modifier.toggleable(bloqueada, role = Role.Switch) {
                            prefs.edit { putBoolean(C.PLAYER_BACKGROUND_AUDIO_LOCKED, it) }
                            bloqueada = it
                        },
                    ) { Interruptor(bloqueada) }
                },
            )
            Bloque(
                "Aplicación",
                { forma ->
                    Fila(
                        Ico.Actualizar, "Actualizar sola", "Versión ${Actualizador.actual}", forma,
                        accion = Modifier.toggleable(actualizarSola, role = Role.Switch) {
                            prefs.edit { putBoolean(C.UPDATE_CHECK_ENABLED, it) }
                            actualizarSola = it
                            if (it) pedirPermisoDeInstalar(context)
                        },
                    ) { Interruptor(actualizarSola) }
                },
                { forma ->
                    Fila(
                        Ico.Info, "Acerca de Reswitch", "Mvrex · basada en Xtra (AGPL-3.0)", forma,
                        accion = Modifier.clickable { dialogo = Dialogo.AcercaDe },
                    ) { Flecha() }
                },
            )
            Bloque(
                "Más",
                { forma ->
                    Fila(
                        Ico.Engranaje, "Todos los ajustes", "Tema, chat, reproductor, descargas y más", forma,
                        accion = Modifier.clickable { todos.launch(AjustesActivity.todosLosDeXtra(context)) },
                    ) { Flecha() }
                },
            )
        }
    }

    when (dialogo) {
        Dialogo.Direccion -> DialogoDireccion(
            repo,
            alCerrar = { dialogo = null },
            alGuardar = { nueva ->
                activo = repo.servidorActivo
                direccion = nueva
                dialogo = null
                alCambiar()
            },
        )
        Dialogo.CerrarSesion -> AlertDialog(
            onDismissRequest = { dialogo = null },
            title = { Text("Cerrar sesión") },
            text = { Text(if (usuario != null) "¿Cerrar la sesión de Twitch de $usuario en este dispositivo?" else "¿Cerrar la sesión de Twitch en este dispositivo?") },
            confirmButton = {
                TextButton(onClick = {
                    dialogo = null
                    salir.launch(Intent(context, LoginActivity::class.java))
                }) { Text("Cerrar sesión") }
            },
            dismissButton = { TextButton(onClick = { dialogo = null }) { Text("Cancelar") } },
        )
        Dialogo.Calidad -> AlertDialog(
            onDismissRequest = { dialogo = null },
            title = { Text("Calidad al empezar") },
            text = {
                Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                    calidades.zip(valoresCalidad).forEach { (nombre, valor) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .selectable(calidad == valor, role = Role.RadioButton) {
                                    prefs.edit { putString(C.PLAYER_DEFAULT_QUALITY, valor) }
                                    calidad = valor
                                    dialogo = null
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = calidad == valor, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
                            Text(nombre, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialogo = null }) { Text("Cancelar") } },
        )
        Dialogo.AcercaDe -> AlertDialog(
            onDismissRequest = { dialogo = null },
            title = { Text("Reswitch ${Actualizador.actual}") },
            text = {
                Text(
                    "Recupera el audio que Twitch silencia en los vídeos, desde tu propio servidor. Hecha por Mvrex sobre " +
                        "Xtra, con su misma licencia libre (AGPL-3.0): el código está en GitHub.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dialogo = null
                    context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/${Actualizador.REPOSITORIO}".toUri()))
                }) { Text("Ver el código") }
            },
            dismissButton = { TextButton(onClick = { dialogo = null }) { Text("Cerrar") } },
        )
        null -> Unit
    }
}

private enum class Dialogo { Direccion, CerrarSesion, Calidad, AcercaDe }

/**
 * Lo mismo que hace Xtra al encender «Actualizar sola»: en Android 14, si aún no tiene el permiso de instalar apps (y no
 * actualiza con el navegador), abre el ajuste de Android para darlo.
 */
private fun pedirPermisoDeInstalar(context: Context) {
    if (Build.VERSION.SDK_INT == Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        !context.prefs().getBoolean(C.UPDATE_USE_BROWSER, false) &&
        !context.packageManager.canRequestPackageInstalls()
    ) {
        try {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri()))
        } catch (e: ActivityNotFoundException) {
        }
    }
}

/**
 * Escribir, cambiar o quitar la dirección. Se guarda solo si el servidor responde (`Repositorio.cambiarServidor`, lo
 * mismo que en la tele); mientras lo comprueba, el diálogo se queda abierto.
 */
@Composable
private fun DialogoDireccion(repo: Repositorio, alCerrar: () -> Unit, alGuardar: (String) -> Unit) {
    var texto by rememberSaveable { mutableStateOf(repo.direccionServidor) }
    var error by remember { mutableStateOf<String?>(null) }
    var comprobando by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!comprobando) alCerrar() },
        title = { Text("Servidor de grabaciones") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Escribe la dirección de tu servidor con su clave. Se guarda solo en este dispositivo.")
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it; error = null },
                    singleLine = true,
                    enabled = !comprobando,
                    placeholder = { Text("https://…duckdns.org/clave") },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            if (comprobando) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Text("Comprobando…", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                }
            } else {
                TextButton(onClick = {
                    comprobando = true
                    alcance.launch {
                        val fallo = repo.cambiarServidor(texto)
                        comprobando = false
                        if (fallo == null) alGuardar(repo.direccionServidor) else error = fallo
                    }
                }) { Text("Guardar") }
            }
        },
        dismissButton = {
            if (!comprobando) {
                Row {
                    if (repo.direccionServidor.isNotBlank()) {
                        TextButton(onClick = {
                            repo.direccionServidor = ""
                            alGuardar("")
                        }) { Text("Quitar") }
                    }
                    TextButton(onClick = alCerrar) { Text("Cancelar") }
                }
            }
        },
    )
}

/** Un apartado: su título en gris y sus filas pegadas, redondeadas por fuera y casi rectas por dentro. */
@Composable
private fun Bloque(titulo: String, vararg filas: @Composable (Shape) -> Unit) {
    Text(
        titulo,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
    )
    Column(verticalArrangement = Arrangement.spacedBy(Reswitch.separacionFilas)) {
        filas.forEachIndexed { i, fila ->
            val arriba = if (i == 0) Reswitch.radioBloque else Reswitch.radioUnion
            val abajo = if (i == filas.lastIndex) Reswitch.radioBloque else Reswitch.radioUnion
            fila(RoundedCornerShape(topStart = arriba, topEnd = arriba, bottomStart = abajo, bottomEnd = abajo))
        }
    }
}

/** Una fila de Ajustes: icono gris, nombre, explicación (con un punto de color si lo lleva) y lo de la derecha. */
@Composable
private fun Fila(
    ico: Ico,
    titulo: String,
    detalle: String?,
    forma: Shape,
    principal: Boolean = false,
    punto: Color? = null,
    accion: Modifier,
    final: @Composable () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = forma, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .clip(forma)
                .then(accion)
                .heightIn(min = if (principal) 88.dp else 72.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icono(ico, MaterialTheme.colorScheme.onSurfaceVariant, 22)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    titulo,
                    style = if (principal) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (detalle != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (punto != null) Box(Modifier.size(8.dp).clip(CircleShape).background(punto))
                        Text(detalle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            final()
        }
    }
}

/** El interruptor de la guía: lo pulsa la fila entera, así que él solo enseña el estado (con el tic si está encendido). */
@Composable
private fun Interruptor(encendido: Boolean) {
    val c = MaterialTheme.colorScheme
    Switch(
        checked = encendido,
        onCheckedChange = null,
        thumbContent = if (encendido) {
            { Icono(Ico.Tic, c.primary, 16) }
        } else {
            null
        },
        colors = SwitchDefaults.colors(
            checkedTrackColor = c.primary,
            checkedThumbColor = c.onPrimary,
            checkedBorderColor = c.primary,
            uncheckedTrackColor = c.surfaceContainerHighest,
            uncheckedThumbColor = c.outline,
            uncheckedBorderColor = c.outline,
        ),
    )
}

@Composable
private fun Flecha() = Icono(Ico.Siguiente, MaterialTheme.colorScheme.onSurfaceVariant, 20)
