# Plan de AudioVOD

Hacia dónde va y lo que ya está decidido. Lo pendiente concreto está en `docs/TAREAS.md`.

## El objetivo

Ver los VOD de Twitch con el audio completo, sin los tramos silenciados, en Chrome, en la tele y en el móvil, sin hacer
nada a mano: el servidor graba solo, la sincronía es automática y las apps se actualizan solas. Para uso personal del
usuario y de su hermano.

## Hoja de ruta

1. **Grabador en un servidor propio** y extensión de Chrome. *Hecho.*
2. **App de Android TV y móvil sobre Xtra**, con interfaz propia para el mando y el audio del servidor como pista de la
   lista de Twitch. *Hecha; falta probar varias cosas en el Chromecast.*
3. **Repositorio público y actualizaciones desde GitHub** (0.1.0). *Publicada y en el Chromecast; falta el móvil y ver
   una actualización de verdad con la 0.1.1.*
4. **Lo siguiente lo decide el usuario:** las funciones de Xtra que faltan en la tele, los detalles de la interfaz y las
   pruebas automáticas. Orden pendiente en `docs/TAREAS.md` («Espera por ti»).

## Decisiones tomadas

- **El orden de la tele nueva (2026-12-08).** Primero las propuestas en Design de las pantallas de la tele que faltan
  (Siguiendo, Explorar, Buscar, la página del canal y el reproductor), como láminas únicas enganchadas a
  `TelePrototipo`. Después se programa en dos lotes: A, Inicio, Ajustes como lista única, el foco al abrir el
  reproductor y el anillo de foco; B, las demás pantallas. La tele nueva se publica solo con los dos lotes hechos, para
  que nunca se vea a medias. Al final, los ajustes se conectan al reproductor de la tele. Palabras del usuario: «vale».
- **La extensión, con la estética de Reswitch (2026-12-08).** Su ventana y lo que pinta en la página de Twitch, con los
  colores, la letra, el redondeo y los interruptores de Reswitch, en claro y oscuro según Chrome. Se propone en Design
  junto con la tele y se programa después de ella. Palabras del usuario: «la extensión la tenemos olvidada, no se puede
  modernizar al nuevo estilo?».
- **Interruptor apagado algo más oscuro en claro (2026-12-08).** De `#848494` a `#828292`, lo mínimo para llegar a
  3:1 sobre su pista. Palabras del usuario: «sí a las dos, oscurécelo y publica la 0.3.4».
- **La paleta completa, sin colores nuevos (2026-12-08).** Los errores van en el rojo de «En directo» de Twitch y los
  colores de apoyo de Material (secundario y terciario), en los grises de la paleta; se descartó un morado suave para
  el apoyo. Palabras del usuario: «lo que me ha propuesto esta bien». Valores en `docs/DISENO.md`.
- **Cómo se proponen los cambios de aspecto (2026-12-08).** Cada pantalla propuesta va en Design como lámina suelta y
  también dentro del prototipo que se puede tocar; al validarla se quitan las láminas sustituidas y los colores viven
  en una sola tabla. Palabras del usuario: «se enseña la pantalla y se ponen en el prototipo interactuable» y «siempre
  se ponen las laminas sueltas y el prototipo interactuable». Detalle en `docs/DISENO.md`.
- **Todos los ajustes, rehechos en los nuestros (2026-12-08).** Los ajustes de Xtra se rehacen todos en los Ajustes
  de Reswitch, con el mismo aspecto, y desaparece «Todos los ajustes», que lleva a los viejos. Palabras del usuario:
  «no, los quiero todos reechos»; poner solo una parte con nuestro aspecto y dejar el resto como estaba «no es lo que
  hemos dicho».
- **Cómo quedan todos los ajustes (2026-12-08).** Aprobada la organización propuesta (pantalla principal por bloques
  y subpantallas Reproductor, Botones del reproductor, Chat, Listas y pantallas y Descargas, con buscador) y quitar lo
  que en Reswitch no hace nada o es técnico: los intermediarios y el cambio de vídeo en los anuncios, el token GQL, las
  pantallas «Token de la API», «Depurar» y «Tema», la biblioteca de red, el idioma, la dirección, la frecuencia y el
  navegador de las actualizaciones y cinco ajustes técnicos del chat. Un ajuste quitado vuelve a su valor seguro (el
  que necesita Reswitch o el de fábrica de Xtra), para que nadie se quede con uno que ya no puede cambiar. Se hace en
  dos lotes; «Todos los ajustes» se queda hasta el segundo. Respuesta del usuario: «ok».
- **Los Ajustes de la tele, todos en la tele y en una sola lista (2026-12-08).** En la tele, Ajustes es una sola
  columna con todos los ajustes: los propios de la tele y todos los del móvil (Reproductor, Chat, Listas y pantallas,
  Descargas…), del mismo catálogo que el móvil, no una copia, con la estética nueva y el foco del mando. Fuera el
  botón «Todos los ajustes» y las dos columnas. Se esconden solo los que en la tele no sirven. Palabras del usuario:
  «quiero que sten todos los ajustes en la tv tambien y que sea una lista».
