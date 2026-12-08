package com.github.andreyasadchy.xtra.tv

import android.Manifest
import android.app.Activity
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.ViewModelProvider
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Accion
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Efecto
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Propia
import com.github.andreyasadchy.xtra.ui.login.LoginActivity
import com.github.andreyasadchy.xtra.ui.settings.SettingsViewModel
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.tokenPrefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Los Ajustes de la interfaz de móvil, nuestros (objetivo «Móvil nuevo», 3 y 10): por bloques, en Material 3 Expressive
 * (`docs/DISENO.md`), con las pantallas y filas de `CatalogoAjustes` y su buscador (la lupa). Están todos los ajustes de
 * Xtra que se usan; los demás se han quitado (`AjustesMovil`). Los menús de Xtra abren esta pantalla en lugar de la
 * suya, y ningún camino lleva ya a la de Xtra.
 */
class AjustesActivity : ComponentActivity() {

    /** Sube al volver a la pantalla, para comprobar otra vez el servidor y la sesión. */
    private var vuelta by mutableIntStateOf(0)

    /** El de los ajustes de Xtra: lo que hacen sus botones (olvidar posiciones, avisos de directos, descargas, copias…). */
    private val xtra by lazy { ViewModelProvider(this, SettingsViewModel.SettingsViewModelFactory)[SettingsViewModel::class.java] }

