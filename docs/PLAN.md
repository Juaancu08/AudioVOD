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

- **El último minuto de un vídeo cuenta como visto, en todo (2026-12-12).** Con menos de 1 minuto por delante, el
  vídeo se abre desde el principio y sale de «Seguir viendo» (venga del aparato o de Twitch), en la tele y el móvil y con una sola
  regla (`ReglasMotor.cercaDelFinal`); es lo que hace Twitch. Palabras del usuario: «sí, pon el último minuto en todo»
  (pregunta 15).
- **Los arreglos de la revisión, en siete lotes y en su orden, antes de seguir con el móvil (2026-12-11).** El orden
  de la pregunta 13 de `docs/TAREAS.md`: el audio que suena solo o sin grabación; la app que se cae o no se actualiza y
  lo privado; el grabador; la publicación y el check; la extensión; lo medio de la tele y el móvil; y la limpieza.
  Palabras del usuario: «vale, arregla todo».
- **La revisión del código entero va antes de seguir con el móvil (2026-12-11).** Antes de Siguiendo, Explorar,
  Guardado y el buscador (Móvil nuevo 49). Palabras del usuario: «vamos con revision del codigo entero» (pregunta 4).
- **Sin servidor, el Inicio de la tele no repite el aviso (2026-12-11, provisional).** Lo dice el indicador de la
  cabecera, como en la lámina `TeleCabecera`; y sin vídeo en la portada, la propia portada, con «Reintentar». El bloque
  de encima de «Populares» se quita: `TeleInicio` no lo lleva. Decidido por el ayudante mientras dormías, con tu permiso
  de esa noche; cámbialo si no te gusta (pregunta 11 de «Espera por ti»).
- **«Audio completo» en las insignias, solo si no falta ningún tramo (2026-12-11, provisional).** La insignia de la
  portada del Inicio y la de arriba del reproductor (tele y móvil) dicen «Audio completo» solo si la grabación recupera
  todos los tramos silenciados. Las tarjetas, la fila «Con audio completo» (que conserva su nombre) y las etiquetas del
  móvil siguen marcando que hay grabación: saberlo tarjeta a tarjeta pediría la lista de Twitch y el `info.json` de
  cada una. Decidido por el ayudante mientras dormías (pregunta 11).
- **Con el chat abierto, el vídeo de la tele va entero (2026-12-09).** Quedan las franjas negras arriba y abajo, con los
  degradados de la lámina por encima: quitarlas costaba recortar o tapar un cuarto de la imagen. Palabras del usuario:
  «si», a publicar la 0.4.2 con la opción C.
- **Las pantallas de la tele que faltaban, aprobadas en Design (2026-12-09).** Siguiendo, Explorar (con la página de
  una categoría), Buscar, la página de un canal y el reproductor de la tele, en la página «Tele» del lienzo de aspecto y
  en `TelePrototipo`, con cuatro cambios: los tramos de la barra en dos colores como en la extensión (morado,
  recuperado; rojo, sin grabación) con la leyenda en la línea del tiempo; un aviso de 4 s «Sigues donde lo dejaste» al
  abrir un vídeo por donde ibas; las pestañas que se abren al pasar el foco; y los títulos de pantalla a 40 con la caja
  de buscar redonda. Al abrir el reproductor, el foco ya está en Pausa, con anillo; las filas de Ajustes llevan anillo
  de foco. Palabras del usuario: «me parece bien».
- **Grabaciones: las 180 más recientes (2026-12-09).** El grabador deja de borrar por días y guarda las 180
  grabaciones más recientes en total, entre todos los canales: al llegar a la 181 se borra la más antigua, sea del
  canal que sea. Seguro de espacio: si el disco llega al 90 % antes, también se borran las más antiguas hasta bajar de
  ahí. Nunca una grabación en curso; el número y el porcentaje, en `config.json`. Va en la parte 2c. Palabras del
  usuario: «sí, 180 en total y en la última tanda».
