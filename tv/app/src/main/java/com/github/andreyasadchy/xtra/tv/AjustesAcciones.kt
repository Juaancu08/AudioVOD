package com.github.andreyasadchy.xtra.tv

import android.app.Application
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.github.andreyasadchy.xtra.util.prefs
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import java.util.Locale

/**
 * Lo que hacen algunas filas de los Ajustes del móvil (lote 2 de «Todos los ajustes»): ordenar las pestañas, elegir el
 * idioma de la traducción del chat, descargar idiomas y buscar una versión nueva. Separado de `AjustesActivity` para que
 * no crezca.
 */

/**
 * Ordena las pestañas de una pantalla de la app (`Pestanas`), como el diálogo de Xtra: cuál se abre primero (el
 * círculo), cuáles se ven (el interruptor) y en qué orden (las flechas). Se guarda al pulsar «Guardar».
 */
@Composable
fun DialogoPestanas(lista: Pestanas.Lista, alCerrar: () -> Unit, alGuardar: () -> Unit) {
    val prefs = LocalContext.current.prefs()
    // Se guarda como texto (el mismo formato de Xtra) para que lo que se lleva ordenado siga al girar el móvil.
    var texto by rememberSaveable { mutableStateOf(Pestanas.guardar(Pestanas.leer(prefs.getString(lista.clave, null), lista))) }
    val pestanas = Pestanas.leer(texto, lista)
    DialogoAjustes(
        onDismissRequest = alCerrar,
        title = { Text(lista.titulo) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    if (lista.conPrimera) "El círculo marca la que se abre primero y el interruptor, si se ve. Las flechas cambian el orden."
                    else "Inicio va siempre la primera. El interruptor dice si se ve cada una y las flechas cambian el orden.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                pestanas.forEachIndexed { i, p ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (lista.conPrimera) {
                            RadioButton(
                                selected = p.inicio,
                                onClick = { texto = Pestanas.guardar(Pestanas.deInicio(pestanas, p.clave)) },
                                modifier = Modifier.semantics { contentDescription = "Abrir primero ${p.nombre}" },
                            )
                        }
                        Text(
                            p.nombre, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = if (lista.conPrimera) 4.dp else 12.dp),
                        )
                        Row(
                            Modifier
                                .clip(Reswitch.pildora)
                                .alternar(p.visible) { texto = Pestanas.guardar(Pestanas.visible(pestanas, p.clave, it)) }
                                .semantics { contentDescription = "Se ve ${p.nombre}" }
                                .padding(horizontal = 4.dp),
                        ) { Interruptor(p.visible) }
                        Flechita("Subir ${p.nombre}", -90f, i > 0) { texto = Pestanas.guardar(Pestanas.mover(pestanas, i, -1)) }
                        Flechita("Bajar ${p.nombre}", 90f, i < pestanas.lastIndex) { texto = Pestanas.guardar(Pestanas.mover(pestanas, i, 1)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(shapes = formasBoton(), onClick = {
                prefs.edit { putString(lista.clave, texto) }
                alGuardar()
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(shapes = formasBoton(), onClick = alCerrar) { Text("Cancelar") } },
    )
}

@Composable
private fun Flechita(nombre: String, giro: Float, puede: Boolean, alPulsar: () -> Unit) {
    IconButton(shapes = formasBotonIcono(), onClick = alPulsar, enabled = puede, modifier = Modifier.size(40.dp).semantics { contentDescription = nombre }) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (puede) 1f else 0.3f)
        Box(Modifier.rotate(giro)) { Icono(Ico.Siguiente, color, 20) }
    }
}

/** Los idiomas a los que traduce ML Kit, con su nombre en el idioma del móvil, en orden. */
private fun idiomas(): List<Pair<String, String>> = TranslateLanguage.getAllLanguages()
    .map { it to Locale.forLanguageTag(it).displayLanguage.replaceFirstChar { c -> c.titlecase() } }
    .sortedBy { it.second }

/**
 * «Traducir a»: la misma fila de elegir que las demás, con los idiomas de ML Kit; la clave y el valor de fábrica, los de
 * su fila del catálogo ([fila]).
 */
@Composable
fun FilaTraducirA(fila: CatalogoAjustes.Propio, forma: ListItemShapes) {
    val opciones = remember { idiomas() }
    val a = remember(fila) { CatalogoAjustes.Eleccion(fila.clave!!, fila.titulo, fila.valor!!, opciones) }
    FilaEleccion(a, forma)
}

/**
 * Los idiomas descargados para traducir sin conexión, como en Xtra: los marcados se descargan y los desmarcados se
 * borran del móvil al pulsar «Guardar».
 */
