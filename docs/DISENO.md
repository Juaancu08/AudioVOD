# Guía de diseño de Reswitch

Cómo se ve Reswitch en el móvil y en la tele. **La base es la skill `m3-expressive`**
(`.claude/skills/m3-expressive/SKILL.md`): sus normas de Material 3 Expressive (tema, movimiento con muelles, formas,
letra con énfasis, papeles de color, componentes, accesibilidad, rendimiento y errores comunes) valen tal cual. Esta
guía no las repite: solo pone encima lo propio de Reswitch. La skill es la base; donde el usuario ha decidido otra
cosa (`docs/PLAN.md`), manda su decisión, y esta guía dice en qué se aparta. Fuera de eso no hay normas propias que
contradigan la skill.

**Material 3 Expressive es estable** desde material3 1.5.0 (18-11-2026; BOM 2026.11.01 y posteriores): se usa todo,
menos lo que en esa versión sigue en pruebas (`LoadingIndicator` y `ContainedLoadingIndicator`, `MaterialShapes` con
`toShape`/`toPath`, `AppBarWithSearch`, el paralaje del carrusel y la hoja inferior fija). La skill se escribió para la
versión de pruebas de 2025 y lo marca todo como experimental (`@OptIn(ExperimentalMaterial3ExpressiveApi::class)`):
desde la 1.5.0 esa anotación solo hace falta en las piezas de la lista, que siguen en pruebas. La app aún está en la
BOM 2026.09.00 (material3 1.4.0), que no trae Expressive (se sacó de la rama 1.4 y volvió en la 1.5.0); mientras no se suba (objetivo «Móvil nuevo», tarea 16), se hace lo mismo con las piezas de la 1.4.0 y la
misma intención. Si un nombre de la skill no existe o cambió, se usa el de la librería.

## Lo que Reswitch pone encima

- **Oscuro y claro en el móvil; la tele, siempre oscura** (`docs/PLAN.md`). Dos paletas propias y fijas, sin color
  dinámico del fondo de pantalla. El usuario elige en Ajustes → Aspecto → Tema: «Automático» (viene puesto; sigue al
  móvil), «Claro» u «Oscuro». Toda la app lo sigue, también las pantallas de Xtra que quedan (con su tema claro u
  oscuro), para que nunca haya una en claro y otra en oscuro. La regla vive en un solo sitio (`TemaMovil`).
- **Los colores salen de la paleta de Twitch** (`docs/PLAN.md`). En oscuro, sus fondos, grises y textos oscuros tal
  cual, y como morado los tonos claros de su propia escala (pastel), con texto morado oscuro encima. En claro, los de
  su modo claro, con bloques blancos sobre un fondo gris muy claro, y el morado de Twitch con texto blanco encima (el
  pastel no se lee sobre blanco). Nada azul. El icono de la app conserva su morado `#A66BFF`, más intenso, para destacar entre los demás iconos.
- **El morado, solo donde hace falta:** interruptores encendidos, botones, barras de progreso, insignias y algún texto
  destacado. **Los iconos van sin color**, en el gris claro del texto secundario y sin círculo detrás (como los iconos
  de una lista en Material 3); los títulos de apartado, también en gris.
- **Activar o desactivar, siempre con interruptor o tic**, nunca con texto («Activado», «Desactivado», «On», «Off»).
  Los ejemplos de la skill que cambian el texto de un botón al pulsarlo («Saved», «Muted») no se copian así: el estado
  lo dice el propio control.
- **Textos en español**, cortos y sin tecnicismos; las descripciones para el lector de pantalla también.
- **La misma carrocería en el móvil y en la tele:** mismos colores, redondeo y letra.
- **La tele no pasa a Expressive** (`docs/PLAN.md`): sigue pensada para el mando, con el foco bien visible (fondo claro
  o anillo claro y algo de escala) y sin componentes táctiles (menús flotantes, barras que se esconden al desplazar,
  deslizadores). De Expressive toma solo el aspecto: colores, redondeo y letra.
- **El reproductor sigue siendo el de Xtra** con lo nuestro dentro, hasta que se decida otra cosa; lo que se le añade
  lleva ya estos colores y formas.
- **Ajustes, por bloques:** cada apartado es un grupo de filas con icono, pegadas entre sí, redondeadas por fuera y
  casi rectas por dentro (como en los Ajustes de Android 16).