- **Los ajustes del reproductor, de verdad en la tele (2026-12-08).** Los que sirven en la tele (saltos, velocidades,
  calidad, dónde te quedaste, carga del vídeo…) se conectan a su propio reproductor para que funcionen; los que allí
  no tienen sentido (segundo plano, ventana flotante, notificación, botones del reproductor del móvil…) no salen.
  Palabras del usuario: «si, claro habra que hacerlos que funcionen, no?» y «los del grupo 1 no tienen sentido,
  entoces para que ponerlos?». El lote de la tele va en dos partes: primero el aspecto y la lista única de Ajustes;
  después, conectar esos ajustes al reproductor de la tele.
- **Sincronía por la marca de tiempo interna del audio**, no a ojo: las tramas del directo y del VOD son las mismas, y
  solo hay que guardar el ancla. El ajuste fino de la extensión queda para casos raros.
- **El servidor, en Google Cloud** (una máquina pequeña con Ubuntu), con un nombre de DuckDNS, HTTPS con Caddy y la clave
  en la dirección. El montaje en Oracle que explica el `LEEME.md` no se llegó a usar.
- **Solo se graba el audio** (70–100 MB por hora) y lo viejo se borra solo (`dias_retencion`, 30 en la configuración
  de ejemplo).
- **La app, sobre Xtra** (AGPL-3.0), metida como subárbol de git. En la tele, interfaz propia («A · Cartelera»: Inicio,
  Siguiendo, Explorar, Buscar y Ajustes); en el móvil, la de Xtra con el audio del servidor. **Nunca se sube nada a
  Xtra.**
- **Un solo repositorio público** (2026-12-06; desde el 2026-12-08, `github.com/Mvrex/Reswitch`), para que la app,
  la interfaz de móvil y la extensión se actualicen solas desde las releases de GitHub. El antiguo `AudioVOD-tv` se borró. Los commits van con
  el correo anónimo de GitHub. La historia se rehízo limpia ese día, sin datos privados.
- **La dirección del servidor no va en el APK:** cada aparato la pide una vez y la guarda.
- **Hasta la 0.2.3, la firma de la app fue la de pruebas de Xtra** (`debug-keystore.jks`, pública), la misma que tenían
  los aparatos, para poder instalar encima. Desde la 0.3.0, la propia de Reswitch (la mudanza, más abajo).
- **La extensión no va a la Chrome Web Store:** se instala en modo desarrollador con `instalar-extension.cmd`, que baja la
  última release.
- **Una versión común** para la app y la extensión, en el archivo `VERSION`.
- **La tele TCL queda fuera del proyecto** (2026-12-06): está formateada, en modo sencillo y sin wifi, y solo hace de
  pantalla del Chromecast. La app de tele se usa y se prueba en el Chromecast.
- **La numeración vuelve a empezar en la 0.1.0 (2026-12-06).** Se borran la release v1.3.0 y su etiqueta, y la primera
  versión publicada es la 0.1.0; la versión de prueba de «Actualizaciones solas» es la 0.1.1. La app solo la tiene el
  usuario (móvil, tele y Chromecast) y la extensión, su Chrome: él los desinstala y los vuelve a configurar, sin
  mantener nada de las versiones viejas. Es la única vez que el número baja.
- **La clave de sesión de Twitch no pasa por Claude.** `vod_1440.py` la pide con `getpass`; no se cambia a leerla del
  portapapeles.
- **Directos del móvil en 2K, con anuncios (2026-12-07).** La interfaz de móvil pide los directos y los VOD a Twitch con
  la sesión del usuario, igual que la tele, para que salga el 1440p. Los servidores contra anuncios de Xtra quedan
  apagados y sus ajustes ocultos: pedían la lista sin la sesión, y Twitch entonces no da el 1440p. A cambio, en los
  directos salen los anuncios de Twitch, como en la tele.
- **Una grabación con huecos se usa igual en la tele y en el móvil (2026-12-07).** En el hueco suena el audio de Twitch
  y al acabar vuelve la grabación, con un salto corto de imagen en cada cambio. Antes, en el móvil, un solo hueco
  hacía que sonara Twitch en todo el VOD.
- **Nombre: Reswitch (2026-12-07, confirmado el 2026-12-08).** Rima con Twitch y es lo que hace: volver a cambiar el
  audio. Sin «Twitch» ni su logo en el nombre o el icono, porque es una marca. El repositorio pasa a
  `github.com/Mvrex/Reswitch` (2026-12-08, lo renombró el usuario); el paquete y la firma cambian una vez, en la
  mudanza (más abajo).
