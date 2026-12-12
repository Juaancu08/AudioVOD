package com.github.andreyasadchy.xtra.tv

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.github.andreyasadchy.xtra.tv.AccesoServidor.Estado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

/** El título de la pantalla, que es también su clave en la pila de Ajustes (`AjustesActivity`). */
const val PANTALLA_APARATOS = "Servidor y aparatos"

/**
 * Lo que se sabe del servidor: lo usan la cabecera y el Inicio (`DatosInicio.servidor`), la fila «Audio de mi servidor»
 * y «Servidor y aparatos». Se calcula solo con [servidorDentro] y [servidorTrasFallo] (R22: antes, el Inicio y Ajustes
 * lo decían cada uno a su manera).
 */
class EstadoDelServidor(val estado: Estado, val resumen: AccesoServidor.Resumen, val grabador: JSONObject?, val cuenta: String)

/** El servidor ha dado [grabaciones] grabaciones: con `estado.json`, lo que se dice de él. */
suspend fun servidorDentro(repo: Repositorio, grabaciones: Int): EstadoDelServidor {
    val e = repo.estadoGrabador()
    return EstadoDelServidor(
        Estado.DENTRO, AccesoServidor.resumen(Estado.DENTRO, "", e, grabaciones, System.currentTimeMillis() / 1000), e,
        repo.acceso().cuenta,
    )
}

/** No se han podido pedir las grabaciones: lo que se dice según cómo fue la última entrada. */
fun servidorTrasFallo(repo: Repositorio): EstadoDelServidor {
    val a = repo.acceso()
    val estado = AccesoServidor.trasFallo(a.estado)
    return EstadoDelServidor(estado, AccesoServidor.resumen(estado, a.detalle, null, 0, System.currentTimeMillis() / 1000), null, a.cuenta)
}

/**
 * Comprueba el servidor (los Ajustes del móvil, que son otra actividad): pide las grabaciones y `estado.json`. No fuerza
 * la entrada (el límite de la puerta es el de toda la casa): tras un fallo, `Puerta` espera sus 10 minutos. La tele no
 * lo usa: enseña lo que ya sabe su Inicio.
 */
suspend fun comprobarServidor(context: Context, repo: Repositorio): EstadoDelServidor {
    val n = try {
        IndiceServidor.grabaciones(context, nuevo = true).size
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        return servidorTrasFallo(repo)
    }
    return servidorDentro(repo, n)
}

/**
 * «Servidor y aparatos» (Ajustes del móvil), como la propuesta aprobada en Design (lámina `Aparatos`): el estado del
 * servidor, la cuenta con la que se entró y los aparatos con acceso de las dos cuentas, cada uno con su papelera (menos
 * este). La dirección no se enseña ni se cambia aquí: va dentro de la app. [estado]: null mientras se comprueba.
 */
