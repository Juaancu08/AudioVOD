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
día con la 1.5.0 (comprobada el 2026-12-08). La app usa material3 1.5.0, fijada sobre la BOM 2026.09.00 (la BOM
2026.12.00 entera pediría compileSdk 37.1, que Xtra no usa). Si un nombre de la skill no existe o cambió, se usa el de
la librería.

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
  de una lista en Material 3); los títulos de apartado, también en gris. **De trazo fino de 2**, copiados de las
  láminas de Design (`Iconos.kt`, el trazo `d` de cada SVG): uno por cosa (la rueda con rayos de la pestaña Ajustes
  es también la tuerca del reproductor y la fila «Reproductor»). Atrás y adelante del reproductor llevan dentro el
  número de segundos de Ajustes.
- **Activar o desactivar, siempre con interruptor o tic**, nunca con texto («Activado», «Desactivado», «On», «Off»).
  Los ejemplos de la skill que cambian el texto de un botón al pulsarlo («Follow» / «Following») no se copian así: el estado
  lo dice el propio control.
- **Textos en español**, cortos y sin tecnicismos; las descripciones para el lector de pantalla también.
- **La misma carrocería en el móvil y en la tele:** mismos colores, redondeo y letra.
- **La tele no pasa a Expressive** (`docs/PLAN.md`): sigue pensada para el mando y sin componentes táctiles (menús
  flotantes, barras que se esconden al desplazar, deslizadores). De Expressive toma solo el aspecto: colores (los de la
  paleta oscura, de la misma tabla: `Col` en `Tema.kt` los lee de `Reswitch.oscuro`), redondeo y letra.
- **El foco del mando, una sola regla** (lámina `TeleFoco`): lo que tiene el foco se vuelve claro (`onSurface`) con el
  texto oscuro y crece un poco. Pestañas y botones, sin más (4 %); tarjetas, con un anillo claro de 4 separado 4 de la
  miniatura y un 6 % más grandes; filas de Ajustes y botones del reproductor, la fila o el botón claros con un anillo
  de 3 separado 4 (2 % y 12 %). Cada pantalla pone el foco en algo al abrirse (el reproductor, en Pausa) y, al volver
  de otra, en lo que se abrió.
- **El reproductor sigue siendo el de Xtra** con lo nuestro dentro, hasta que se decida otra cosa; lo que se le añade
  lleva ya estos colores y formas.
- **Ajustes, por bloques:** cada apartado es un grupo de filas con icono, pegadas entre sí, redondeadas por fuera y
  casi rectas por dentro (como en los Ajustes de Android 16), con la lista segmentada de Material
  (`SegmentedListItem`). Al pulsar una fila, sus uniones se redondean un poco (12). Una fila con interruptor se anuncia
  como interruptor, no como casilla.
- **Al pulsar, cambia la forma:** los botones de texto y de icono (la flecha, la lupa, los de los diálogos) se cuadran
  un poco (de píldora a 12) mientras se pulsan.
- **El título de cada pantalla se encoge al bajar:** la barra grande de Material (`LargeFlexibleTopAppBar`): el título
  grande se va y uno pequeño (Space Grotesk 22) se queda arriba junto a la flecha y la lupa, con la barra en
  `surfaceContainerLow`; al volver arriba, se hace grande otra vez.
- **La lupa abre el buscador de Material a pantalla completa** (`ExpandedFullScreenContainedSearchBar`), que crece desde
  la lupa: la caja redondeada en `surfaceContainerHigh` con la flecha y la X de borrar, el teclado puesto y lo encontrado
  debajo mientras se escribe, con las filas de verdad. Se cierra con la flecha o con el gesto de atrás, que lo encoge
  siguiendo el dedo.
- **Esperas con onda:** «Comprobando…» y la descarga de una versión llevan la barra o la rueda ondulada de Material.
- **Vibración:** un toque corto al encender y otro al apagar cada interruptor; al guardar algo escrito (la dirección
  del servidor, un número), un toque de «hecho» si vale y uno de «no» si está mal.
- **El icono redondo de Reswitch marca lo que tiene el audio recuperado**, igual en la tele y en el móvil: en las
  tarjetas, arriba a la izquierda, el propio icono de la app (la A, «Hueco cosido») en su forma circular, con un borde
  oscuro y una sombra para separarlo de la miniatura, sin texto; para el lector de pantalla dice «Audio completo».
  Sustituye a la insignia de texto «Audio completo». Con grabación, también si tiene huecos, el icono; sin grabación,
  nada; en directo, la insignia «En directo». Se usa el dibujo real del icono, el mismo que sale de
  `tools/iconos/GenerarIconos.java` (el de `ic_launcher_foreground`), nunca una imitación: el de Design es solo una
  referencia visual.

## Los valores