- **El reproductor del móvil, como en Design (2026-12-11, provisional).** Visto bueno del ayudante, mientras el usuario
  dormía, a las decisiones a–i de la pregunta 10 (`docs/TAREAS.md`): dos toques a un lado saltan 10 s; de pie, título,
  canal, insignia y leyenda debajo del vídeo; calidad, audio y velocidad en una hoja que sube desde abajo, que se abre
  siempre desde su botón (la insignia es un atajo más, porque desde el 2026-12-11 «Audio completo» solo sale si no
  falta ningún tramo); el audio, con el interruptor «Audio de tu servidor»; de pie y con los botones a la vista, sin el
  aviso del tramo pero con «Sigues donde lo dejaste»; el reproductor pequeño con ✕ además de deslizarlo; la
  notificación dice qué audio suena; los botones de fábrica, los de Xtra; y el programa en 3 lotes. Palabras del
  usuario, al irse a dormir: «sobre las propuestas, haz las que me hubieses recomendado a mí». Decidido además por el
  constructor en el lote 2a: el lote 2 va en dos mitades; lo descargado y el reproductor alternativo de Xtra siguen con
  la pantalla de Xtra; y, con algún tramo sin grabar, el interruptor dice «Con los tramos que se grabaron» en vez de
  «Completo, sin silencios». Y, decidido por el ayudante: de pie y con los botones a la vista, los avisos van debajo de
  la información (encima del chat), sin tapar título, canal, insignia ni leyenda.
- **Reproductor único y seguir sobre Xtra (2026-12-09).** El usuario prefiere un reproductor único nuestro para la tele
  y el móvil, sobre el motor de Xtra, en lugar de rehacer la app sin Xtra (tarea en «Móvil nuevo»). Palabras del
  usuario: «apunta el reproductor único en la lista».
- **Conectarse al servidor con la cuenta de Twitch (2026-12-08).** El aparato manda al servidor la sesión de Twitch que
  ya tiene (la extensión, la de Chrome); el servidor la comprueba con Twitch, solo admite las cuentas de los dos
  hermanos, la descarta sin guardarla y da al aparato un permiso propio; conectado, ya no depende de Twitch. Todos los
  aparatos (tele, Chromecast, móviles y Chrome) entran solo así: sin página de activación ni código corto de respaldo.
  La lista de aparatos, con su botón para quitar uno, y el estado del servidor van en nuestros Ajustes de la app (y en
  la ventana de la extensión si encaja). Si algún aparato no pudiera usar la sesión de Twitch, se le pregunta al
  usuario antes de buscar otra salida. Sin registrar ninguna app en Twitch. Sustituye a la clave de cuatro palabras y
  al código con QR. Palabras del usuario: «lo hacemos así» y «la página de activación no hace falta si Reswitch entra
  a mi cuenta a través del inicio de sesión de Twitch».
- **Servidor y aparatos (2026-12-08, aprobado en Design: lámina «Servidor y aparatos»).** En Ajustes del móvil, una
  pantalla con el estado del servidor, la cuenta con la que se entró y los aparatos con acceso. Palabras del usuario:
  «sí, las cuatro me valen». Las cuatro:
  1. La lista de aparatos, con su papelera, solo en la app del móvil; la extensión enseña el estado y su cuenta.
  2. Cada hermano ve y puede quitar también los aparatos del otro.
  3. Quitar un aparato le corta el acceso sin bloquearlo para siempre: si en él sigue abierta la sesión de Twitch,
     vuelve a entrar solo (lo dice una nota en la pantalla); para un aparato perdido, se cierra su sesión en Twitch.
  4. En la tele, solo el estado del servidor en sus Ajustes; la lista, en el móvil.
- **La dirección del servidor, dentro de la app y la extensión (2026-12-08).** No se escribe en ningún aparato: se mete
  al compilar desde un secreto de GitHub (nunca en git), con un modo escondido para cambiarla a mano. Queda escondida,
  no cifrada; la seguridad es la cuenta de Twitch. Palabras del usuario: «vale, lo hacemos así». Sustituye a la regla
  de antes («la dirección no va en el APK: cada aparato la pide una vez»). Va el dominio propio de Cloudflare (abajo).
  Hecho en la parte 2c-1: secreto `RESWITCH_SERVIDOR`; el modo escondido es un enlace por adb en la app y Alt+S en la
  ventana de la extensión.