    /** La búsqueda y descarga de versión nueva, que sigue al girar el móvil. */
    private val modelo by lazy { ViewModelProvider(this)[ModeloAjustes::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        // El fondo de la ventana, mientras se pinta la pantalla, ya en el tema que toca (`TemaMovil`).
        setTheme(if (TemaMovil.oscuro(this)) R.style.DarkTheme else R.style.LightTheme)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TemaReswitch {
                PantallaAjustes(
                    vuelta = vuelta,
                    xtra = xtra,
                    modelo = modelo,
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
        modelo.version.alVolver()
    }

    companion object {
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

/** Las pantallas a las que se puede entrar desde la principal, por su título (es lo que se guarda al girar el móvil). */
private val SUBPANTALLAS = CatalogoAjustes.PANTALLAS.filter { it !== CatalogoAjustes.PRINCIPAL }

@Composable
private fun PantallaAjustes(
    vuelta: Int,
    xtra: SettingsViewModel,
    modelo: ModeloAjustes,
    alSalir: () -> Unit,
    alCambiar: () -> Unit,
    alCambiarCuenta: () -> Unit,
) {
    val context = LocalContext.current
    val repo = remember { Repositorio(context.applicationContext) }
    val prefs = remember { context.prefs() }
    var dialogo by rememberSaveable { mutableStateOf<Dialogo?>(null) }

    // ----- Las subpantallas: se entra con «Abrir» y se sale con la flecha o el gesto de atrás (`PilaAnimada`) -----
    var pila by rememberSaveable { mutableStateOf(listOf<String>()) }
    fun pantallaDe(claves: List<String>) =
        claves.lastOrNull()?.let { t -> SUBPANTALLAS.firstOrNull { it.titulo == t } } ?: CatalogoAjustes.PRINCIPAL

    // ----- El buscador: mientras está abierto, la pantalla enseña lo encontrado; atrás lo cierra -----
    var buscando by rememberSaveable { mutableStateOf(false) }
    var busqueda by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = buscando) {
        buscando = false
        busqueda = ""
    }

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

    // ----- Las filas hechas a mano -----
    var actualizarSola by remember { mutableStateOf(prefs.getBoolean(C.UPDATE_CHECK_ENABLED, true)) }
    var calidad2k by remember { mutableStateOf(repo.permitirHevc) }
    val buscarVersion = BuscadorDeVersion(modelo)
    var pestanas by rememberSaveable { mutableStateOf<String?>(null) } // la clave de la lista que se está ordenando

    // ----- Copia de seguridad: la hace y la recupera Xtra (sus ajustes y su base de datos), como antes -----
    val guardarCopia = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { carpeta ->
        if (carpeta != null) {
            xtra.backupSettings(carpeta.toString())
            Toast.makeText(context, "Guardando la copia en la carpeta elegida…", Toast.LENGTH_SHORT).show()
        }
    }
    val recuperarCopia = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { archivos ->
        if (archivos.isNotEmpty()) {
            xtra.restoreSettings(
                list = archivos.map { it.toString() },
                networkLibrary = prefs.getString(C.NETWORK_LIBRARY, C.OKHTTP),
                gqlHeaders = TwitchApiHelper.getGQLHeaders(context, true),
                helixHeaders = TwitchApiHelper.getHelixHeaders(context),
            )
        }
    }

    @Composable
    fun propia(cual: Propia, forma: ListItemShapes) = when (cual) {
        Propia.SERVIDOR -> Fila(
            Ico.Servidor, "Audio de mi servidor", estado, forma,
            principal = true,
            punto = if (encendido && conectado == true) LocalPaleta.current.conectado else MaterialTheme.colorScheme.outline,
            pulsar = Pulsar.Alternar(encendido) { quiere ->
                if (quiere && !hayDireccion) {
                    dialogo = Dialogo.Direccion
                } else {
                    repo.servidorActivo = quiere
                    activo = quiere
                    alCambiar()
                }
            },
        ) { Interruptor(encendido) }
        Propia.DIRECCION -> Fila(
            Ico.Enlace, "Dirección del servidor",
            if (hayDireccion) "Guardada · se mantiene aunque lo apagues" else "Sin poner · toca para escribirla",
            forma,
            pulsar = Pulsar.Tocar { dialogo = Dialogo.Direccion },
        ) { Flecha() }
        Propia.CUENTA -> Fila(
            Ico.Persona, "Twitch",
            when {
                sesion && usuario != null -> "Sesión iniciada como $usuario"
                sesion -> "Sesión iniciada"
                else -> "Sin iniciar sesión · toca para entrar"
            },
            forma,
            pulsar = Pulsar.Tocar {
                if (sesion) dialogo = Dialogo.CerrarSesion
                else entrar.launch(Intent(context, LoginActivity::class.java))
            },
        ) { Flecha() }
        // Lo mismo que el ajuste de la tele: los códecs que se piden a Twitch (el 1440p solo llega en HEVC o AV1).
        Propia.CALIDAD_2K -> Fila(
            Ico.Calidad, "1440p cuando lo haya", "Apágalo si el móvil se traba con esa calidad", forma,
            pulsar = Pulsar.Alternar(calidad2k) {
                repo.permitirHevc = it
                calidad2k = it
            },
        ) { Interruptor(calidad2k) }
        Propia.ACTUALIZAR_SOLA -> Fila(
            Ico.Actualizar, "Actualizar sola", "Versión ${Actualizador.actual}", forma,
            pulsar = Pulsar.Alternar(actualizarSola) {
                prefs.edit { putBoolean(C.UPDATE_CHECK_ENABLED, it) }
                actualizarSola = it
                if (it) pedirPermisoDeInstalar(context)
            },
        ) { Interruptor(actualizarSola) }
        Propia.ACERCA_DE -> Fila(
            Ico.Info, "Acerca de Reswitch", "Mvrex · basada en Xtra (AGPL-3.0)", forma,
            pulsar = Pulsar.Tocar { dialogo = Dialogo.AcercaDe },
        ) { Flecha() }
        Propia.TRADUCIR_A -> FilaTraducirA(forma)
    }

    /** Lo que hacía Xtra al cambiar el ajuste, además de guardarlo. `valor`: lo guardado (sí/no o el texto del número). */
    fun efecto(cual: Efecto?, valor: Any) {
        val encendidoAhora = valor == true
        when (cual) {
            null -> Unit
            Efecto.ANCHO_DEL_CHAT -> {
                guardarAnchoDelChat(context, valor.toString())
                alCambiar()
            }
            Efecto.AVISOS_DE_DIRECTOS -> {
                val actividad = context as? Activity
                if (actividad != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ActivityCompat.checkSelfPermission(actividad, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    ActivityCompat.requestPermissions(actividad, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
                }
                xtra.toggleNotifications(
                    enabled = encendidoAhora,
                    networkLibrary = prefs.getString(C.NETWORK_LIBRARY, C.OKHTTP),
                    gqlHeaders = TwitchApiHelper.getGQLHeaders(context, true),
                    helixHeaders = TwitchApiHelper.getHelixHeaders(context),
                )
            }
            Efecto.PERMISO_DE_BLOQUEO -> if (encendidoAhora) {
                val politica = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                val admin = ComponentName(context, DeviceAdminReceiver::class.java)
                if (!politica.isAdminActive(admin)) {
                    context.startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin))
                }
            }
        }
    }

    fun hacer(accion: Accion) {
        when (accion) {
            Accion.BORRAR_BUSQUEDAS -> dialogo = Dialogo.BorrarBusquedas
            Accion.IDIOMAS_DESCARGADOS -> dialogo = Dialogo.Idiomas
            Accion.GUARDAR_COPIA -> try {
                guardarCopia.launch(null)
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(context, "Este móvil no tiene dónde elegir la carpeta", Toast.LENGTH_SHORT).show()
            }
            Accion.RECUPERAR_COPIA -> dialogo = Dialogo.RecuperarCopia
            Accion.BUSCAR_VERSION -> buscarVersion()
            Accion.OLVIDAR_POSICIONES -> dialogo = Dialogo.OlvidarPosiciones
            Accion.IMPORTAR_DESCARGAS -> {
                xtra.importDownloads()
                Toast.makeText(context, "Buscando las descargas guardadas en la app…", Toast.LENGTH_SHORT).show()
            }
            Accion.ADMINISTRADOR_DEL_DISPOSITIVO -> try {
                context.startActivity(Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.DeviceAdminSettings")))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(context, "Este móvil no tiene esa pantalla de Android", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Una fila del catálogo, viva: lee y guarda su ajuste y hace lo que hacía Xtra al cambiarlo. */
    @Composable
    fun fila(a: CatalogoAjustes.Ajuste, de: CatalogoAjustes.Pantalla, forma: ListItemShapes) {
        // Lo de «Listas y pantallas» se ve en las listas de debajo: al volver, se vuelven a crear.
        val avisar = { if (de.rehaceLaDeDebajo) alCambiar() }
        when (a) {
            is CatalogoAjustes.Interruptor -> FilaInterruptor(a, forma) {
                efecto(a.efecto, it)
                avisar()
            }
            is CatalogoAjustes.Eleccion -> FilaEleccion(a, forma) { if (de.rehaceLaDeDebajo || a.rehaceLaDeDebajo) alCambiar() }
            is CatalogoAjustes.Numero -> FilaNumero(a, forma) {
                efecto(a.efecto, it)
                avisar()
            }
            is CatalogoAjustes.Velocidades -> FilaVelocidades(a, forma, avisar)
            is CatalogoAjustes.Hacer -> Fila(a.ico, a.titulo, a.explicacion, forma, pulsar = Pulsar.Tocar { hacer(a.accion) })
            is CatalogoAjustes.Abrir -> Fila(
                a.ico, a.titulo, a.explicacion, forma,
                pulsar = Pulsar.Tocar {
                    buscando = false
                    busqueda = ""
                    pila = pila + a.pantalla.titulo
                },
            ) { Flecha() }
            is CatalogoAjustes.Orden -> Fila(
                null, a.titulo, Pestanas.leer(prefs.getString(a.lista.clave, null), a.lista).filter { it.visible }.joinToString(", ") { it.nombre },
                forma,
                pulsar = Pulsar.Tocar { pestanas = a.lista.clave },
            ) { Flecha() }
            is CatalogoAjustes.Propio -> propia(a.cual, forma)
        }
    }

    // Cada pantalla recuerda hasta dónde se había bajado: al volver de una subpantalla, se sigue donde se estaba.
    val desplazamientos = remember { HashMap<String, ScrollState>() }
    PilaAnimada(pila, atras = { pila = pila.dropLast(1) }, gesto = !buscando) { claves ->
        val pantalla = pantallaDe(claves)
        // La lupa solo vale en la pantalla de arriba; abrirla y cerrarla funde una vista con la otra.
        val conLupa = buscando && claves == pila
        val movimiento = MaterialTheme.motionScheme
        AnimatedContent(
            conLupa,
            transitionSpec = { fadeIn(movimiento.defaultEffectsSpec()) togetherWith fadeOut(movimiento.defaultEffectsSpec()) },
            label = "lupa",
        ) { lupa ->
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(if (lupa) rememberScrollState() else desplazamientos.getOrPut(pantalla.titulo) { ScrollState(0) })
                .padding(bottom = 32.dp),
        ) {
            Row(Modifier.height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    shapes = formasBotonIcono(),
                    onClick = {
                        when {
                            buscando -> {
                                buscando = false
                                busqueda = ""
                            }
                            pila.isEmpty() -> alSalir()
                            else -> pila = pila.dropLast(1)
                        }
                    },
                    modifier = Modifier.size(48.dp).semantics { contentDescription = "Volver" },
                ) {
                    Icono(Ico.Atras, MaterialTheme.colorScheme.onSurface, 24)
                }
                if (lupa) {
                    CampoDeBusqueda(busqueda, { busqueda = it }, Modifier.weight(1f).padding(end = 12.dp))
                } else {
                    Box(Modifier.weight(1f))
                    IconButton(
                        shapes = formasBotonIcono(),
                        onClick = { buscando = true },
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Buscar un ajuste" },
                    ) {
                        Icono(Ico.Buscar, MaterialTheme.colorScheme.onSurface, 24)
                    }
                }
            }
            if (lupa) {
                ResultadosDeBusqueda(busqueda) { e, forma -> fila(e.fila, e.pantalla, forma) }
            } else {
                Text(
                    pantalla.titulo,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp).semantics { heading() },
                )
                Column(Modifier.padding(horizontal = 16.dp)) {
                    pantalla.bloques.forEach { bloque ->
                        Bloque(
                            bloque.titulo,
                            filasVisibles(context, bloque.filas).map { a -> @Composable { forma: ListItemShapes -> fila(a, pantalla, forma) } },
                        )
                    }
                }
            }
        }
        }
    }

    pestanas?.let { clave ->
        Pestanas.porClave(clave)?.let { lista ->
            DialogoPestanas(
                lista,
                alCerrar = { pestanas = null },
                alGuardar = {
                    pestanas = null
                    alCambiar()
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
        Dialogo.CerrarSesion -> DialogoAjustes(
            onDismissRequest = { dialogo = null },
            title = { Text("Cerrar sesión") },
            text = { Text(if (usuario != null) "¿Cerrar la sesión de Twitch de $usuario en este dispositivo?" else "¿Cerrar la sesión de Twitch en este dispositivo?") },
            confirmButton = {
                TextButton(shapes = formasBoton(), onClick = {
                    dialogo = null
                    salir.launch(Intent(context, LoginActivity::class.java))
                }) { Text("Cerrar sesión") }
            },
            dismissButton = { TextButton(shapes = formasBoton(), onClick = { dialogo = null }) { Text("Cancelar") } },
        )
        Dialogo.OlvidarPosiciones -> DialogoAjustes(
            onDismissRequest = { dialogo = null },
            title = { Text("Olvidar dónde te quedaste") },
            text = { Text("Todos los vídeos volverán a empezar desde el principio. ¿Lo borro?") },
            confirmButton = {
                TextButton(shapes = formasBoton(), onClick = {
                    dialogo = null
                    xtra.deletePositions()
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(shapes = formasBoton(), onClick = { dialogo = null }) { Text("Cancelar") } },
        )
        Dialogo.BorrarBusquedas -> DialogoAjustes(
            onDismissRequest = { dialogo = null },
            title = { Text("Borrar las búsquedas") },
            text = { Text("Se olvidan todas las búsquedas recordadas. ¿Las borro?") },
            confirmButton = {
                TextButton(shapes = formasBoton(), onClick = {
                    dialogo = null
                    xtra.deleteRecentSearches()
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(shapes = formasBoton(), onClick = { dialogo = null }) { Text("Cancelar") } },
        )
        Dialogo.RecuperarCopia -> DialogoAjustes(
            onDismissRequest = { dialogo = null },
            title = { Text("Recuperar una copia") },
            text = {
                Text(
                    "Elige a la vez los dos archivos de la copia: el de ajustes (termina en «_preferences.xml») y el de " +
                        "datos («database»). Lo de ahora se sustituye y Reswitch se vuelve a abrir con lo de la copia.",
                )
            },
            confirmButton = {
                TextButton(shapes = formasBoton(), onClick = {
                    dialogo = null
                    try {
                        recuperarCopia.launch(arrayOf("*/*"))
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(context, "Este móvil no tiene dónde elegir los archivos", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Elegir los archivos") }
            },
            dismissButton = { TextButton(shapes = formasBoton(), onClick = { dialogo = null }) { Text("Cancelar") } },
        )
        Dialogo.Idiomas -> DialogoIdiomas(alCerrar = { dialogo = null })
        Dialogo.AcercaDe -> DialogoAjustes(
            onDismissRequest = { dialogo = null },
            title = { Text("Reswitch ${Actualizador.actual}") },
            text = {
                Text(
                    "Recupera el audio que Twitch silencia en los vídeos, desde tu propio servidor. Hecha por Mvrex sobre " +
                        "Xtra, con su misma licencia libre (AGPL-3.0): el código está en GitHub.",
                )
            },
            confirmButton = {
                TextButton(shapes = formasBoton(), onClick = {
                    dialogo = null
                    context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/${Actualizador.REPOSITORIO}".toUri()))
                }) { Text("Ver el código") }
            },
            dismissButton = { TextButton(shapes = formasBoton(), onClick = { dialogo = null }) { Text("Cerrar") } },
        )
        null -> Unit
    }
}

private enum class Dialogo { Direccion, CerrarSesion, OlvidarPosiciones, BorrarBusquedas, RecuperarCopia, Idiomas, AcercaDe }

/**
 * Lo que hacía Xtra al cambiar el ancho del chat: además del tanto por ciento, guarda los píxeles que ocupa con el móvil
 * tumbado (el lado largo de la pantalla), que es lo que lee el reproductor.
 */
private fun guardarAnchoDelChat(context: Context, porCiento: String) {
    val pantalla = context.resources.displayMetrics
    val ancho = (maxOf(pantalla.widthPixels, pantalla.heightPixels) * ((porCiento.toIntOrNull() ?: 30) / 100f)).toInt()
    context.prefs().edit { putInt(C.LANDSCAPE_CHAT_WIDTH, ancho) }
}

/** El campo de la lupa: se abre con el teclado puesto. */
@Composable
private fun CampoDeBusqueda(texto: String, alCambiar: (String) -> Unit, modifier: Modifier) {
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { foco.requestFocus() }
    OutlinedTextField(
        value = texto,
        onValueChange = alCambiar,
        singleLine = true,
        placeholder = { Text("Buscar un ajuste") },
        shape = MaterialTheme.shapes.extraLarge,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier.focusRequester(foco),
    )
}

/** Lo encontrado, agrupado por dónde vive cada fila («Reproductor · Pausar solo»), con las filas de verdad. */
@Composable
private fun ResultadosDeBusqueda(texto: String, fila: @Composable (CatalogoAjustes.Encontrado, ListItemShapes) -> Unit) {
    val context = LocalContext.current
    val encontrado = remember(texto) { CatalogoAjustes.buscar(texto).filter { cumple(context, it.fila.requisito) } }
    Column(Modifier.padding(horizontal = 16.dp)) {
        when {
            texto.isBlank() -> Unit
            encontrado.isEmpty() -> Text(
                "No hay ningún ajuste con «${texto.trim()}»",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
            else -> encontrado.groupBy { it.donde }.forEach { (donde, filas) ->
                // Con la clave de cada fila: al cambiar lo buscado, cada una lee su propio ajuste y no el del hueco anterior.
                Bloque(donde, filas.map { e -> @Composable { forma: ListItemShapes -> key(e.fila) { fila(e, forma) } } })
            }
        }
    }
}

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
    val tacto = LocalHapticFeedback.current
    DialogoAjustes(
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
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            if (comprobando) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                    CircularWavyProgressIndicator(Modifier.size(32.dp))
                    Text("Comprobando…", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                }
            } else {
                TextButton(shapes = formasBoton(), onClick = {
                    comprobando = true
                    alcance.launch {
                        val fallo = repo.cambiarServidor(texto)
                        comprobando = false
                        vibrarGuardar(tacto, fallo == null)
                        if (fallo == null) alGuardar(repo.direccionServidor) else error = fallo
                    }
                }) { Text("Guardar") }
            }
        },
        dismissButton = {
            if (!comprobando) {
                Row {
                    if (repo.direccionServidor.isNotBlank()) {
                        TextButton(shapes = formasBoton(), onClick = {
                            repo.direccionServidor = ""
                            alGuardar("")
                        }) { Text("Quitar") }
                    }
                    TextButton(shapes = formasBoton(), onClick = alCerrar) { Text("Cancelar") }
                }
            }
        },
    )
}