Los de la propuesta A (oscuro), elegida por el usuario en Design el 2026-12-08 (objetivo «Móvil nuevo», tarea 2), los
del tema claro, aprobado en Design el 2026-12-08 (tarea 13), y la paleta completa (error, secundario y terciario, sin
colores nuevos), aprobada el 2026-12-08 (tarea 22). Son los únicos que se usan en el código: en un solo sitio
del tema (`TemaReswitch.kt`), nunca sueltos por las pantallas. Entre paréntesis, el contraste medido.

**Colores** (con su papel de Material 3):

| Para qué | Papel | Oscuro | Claro |
|---|---|---|---|
| Botones, interruptor encendido, barras de progreso y texto morado destacado (p. ej. «SEGUIR VIENDO») | `primary` | `#D1B3FF` (tono 12 de Twitch; como texto, 9,1:1 sobre bloque) | `#772CE8` (el de Twitch; como texto, 6,3:1 sobre bloque y 5,9:1 sobre fondo) |
| Texto e iconos sobre ese morado; bola del interruptor | `onPrimary` | `#23094E` (9,5:1) | `#FFFFFF` (6,3:1) |
| Fondo morado, si hace falta uno | `primaryContainer` / `onPrimaryContainer` | `#330C6E` / `#E3D1FF` (10,4:1) | `#E3D1FF` / `#330C6E` (10,5:1) |
| Errores (texto, borde del campo) y su texto encima | `error` / `onError` | `#FF8280` / `#0E0E10` (el rojo de «En directo»; 5,9:1 sobre diálogo) | `#E91916` / `#FFFFFF` (4,6:1 sobre diálogo) |
| Fondo rojo suave, si hace falta uno | `errorContainer` / `onErrorContainer` | `#4A1212` / `#FFC2C1` (9,9:1) | `#FFE0E0` / `#5C0000` (11,7:1) |
| Apoyo: lo que Material pinta en «secundario» y «terciario» (botón tonal, pastilla de lo elegido, pista de las esperas onduladas) | `secondary`, `tertiary` / `onSecondary`, `onTertiary` | `#ADADB8` / `#0E0E10` | `#53535F` / `#FFFFFF` |
| Fondo de apoyo y su texto | `secondaryContainer`, `tertiaryContainer` / `on…Container` | `#323239` / `#EFEFF1` (11,1:1) | `#E6E6EA` / `#0E0E10` (15,5:1) |
| Fondo de pantalla | `background`, `surface` | `#0E0E10` | `#F7F7F8` |
| Lo más bajo (por si Material lo pide) | `surfaceContainerLowest` | `#0E0E10` | `#FFFFFF` |
| Barras y paneles | `surfaceContainerLow` | `#18181B` | `#EFEFF1` |
| Bloques de Ajustes | `surfaceContainer` | `#1F1F23` | `#FFFFFF` |
| Miniaturas vacías, bloque alto | `surfaceContainerHigh`, `surfaceVariant` | `#26262C` | `#E6E6EA` |
| Pista del interruptor apagado, botón secundario | `surfaceContainerHighest` | `#323239` | `#E6E6EA` |
| Fondo de los diálogos | `dialogo` (propio) | `#2A2A30` | `#FFFFFF` |
| Texto | `onSurface` | `#EFEFF1` (14,3:1) | `#0E0E10` (19,3:1 sobre bloque, 18,0:1 sobre fondo) |
| Texto 2, iconos y títulos de apartado | `onSurfaceVariant` | `#ADADB8` (7,4:1) | `#53535F` (7,6:1 sobre bloque, 7,1:1 sobre fondo) |
| Contorno; bola y borde del interruptor apagado | `outline` | `#848494` (3,5:1 sobre la pista apagada) | `#828292` (3,8:1 sobre bloque y 3,0:1 sobre la pista apagada; oscurecido un punto el 2026-12-08 para llegar a 3:1) |
| Separaciones finas | `outlineVariant` | `#3B3B44` | `#D3D3D9` |
| En directo (fondo) y su texto | `enDirecto` / `sobreDirecto` (propios) | `#FF8280` / `#0E0E10` (8,0:1) | `#E91916` / `#FFFFFF` (4,6:1) |
| Conectado (punto) | `conectado` (propio) | `#5CFFBE` (12,9:1) | `#00A86B` (3,1:1 sobre bloque) |
| Foco en la tele (fondo o anillo) y su texto | `onSurface` / `background` | `#EFEFF1` / `#0E0E10` | (la tele no tiene claro) |

**Redondeo:** 4 en la unión entre bloques pegados · 12 en las opciones de una lista dentro de un diálogo y en lo que se
está pulsando (uniones de filas, botones) · 16 en las tarjetas, las miniaturas y la imagen de portada de la tele (como
en `TeleInicio`, aprobada el 2026-12-09) · 20 por fuera de los bloques de Ajustes · entero (píldora) en botones,
interruptores, pestañas e insignias. Bloques de Ajustes separados por 2. Todos, en `TemaReswitch.kt`.

