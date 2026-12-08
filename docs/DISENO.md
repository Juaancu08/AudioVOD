# Guía de diseño de Reswitch

Cómo se ve Reswitch en el móvil y en la tele. **La base es la skill `m3-expressive`**
(`.claude/skills/m3-expressive/SKILL.md`): sus normas de Material 3 Expressive (tema, movimiento con muelles, formas,
letra con énfasis, papeles de color, componentes, accesibilidad, rendimiento y errores comunes) valen tal cual. Esta
guía no las repite: solo pone encima lo propio de Reswitch. La skill es la base; donde el usuario ha decidido otra
cosa (`docs/PLAN.md`), manda su decisión, y esta guía dice en qué se aparta. Fuera de eso no hay normas propias que
contradigan la skill.

Una salvedad de método, no de diseño: los ejemplos de código de la skill pueden no coincidir con la librería que usa la
app (Compose BOM de `tv/gradle/libs.versions.toml`). Si un nombre no existe o cambió, se usa el que tenga la librería,
con la misma intención.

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

## Cómo se propone un cambio de aspecto

Primero en Design (un artefacto, a tamaño real, con los colores, el redondeo, la letra y los interruptores de verdad);
después, ya programado, se comprueba con capturas de la tele y el móvil virtuales (`CLAUDE.md`, «Cómo se hace un
lote»).
