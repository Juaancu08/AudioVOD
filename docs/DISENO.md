# Guía de diseño de Reswitch

Cómo se ve Reswitch en el móvil y en la tele. **La base es la skill `m3-expressive-compose`**
(`.claude/skills/m3-expressive-compose/`: `SKILL.md` y sus `references/`): sus normas de Material 3 Expressive (tema,
movimiento, formas, letra con énfasis, papeles de color, componentes, atrás predictivo, transiciones, vibración,
accesibilidad y movimiento reducido, estados al pulsar y con foco, y la tele con mando) valen tal cual. Esta guía no
las repite: solo pone encima lo propio de Reswitch. La skill es la base; donde el usuario ha decidido otra cosa
(`docs/PLAN.md`), manda su decisión, y esta guía dice en qué se aparta. Fuera de eso no hay normas propias que
contradigan la skill.

**Material 3 Expressive es estable** desde material3 1.5.0 (18-11-2026): se usa todo menos las piezas Expressive que
la skill da como aún en pruebas (las de `@ExperimentalMaterial3ExpressiveApi`, en `references/api-status.md`, «Still
opt-in»), que no se usan. Las piezas de Material más viejas que siguen en pruebas (las de `@ExperimentalMaterial3Api`,
como los tooltips o las hojas inferiores) se pueden usar si hacen falta. La skill está al
día con la 1.5.0 (comprobada el 2026-12-08). La app aún está en la BOM 2026.09.00 (material3 1.4.0), que no trae
Expressive; mientras no se suba (objetivo «Móvil nuevo», tarea 16), se hace lo mismo con las piezas de la 1.4.0 y la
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
  Los ejemplos de la skill que cambian el texto de un botón al pulsarlo («Follow» / «Following») no se copian así: el estado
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
del tema claro, aprobado en Design el 2026-12-08 (tarea 13). Son los únicos que se usan en el código: en un solo sitio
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

La skill manda (`references/motion.md`, muelles dentro de cada pantalla; `transitions.md`, el paso entre pantallas;
`predictive-back.md`, el gesto de atrás). Lo propio de Reswitch, en el móvil:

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
- **Si en Android se quitan las animaciones**, todo cambia al momento (Compose lo respeta solo; no se fuerza nada;
  la skill, `accessibility.md`).
- **La tele** no lleva atrás predictivo (no hay gesto): sus cambios siguen el foco del mando.

## La skill, apartado por apartado

Lo que se decidió de cada parte de la skill (2026-12-08, repasado con la skill nueva el mismo día). «Al subir» = con
material3 1.5.0 (tarea 16). Cada fila nombra su archivo de `references/`.

| Apartado de la skill | Se usa | Cómo, o por qué no |
|---|---|---|
| Versión y piezas en pruebas (`api-status.md`) | Sí | Las piezas Expressive aún en pruebas no se usan. Al subir: material3 1.5.0 fijado sobre la BOM de ahora (la BOM 2026.12.00 pide compileSdk 37.1 y Xtra usa 37; sacado de los metadatos de las librerías, sin compilar aún). |
| Tema (`theme.md`, `MaterialExpressiveTheme`) | Sí | Hoy `MaterialTheme` con nuestros colores, letra y formas (`TemaReswitch`); al subir, `MaterialExpressiveTheme` con los mismos valores. |
| Color: esquemas `expressive*` y color dinámico (`theme.md`) | No | Dos paletas propias y fijas, de Twitch (decisión del usuario). |
| Color: papeles (`theme.md`) | Sí | El morado solo donde hace falta; los papeles siempre en pareja (`primary` / `onPrimary`). |
| Letra con énfasis (`theme.md`, `*Emphasized`) | No | La letra la eligió el usuario (Space Grotesk e Inter); el énfasis ya va en el peso y el tamaño. |
| Escala de formas (`theme.md`) | En parte | El redondeo lo eligió el usuario (los valores de arriba), dentro de `Reswitch.formas`; no se usan los pasos «increased». |
| Formas abstractas y que cambian (`shapes.md`, `MaterialShapes`) | No | Siguen en pruebas en la 1.5.0. El cambio de forma al pulsar de los botones Expressive estables, sí, al subir. |
| Movimiento dentro de una pantalla (`motion.md`) | Sí | Muelles (`Reswitch.movimiento`); al subir, los de `MaterialTheme.motionScheme`. |
| Paso entre pantallas (`transitions.md`) | Sí | «Adelante y atrás» con deslizamiento y fundido, sin rebote (`PilaAnimada`, «Movimiento», arriba). |
| Atrás predictivo (`predictive-back.md`) | Sí | En todas las pantallas nuestras menos la primera, con `PilaAnimada`. |
| Elementos compartidos (`transitions.md`) | Sí, cuando haya | Al pasar de una lista a su detalle (las demás pantallas del móvil); hoy no hay ninguno. |
| Componentes Expressive (`components.md`) | Sí, al subir | Al rehacer cada pantalla del móvil, la pieza estable que toque. Hoy, las de la 1.4.0. `LoadingIndicator`, no (en pruebas). |
| Estados al pulsar y con foco (`states.md`) | Sí | La onda de Material en cada fila y botón; en la tele, el foco de «Lo que Reswitch pone encima». |
| Vibración (`haptics.md`) | Sí | Un toque corto al encender y otro al apagar cada interruptor (`Modifier.alternar`). |
| Accesibilidad (`accessibility.md`) | Sí | Filas de 72 o más y botones de 48, cada fila con interruptor es un solo toque; contrastes medidos en la tabla; textos y descripciones en español. |
| Movimiento reducido (`accessibility.md`) | Sí | Con las animaciones quitadas en Android, todo cambia al momento (Compose lo respeta solo). |
| Tele y mando (`tv.md`) | En parte | Las reglas de foco, sí (el foco siempre visible y puesto al abrir cada pantalla). La librería `tv-material` y Expressive en la tele, no: la tele lleva piezas propias con nuestro aspecto (decisión del usuario). |
| Diseño expresivo y repaso (`expressive-design.md`, `audit.md`) | Sí | Al proponer o revisar una pantalla, menos lo que choca con las decisiones de arriba (color dinámico, esquemas expressive, letra). |

## Cómo se propone un cambio de aspecto

Primero en Design (un artefacto, a tamaño real, con los colores, el redondeo, la letra y los interruptores de verdad);
después, ya programado, se comprueba con capturas de la tele y el móvil virtuales (`CLAUDE.md`, «Cómo se hace un
lote»).