- **El icono redondo de Reswitch marca lo que tiene el audio recuperado**, igual en la tele y en el móvil: en las
  tarjetas, arriba a la izquierda, el propio icono de la app (la A, «Hueco cosido») en su forma circular, con un borde
  oscuro y una sombra para separarlo de la miniatura, sin texto; para el lector de pantalla dice «Audio completo».
  Sustituye a la insignia de texto «Audio completo». Con grabación, también si tiene huecos, el icono; sin grabación,
  nada; en directo, la insignia «En directo». Se usa el dibujo real del icono, el mismo que sale de
  `tools/iconos/GenerarIconos.java` (el de `ic_launcher_foreground`), nunca una imitación: el de Design es solo una
  referencia visual.

## Los valores

Los de la propuesta A (oscuro), elegida por el usuario en Design el 2026-12-08 (objetivo «Móvil nuevo», tarea 2), y los
del tema claro, aprobado en Design el 2026-12-08 (tarea 14). Son los únicos que se usan en el código: en un solo sitio
del tema (`TemaReswitch.kt`), nunca sueltos por las pantallas. Entre paréntesis, el contraste medido.

**Colores** (con su papel de Material 3):

| Para qué | Papel | Oscuro | Claro |
|---|---|---|---|
| Botones, interruptor encendido, barras de progreso y texto morado destacado (p. ej. «SEGUIR VIENDO») | `primary` | `#D1B3FF` (tono 12 de Twitch; como texto, 9,1:1 sobre bloque) | `#772CE8` (el de Twitch) |
| Texto e iconos sobre ese morado; bola del interruptor | `onPrimary` | `#23094E` (9,5:1) | `#FFFFFF` (6,1:1) |
| Fondo morado, si hace falta uno | `primaryContainer` / `onPrimaryContainer` | `#330C6E` / `#E3D1FF` (10,4:1) | `#E3D1FF` / `#330C6E` |
| Fondo de pantalla | `background`, `surface` | `#0E0E10` | `#F7F7F8` |
| Lo más bajo (por si Material lo pide) | `surfaceContainerLowest` | `#0E0E10` | `#FFFFFF` |
| Barras y paneles | `surfaceContainerLow` | `#18181B` | `#EFEFF1` |
| Bloques de Ajustes | `surfaceContainer` | `#1F1F23` | `#FFFFFF` |
| Miniaturas vacías, bloque alto | `surfaceContainerHigh`, `surfaceVariant` | `#26262C` | `#E6E6EA` |
| Pista del interruptor apagado, botón secundario | `surfaceContainerHighest` | `#323239` | `#E6E6EA` |
| Fondo de los diálogos | `dialogo` (propio) | `#2A2A30` | `#FFFFFF` |
| Texto | `onSurface` | `#EFEFF1` (14,3:1) | `#0E0E10` |
| Texto 2, iconos y títulos de apartado | `onSurfaceVariant` | `#ADADB8` (7,4:1) | `#53535F` |
| Contorno; bola y borde del interruptor apagado | `outline` | `#848494` | `#848494` |
| Separaciones finas | `outlineVariant` | `#3B3B44` | `#D3D3D9` |
| En directo (fondo) y su texto | `enDirecto` / `sobreDirecto` (propios) | `#FF8280` / `#0E0E10` (8,0:1) | `#E91916` / `#FFFFFF` |
| Conectado (punto) | `conectado` (propio) | `#5CFFBE` | `#00A86B` |
| Foco en la tele (fondo o anillo) y su texto | `onSurface` / `background` | `#EFEFF1` / `#0E0E10` | (la tele no tiene claro) |

**Redondeo:** 4 en la unión entre bloques pegados · 16 en las tarjetas y miniaturas · 20 por fuera de los bloques de
Ajustes · 28 en la imagen de portada de la tele · entero (píldora) en botones, interruptores, pestañas e insignias.
Bloques de Ajustes separados por 2.

**Letra:** títulos en Space Grotesk 700 (36 en el móvil y 40 en la tele, los dos con 44 de interlínea); el resto en
Inter: 18 seminegrita para el ajuste principal, 16 media para el nombre de un ajuste, 14 normal para la explicación
(texto 2) y 13 negrita espaciada para las etiquetas. Son las fuentes que ya lleva la app.

**Interruptor:** pista de 52 × 32; encendido, pista `primary` y bola de 24 en `onPrimary` con un tic `primary`;
apagado, pista `surfaceContainerHighest` con borde de 2 en `outline` y bola de 16 en `outline`. Igual en los dos temas.

## Movimiento

La skill manda (su apartado «Motion»: muelles en vez de duraciones, y «Predictive Back Gesture Animations»). Lo propio
de Reswitch, en el móvil:

- **Toda pantalla nuestra del móvil se mueve al entrar y al salir** (hoy, Ajustes; las que vengan, igual). La nueva
  llega desde la derecha y la de atrás se aparta un poco a la izquierda; al volver con la flecha, la de arriba se
  encoge y se va, y la de atrás vuelve a su sitio. Nunca un cambio de golpe. Se hace con `PilaAnimada`
  (`Navegacion.kt`), que sirve para cualquier pila de pantallas.