- **Un dominio propio para el servidor (2026-12-08).** El usuario compró un dominio con el nombre de Reswitch en
  Cloudflare, con su cuenta (el nombre, solo en `privado/PRIVADO.md`: el dominio del servidor no va en git). El
  servidor usa solo ese dominio y DuckDNS se quita del todo (su actualización, su parte en Caddy y su token; la cuenta
  la borra el usuario) en el mismo paso en que se pone en el servidor lo nuevo de la app (2b y 2c), sin esperar a que
  los aparatos se actualicen: hasta que cada uno lo haga, suena el audio de Twitch. Ese paso hace las dos cosas a la
  vez, con vuelta atrás. Palabras del usuario: «pero quiero quitar el dominio del dns en cuanto hagamos la
  actualización». Cuándo exactamente (2026-12-09, el ayudante, en 2c-1): en cuanto se publica la
  versión que trae la dirección dentro (hecho al publicar la 0.4.0; la orden `--quitar-lo-viejo` ya no existe); hasta entonces convive con lo nuevo, para que los aparatos
  de hoy no se queden sin audio entre poner 2c-1 en el servidor y publicar. La
  app y la extensión traen la dirección dentro y entran con Twitch; no hay pantalla para escribirla, salvo el modo
  escondido de pruebas. El servidor actualiza él mismo su registro si cambia la IP, con un token de Cloudflare
  limitado a esa zona y a editar DNS que pone el usuario. Palabras del usuario: «[el dominio] ya está» y «no, que solo
  tenga el dominio y se borre el de duckdns; como el inicio de sesión se va a hacer por cuenta de twitch no es tanto
  lío ni poner servidores ni nada, va a ir integrado en la app».
- **Rellenar los huecos de la grabación con el VOD en curso y poner el grabador aunque haya directo (2026-12-08).**
  Mejora S11 del grabador: un hueco (un reinicio, una actualización o un corte) se rellena con el audio del VOD que
  Twitch va generando durante el directo, antes de que lo silencie, si los datos dicen que es fiable. Con ese
  paracaídas, la parte 2a (solo el grabador) se pone en el servidor nada más cerrarla, aunque haya directo; DuckDNS
  sigue hasta la versión nueva de la app. Palabras del usuario: «¿y si coge ese trozo del VOD que se genera en Twitch
  cuando todavía está en directo? Twitch, hasta que no sube el VOD completo una vez terminado el directo, no silencia
  nada» y «avísame cuando termine la primera tanda, hacemos eso y ya continuamos y somos felices, y para otra
  actualización que hagamos ya tenemos ese paracaídas de cogerlo del VOD generado».
  El 2026-12-08 el usuario autorizó expresamente poner 2a durante un directo, avisado de que la norma dice nunca y de
  que quedaría un hueco que S11 rellena a los pocos minutos («si», a «¿Lo pongo en el servidor ahora, aunque haya
  directo?»). Vale para esa vez: la próxima, se vuelve a preguntar.
  El 2026-12-09 lo volvió a autorizar expresamente para 2c-1, con illojuan unas 8 horas en directo y avisado de que el
  grabador se reinicia unos segundos: «si, ponlo, antes el salvavidas lo ha hecho bien». También vale solo para esa vez.
- **Mejorar todo el servidor y que el audio cargue al momento al saltar (2026-12-08).** Las mejoras S1 a S10 de
  `docs/REVISION.md` y medir y arreglar la espera del audio al adelantar o retrasar. Palabras del usuario: «¿no se puede
  mejorar aún más el código de, por ejemplo, que cuando le doy a las flechas de dirección para adelantar o retrasar el
  VOD hay veces que tarda un poquito en cargar el audio y cosas de esas? Aparte de mejorar todo lo demás, cambiar la
  dirección del server a retwitch, etc.».

- **El lote «Extensión y seguir por donde ibas», en dos partes y una sola versión (2026-12-08).** Parte 1: seguir por
  donde ibas, la extensión y su instalador nuevo; parte 2, en otro chat: el servidor. Se publica una versión cuando el
  lote entero está hecho. Palabras del usuario: «vale, pues el lote se divide en 2 y publicamos la versión cuando el
  lote completo esté hecho».