**Letra:** títulos en Space Grotesk 700 (36 en el móvil y 40 en la tele, los dos con 44 de interlínea); el resto en
Inter: 18 seminegrita para el ajuste principal, 16 media para el nombre de un ajuste, 14 normal para la explicación
(texto 2) y 13 negrita espaciada para las etiquetas. En la tele, más grande para verse de lejos: filas de Ajustes de
84 con el nombre a 20 y la explicación a 16; títulos de fila de tarjetas en Space Grotesk 26; pestañas y botones a 18.
Son las fuentes que ya lleva la app.

**Interruptor:** pista de 52 × 32; encendido, pista `primary` y bola de 24 en `onPrimary` con un tic `primary`;
apagado, pista `surfaceContainerHighest` con borde de 2 en `outline` y bola de 16 en `outline`. Igual en los dos temas.

## Movimiento

La skill manda (`references/motion.md`, muelles dentro de cada pantalla; `transitions.md`, el paso entre pantallas;
`predictive-back.md`, el gesto de atrás). Lo propio de Reswitch, en el móvil:

- **Toda pantalla nuestra del móvil se mueve al entrar y al salir** (hoy, Ajustes; las que vengan, igual). La nueva
  llega desde la derecha y la de atrás se aparta un poco a la izquierda; al volver con la flecha, la de arriba se
  encoge y se va, y la de atrás vuelve a su sitio. Nunca un cambio de golpe. Se hace con `PilaAnimada`
  (`Navegacion.kt`), que sirve para cualquier pila de pantallas.
- **Atrás predictivo en todas** (la regla para cada pantalla nueva): al arrastrar desde el borde, la pantalla sigue al
  dedo como pide la guía de Android (se encoge del 100 % al 90 %, se redondea y deja ver la anterior, que pasa del 110 %
  al 100 %; el avance va suavizado al principio) y, si se suelta antes, vuelve a su sitio. En la primera pantalla de una actividad no se coge el gesto: sale
  la animación de Android de volver a la pantalla anterior o al inicio.
- **Lo que aparece dentro de una pantalla** (un bloque que cambia) se funde, sin saltos; el buscador crece desde la lupa
  con el movimiento propio de Material.
- **Dentro de una pantalla, los muelles de Material** (`MaterialTheme.motionScheme`, el esquema «expressive»):
  `default…EffectsSpec` para aparecer y apagarse, `…SpatialSpec` para mover o cambiar de tamaño.
- **Entre pantallas, curvas y duraciones de Material, sin rebote** (la skill, `transitions.md`), en un solo sitio:
  `Reswitch.transicion` (`TemaReswitch.kt`): llegar 400 ms y apartarse 200 ms con las curvas «emphasized», y las del
  gesto de atrás.
- **Si en Android se quitan las animaciones**, todo cambia al momento (Compose lo respeta solo; no se fuerza nada;
  la skill, `accessibility.md`).
- **La tele** no lleva atrás predictivo (no hay gesto): sus cambios siguen el foco del mando.

## La skill, apartado por apartado

Lo que se decidió de cada parte de la skill (2026-12-08, repasado con la skill nueva el mismo día y al subir a
material3 1.5.0). Cada fila nombra su archivo de `references/`.