- **Atrás predictivo en todas** (la regla para cada pantalla nueva): al arrastrar desde el borde, la pantalla sigue al dedo (se encoge, se redondea y
  deja ver la anterior) y, si se suelta antes, vuelve a su sitio. En la primera pantalla de una actividad no se coge el gesto: sale
  la animación de Android de volver a la pantalla anterior o al inicio.
- **Lo que aparece dentro de una pantalla** (la lupa, un bloque que cambia) se funde, sin saltos.
- **Muelles, en un solo sitio:** `Reswitch.movimiento` (`TemaReswitch.kt`): `pantalla` para mover pantallas enteras
  (sin rebote, que dejaría ver el borde) y `efecto` para aparecer y apagarse. Hoy, muelles a mano (la 1.4.0 no trae el
  `motionScheme` estable); al subir a la 1.5.0 pasan a `MaterialTheme.motionScheme` (tarea 16), en ese mismo sitio.
- **Si en Android se quitan las animaciones**, todo cambia al momento (Compose lo respeta solo; no se fuerza nada).
- **La tele** no lleva atrás predictivo (no hay gesto): sus cambios siguen el foco del mando.

## La skill, apartado por apartado

Lo que se decidió de cada parte de la skill (2026-12-08). «Al subir» = con material3 1.5.0 (tarea 16).

| Apartado de la skill | Se usa | Cómo, o por qué no |
|---|---|---|
| Tema (`MaterialExpressiveTheme`) | Sí | Hoy `MaterialTheme` con nuestros colores, letra y formas (`TemaReswitch`); al subir, `MaterialExpressiveTheme` con los mismos valores. |
| Movimiento: muelles y tokens (`motionScheme`) | Sí | Muelles en todo (`Reswitch.movimiento`); al subir, los tokens de `MaterialTheme.motionScheme`. |
| Transiciones de pantalla y atrás predictivo | Sí | `PilaAnimada` («Movimiento», arriba). |
| Elementos compartidos entre pantallas | Sí, cuando haya | Al pasar de una lista a su detalle (las demás pantallas del móvil); hoy no hay ninguno. |
| Animaciones por fotogramas clave | Sí, cuando haga falta | Ninguna pantalla lo pide aún. |
| Formas: tokens y redondeos | En parte | El redondeo lo eligió el usuario (los valores de arriba); no se usan los tokens «increased». |
| Formas que cambian (`MaterialShapes`, morphing) | No | Siguen en pruebas en la 1.5.0. El cambio de forma de los botones Expressive estables, sí, al subir. |
| Letra con énfasis (`*Emphasized`) | No | La letra la eligió el usuario (Space Grotesk e Inter); el énfasis ya va en el peso y el tamaño. |
| Color: esquemas `expressive*ColorScheme` y color dinámico | No | Dos paletas propias y fijas, de Twitch (decisión del usuario). |
| Color: terciario y papeles de énfasis | No | El morado solo donde hace falta; los papeles siempre en pareja (`primary` / `onPrimary`). |
| Componentes Expressive (botones, grupos, barras, menús, progreso ondulado…) | Sí, al subir | Al rehacer cada pantalla del móvil, la pieza estable que toque. Hoy, las de la 1.4.0. `LoadingIndicator`, no (en pruebas): la rueda de progreso normal. `VerticalSlider`: sin comprobar. |
| Estados al pulsar y con foco | Sí | La onda de Material en cada fila y botón; en la tele, el foco de «Lo que Reswitch pone encima». |
| Respuesta háptica | Sí | Un toque corto al encender y otro al apagar cada interruptor (`Modifier.alternar`). |
| Accesibilidad: tamaño táctil, contraste, lector de pantalla | Sí | Filas de 72 o más y botones de 48; contrastes medidos en la tabla; textos y descripciones en español. |
| Movimiento reducido | Sí | Con las animaciones quitadas en Android, todo cambia al momento (Compose lo respeta solo; `LocalReduceMotion` de la skill no existe). |
| Rendimiento (`graphicsLayer`, muelles fijos, claves estables) | Sí | Tal cual. |
| Errores comunes | Sí | Menos el 1 (el `@OptIn` solo hace falta en las piezas aún en pruebas, que no usamos), el 8 y el 14 (no usamos esquemas expressive ni color dinámico). |

## Cómo se propone un cambio de aspecto

Primero en Design (un artefacto, a tamaño real, con los colores, el redondeo, la letra y los interruptores de verdad);
después, ya programado, se comprueba con capturas de la tele y el móvil virtuales (`CLAUDE.md`, «Cómo se hace un
lote»).
