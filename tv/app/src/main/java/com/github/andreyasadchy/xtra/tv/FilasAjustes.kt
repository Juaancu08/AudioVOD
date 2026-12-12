package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Ajuste
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Eleccion
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Interruptor
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Numero
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Requisito
import com.github.andreyasadchy.xtra.tv.CatalogoAjustes.Velocidades
import com.github.andreyasadchy.xtra.util.prefs
import java.math.BigDecimal

/**
 * Las piezas de los Ajustes del móvil (`docs/DISENO.md`, «Ajustes, por bloques»): el bloque, la fila, el interruptor, y
 * las filas que salen del catálogo (`CatalogoAjustes`) con sus diálogos. Cada fila lee y guarda su ajuste en la misma
 * clave que Xtra.
 */

/**
 * Un apartado: su título en gris y sus filas pegadas, redondeadas por fuera y casi rectas por dentro (la lista
 * segmentada de Material). Al pulsar una fila, sus uniones se redondean un poco.
 */
@Composable
fun Bloque(titulo: String, filas: List<@Composable (ListItemShapes) -> Unit>) {
    if (filas.isEmpty()) return
    if (LocalAjustesTele.current) {
        TituloBloqueTele(titulo)
        Column(verticalArrangement = Arrangement.spacedBy(Reswitch.separacionFilas)) {
            filas.forEachIndexed { i, fila ->
                val forma = formaEnBloque(i, filas.size)
                fila(ListItemShapes(forma, forma, forma, forma, forma, forma))
            }
        }
        return
    }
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
            val forma = RoundedCornerShape(topStart = arriba, topEnd = arriba, bottomStart = abajo, bottomEnd = abajo)
            val pulsada = Reswitch.radioPulsado
            val alPulsar = RoundedCornerShape(
                topStart = maxOf(arriba, pulsada), topEnd = maxOf(arriba, pulsada),
                bottomStart = maxOf(abajo, pulsada), bottomEnd = maxOf(abajo, pulsada),
            )
            // Normal, elegida, pulsada, con foco, con el ratón encima y arrastrada: solo cambia al pulsar o arrastrar.
            fila(ListItemShapes(forma, forma, alPulsar, forma, forma, alPulsar))
        }
    }
}

/** Qué hace una fila al pulsarla: abrir algo o cambiar su interruptor. */
sealed interface Pulsar {
    class Tocar(val alTocar: () -> Unit) : Pulsar
    class Alternar(val encendido: Boolean, val alCambiar: (Boolean) -> Unit) : Pulsar
}

/**
 * Una fila de Ajustes (`SegmentedListItem` de Material): icono gris (si lo lleva), nombre, explicación (con un punto de
 * color si lo lleva) y lo de la derecha. Con `Pulsar.Alternar`, la fila entera es el interruptor (`comoInterruptor`).
 */
@Composable
fun Fila(
    ico: Ico?,
    titulo: String,
    detalle: String?,
    forma: ListItemShapes,
    principal: Boolean = false,
    punto: Color? = null,
    pulsar: Pulsar,
    final: @Composable () -> Unit = {},
) {
    if (LocalAjustesTele.current) {
        FilaTele(ico, titulo, detalle, forma.shape as? CornerBasedShape ?: formaEnBloque(0, 1), punto, pulsar, final)
        return
    }
    val c = MaterialTheme.colorScheme
    val tacto = LocalHapticFeedback.current
    // La variante con «checked» de Material se anuncia como casilla: el interruptor se dice con `comoInterruptor`.
    val (alTocar, interruptor) = when (pulsar) {
        is Pulsar.Tocar -> pulsar.alTocar to Modifier
        is Pulsar.Alternar -> {
            val cambiar = { vibrarAlternar(tacto, !pulsar.encendido); pulsar.alCambiar(!pulsar.encendido) }
            cambiar to Modifier.comoInterruptor(pulsar.encendido)
        }
    }
    SegmentedListItem(
        onClick = alTocar,
        shapes = forma,
        modifier = Modifier.fillMaxWidth().heightIn(min = if (principal) 88.dp else 72.dp).then(interruptor),
        leadingContent = ico?.let {
            { Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { Icono(it, c.onSurfaceVariant, 22) } }
        },
        trailingContent = final,
        supportingContent = detalle?.let {
            {
                val estilo = MaterialTheme.typography.bodyMedium
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // El punto, centrado en la primera línea (con la letra grande, el texto ocupa varias).
                    if (punto != null) {
                        Box(Modifier.height(with(LocalDensity.current) { estilo.lineHeight.toDp() }), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(punto))
                        }
                    }
                    Text(it, style = estilo, color = c.onSurfaceVariant)
                }
            }
        },
        colors = ListItemDefaults.segmentedColors(
            containerColor = c.surfaceContainer,
            contentColor = c.onSurface,
            leadingContentColor = c.onSurfaceVariant,
            trailingContentColor = c.onSurfaceVariant,
            supportingContentColor = c.onSurfaceVariant,
        ),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            titulo,
            style = if (principal) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            color = c.onSurface,
        )
    }
}

