package com.github.andreyasadchy.xtra.tv

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExpandedFullScreenContainedSearchBar
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch

/**
 * Una pantalla de Ajustes del móvil con la barra grande de Material (`LargeFlexibleTopAppBar`, Móvil nuevo 32): el
 * título grande (Space Grotesk 36) se encoge al bajar y se queda arriba, pequeño (22), junto a la flecha y la lupa, con
 * la barra en otro tono que el fondo (`surfaceContainerLow`); al volver arriba se hace grande otra vez.
 *
 * `estadoBarra` y `desplazamiento` son de cada pantalla: al volver de una subpantalla, se sigue donde se estaba.
 */
@Composable
fun PantallaDeAjustes(
    titulo: String,
    estadoBarra: TopAppBarState,
    desplazamiento: ScrollState,
    alVolver: () -> Unit,
    acciones: @Composable RowScope.() -> Unit,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    val barra = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(estadoBarra)
    val colores = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .background(colores.background)
            .nestedScroll(barra.nestedScrollConnection),
    ) {
        // La barra pone su título pequeño con `titleLarge`: aquí, el de Reswitch (`Reswitch.tituloPequeno`).
        MaterialTheme(
            colorScheme = colores,
            motionScheme = MaterialTheme.motionScheme,
            shapes = MaterialTheme.shapes,
            typography = MaterialTheme.typography.copy(titleLarge = Reswitch.tituloPequeno),
        ) {
            LargeFlexibleTopAppBar(
                title = { Text(titulo, modifier = Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(
                        shapes = formasBotonIcono(),
                        onClick = alVolver,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Volver" },
                    ) {
                        Icono(Ico.Atras, colores.onSurface, 24)
                    }
                },
                actions = acciones,
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colores.background,
                    scrolledContainerColor = colores.surfaceContainerLow,
                    navigationIconContentColor = colores.onSurface,
                    titleContentColor = colores.onSurface,
                    actionIconContentColor = colores.onSurface,
                ),
                scrollBehavior = barra,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(desplazamiento)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(bottom = 32.dp),
            content = contenido,
        )
    }
}

/**
 * La lupa de la barra (Móvil nuevo 33). En la pantalla de arriba (`activa`) es el buscador de Material plegado
 * (`SearchBar`) con la forma de la lupa: así, al tocarla, el buscador crece desde ella hasta ocupar la pantalla. En la
 * de debajo (mientras el gesto de atrás la deja ver) solo se dibuja, con las mismas medidas, para que no salte.
 */
@Composable
fun LupaDeAjustes(estado: SearchBarState, activa: Boolean) {
    val alcance = rememberCoroutineScope()
    // La caja abierta sale con el alto de la lupa plegada: con menos de lo que pide la letra, Material la deja baja y
    // corta las letras por abajo. Así que la lupa mide lo que la caja: 56 (la interlínea de bodyLarge, 22, más el
    // margen de Material arriba y abajo, 34), o más con la letra del móvil agrandada (lo que sobra de la barra no se
    // ve: el fondo es transparente).
    val margenCaja = SearchBarDefaults.InputFieldHeight - 22.dp
    val alto = maxOf(
        SearchBarDefaults.InputFieldHeight,
        with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() } + margenCaja,
    )
    val lupa = @Composable {
        Box(Modifier.width(SearchBarDefaults.InputFieldHeight).height(alto), contentAlignment = Alignment.Center) {
            if (activa) {
                IconButton(
                    shapes = formasBotonIcono(),
                    onClick = { alcance.launch { estado.animateToExpanded() } },
                    modifier = Modifier.size(48.dp).semantics { contentDescription = "Buscar un ajuste" },
                ) {
                    Icono(Ico.Buscar, MaterialTheme.colorScheme.onSurface, 24)
                }
            } else {
                Icono(Ico.Buscar, MaterialTheme.colorScheme.onSurface, 24)
            }
        }
    }
    if (!activa) {
        Box(Modifier.requiredHeight(alto)) { lupa() }
        return
    }
    SearchBar(
        state = estado,
        modifier = Modifier.requiredHeight(alto),
        inputField = lupa,
        shape = CircleShape,
        colors = SearchBarDefaults.colors(containerColor = Color.Transparent, dividerColor = Color.Transparent),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    )
}

/**
 * El buscador abierto, a pantalla completa (`ExpandedFullScreenContainedSearchBar`): la caja redondeada arriba, con la
 * flecha y la X de borrar, y debajo lo encontrado mientras se escribe (`resultados`). Se abre con el teclado puesto y
 * se cierra con la flecha o con el gesto de atrás, que Material hace seguir al dedo. Al cerrarse, se borra lo escrito.
 */
@Composable
fun BuscadorDeAjustes(
    estado: SearchBarState,
    texto: TextFieldState,
    resultados: @Composable (String) -> Unit,
) {
    val alcance = rememberCoroutineScope()
    val colores = MaterialTheme.colorScheme
    LaunchedEffect(estado.currentValue) {
        if (estado.currentValue == SearchBarValue.Collapsed) texto.clearText()
    }
    val campo = @Composable {
        SearchBarDefaults.InputField(
            textFieldState = texto,
            searchBarState = estado,
            onSearch = {},
            textStyle = MaterialTheme.typography.bodyLarge,
            placeholder = { Text("Buscar un ajuste") },
            leadingIcon = {
                IconButton(
                    shapes = formasBotonIcono(),
                    onClick = { alcance.launch { estado.animateToCollapsed() } },
                    modifier = Modifier.size(48.dp).semantics { contentDescription = "Cerrar la búsqueda" },
                ) {
                    Icono(Ico.Atras, colores.onSurface, 24)
                }
            },
            trailingIcon = if (texto.text.isEmpty()) null else {
                {
                    IconButton(
                        shapes = formasBotonIcono(),
                        onClick = { texto.clearText() },
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Borrar lo escrito" },
                    ) {
                        Icono(Ico.Borrar, colores.onSurfaceVariant, 22)
                    }
                }
            },
            colors = SearchBarDefaults.inputFieldColors(
                focusedContainerColor = colores.surfaceContainerHigh,
                unfocusedContainerColor = colores.surfaceContainerHigh,
                focusedPlaceholderColor = colores.onSurfaceVariant,
                unfocusedPlaceholderColor = colores.onSurfaceVariant,
            ),
        )
    }
    ExpandedFullScreenContainedSearchBar(
        state = estado,
        inputField = campo,
        colors = SearchBarDefaults.colors(containerColor = colores.background, dividerColor = Color.Transparent),
    ) {
        // El buscador abierto es una ventana aparte: sus iconos de arriba y abajo (hora, batería) siguen al tema, como los
        // de la pantalla (`TemaReswitch`); si no, en oscuro salen oscuros sobre el fondo oscuro.
        val ventana = (LocalView.current.parent as? DialogWindowProvider)?.window
        val claro = colores.background.luminance() > 0.5f
        val vista = LocalView.current
        if (ventana != null) {
            SideEffect {
                WindowCompat.getInsetsController(ventana, vista).apply {
                    isAppearanceLightStatusBars = claro
                    isAppearanceLightNavigationBars = claro
                }
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(bottom = 24.dp),
        ) {
            resultados(texto.text.toString())
        }
    }
}