- **Logo: la idea A, «Hueco cosido» (2026-12-08).** Una onda de sonido en barras claras con el tramo que Twitch dejó
  en silencio cosido en zigzag morado (#A66BFF), sobre fondo casi negro. Sustituye a la C (el interruptor con la onda),
  que fue la de la 0.3.0: el usuario cambió de opinión el mismo día. Elegida entre tres en Design, vistas a tamaño
  real. En la tele, el cartel lleva el dibujo y «Reswitch» con «Re» en morado.
- **Móvil con carrocería propia (2026-12-07):** en Compose, al estilo Material 3 Expressive de Android 16, pantalla a
  pantalla, sobre el motor de Xtra. De la app de Twitch se toma solo el orden de las cosas, no su diseño. El reproductor
  sigue de momento siendo el de Xtra con lo nuestro enganchado dentro.
- **La tele y el móvil, con el mismo aspecto (2026-12-07):** oscuro, como las apps de streaming, con los mismos colores,
  redondeo y letra. El móvil tiene además tema claro (2026-12-08, abajo); la tele, siempre oscura. No gustan el azul ni los colores de la tele de ahora. La tele no pasa a Expressive: sigue pensada para
  el mando, solo con ese aspecto.
- **Activar o desactivar, con interruptor o tic (2026-12-07)**, nunca con texto.
- **Color fijo, morado, a partir de los de Twitch (2026-12-08).** La app no usa los colores del sistema de cada
  aparato (la tele no los tiene): un morado propio fijo, sacado de la paleta de Twitch (su morado y sus fondos
  oscuros), con los tonos que pida Material 3 Expressive para que se lea bien. De Twitch, solo los colores.
- **Aspecto elegido: la propuesta A en pastel (2026-12-08).** Elegida en Design: fondos y grises de Twitch, morados
  claros de su escala solo en interruptores, botones, barras, insignias y algún texto destacado; iconos y títulos de
  apartado sin color. El icono de la app conserva su morado. Los valores exactos están en `docs/DISENO.md`.
- **Tema claro y oscuro en el móvil (2026-12-08).** Idea del usuario («podriamos hacer claro y oscuro»); propuesta
  aprobada en Design («vale.. me gusta»). En Ajustes → Aspecto → Tema: «Automático» (viene puesto, sigue al móvil),
  «Claro» u «Oscuro», y toda la app lo sigue, también las pantallas de Xtra que quedan. En claro, los colores del modo
  claro de Twitch y su morado (el pastel no se lee sobre blanco). La tele sigue siempre en oscuro.
- **La marca de audio completo (2026-12-08):** en la tele y en el móvil, lo que tiene el audio recuperado se marca con
  el icono real de la app en su forma redonda (el icono A en un círculo), sin texto, en lugar de la insignia «Audio
  completo». Los mismos estados en los dos: con grabación (también con huecos), el icono; sin grabación, nada; en
  directo, la insignia «En directo».
- **Nombre interno y firma propios, una sola vez, dentro del rediseño (2026-12-08).** El paquete de la app pasa a uno
  propio y la app se firma con una clave propia, en el objetivo «Móvil nuevo», y se registra en la verificación de
  desarrolladores de Google. Motivo: la firma de ahora es la clave de prueba pública de Xtra (certificado de Andrey
  Asadchy, con la contraseña en su código): Play Protect avisa en cada instalación y cualquiera podría firmar una app
  falsa con ella. Lo que dice la ayuda de Google (leída el 2026-12-08): la verificación será obligatoria en 2027 fuera
  de Brasil, Indonesia, Singapur y Tailandia; la cuenta gratis de distribución limitada no pide documento de identidad
  y admite hasta 50 aparatos autorizados; instalar por adb seguirá siendo posible.
- **Cómo es la mudanza (2026-12-08).** Paquete nuevo `com.mvrex.reswitch`. La clave la crea el usuario en su ventana
  (`tools/crear-firma.ps1`), vive solo en `privado/firma/` con su copia de seguridad, y las releases se firman en
  GitHub con ella guardada como secreto, que el usuario mete a mano en la web del repositorio. Sin versión puente ni
  aviso de mudanza: la app vieja solo está en la tele y el móvil del usuario, y él la desinstala a mano, instala
  Reswitch, pone el servidor y vuelve a entrar en Twitch. La primera release de la app nueva es la 0.3.0, con
  `Reswitch.apk`; la app vieja ya no se actualiza.
- **Nombre de desarrollador público: Mvrex (2026-12-08).** Es el que va donde haga falta un autor o desarrollador
  («Acerca de», el autor de la extensión, la ficha de Google). Es un alias público y puede ir a git; nada más personal.
- **Propuestas de diseño (2026-12-07):** primero en Design (un artefacto) y después se comprueban con capturas.
- **Uso personal:** las grabaciones y la dirección con su clave son solo para el usuario y su hermano.
- **Método de trabajo (2026-12-06):** el de Nexus y AceFlow: lotes por objetivos, documentos en `docs/` y dos chats,
  constructor y revisor (`CLAUDE.md`).

## Más adelante

Nada decidido todavía más allá de `docs/TAREAS.md`.