| Apartado de la skill | Se usa | Cómo, o por qué no |
|---|---|---|
| Versión y piezas en pruebas (`api-status.md`) | Sí | material3 1.5.0 fijado sobre la BOM 2026.09.00 (la 2026.12.00 entera pide compileSdk 37.1 y Xtra usa 37). Las piezas Expressive aún en pruebas no se usan. |
| Tema (`theme.md`, `MaterialExpressiveTheme`) | Sí | `MaterialExpressiveTheme` con nuestros colores, letra y formas (`TemaReswitch`) y `MotionScheme.expressive()`. |
| Color: esquemas `expressive*` y color dinámico (`theme.md`) | No | Dos paletas propias y fijas, de Twitch (decisión del usuario). |
| Color: papeles (`theme.md`) | Sí | El morado solo donde hace falta; los papeles siempre en pareja (`primary` / `onPrimary`). |
| Letra con énfasis (`theme.md`, `*Emphasized`) | No | La letra la eligió el usuario (Space Grotesk e Inter); el énfasis ya va en el peso y el tamaño. |
| Escala de formas (`theme.md`) | En parte | El redondeo lo eligió el usuario (los valores de arriba), dentro de `Reswitch.formas`; no se usan los pasos «increased». |
| Formas abstractas y que cambian (`shapes.md`, `MaterialShapes`) | En parte | Las abstractas no: siguen en pruebas en la 1.5.0. El cambio de forma al pulsar, sí: botones (`formasBoton`, `formasBotonIcono`) y filas de Ajustes. |
| Movimiento dentro de una pantalla (`motion.md`) | Sí | Los muelles de `MaterialTheme.motionScheme`. |
| Paso entre pantallas (`transitions.md`) | Sí | «Adelante y atrás» con deslizamiento y fundido, con las curvas de Material y sin rebote (`PilaAnimada` y `Reswitch.transicion`, «Movimiento», arriba). |
| Atrás predictivo (`predictive-back.md`) | Sí | En todas las pantallas nuestras menos la primera, con `PilaAnimada`, con las escalas de la guía de Android (90 % y 110 %). |
| Elementos compartidos (`transitions.md`) | Sí, cuando haya | Al pasar de una lista a su detalle (las demás pantallas del móvil); hoy no hay ninguno. |
| Componentes Expressive (`components.md`) | Sí | La pieza estable que toque: hoy, la lista segmentada en Ajustes, los botones que cambian de forma, las esperas onduladas, la barra grande que se encoge y el buscador a pantalla completa (`BarraAjustes.kt`). `LoadingIndicator`, no (en pruebas). |
| Estados al pulsar y con foco (`states.md`) | Sí | La onda de Material en cada fila y botón; en la tele, el foco de «Lo que Reswitch pone encima». |
| Vibración (`haptics.md`) | Sí | Un toque corto al encender y otro al apagar cada interruptor (`vibrarAlternar`); «hecho» o «no» al guardar algo escrito (`vibrarGuardar`). |
| Accesibilidad (`accessibility.md`) | Sí | Filas de 72 o más y botones de 48, cada fila con interruptor es un solo toque; contrastes medidos en la tabla; textos y descripciones en español. Ajustes, probado con la letra al 200 % (2026-12-08): nada se corta. |
| Movimiento reducido (`accessibility.md`) | Sí | Con las animaciones quitadas en Android, todo cambia al momento (Compose lo respeta solo). |
| Tele y mando (`tv.md`) | En parte | Las reglas de foco, sí (el foco siempre visible y puesto al abrir cada pantalla; «El foco del mando», arriba). La librería `tv-material` y Expressive en la tele, no: la tele lleva piezas propias con nuestro aspecto (decisión del usuario). Los Ajustes de la tele son los del móvil con otras piezas (`AjustesTele.kt`); sus diálogos son los de Material, con la capa de foco más fuerte. |
| Diseño expresivo y repaso (`expressive-design.md`, `audit.md`) | Sí | Al proponer o revisar una pantalla, menos lo que choca con las decisiones de arriba (color dinámico, esquemas expressive, letra). |

## Cómo se propone un cambio de aspecto

Norma del usuario (2026-12-08): «se enseña la pantalla y se ponen en el prototipo interactuable»; y «siempre se ponen
las laminas sueltas y el prototipo interactuable».

1. **Primero en Design**, en el lienzo de aspecto, a tamaño real, con los colores, el redondeo, la letra y los
   interruptores de verdad. Cada pantalla propuesta va **de las dos formas**: como lámina suelta y dentro del prototipo
   que se puede tocar, con su navegación (`Prototipo.dc.html` en el móvil, con el selector de tema;
   `TelePrototipo.dc.html` en la tele, con el mando en pantalla).
   **Cada pantalla existe una sola vez** en el lienzo, en la tele y en el móvil (norma del usuario, 2026-12-08: «sí,
   móntalo así tanto en la tele como en el móvil y en todo design»): es una lámina-componente con la propiedad «tema»
   (claro u oscuro) y las llamadas que le pasa el prototipo. La versión en claro y los prototipos la usan con
   `dc-import`, sin copias, así que cambiar una lámina lo actualiza todo. Una propuesta nueva se hace como lámina única
   y se engancha al prototipo.
   **Un solo prototipo por aparato** (queja del usuario, 2026-12-09: «las propuestas tienen muchos prototipos ahora, en
   vez de meterlas en el mismo»): `Prototipo` (móvil), `TelePrototipo` (tele) y `ExtensionPrototipo` (extensión). Son
   los únicos con `is_interactive` (el botón Play); las láminas sueltas no lo llevan nunca, también las nuevas. Una
   pantalla nueva que se pueda tocar entra en el prototipo de su aparato, no en uno propio.
2. **Cuando el usuario la valida**, se quitan del lienzo las láminas que quedan sustituidas, y los colores aprobados
   viven en una sola tabla (`Valores.dc.html`, página «Colores, letra e icono»), además de en «Los valores», arriba.
3. **Después, ya programada**, se comprueba con capturas de la tele y el móvil virtuales (`CLAUDE.md`, «Cómo se hace un
   lote»).
