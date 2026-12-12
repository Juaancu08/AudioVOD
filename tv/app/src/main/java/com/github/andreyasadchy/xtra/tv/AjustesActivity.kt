package com.github.andreyasadchy.xtra.tv

import android.Manifest
import android.app.Activity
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.ViewModelProvider
import com.github.andreyasadchy.xtra.util.applyTheme
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Accion
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Efecto
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Propia
import com.github.andreyasadchy.xtra.ui.login.LoginActivity
import com.github.andreyasadchy.xtra.ui.main.MainActivity
import com.github.andreyasadchy.xtra.ui.settings.SettingsViewModel
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.tokenPrefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

/** Las pantallas a las que se puede entrar desde la principal, por su título (es lo que se guarda al girar el móvil). */
private val SUBPANTALLAS = CatalogoAjustes.PANTALLAS.filter { it !== CatalogoAjustes.PRINCIPAL }

/**
 * Ajustes, con todo lo que hacen sus filas. Los mismos en el móvil (`AjustesActivity`) y en la tele (`AjustesDeLaTele`,
 * con `tele`): allí se pintan para el mando, sin la lupa, y la cuenta y la versión nueva son las de la tele.
 */
@Composable
internal fun PantallaAjustes(
    vuelta: Int,
    xtra: SettingsViewModel,
    version: VersionNueva,
    alSalir: () -> Unit,
    alCambiar: () -> Unit,
    alCambiarCuenta: () -> Unit,
    tele: AjustesEnLaTele? = null,
    /** Abrir ya en «Servidor y aparatos» (el aviso «Sin conexión» del Inicio del móvil). */
    abrirEnAparatos: Boolean = false,
) {
    val context = LocalContext.current
    val repo = remember { Repositorio(context.applicationContext) }
    val prefs = remember { context.prefs() }
    var dialogo by rememberSaveable { mutableStateOf<Dialogo?>(null) }

    // ----- Las subpantallas: se entra con «Abrir» y se sale con la flecha o el gesto de atrás (`PilaAnimada`) -----
    var pila by rememberSaveable { mutableStateOf(if (abrirEnAparatos) listOf(PANTALLA_APARATOS) else listOf()) }
    // La fila que abrió cada subpantalla y, al volver, la que tiene que recuperar el foco (en la tele, con el mando).
    var abiertaDesde by rememberSaveable { mutableStateOf(listOf<String>()) }
    val volverAFila = remember { mutableStateOf<String?>(null) }
    // En la tele, el foco va a la lista al entrar en una subpantalla o al volver de ella, no al abrir la pestaña.
    var hayQueEnfocar by remember { mutableStateOf(false) }
    fun volverAtras() {
        pila = pila.dropLast(1)
        volverAFila.value = abiertaDesde.lastOrNull()
        abiertaDesde = abiertaDesde.dropLast(1)
    }
    fun pantallaDe(claves: List<String>) =
        claves.lastOrNull()?.let { t -> SUBPANTALLAS.firstOrNull { it.titulo == t } } ?: CatalogoAjustes.PRINCIPAL

    // ----- El buscador (la lupa): se abre a pantalla completa encima de todo; atrás lo cierra (`BuscadorDeAjustes`) -----
    val busqueda = rememberSearchBarState()
    val textoBuscado = rememberTextFieldState()
    val alcance = rememberCoroutineScope()

    // ----- Servidor -----
    val direccion = repo.direccionServidor
    var activo by preferencia(prefs, Repositorio.SERVIDOR_ACTIVO) { repo.servidorActivo }
    var comprobadoAqui by remember { mutableStateOf<EstadoDelServidor?>(null) }
    // En la tele, lo que ya sabe su Inicio (lo mismo que dice la cabecera); en el móvil, Ajustes es otra actividad y lo
    // comprueba al abrir, al volver a la app y al entrar en «Servidor y aparatos» (mientras, se ve lo de antes).
    val comprobado = if (tele != null) tele.servidor else comprobadoAqui
    val enAparatos = pila.lastOrNull() == PANTALLA_APARATOS
    LaunchedEffect(direccion, activo) { comprobadoAqui = null }
    LaunchedEffect(direccion, activo, vuelta, enAparatos) {
        // vuelta es 0 hasta el primer onResume, que llega enseguida.
        if (tele != null || vuelta == 0 || direccion.isBlank() || !activo) return@LaunchedEffect
        comprobadoAqui = comprobarServidor(context, repo)
    }
    val hayDireccion = direccion.isNotBlank()
    val encendido = activo && hayDireccion
    val estado = when {
        !hayDireccion -> AccesoServidor.SIN_CONFIGURAR
        !activo -> AccesoServidor.APAGADO.linea
        else -> comprobado?.resumen?.linea ?: "Comprobando…"
    }

    // ----- Cuenta de Twitch -----
    val sesion = tele?.let { it.usuario != null } ?: remember(vuelta) {
        !TwitchApiHelper.getGQLHeaders(context, true)[C.HEADER_TOKEN].isNullOrBlank() ||
            !TwitchApiHelper.getHelixHeaders(context)[C.HEADER_TOKEN].isNullOrBlank()
    }
    val usuario = if (tele != null) tele.usuario else remember(vuelta) { context.tokenPrefs().getString(C.USERNAME, null) }
    val entrar = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) alCambiarCuenta()
    }
    val salir = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { alCambiarCuenta() }

    // ----- Las filas hechas a mano -----
    var actualizarSola by preferencia(prefs, C.UPDATE_CHECK_ENABLED) { prefs.getBoolean(C.UPDATE_CHECK_ENABLED, true) }
    var calidad2k by preferencia(prefs, C.TOKEN_SUPPORTED_CODECS) { repo.permitirHevc }
    val buscarVersion = BuscadorDeVersion(version)
    var pestanas by rememberSaveable { mutableStateOf<String?>(null) } // la clave de la lista que se está ordenando

    // ----- Copia de seguridad: la guarda Xtra (sus ajustes y su base de datos); la recupera `RecuperarCopia` -----
    val guardarCopia = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { carpeta ->
        if (carpeta != null) {
            xtra.backupSettings(carpeta.toString())
            Toast.makeText(context, "Guardando la copia en la carpeta elegida…", Toast.LENGTH_SHORT).show()
        }
    }
    val recuperarCopia = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { archivos ->
        if (archivos.isNotEmpty()) alcance.launch {
            val plan = withContext(Dispatchers.IO) { RecuperarCopia.leer(context, archivos) }
            when (plan) {
                is RecuperarCopia.Plan.No -> Toast.makeText(context, plan.motivo, Toast.LENGTH_LONG).show()
                is RecuperarCopia.Plan.Recuperar -> {
                    Toast.makeText(context, "Recuperando la copia…", Toast.LENGTH_SHORT).show()
                    try {
                        withContext(Dispatchers.IO) { RecuperarCopia.recuperar(context, plan) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(context, "No se pudo leer la copia. Vuelve a intentarlo.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    @Composable
    fun propia(a: CatalogoAjustes.Propio, forma: ListItemShapes) = when (a.cual) {
        Propia.SERVIDOR -> Fila(
            Ico.Servidor, "Audio de mi servidor", estado, forma,
            principal = true,
            // En la tele, el punto del mismo color que el estado de la cabecera: verde si va bien, rojo si no.
            punto = when {
                encendido && comprobado?.resumen?.bien == true -> LocalPaleta.current.conectado
                tele != null && encendido && comprobado?.resumen?.bien == false -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.outline
            },
            pulsar = Pulsar.Alternar(encendido) { quiere ->
                if (hayDireccion) {
                    repo.servidorActivo = quiere
                    activo = quiere
                    alCambiar()
                }
            },
        ) { Interruptor(encendido) }
        Propia.APARATOS -> Fila(
            Ico.Movil, PANTALLA_APARATOS, "Estado, tu cuenta y los aparatos con acceso", forma,
            pulsar = Pulsar.Tocar {
                if (busqueda.currentValue == SearchBarValue.Expanded) alcance.launch { busqueda.animateToCollapsed() }
                pila = pila + PANTALLA_APARATOS
            },
        ) { Flecha() }
        Propia.CUENTA -> Fila(
            Ico.Persona, "Twitch",
            when {
                // En la tele, como en `TeleAjustes`, para qué sirve; y se entra con OK, no tocando.
                sesion && usuario != null -> "Sesión iniciada como $usuario" + if (tele != null) " · para 1440p y tus canales" else ""
                sesion -> "Sesión iniciada"
                tele != null -> "Sin iniciar sesión · pulsa OK para entrar"
                else -> "Sin iniciar sesión · toca para entrar"
            },
            forma,
            pulsar = Pulsar.Tocar {
                when {
                    sesion -> dialogo = Dialogo.CerrarSesion
                    // En la tele se entra con el código de twitch.tv/activate.
                    tele != null -> tele.entrar()
                    else -> entrar.launch(Intent(context, LoginActivity::class.java))
                }
            },
        ) { Flecha() }
        // Lo mismo que el ajuste de la tele: los códecs que se piden a Twitch (el 1440p solo llega en HEVC o AV1).
        Propia.CALIDAD_2K -> Fila(
            Ico.Calidad, "1440p cuando lo haya",
            if (tele != null) "Apágalo solo si el vídeo va a saltos en esta tele" else "Apágalo si el móvil se traba con esa calidad",
            forma,
            pulsar = Pulsar.Alternar(calidad2k) {
                repo.permitirHevc = it
                calidad2k = it
            },
        ) { Interruptor(calidad2k) }
        Propia.ACTUALIZAR_SOLA -> Fila(
            Ico.Actualizar, "Actualizar sola",
            ActualizacionSola.lista?.takeIf { actualizarSola }?.let { "Versión ${Actualizador.actual} · la $it se instala al salir" } ?: "Versión ${Actualizador.actual}",
            forma,
            pulsar = Pulsar.Alternar(actualizarSola) {
                prefs.edit { putBoolean(C.UPDATE_CHECK_ENABLED, it) }
                actualizarSola = it
                if (it) pedirPermisoDeInstalar(context)
            },
        ) { Interruptor(actualizarSola) }
        // Solo en la pestaña Ajustes de la tele: desde Xtra clásico (que abre esta actividad) ya se está en él.
        Propia.XTRA_CLASICO -> if (tele != null) Fila(
            Ico.Tele, "Xtra clásico", "La interfaz original de Xtra: descargas, marcadores y escribir en el chat", forma,
            pulsar = Pulsar.Tocar { context.startActivity(Intent(context, MainActivity::class.java)) },
        ) { Flecha() } else Unit
        Propia.ACERCA_DE -> Fila(
            Ico.Info, "Acerca de Reswitch", "Mvrex · basada en Xtra (AGPL-3.0)" + if (tele != null) " · código en GitHub" else "", forma,
            pulsar = Pulsar.Tocar { dialogo = Dialogo.AcercaDe },
        ) { Flecha() }
        Propia.TRADUCIR_A -> FilaTraducirA(a, forma)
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
            Efecto.PERMISO_DE_BLOQUEO -> if (encendidoAhora && !PermisoBloqueo.dado(context)) PermisoBloqueo.pedir(context)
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
                a.ico, a.titulo, if (tele != null) a.enLaTele ?: a.explicacion else a.explicacion, forma,
                pulsar = Pulsar.Tocar {
                    if (busqueda.currentValue == SearchBarValue.Expanded) alcance.launch { busqueda.animateToCollapsed() }
                    pila = pila + a.pantalla.titulo
                    abiertaDesde = abiertaDesde + "${de.titulo}/${a.titulo}"
                    hayQueEnfocar = true
                },
            ) { Flecha() }
            is CatalogoAjustes.Orden -> Fila(
                null, a.titulo, Pestanas.leer(prefs.getString(a.lista.clave, null), a.lista).filter { it.visible }.joinToString(", ") { it.nombre },
                forma,
                pulsar = Pulsar.Tocar { pestanas = a.lista.clave },
            ) { Flecha() }
            is CatalogoAjustes.Propio -> propia(a, forma)
        }
    }

    /** Lo de dentro de una pantalla: «Servidor y aparatos» o los bloques del catálogo. */
    @Composable
    fun cuerpo(claves: List<String>) {
        val pantalla = pantallaDe(claves)
        if (claves.lastOrNull() == PANTALLA_APARATOS) {
            val sin = AccesoServidor.Estado.SIN_SERVIDOR
            val enPantalla = when {
                !hayDireccion -> EstadoDelServidor(sin, AccesoServidor.resumen(sin, "", null, 0, 0), null, "")
                !activo -> EstadoDelServidor(sin, AccesoServidor.APAGADO, null, "")
                else -> comprobado
            }
            ServidorYAparatos(repo, enPantalla)
        } else Column(if (tele != null) Modifier else Modifier.padding(horizontal = 16.dp)) {
            pantalla.bloques.forEach { bloque ->
                Bloque(
                    bloque.titulo,
                    filasVisibles(context, bloque.filas).map { a -> @Composable { forma: ListItemShapes -> fila(a, pantalla, forma) } },
                )
            }
        }
    }

    // Cada pantalla recuerda hasta dónde se había bajado y si su título estaba encogido: al volver de una subpantalla,
    // se sigue donde se estaba.
    val desplazamientos = remember { HashMap<String, ScrollState>() }
    val barras = remember { HashMap<String, TopAppBarState>() }
    PilaAnimada(pila, atras = ::volverAtras) { claves ->
        val titulo = if (claves.lastOrNull() == PANTALLA_APARATOS) PANTALLA_APARATOS else pantallaDe(claves).titulo
        val desplazamiento = desplazamientos.getOrPut(titulo) { ScrollState(0) }
        if (tele != null) {
            PantallaDeAjustesTele(
                titulo = titulo,
                volverA = if (claves.isEmpty()) null else pantallaDe(claves.dropLast(1)).titulo,
                desplazamiento = desplazamiento,
                // Al volver, el foco lo pide la fila de la que se salió (`LocalVolverAFila`).
                pedirFoco = hayQueEnfocar && claves == pila && volverAFila.value == null,
            ) {
                CompositionLocalProvider(LocalVolverAFila provides volverAFila, LocalPantallaTele provides titulo) { cuerpo(claves) }
            }
        } else PantallaDeAjustes(
            titulo = titulo,
            estadoBarra = barras.getOrPut(titulo) { TopAppBarState(-Float.MAX_VALUE, 0f, 0f) },
            desplazamiento = desplazamiento,
            alVolver = { if (pila.isEmpty()) alSalir() else volverAtras() },
            acciones = {
                // El buscador crece desde la lupa de la pantalla de arriba; la de debajo (en el gesto de atrás), solo la dibuja.
                LupaDeAjustes(busqueda, activa = claves == pila)
            },
        ) { cuerpo(claves) }
    }

    if (tele == null) {
        BuscadorDeAjustes(busqueda, textoBuscado) { texto ->
            ResultadosDeBusqueda(texto) { e, forma -> fila(e.fila, e.pantalla, forma) }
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
        Dialogo.CerrarSesion -> DialogoAjustes(
            onDismissRequest = { dialogo = null },
            title = { Text("Cerrar sesión") },
            text = { Text(if (usuario != null) "¿Cerrar la sesión de Twitch de $usuario en este dispositivo?" else "¿Cerrar la sesión de Twitch en este dispositivo?") },
            confirmButton = {
                TextButton(shapes = formasBoton(), onClick = {
                    dialogo = null
                    if (tele != null) tele.cerrarSesion() else salir.launch(Intent(context, LoginActivity::class.java))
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

private enum class Dialogo { CerrarSesion, OlvidarPosiciones, BorrarBusquedas, RecuperarCopia, Idiomas, AcercaDe }

/**
 * Lo que hacía Xtra al cambiar el ancho del chat: además del tanto por ciento, guarda los píxeles que ocupa con el móvil
 * tumbado (el lado largo de la pantalla), que es lo que lee el reproductor.
 */
private fun guardarAnchoDelChat(context: Context, porCiento: String) {
    val pantalla = context.resources.displayMetrics
    val ancho = (maxOf(pantalla.widthPixels, pantalla.heightPixels) * ((porCiento.toIntOrNull() ?: 30) / 100f)).toInt()
    context.prefs().edit { putInt(C.LANDSCAPE_CHAT_WIDTH, ancho) }
}

/** Lo encontrado, agrupado por dónde vive cada fila («Reproductor · Pausar solo»), con las filas de verdad. */
@Composable
private fun ResultadosDeBusqueda(texto: String, fila: @Composable (CatalogoAjustes.Encontrado, ListItemShapes) -> Unit) {
    val context = LocalContext.current
    val encontrado = remember(texto) { CatalogoAjustes.buscar(texto).filter { cumple(context, it.fila.requisito) } }
    Column(Modifier.padding(horizontal = 16.dp)) {
        when {
            texto.isBlank() -> Text(
                "Escribe el nombre de un ajuste o lo que hace: «pausa», «emotes», «tema»… Busca en todos, sin importar " +
                    "tildes ni mayúsculas.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
            encontrado.isEmpty() -> Text(
                "Ningún ajuste tiene «${texto.trim()}».",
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