- **Un instalador mejor para la extensión, sin la tienda de Chrome (2026-12-08).** Doble clic, primera carga guiada y
  al día sola desde la carpeta. Palabras del usuario: «¿se puede hacer un instalador mejor para la extensión?» y «pero...
  ¿se puede hacer como parte de este lote?».

- **Mejorar el servidor en este lote (2026-12-08).** Se analiza el grabador, se propone una lista de mejoras y una
  forma de conectarse sin copiar el enlace largo, eliges qué se hace y se programa en el repositorio y se prueba en
  local; se pone en el servidor solo con tu sí y sin directo en marcha. Si se perdiera una grabación, el respaldo es tu
  copia de Stream Recorder. Palabras del usuario: «en este mismo lote vamos a poner también mejorar el server, ya que
  creo que es una versión muy primitiva de lo que hicimos y podría estar mejor…» y «no te estoy diciendo que lo
  cambiemos, solo mejorarlo, nos traemos el código aquí, lo mejoramos aquí y cuando termine la grabación lo
  actualizamos».

- **Antes de la tele, un lote de la extensión y de seguir por donde ibas (2026-12-08).** La extensión con la estética
  de Reswitch y que el punto donde te quedas en un VOD sea el mismo en la web de Twitch, la tele y el móvil, cada
  hermano con su cuenta. Va antes de las propuestas de la tele, que se retrasan un lote. Palabras del usuario: «vamos a
  hacer un lote solo de la extensión y de seguir por donde estaba independientemente de si es en la web o en nuestra
  app».
- **El orden de la tele nueva (2026-12-08).** Primero las propuestas en Design de las pantallas de la tele que faltan
  (Siguiendo, Explorar, Buscar, la página del canal y el reproductor), como láminas únicas enganchadas a
  `TelePrototipo`. Después se programa en dos lotes: A, Inicio, Ajustes como lista única, el foco al abrir el
  reproductor y el anillo de foco; B, las demás pantallas. La tele nueva se publica solo con los dos lotes hechos, para
  que nunca se vea a medias. Al final, los ajustes se conectan al reproductor de la tele. Palabras del usuario: «vale».
- **La extensión, rediseñada entera (2026-12-08).** No basta con cambiarle el aspecto: se repiensa qué es y dónde vive.
  La primera propuesta (la misma ventana con los colores de Reswitch) se rechazó. La nueva parte de llevar el centro al
  reproductor de Twitch (un botón en sus controles con un panel), marcar en su barra los tramos silenciados
  (recuperados o no) y en sus listas los VOD con grabación, y dejar la ventana de Chrome solo para configurar, con una
  bienvenida la primera vez. Lo que va sobre Twitch sigue su tema; la ventana, el de Chrome. Nada pierde función. Se
  programa antes que la tele. Palabras del usuario: «la extensión la tenemos olvidada, no se puede modernizar al nuevo
  estilo?» y, al ver la primera propuesta, «pero... no quiero cambiar lo visual, quiero un rediseño completo de la
  extensión». La propuesta (página «Extensión» del lienzo de aspecto) la aprobó el 2026-12-08: «me gusta».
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
- **El servidor, en Google Cloud** (una máquina pequeña con Ubuntu), con el dominio propio (arriba), HTTPS con Caddy y
  la entrada con la cuenta de Twitch (la clave en la dirección y DuckDNS se quitan al publicar la versión de 2c). El
  montaje en Oracle que explica el `LEEME.md` no se llegó a usar.
- **Solo se graba el audio** (70–100 MB por hora) y lo viejo se borra solo: se guardan las 180 grabaciones más
  recientes (arriba).
- **La app, sobre Xtra** (AGPL-3.0), metida como subárbol de git. En la tele, interfaz propia («A · Cartelera»: Inicio,
  Siguiendo, Explorar, Buscar y Ajustes); en el móvil, la de Xtra con el audio del servidor. **Nunca se sube nada a
  Xtra.**
- **Un solo repositorio público** (2026-12-06; desde el 2026-12-08, `github.com/Mvrex/Reswitch`), para que la app,
  la interfaz de móvil y la extensión se actualicen solas desde las releases de GitHub. El antiguo `AudioVOD-tv` se borró. Los commits van con
  el correo anónimo de GitHub. La historia se rehízo limpia ese día, sin datos privados.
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