@Composable
fun ServidorYAparatos(
    repo: Repositorio,
    estado: EstadoDelServidor?,
) {
    val tacto = LocalHapticFeedback.current
    val alcance = rememberCoroutineScope()
    var aparatos by remember { mutableStateOf<List<AccesoServidor.Aparato>?>(null) }
    var falloLista by remember { mutableStateOf(false) }
    var pregunta by rememberSaveable { mutableStateOf<String?>(null) } // el id del aparato que se va a quitar
    val dentro = estado?.estado == Estado.DENTRO

    LaunchedEffect(dentro) {
        if (!dentro) return@LaunchedEffect
        aparatos = try {
            repo.aparatos().also { falloLista = false }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            falloLista = true
            null
        }
    }

    Column(Modifier.padding(horizontal = 16.dp)) {
        // ----- Servidor -----
        val r = estado?.resumen
        val datos = estado?.grabador?.takeIf { dentro && r?.bien == true }
        val ahora = System.currentTimeMillis() / 1000
        Bloque(
            "Servidor",
            listOfNotNull(
                @Composable { forma: ListItemShapes ->
                    Fila(
                        Ico.Servidor, r?.titulo ?: "Comprobando…", r?.detalle, forma,
                        principal = true,
                        punto = when (r?.bien) {
                            true -> LocalPaleta.current.conectado
                            false -> MaterialTheme.colorScheme.error
                            null -> null
                        },
                        pulsar = Pulsar.Tocar {},
                    )
                },
                datos?.let { AccesoServidor.espacio(it) }?.let { texto ->
                    @Composable { forma: ListItemShapes -> Fila(Ico.Disco, "Espacio libre", texto, forma, pulsar = Pulsar.Tocar {}) }
                },
                datos?.let { AccesoServidor.encendido(it, ahora) }?.let { texto ->
                    @Composable { forma: ListItemShapes -> Fila(Ico.Reloj, "Encendido sin parar", texto, forma, pulsar = Pulsar.Tocar {}) }
                },
            ),
        )

        // ----- Tu cuenta -----
        if (estado != null) {
            val (titulo, detalle) = AccesoServidor.cuenta(estado.estado, estado.cuenta)
            Bloque("Tu cuenta", listOf { forma -> Fila(Ico.Persona, titulo, detalle, forma, pulsar = Pulsar.Tocar {}) })
        }

        // ----- Los aparatos, solo con acceso -----
        val lista = aparatos
        if (dentro && lista != null) {
            AccesoServidor.porCuenta(lista, estado?.cuenta.orEmpty()).forEachIndexed { i, (cuenta, deEsta) ->
                Bloque(
                    if (i == 0) "Tus aparatos" else "De $cuenta",
                    deEsta.map { a -> @Composable { forma: ListItemShapes -> FilaAparato(a, ahora, forma) { pregunta = a.id } } },
                )
            }
            Text(
                "Cada aparato entra solo, con la sesión de Twitch que ya tiene. Si quitas uno y en él sigue abierta la " +
                    "sesión de Twitch, volverá a entrar: para que no vuelva, cierra también esa sesión en Twitch.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp),
            )
        } else if (dentro && falloLista) {
            Text(
                "No se pudo leer la lista de aparatos. Vuelve a abrir esta pantalla para intentarlo otra vez.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp),
            )
        }
    }

    val elegido = aparatos?.firstOrNull { it.id == pregunta }
    if (elegido != null) {
        DialogoAjustes(
            onDismissRequest = { pregunta = null },
            title = { Text("¿Quitar el acceso de ${elegido.nombre}?") },
            text = { Text("Dejará de sonar en él el audio de tu servidor hasta que vuelva a entrar con Twitch.") },
            confirmButton = {
                TextButton(shapes = formasBoton(), onClick = {
                    pregunta = null
                    alcance.launch {
                        val bien = try {
                            repo.quitarAparato(elegido.id)
                            aparatos = aparatos?.filterNot { it.id == elegido.id }
                            true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            false
                        }
                        vibrarGuardar(tacto, bien)
                    }
                }) { Text("Quitar") }
            },
            dismissButton = { TextButton(shapes = formasBoton(), onClick = { pregunta = null }) { Text("Cancelar") } },
        )
    }
}

/** Un aparato: su icono, su nombre, «Este aparato» y cuándo se usó; la papelera, en todos menos en este. */
@Composable
private fun FilaAparato(a: AccesoServidor.Aparato, ahora: Long, forma: ListItemShapes, quitar: () -> Unit) {
    val ico = when (a.tipo) {
        AccesoServidor.Tipo.MOVIL -> Ico.Movil
        AccesoServidor.Tipo.TELE -> Ico.Tele
        AccesoServidor.Tipo.PC -> Ico.Ordenador
        AccesoServidor.Tipo.OTRO -> Ico.Servidor
    }
    val uso = AccesoServidor.hace(a.uso, ahora)
    Fila(
        ico, a.nombre, uso, forma,
        pulsar = Pulsar.Tocar { if (!a.este) quitar() },
    ) {
        if (a.este) {
            Box(
                Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
            ) { Text("Este aparato", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer) }
        } else {
            IconButton(onClick = quitar, modifier = Modifier.semantics { contentDescription = "Quitar el acceso de ${a.nombre}" }) {
                Row(verticalAlignment = Alignment.CenterVertically) { Icono(Ico.Papelera, MaterialTheme.colorScheme.onSurfaceVariant, 22) }
            }
        }
    }
}