/** El toque corto al encender y el otro al apagar (`docs/DISENO.md`). */
fun vibrarAlternar(tacto: HapticFeedback, encendido: Boolean) =
    tacto.performHapticFeedback(if (encendido) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)

/** Al guardar algo escrito (la dirección del servidor, un número): un toque de «hecho» o uno de «no» si está mal. */
fun vibrarGuardar(tacto: HapticFeedback, bien: Boolean) =
    tacto.performHapticFeedback(if (bien) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)

/** Cómo se anuncia un interruptor al lector de pantalla: el papel y si está encendido. La única forma, para todos. */
fun Modifier.comoInterruptor(encendido: Boolean) = semantics {
    role = Role.Switch
    toggleableState = ToggleableState(encendido)
}

/**
 * Lo que hace de interruptor un trozo de una fila que no es una fila de Ajustes (las pestañas): la pulsación lo cambia,
 * se anuncia como las filas (`comoInterruptor`) y vibra como ellas (`vibrarAlternar`).
 */
@Composable
fun Modifier.alternar(encendido: Boolean, alCambiar: (Boolean) -> Unit): Modifier {
    val tacto = LocalHapticFeedback.current
    return comoInterruptor(encendido).clickable {
        vibrarAlternar(tacto, !encendido)
        alCambiar(!encendido)
    }
}

/** El interruptor de la guía: lo pulsa la fila entera, así que él solo enseña el estado (con el tic si está encendido). */
@Composable
fun Interruptor(encendido: Boolean) {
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
fun Flecha() = Icono(
    Ico.Siguiente,
    if (LocalAjustesTele.current && LocalFilaEnfocada.current) Col.Texto2Foco else MaterialTheme.colorScheme.onSurfaceVariant,
    20,
)

/** Un diálogo de Ajustes, con el fondo de diálogo de la paleta en uso (`Paleta.dialogo`). */
@Composable
fun DialogoAjustes(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) = AlertDialog(
    onDismissRequest = onDismissRequest,
    confirmButton = confirmButton,
    dismissButton = dismissButton,
    title = title,
    text = text,
    containerColor = LocalPaleta.current.dialogo,
)

/** Si este aparato tiene lo que la fila necesita (como Xtra, que esconde lo que no se puede usar). */
fun cumple(context: Context, requisito: Requisito?): Boolean {
    if (requisito == null) return true
    val tele = TemaMovil.esTele(context)
    // En la tele no sale lo que solo sirve en el móvil: la misma regla que vigila `AjustesTeleTest` (`seVeEnLaTele`).
    if (tele && requisito.soloMovil) return false
    return when (requisito) {
        Requisito.VENTANA_FLOTANTE -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        Requisito.ANDROID_9, Requisito.MOVIL_ANDROID_9 -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        Requisito.MOVIL_ANDROID_12 -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        Requisito.ARM64 -> Build.SUPPORTED_64_BIT_ABIS.firstOrNull() == "arm64-v8a"
        Requisito.MOVIL -> true
        Requisito.TELE -> tele
    }
}

/**
 * El valor guardado en [clave], al día si cambia en otro sitio (la misma fila desde la lupa, encima de esta pantalla):
 * así lo que se ve es siempre lo guardado. [leer] lo lee de [prefs].
 */
@Composable
fun <T> preferencia(prefs: SharedPreferences, clave: String?, leer: () -> T): MutableState<T> {
    val estado = remember(prefs, clave) { mutableStateOf(leer()) }
    DisposableEffect(prefs, clave) {
        val oyente = SharedPreferences.OnSharedPreferenceChangeListener { _, cambiada ->
            if (cambiada == clave) estado.value = leer()
        }
        prefs.registerOnSharedPreferenceChangeListener(oyente)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(oyente) }
    }
    return estado
}