@Composable
fun DialogoIdiomas(alCerrar: () -> Unit) {
    val context = LocalContext.current
    val opciones = remember { idiomas() }
    val gestor = remember { RemoteModelManager.getInstance() }
    var descargados by remember { mutableStateOf<Set<String>?>(null) }
    // Lo marcado, como texto para que siga al girar el móvil; null hasta saber lo que hay descargado.
    var marcadosTexto by rememberSaveable { mutableStateOf<String?>(null) }
    val marcados = marcadosTexto?.split(',')?.filter { it.isNotEmpty() }?.toSet().orEmpty()
    LaunchedEffect(Unit) {
        gestor.getDownloadedModels(TranslateRemoteModel::class.java).addOnSuccessListener { modelos ->
            val l = modelos.map { it.language }.toSet()
            descargados = l
            if (marcadosTexto == null) marcadosTexto = l.joinToString(",")
        }
    }
    DialogoAjustes(
        onDismissRequest = alCerrar,
        title = { Text("Idiomas descargados") },
        text = {
            if (descargados == null) {
                Text("Mirando qué idiomas hay en el móvil…")
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    opciones.forEach { (idioma, nombre) ->
                        val si = idioma in marcados
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(Reswitch.formaOpcion)
                                .toggleable(si, role = Role.Checkbox) { marcadosTexto = (if (it) marcados + idioma else marcados - idioma).joinToString(",") },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = si, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
                            Text(nombre, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(shapes = formasBoton(), enabled = descargados != null, onClick = {
                val antes = descargados.orEmpty()
                (antes - marcados).forEach { gestor.deleteDownloadedModel(TranslateRemoteModel.Builder(it).build()) }
                val nuevos = marcados - antes
                nuevos.forEach { gestor.download(TranslateRemoteModel.Builder(it).build(), DownloadConditions.Builder().build()) }
                if (nuevos.isNotEmpty()) Toast.makeText(context, "Descargando los idiomas elegidos…", Toast.LENGTH_SHORT).show()
                alCerrar()
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(shapes = formasBoton(), onClick = alCerrar) { Text("Cancelar") } },
    )
}

/** Lo que tiene que seguir vivo al girar el móvil en Ajustes: la búsqueda y la descarga de una versión nueva. */
class ModeloAjustes(app: Application) : AndroidViewModel(app) {
    val version = VersionNueva(
        app, viewModelScope,
        "Para actualizarse, Reswitch necesita permiso para instalar apps. Dáselo en los ajustes de Android (Apps → Acceso especial).",
    )
}

/**
 * «Buscar versión nueva ahora»: lo mismo que el botón de la tele (`VersionNueva`), con sus diálogos. Devuelve lo que
 * hay que llamar al pulsar la fila.
 */
@Composable
fun BuscadorDeVersion(version: VersionNueva): () -> Unit {
    val context = LocalContext.current
    // Se está preguntando si instalar la versión encontrada.
    var preguntar by rememberSaveable { mutableStateOf(false) }
    val v = version.nueva
    val progreso = version.progreso
    if (v != null && progreso != null) {
        DialogoAjustes(
            onDismissRequest = {},
            title = { Text("Descargando la ${v.numero}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LinearWavyProgressIndicator(progress = { progreso }, modifier = Modifier.fillMaxWidth())
                    // Sin el tamaño (se supo la versión por la página de GitHub, no por su consulta), solo el porcentaje.
                    if (v.tamano > 0) Text("${Formatter.formatFileSize(context, (progreso * v.tamano).toLong())} de ${Formatter.formatFileSize(context, v.tamano)}")
                    else Text("${(progreso * 100).toInt()} %")
                }
            },
            confirmButton = { TextButton(shapes = formasBoton(), onClick = version::cancelar) { Text("Cancelar") } },
        )
    } else if (v != null && preguntar) {
        DialogoAjustes(
            onDismissRequest = { preguntar = false },
            title = { Text("Hay una versión nueva") },
            text = { Text("La ${v.numero} (tienes la ${Actualizador.actual}). Al instalarse, Reswitch se cerrará: vuelve a abrirla.") },
            confirmButton = {
                TextButton(shapes = formasBoton(), onClick = {
                    preguntar = false
                    version.instalar()
                }) { Text("Actualizar") }
            },
            dismissButton = { TextButton(shapes = formasBoton(), onClick = { preguntar = false }) { Text("Ahora no") } },
        )
    }
    return {
        Toast.makeText(context, "Buscando…", Toast.LENGTH_SHORT).show()
        version.buscar { nueva, motivo ->
            when {
                motivo != null -> Toast.makeText(context, motivo, Toast.LENGTH_LONG).show()
                nueva != null -> preguntar = true
                else -> Toast.makeText(context, "Tienes la última versión (${Actualizador.actual})", Toast.LENGTH_LONG).show()
            }
        }
    }
}