/** Un interruptor del catálogo. `alCambiar` hace lo que Xtra hacía además de guardarlo (`Efecto`). */
@Composable
fun FilaInterruptor(a: Interruptor, forma: ListItemShapes, alCambiar: (Boolean) -> Unit) {
    val prefs = LocalContext.current.prefs()
    var encendido by preferencia(prefs, a.clave) { prefs.getBoolean(a.clave, a.encendido) }
    Fila(
        a.ico, a.titulo, a.explicacion, forma,
        pulsar = Pulsar.Alternar(encendido) {
            prefs.edit { putBoolean(a.clave, it) }
            encendido = it
            alCambiar(it)
        },
    ) { Interruptor(encendido) }
}

/** Una elección: la fila enseña la elegida y abre la lista. */
@Composable
fun FilaEleccion(a: Eleccion, forma: ListItemShapes, alCambiar: () -> Unit = {}) {
    val context = LocalContext.current
    val prefs = context.prefs()
    // El de fábrica, si depende del aparato (las columnas), es el que dice Xtra para este.
    val deFabrica = remember { a.recurso?.let(context::getString) ?: a.valor }
    var valor by preferencia(prefs, a.clave) { prefs.getString(a.clave, deFabrica) ?: deFabrica }
    var abierto by rememberSaveable { mutableStateOf(false) }
    val tele = LocalAjustesTele.current
    Fila(
        a.ico, a.titulo, listOfNotNull(a.opciones.firstOrNull { it.first == valor }?.second ?: valor, a.explicacion).joinToString(" · "), forma,
        pulsar = Pulsar.Tocar { abierto = true },
    ) { Flecha() }
    if (abierto) {
        DialogoAjustes(
            onDismissRequest = { abierto = false },
            title = { Text(a.titulo) },
            text = {
                Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                    a.opciones.filter { !tele || it.first !in a.soloMovil }.forEach { (v, nombre) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(Reswitch.formaOpcion)
                                .selectable(valor == v, role = Role.RadioButton) {
                                    prefs.edit { putString(a.clave, v) }
                                    valor = v
                                    abierto = false
                                    alCambiar()
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = valor == v, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
                            Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(nombre, style = MaterialTheme.typography.bodyLarge)
                                a.notas[v]?.let {
                                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(shapes = formasBoton(), onClick = { abierto = false }) { Text("Cancelar") } },
        )
    }
}

/** Un número: la fila enseña el valor con su unidad y abre un diálogo para escribirlo. */
@Composable
fun FilaNumero(a: Numero, forma: ListItemShapes, alCambiar: (String) -> Unit = {}) {
    val prefs = LocalContext.current.prefs()
    fun leer() = if (a.entero) prefs.getInt(a.clave, a.valor.toInt()).toString() else prefs.getString(a.clave, a.valor) ?: a.valor
    var guardado by preferencia(prefs, a.clave, ::leer)
    var abierto by rememberSaveable { mutableStateOf(false) }
    Fila(
        a.ico, a.titulo, FormatoAjustes.numero(guardado, a.unidad, a.escala, a.vacio), forma,
        pulsar = Pulsar.Tocar { abierto = true },
    ) { Flecha() }
    if (abierto) {
        // Con el cursor al final, como Xtra: así se borra y se escribe encima sin tocar el campo.
        var texto by rememberSaveable(stateSaver = TextFieldValue.Saver) {
            FormatoAjustes.paraEscribir(guardado, a.escala).let { mutableStateOf(TextFieldValue(it, TextRange(it.length))) }
        }
        var error by remember { mutableStateOf<String?>(null) }
        val foco = remember { FocusRequester() }
        val tacto = LocalHapticFeedback.current
        DialogoAjustes(
            onDismissRequest = { abierto = false },
            title = { Text(a.titulo) },
            text = {
                LaunchedEffect(Unit) { foco.requestFocus() }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    a.explicacion?.let { Text(it) }
                    OutlinedTextField(
                        value = texto,
                        onValueChange = { texto = it; error = null },
                        singleLine = true,
                        suffix = if (a.unidad.isNotEmpty()) ({ Text(a.unidad) }) else null,
                        placeholder = a.vacio?.let { { Text(it) } },
                        isError = error != null,
                        supportingText = error?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = if (a.decimales) KeyboardType.Decimal else KeyboardType.Number),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().focusRequester(foco),
                    )
                }
            },
            confirmButton = {
                TextButton(shapes = formasBoton(), onClick = {
                    when (val r = FormatoAjustes.leerNumero(texto.text, a)) {
                        is FormatoAjustes.Leido.Mal -> {
                            vibrarGuardar(tacto, false)
                            error = r.porque
                        }
                        is FormatoAjustes.Leido.Bien -> {
                            vibrarGuardar(tacto, true)
                            prefs.edit { if (a.entero) putInt(a.clave, r.guardar.toInt()) else putString(a.clave, r.guardar) }
                            guardado = r.guardar
                            abierto = false
                            alCambiar(r.guardar)
                        }
                    }
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(shapes = formasBoton(), onClick = { abierto = false }) { Text("Cancelar") } },
        )
    }
}

/** La lista de velocidades del reproductor: una por línea, como la guarda Xtra. */
@Composable
fun FilaVelocidades(a: Velocidades, forma: ListItemShapes, alCambiar: () -> Unit = {}) {
    val prefs = LocalContext.current.prefs()
    var guardado by preferencia(prefs, a.clave) { prefs.getString(a.clave, a.valor) ?: a.valor }
    var abierto by rememberSaveable { mutableStateOf(false) }
    Fila(a.ico, a.titulo, FormatoAjustes.velocidades(guardado), forma, pulsar = Pulsar.Tocar { abierto = true }) { Flecha() }
    if (abierto) {
        var texto by rememberSaveable(stateSaver = TextFieldValue.Saver) {
            guardado.lines().joinToString("\n") { it.trim().replace('.', ',') }.let { mutableStateOf(TextFieldValue(it, TextRange(it.length))) }
        }
        var error by remember { mutableStateOf<String?>(null) }
        val foco = remember { FocusRequester() }
        val tacto = LocalHapticFeedback.current
        DialogoAjustes(
            onDismissRequest = { abierto = false },
            title = { Text(a.titulo) },
            text = {
                LaunchedEffect(Unit) { foco.requestFocus() }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Una por línea. 1 es la velocidad normal.")
                    OutlinedTextField(
                        value = texto,
                        onValueChange = { texto = it; error = null },
                        minLines = 4,
                        maxLines = 8,
                        isError = error != null,
                        supportingText = error?.let { { Text(it) } },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().focusRequester(foco),
                    )
                }
            },
            confirmButton = {
                TextButton(shapes = formasBoton(), onClick = {
                    val lista = FormatoAjustes.leerVelocidades(texto.text)
                    vibrarGuardar(tacto, lista != null)
                    if (lista == null) {
                        error = "Escribe números mayores que 0, uno por línea"
                    } else {
                        prefs.edit { putString(a.clave, lista) }
                        guardado = lista
                        abierto = false
                        alCambiar()
                    }
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(shapes = formasBoton(), onClick = { abierto = false }) { Text("Cancelar") } },
        )
    }
}

/** Cómo se enseñan y se leen los números de los Ajustes (sin Android: lo prueba `FormatoAjustesTest`). */
object FormatoAjustes {

    sealed interface Leido {
        class Bien(val guardar: String) : Leido
        class Mal(val porque: String) : Leido
    }

    private fun bonito(n: BigDecimal) = n.stripTrailingZeros().toPlainString().replace('.', ',')

    /** El valor guardado, como se escribe en el diálogo (en la unidad que se enseña). */
    fun paraEscribir(guardado: String, escala: Int): String {
        val n = guardado.trim().toBigDecimalOrNull() ?: return ""
        return bonito(n.divide(BigDecimal(escala)))
    }

    /** «10 segundos», «2,5 segundos», «1 minuto», «0,97×», o el texto de vacío. */
    fun numero(guardado: String, unidad: String, escala: Int = 1, vacio: String? = null): String {
        val n = guardado.trim().toBigDecimalOrNull()?.divide(BigDecimal(escala)) ?: return vacio ?: guardado
        val cifra = bonito(n)
        return when {
            unidad.isEmpty() -> cifra
            unidad == "×" -> "$cifra×"
            n.compareTo(BigDecimal.ONE) == 0 && unidad.endsWith("s") -> "$cifra ${unidad.dropLast(1)}"
            else -> "$cifra $unidad"
        }
    }

    fun leerNumero(texto: String, a: Numero): Leido {
        val t = texto.trim().replace(',', '.')
        if (t.isEmpty()) {
            return if (a.vacio != null) Leido.Bien("") else Leido.Mal("Escribe un número")
        }
        val n = t.toBigDecimalOrNull() ?: return Leido.Mal("Escribe solo un número")
        if (!a.decimales && n.stripTrailingZeros().scale() > 0) return Leido.Mal("Sin decimales")
        if (n.signum() < 0) return Leido.Mal("No puede ser negativo")
        a.minimo?.let { if (n < BigDecimal(it)) return Leido.Mal("Como poco, ${bonito(BigDecimal(it))}") }
        a.maximo?.let { if (n > BigDecimal(it)) return Leido.Mal("Como mucho, ${bonito(BigDecimal(it))}") }
        val guardar = n.multiply(BigDecimal(a.escala))
        return Leido.Bien(
            if (a.escala > 1 || a.entero || !a.decimales) guardar.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString()
            else guardar.stripTrailingZeros().toPlainString(),
        )
    }

    /** «De 0,25× a 8× · 11 velocidades». */
    fun velocidades(guardado: String): String {
        val lista = guardado.lines().mapNotNull { it.trim().toBigDecimalOrNull() }
        if (lista.isEmpty()) return "Ninguna"
        if (lista.size == 1) return "Solo ${bonito(lista[0])}×"
        return "De ${bonito(lista.min())}× a ${bonito(lista.max())}× · ${lista.size} velocidades"
    }

    /** La lista escrita, ordenada y como la guarda Xtra («0.25\n0.5…»); null si algo no es un número mayor que 0. */
    fun leerVelocidades(texto: String): String? {
        val lineas = texto.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val numeros = lineas.map { it.replace(',', '.').toBigDecimalOrNull() ?: return null }
        if (numeros.isEmpty() || numeros.any { it.signum() <= 0 }) return null
        return numeros.distinct().sorted().joinToString("\n") {
            val s = it.stripTrailingZeros().toPlainString()
            if ('.' in s) s else "$s.0"
        }
    }
}

/** Las filas de una pantalla del catálogo que este aparato puede usar. */
fun filasVisibles(context: Context, filas: List<Ajuste>) = filas.filter { cumple(context, it.requisito) }
