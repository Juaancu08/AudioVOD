# Historial

Lo que se ha hecho, de lo más nuevo a lo más viejo. Una sección por lote, con una línea por cosa. Lo anterior al
2026-12-06 sale de `ESTADO.md` y `NOVEDADES.md` (borrados ese día).

Las secciones de una versión publicada se titulan con su número: `## X.Y.Z · fecha · título`. **Su texto es el de la
release en GitHub** (lo copia `.github/workflows/publicar.yml` hasta la siguiente sección), así que se escriben para quien
la instala.

## 0.5.1 · 2026-12-12 · Seguir viendo con el último minuto y muchos arreglos

- **Seguir viendo:** un vídeo al que le queda menos de 1 minuto cuenta como visto. Sale de «Seguir viendo» (lo vieras
  en este aparato o en otro) y, al abrirlo, empieza desde el principio. Igual en la tele y el móvil.
- **El audio:** una pausa sigue en pausa al cruzar un tramo, cambiar el audio o bloquear la pantalla; «Apagar a una
  hora» ya no hace que el vídeo vuelva a sonar desde el principio; un corte de red vuelve al mismo punto en vez de
  pasarse al audio de Twitch; abrir un VOD ya no espera al servidor si está caído.
- **Móvil:** la barra y la velocidad de la notificación van con el reproductor de Reswitch; si Android cierra la app,
  el vídeo vuelve por donde iba (y en pausa si lo estaba); cambiar el modo oscuro ya no lo pausa.
- **Tele:** el Inicio carga antes y pide mucho menos a Twitch; «Seguir viendo» dice por dónde ibas nada más volver de
  un vídeo; la cabecera y Ajustes dicen lo mismo del servidor.
- **Actualizaciones y copias:** una instalación que falla ya no deja la app sin actualizarse; la versión nueva se
  descarga sin volver a preguntar a GitHub; recuperar una copia de seguridad recupera los ajustes y la base, o nada con
  un aviso; el permiso de tu servidor no sale del aparato en las copias.
- **Chrome:** la extensión ya no gasta el límite de entradas de la casa con un permiso rechazado; al pasar a otro VOD
  ya no suena un momento el anterior; a 1,5× o 2× la grabación no suena aguda; se pone al día solo con Chrome cerrado.

## Grabador 2.2.1 en el servidor · 2026-12-12

- Puestos en el servidor el grabador 2.2.1 (con lo del 2.2.0: maratones de más de 26 h, cambio de formato del audio,
  disco lleno y R30) y la puerta 1.0.1, sin directo y con `actualizar.sh`. La prueba de las herramientas del PC se
  salta allí, donde solo está `servidor/` (paraba la actualización).

## Lote «El último minuto» · 2026-12-12 (Revisión 18; R32)

- Un vídeo al que le queda menos de 1 minuto cuenta como visto: se abre desde el principio (antes, solo con menos de
  15 s), también con el reproductor de Xtra, y sale de «Seguir viendo», lo vieras en este aparato o en otro. Una sola
  regla en la tele y el móvil, con su prueba. En la 0.5.1.

## Lote «Limpieza», 7c · 2026-12-12 (Más adelante 1; R3)

- El grabador (2.2.1), partido solo moviendo código: `grabador.py` (configuración, canales en marcha y bucle principal),
  `canal.py` (cada canal: grabar, buscar el VOD y rellenar), `grabaciones.py` (el índice y cada grabación) y `red.py`
  (lo que se pide a Twitch). `actualizar.sh` copia los archivos nuevos; sus pruebas, las dos herramientas que lo usan y
  `tools/grabacion_con_hueco.py` apuntan al archivo nuevo de cada cosa. Puesto en el servidor el 2026-12-12.
- Se quedan enteros, con el porqué en `docs/REVISION.md` (R3): `content.js`, `Reproductor.kt`, `CatalogoAjustes.kt` y
  el `Repositorio` de `Datos.kt`.
- Comprobado con el check y las 124 pruebas del grabador, las mismas que antes.

## Lote «Limpieza», 7b · 2026-12-12 (Más adelante 1; R3)

- Partidos, solo moviendo código, cinco archivos grandes de la app: `CaraMovil.kt` (con `ControlesMovil.kt`,
  `InfoMovil.kt` y `OpcionesMovil.kt`), `Pantallas.kt` (con `InicioTele.kt`, `BuscarTele.kt`, `CanalTele.kt` y
  `SesionTele.kt`), `PantallaReproductor.kt` (con `PiezasReproductor.kt`, `BarraReproductor.kt` y
  `OpcionesReproductor.kt`), `AjustesActivity.kt` (con `PantallaAjustes.kt`) y los modelos de `Datos.kt` (`Modelos.kt`).
- Comprobado que cada línea de código sigue igual (solo cambian las importaciones, las cabeceras nuevas y lo que pasa de
  `private` a `internal` para verse entre archivos), con el check y una pasada por la tele y el móvil virtuales. Sin
  publicar.

## Lote «Limpieza», 7a · 2026-12-12 (Revisión 15 y 16; R32 y R33)

- Fuera lo que no usaba nadie (dos funciones del foco de la tele, un icono, un texto que solo usaban las pruebas y
  `fonttools`) y, solo en el repositorio, la ruta vieja del servidor con la clave (`--quitar-lo-viejo`), quitada del
  servidor al publicar la 0.4.0.
- Una sola forma de cada cosa: pedir el foco, el modo combinado del audio, el nombre de una calidad y el tema de Xtra;
  la cara del reproductor del móvil ya solo pinta. Las dos reglas de «cerca del final» esperan la pregunta 15.
- `ARQUITECTURA.md`, `HERRAMIENTAS.md` y `tv/AUDIOVOD.md` dicen lo que hay; del `LEEME.md`, corregido lo falso.
- Comprobado con el check y una pasada por la tele y el móvil virtuales (abrir, Inicio, un VOD y Ajustes).

## Lote «Lo medio de la tele y el móvil», 6b · 2026-12-12 (Audio 17, Revisión 13 y 14; R24, R25 y R29)

- La barra y la velocidad de la notificación del móvil pasan por el reproductor de Reswitch, como sus saltos (el chat
  del VOD se entera); al coger el reproductor, se para lo que Xtra tuviera cargando.
- Abrir un VOD busca la grabación a la vez que pide el vídeo a Twitch; con el servidor caído o colgado ya no se esperan
  4 s en cada VOD.
- Si Android cierra la app, el vídeo vuelve por donde iba, en pausa si lo estaba, y pequeño si lo estaba; cambiar el
  modo oscuro ya no lo pausa; con el reproductor pequeño, salir no abre la ventana flotante; el chat ya no deja memoria
  ocupada al cerrar cada vídeo.
- En Ajustes, una fila cambiada desde la lupa sale cambiada debajo; entrar o salir de la cuenta vuelve a empezar la app
  como Xtra; «Guardar una copia» lleva también «Audio de mi servidor».

## Lote «Lo medio de la tele y el móvil», 6a · 2026-12-12 (Actualizaciones solas 15, Revisión 5, 11 y 12; R14, R15, R22, R23 y R28)

- Recuperar una copia de seguridad recupera los ajustes y la base en cualquier orden en que se elijan, o nada si falta
  uno (con un aviso), y la app se vuelve a abrir siempre: antes podía no recuperar nada o machacar la base.
- El Inicio de la tele pide a Twitch solo lo que le falta, de 4 en 4, y los canales que sigues una vez (antes, cientos
  de consultas al abrir); «Seguir viendo» dice por dónde ibas nada más volver de un vídeo; las miniaturas de la barra
  se cargan según se buscan.
- La cabecera y Ajustes de la tele dicen lo mismo del servidor; Atrás solo actúa sobre la pantalla de arriba; el código
  de entrar con Twitch se renueva antes de caducar.
- La versión nueva se descarga sin volver a preguntar a GitHub y no vuelve a empezar al salir de la app.

## Lote «La extensión» · 2026-12-12 (Audio 18 y 19; R18, R26 y R31)

- Si el servidor rechaza un permiso recién dado, la extensión ya no vuelve a entrar en cada petición (gastaba el límite
  de entradas de toda la casa): la regla de la app, de menos de un minuto. Al cerrar la sesión de Twitch, olvida el
  permiso; entrar y las listas tienen plazo.
- Al pasar a otro VOD sin recargar, ya no suena un momento la grabación del anterior; a 1,5× o 2× la grabación
  conserva el tono. Una sola regla para colocar los trozos en la app y la extensión; el panel sin servidor dice lo que
  pasa; si Twitch contesta con error, los tramos silenciados se vuelven a pedir.
- El actualizador de la extensión pone la versión nueva solo con Chrome cerrado (con Chrome abierto, la ventana ya leía
  la nueva: visto en un Chrome aparte) y la tarea de Windows, cada 10 minutos, ejecuta una copia fija suya, no la que
  llega con cada versión. Con su prueba automática.

## Capturas fuera de la historia · 2026-12-12 (pregunta 14, Revisión 6)

- Las 16 capturas viejas (`capturas/`) borradas también de la historia con `git filter-repo`: `main` y las etiquetas
  v0.1.0 a v0.5.0 reescritas y subidas a la fuerza, en un solo push, sin lanzar el flujo de publicar. Las 16 releases,
  con los mismos archivos y huellas; la última sigue siendo la 0.5.0. Lo que GitHub guarda de antes, en Revisión 17.

## Lote «La publicación y el check» · 2026-12-12 (Revisión 7, 8 y 10; R20, R21 y R27)

- La publicación en GitHub, en tres trabajos: las pruebas de la app y la extensión primero, sin secretos; compilar con
  la firma, sin permiso de escribir; y crear la release, sin ver la firma. Las acciones de otros, fijadas por SHA (lo
  vigila el check), la etiqueta tiene que estar en `main` y la dirección del servidor va tapada en el registro (R20).
- El check vigila de verdad lo privado (`tools/vigilar_privado.py`): el usuario SSH, claves, tokens, rutas de un PC,
  correos y el nombre del equipo, también en lo preparado con `git add`; MAL sin `privado/`. Además importa las
  herramientas, lee los `.ps1`, no toma un fallo de git por «nada» y mira el paquete del APK (R21).
- `vod_1440` vuelve a arrancar y pasa la sesión de Twitch a streamlink en un archivo temporal, con la misma función
  que el grabador (`conf_sesion`, sin cambio para el servidor: va en el grabador 2.2.0, puesto con el 2.2.1); los scripts de
  los secretos de GitHub copian sin el historial del portapapeles (R27).

## Lote «El grabador» · 2026-12-11 (Servidor 7 a 10; R9, R10, R11, R30 y parte de R32)

- El grabador sigue guardando tras 26 h de directo: la marca de tiempo del audio da la vuelta (26,5 h en TS, 24,8 h en
  fMP4 de 32 bits) y ahora se guarda «desenrollada», también al rellenar con el VOD y en el ancla (R9).
- Si el formato del audio cambia a mitad de emisión, lo que llega sigue en otra grabación de la misma emisión en vez de
  perderse (R10). Aún no suena: la app y la extensión ven solo la primera (Audio 20).
- Con el disco lleno, el grabador arranca igual y borra lo más antiguo para hacer sitio (R11).
- Los detalles del grabador y la puerta (R30): quitar una cuenta vale siempre, sin canales sigue en marcha, la lista
  del directo pide otra dirección a los 3 fallos o 20 s, una sola escritura atómica (`disco.py`) y volver atrás para la
  puerta si la trajo la actualización. Fuera `--servir` del grabador y de `grabacion_con_hueco.py` (R32). Grabador 2.2.0 y puerta 1.0.1, puestos en el
  servidor el 2026-12-12 con el 2.2.1.

## Lote «La app que se cae o no se actualiza, y lo privado» · 2026-12-11 (Actualizaciones solas 14 y 16, Revisión 2, 6 y 9; R12, R13, R16, R17 y R19)

- Una instalación que falla o se cancela ya no deja el actualizador parado: «Actualizar» vuelve a funcionar, la
  cabecera deja de decir «se instala al salir» y se reintenta sola a la hora (R12). La regla, en
  `ActualizacionSola.trasInstalar` con su prueba (`RespuestaInstaladorTest`).
- Abrir un enlace con un vídeo por restaurar ya no puede cerrar la app (R13).
- Fuera el «instalar actualización» de Xtra que otra app podía usar para abrir pantallas de Reswitch (R16).
- El permiso del servidor y su `id` van aparte (`audiovod_puerta`) y no salen del aparato ni en la copia de Google ni
  al pasar a otro móvil; tampoco la sesión de Twitch al pasar a otro móvil (R17, con `CopiaSeguridadTest`).
- Fuera de git las 16 capturas viejas con datos de otras personas; el check no deja que vuelvan (R19). Siguen en la
  historia del repositorio (pregunta 14).

## Lote «El audio que suena solo o sin grabación» · 2026-12-11 (Audio 13 a 16; R5 a R8 y parte de R24)

- «Apagar a una hora» pausa con el motor donde iba; antes el servicio vaciaba el reproductor y el vídeo podía volver a
  sonar desde el principio (R5).
- El motor guarda si debe sonar y cada carga lo respeta: una pausa sigue en pausa al cruzar un hueco, cambiar el audio
  o bloquear la pantalla nada más abrir un VOD (R6).
- La grabación de un VOD la busca el motor al abrirlo, igual en la tele y el móvil, en el índice que comparten con el
  Inicio (R7).
- Solo un fallo de algo pedido a tu servidor pasa a Twitch hasta el final; un corte de red recarga en el mismo punto,
  con cuatro reintentos (R8).
- Del motor (R24): recargar en los últimos 15 s sigue donde iba; un motor que se cierra tarde no suelta el reproductor
  del vídeo siguiente; los saltos de la notificación no hacen nada en un directo.
- Lo que decide el motor, en `ReglasMotor` con su prueba (`ReglasMotorTest`).

## Lote «Revisión del código entero» · 2026-12-11 (Revisión 1)

- Todo lo nuestro leído línea a línea por ocho lectores con contexto limpio, sin cambiar código: 34 hallazgos en
  `docs/REVISION.md` (R1 a R34; nueve graves, R5 a R13), cada uno con su arreglo y su tarea.

## 0.5.0 · 2026-12-11 · El móvil nuevo: su reproductor y su Inicio

- **El reproductor del móvil, nuevo:** los VOD, directos y clips se ven con el reproductor de Reswitch, el mismo motor
  que la tele. Debajo del vídeo, el título, la insignia de audio, la leyenda de los tramos y el chat; la barra con los
  tramos silenciados en morado (los recupera tu servidor) o en rojo (no hay grabación); la hoja «Calidad y opciones»
  con la calidad, el audio de tu servidor y la velocidad; y el menú ⋮ con todo lo de antes (descargar, guardar,
  compartir, espectadores, emotes y chat) y «Apagar a una hora».
- **Gestos y botones:** dos toques a un lado del vídeo saltan; tumbado, dos toques en el centro abren el chat; de pie,
  arrastrar el vídeo hacia abajo lo hace pequeño. Los botones que eliges en «Botones del reproductor» salen en él.
- **Tumbado y fuera de la app:** pantalla completa con el chat al lado si lo pides; la ventana flotante, la
  notificación y la pantalla de bloqueo dicen qué audio suena («Audio de tu servidor», «Audio de Twitch» o «En
  directo») y sus botones de atrás y adelante saltan como los del reproductor.
- **El Inicio del móvil, nuevo:** la app abre en el Inicio de Reswitch, como el de la tele: «Seguir viendo», tus
  grabaciones, los directos y vídeos de tus canales y los populares de Twitch. Abajo, la barra nueva con Inicio,
  Siguiendo, Explorar y Guardado; arriba, la lupa, Ajustes y el aviso «Sin conexión» si tu servidor no responde. «Abrir
  la app en Siguiendo» sale de Ajustes: ahora siempre abre en el Inicio.
- **Tele y móvil:** «Audio completo» solo si la grabación recupera todos los tramos; con el audio de tu servidor apagado
  o el servidor caído, la insignia dice «Audio de Twitch» y la leyenda «N tramos silenciados»; el chat con la letra del
  diseño y los mensajes resaltados en morado.
- **Tele:** la portada del Inicio cuenta los tramos como el reproductor; con la app abierta, las grabaciones nuevas
  llegan al volver al Inicio sin que la fila salte; sin conexión con el servidor, el aviso sale una sola vez.
- **Arreglos:** si el servidor se cae a mitad de vídeo, «Solo audio» sigue sonando con el audio de Twitch; abrir un
  enlace de vídeo con la app cerrada ya no la cierra.

## Lote «Inicio del móvil» · 2026-12-11 (en la 0.5.0)

- **Móvil:** la app abre en el Inicio de Reswitch (lámina `MovilInicio`): «Seguir viendo», tus grabaciones, los
  directos y vídeos de tus canales y los populares de Twitch, con la barra de abajo nueva (Inicio, Siguiendo, Explorar
  y Guardado), la lupa, Ajustes y el aviso «Sin conexión» si tu servidor no responde. En claro y en oscuro.
- **Tele:** nada cambia a la vista; su Inicio y el del móvil sacan los datos y las reglas del mismo sitio.

## 2026-12-11 · Inicio del móvil, la propuesta (Móvil nuevo 47)

- Propuesta en Design de la primera pantalla del móvil, que sustituye a la portada de Xtra: lo del Inicio de la tele
  hecho para el dedo, con la barra de abajo nueva, en claro y oscuro y con sus estados; el prototipo del móvil ya abre
  en ella. Sin programar nada.

## Lote «Tumbado y fuera de la app» (reproductor único, lote 3) · 2026-12-11 (en la 0.5.0)

- **Móvil:** la notificación (y la pantalla de bloqueo) dice qué audio suena junto al canal: «Audio de tu servidor»,
  «Audio de Twitch» o «En directo», y cambia al momento si apagas el audio de tu servidor o se cae.
- **Móvil:** atrás y adelante de la notificación y de los auriculares saltan como los botones del reproductor (los toques
  seguidos se juntan), con las flechas circulares de Reswitch; la ventana flotante lleva los iconos de Reswitch.
- **Móvil:** tumbado, «Calidad y opciones» y «Más opciones» se quedan por debajo del título y sin la barra de Android
  encima; de pie, la hoja no pasa del alto de su diseño. Con el chat al lado, el título del vídeo ya se lee.
- **Por dentro:** el reproductor de Xtra ya no decide nada del audio de tu servidor: los huecos de la grabación, la caída
  del servidor y qué suena se deciden en un solo sitio, el mismo para la tele y el móvil.

## Lote «El móvil de pie», segunda mitad · 2026-12-11 (en la 0.5.0)

- **Móvil:** el menú ⋮ del reproductor, con lo que traía Xtra (descargar, guardar, compartir, la lista de espectadores,
  buscar el vídeo de un directo, los emotes y el chat), y «Apagar a una hora» con su diálogo nuevo y su aviso.
- **Móvil:** dos toques a un lado del vídeo saltan con un destello; tumbado, dos toques en el centro abren el chat; de
  pie, arrastrar el vídeo hacia abajo lo hace pequeño.
- **Móvil:** los botones que eliges en «Botones del reproductor» salen en el reproductor: descargar, seguir, apagar a una
  hora, capítulos, volumen, igualar el volumen, solo audio, subtítulos, ir al directo, escribir en el chat y la pausa
  en los directos.
- **Tele y móvil:** con el audio de tu servidor apagado o el servidor caído, la leyenda dice «13 tramos silenciados» (ya
  no «sin grabación», que era falso).
- **Móvil:** el círculo de carga sale centrado dentro del botón de reproducir; tumbado, un directo lleva «● En
  directo» junto al título.
- **Móvil:** Descargar, Capítulos, Volumen y la Lista de espectadores salen con los colores y la letra de Reswitch, en
  claro y oscuro, y la barra de arriba se lee sobre el vídeo.
- **Móvil:** abrir un enlace de vídeo con la app cerrada y otro vídeo por volver a abrir ya no cierra la app.

## Lote «El móvil de pie», primera mitad · 2026-12-11 (en la 0.5.0)

- **Móvil:** los VOD, directos y clips se ven con el reproductor nuevo, como su diseño: el vídeo con sus botones, la
  barra con los tramos en dos colores, debajo el título, la insignia, la leyenda y el chat, y la hoja «Calidad y
  opciones» con la calidad, el audio de tu servidor y la velocidad.
- **Móvil:** el reproductor pequeño, con su ✕ o deslizándolo a un lado para cerrarlo; tumbado, a pantalla completa con
  el chat al lado si lo pides; la ventana flotante, la notificación y seguir sonando con la pantalla apagada, como antes.
- **Por dentro:** el móvil reproduce con el mismo motor que la tele; lo descargado sigue con el reproductor de Xtra.
- **Tele y móvil:** el chat del reproductor con la letra y los márgenes del diseño, nombres en negrita y los mensajes
  resaltados en el morado del tema (las menciones, en rojo); y si el servidor no contesta o apagas su audio, los tramos ya no salen como recuperados y la insignia dice «Audio de
  Twitch»; en un hueco de la grabación la insignia ya no cambia.

## Lote «Arreglos pequeños y limpieza de la lista» · 2026-12-11 (en la 0.5.0)

- **Tele:** la portada del Inicio cuenta los tramos como el reproductor: solo lo que la grabación recupera, y lo que no.
- **Tele y móvil:** «Audio completo» en la portada y en el reproductor solo si la grabación recupera todos los tramos.
- **Tele:** con la app abierta, las grabaciones nuevas llegan al volver al Inicio, y la fila no salta ni pierde el foco.
- **Tele:** sin conexión con el servidor, el Inicio lo dice una sola vez: en la cabecera (y en la portada, si está vacía).
- **Móvil:** si el servidor se cae a mitad de vídeo, «Solo audio» sigue sonando, con el audio de Twitch.
- **Móvil:** los VOD guardados llevan la etiqueta «Audio completo».
- **La lista:** descartadas las tareas de «Conectar fácil», que sustituyó entrar con Twitch con la dirección dentro de la app.

## 0.4.2 · 2026-12-09 · La tele igual que su diseño

- **La tele, como su diseño:** iconos de línea fina en toda la tele; las filas de tarjetas con menos hueco entre el
  título y las tarjetas y sin tarjetas cortadas en los bordes al moverte por ellas; el aviso del servidor del Inicio,
  como una fila de Ajustes; y los textos de Ajustes pensados para el mando.
- **El reproductor de la tele:** el chat con letra más pequeña, nombres en negrita y en español; atrás y adelante con
  sus segundos dentro; la fecha bajo el título del vídeo; y el engranaje más corto, sin el formato de cada calidad y
  con las velocidades en una sola fila.
- **Por dentro:** la tele reproduce con el mismo reproductor que el móvil, y qué audio suena se decide en un solo sitio
  para los dos. La sincronía y los saltos, medidos antes y después, iguales.

## 0.4.1 · 2026-12-09 · La tele nueva y actualizaciones que llegan solas

- **La tele, nueva:** los colores, la letra y las formas del móvil. Cabecera con pestañas en píldora, Inicio, Siguiendo,
  Explorar (con la página de cada categoría), Buscar y la página de un canal rehechos; tarjetas con el icono redondo de
  Reswitch y el foco claro con anillo. Al volver de una pantalla, el foco vuelve a donde estabas.
- **El reproductor de la tele, nuevo:** los tramos silenciados en morado si tu servidor los recupera y en rojo si no hay
  grabación, con su leyenda; «Sigues donde lo dejaste» al abrir un vídeo por donde ibas; el panel de Calidad, Audio y
  Velocidad; y el foco ya en Pausa al abrirlo.
- **Ajustes de la tele:** los mismos del móvil, en una sola lista, sin lo que en la tele no sirve. Los del reproductor
  hacen ya lo que dicen: saltos de atrás y adelante, velocidades, calidad al empezar (y se recuerda la última), pausar
  si otra app pone sonido o al quitar los auriculares, pantalla encendida en pausa, recordar dónde te quedaste, carga
  del vídeo y de los directos, y quitar el chat.
- **Actualizaciones que llegan solas:** la tele, el Chromecast y el móvil miran cada 6 horas si hay versión nueva, la
  descargan y la instalan solos al salir de la app (nunca con un vídeo abierto), sin preguntar (Android 12 o más).
  Esta es la primera versión que lo hace: si tu aparato tiene la 0.4.0, esta se pone una vez a mano (Ajustes → Buscar
  versión nueva ahora); las siguientes llegarán solas. Tras instalarse, la app se vuelve a abrir a mano.
- Si GitHub no deja mirar las versiones (su límite de consultas, que es de toda la conexión de casa), la app y la
  extensión miran la página de la última versión, que no tiene límite.
- El instalador de la extensión ya no da por hecho que está en Chrome: enseña siempre cómo comprobarlo y cargarla.

## 2026-12-09 · Reproductor único, la propuesta (Móvil nuevo 38)

- Propuesta en Design de cómo se verá el reproductor del móvil (de pie y tumbado, en claro y oscuro, con los tramos,
  el interruptor de audio, el menú, el temporizador, los gestos, el reproductor pequeño, la ventana flotante y la
  notificación); el prototipo del móvil ya abre vídeos. Y el plan para programarlo en 3 lotes. Sin programar nada.

## 2026-12-09 · Los ajustes, conectados al reproductor de la tele (Móvil nuevo 39)

- En la tele, los ajustes del reproductor hacen ya lo que dicen: los saltos de atrás y adelante, las velocidades del
  engranaje, la calidad con la que empieza cada vídeo (y la última que eliges se recuerda), pausar cuando otra app pone
  sonido o al quitar los auriculares, la pantalla encendida en pausa, recordar dónde te quedaste, la carga del vídeo y
  de los directos, y quitar el chat.
- En los Ajustes de la tele ya no salen tapar los anuncios, el ancho del chat con el móvil tumbado ni seguir en el chat
  en segundo plano, que allí no hacían nada; ni «Solo audio» y «Solo el chat» en la calidad al empezar.

## 2026-12-09 · Actualizaciones que llegan solas (Actualizaciones solas 10 a 13)

- La tele, el Chromecast y el móvil miran cada 6 horas si hay versión nueva, la descargan y la instalan solos al salir
  de la app (nunca con un vídeo abierto), sin preguntar (Android 12 o más). Antes la tele solo avisaba en Ajustes y el Chromecast se quedó en la
  0.3.2.
- Si GitHub no deja mirar (su cupo, que es de toda la conexión de casa), la app y la extensión miran la página de la
  última versión, que no tiene cupo; si tampoco, dicen por qué.
- El móvil ya no usa el actualizador de Xtra: uno solo para la tele y el móvil.
- El instalador de la extensión ya no da por hecho que está en Chrome: enseña siempre cómo comprobarlo y cargarla.

## 2026-12-09 · La tele, lote B (Móvil nuevo 4)

- Siguiendo, Explorar, la página de una categoría, Buscar (caja redonda y teclado más grande) y la página de un canal,
  como en Design.
- El reproductor de la tele, como en Design: los tramos silenciados en morado si tu servidor los recupera y en rojo si
  no hay grabación, con la leyenda en la línea del tiempo; «Sigues donde lo dejaste» 4 s al abrir un vídeo por donde
  ibas; «Audio de Twitch» en gris; el panel de Calidad, Audio y Velocidad nuevo; botones, avisos, destello y error con
  las medidas de Design.
- El reproductor, partido en motor, lo que se cuenta (con su prueba) y pantalla, para el reproductor único.
- Al volver de un canal a Buscar, el foco vuelve al canal que abriste (caía en la pestaña).

## 2026-12-09 · La tele, lote A (Móvil nuevo 4 y 15)

- La tele con los colores del móvil (de la misma paleta oscura), su letra y sus formas: cabecera con pestañas en
  píldora, Inicio, tarjetas con el icono redondo de Reswitch (el dibujo real del icono) y el foco claro con anillo.
- Al bajar por el Inicio, la fila con el foco queda la segunda, con la de antes encima.
- Ajustes de la tele: los mismos del móvil, del mismo catálogo y con la misma lógica, en una sola lista con aspecto de
  tele; sin lo que allí no sirve. Fuera «Todos los ajustes». Al volver de una subpantalla, el foco vuelve a su fila.
- Al abrir el reproductor, el foco ya está en Pausa (Android se lo quitaba al acabar de llegar la pantalla).

## 2026-12-09 · Propuestas de la tele

- Propuestas en Design de Siguiendo, Explorar (con la página de una categoría), Buscar, la página de un canal y el
  reproductor de la tele, enganchadas a `TelePrototipo`; el foco ya puesto al abrir el reproductor y el anillo de foco
  en las filas de Ajustes. Aprobadas con cuatro cambios (`docs/PLAN.md`).

## 0.4.0 · 2026-12-09 · Entrar con Twitch, seguir por donde ibas y saltos al momento

- **Se entra con tu cuenta de Twitch:** la tele, el móvil y la extensión ya no necesitan ninguna dirección ni clave.
  Cada aparato entra solo con la sesión de Twitch que ya tiene abierta (en Chrome, la de twitch.tv), y solo pueden
  entrar las cuentas de los dos hermanos. Si un aparato no tiene sesión de Twitch, suena el audio de Twitch hasta que
  la inicies.
- **Seguir por donde ibas en todas partes:** el punto donde te quedas en un VOD se guarda en tu cuenta de Twitch; lo
  dejado en la web empieza ahí en la tele y el móvil, y al revés. «Seguir viendo» de la tele trae los últimos VOD de tus
  canales.
- **La extensión, nueva:** el botón de Reswitch en el reproductor de Twitch, con su panel; los tramos silenciados en la
  barra (en morado los recuperados, en rojo los que no tienen grabación); una marca en las miniaturas con grabación; y
  una ventana solo para configurar, con «Entrar con Twitch». Se pone al día sola: el instalador deja una tarea que baja
  cada versión nueva, y Chrome la usa al reiniciarse.
- **«Servidor y aparatos»** en los Ajustes del móvil: si el servidor funciona y qué graba, el espacio libre, con qué
  cuenta entraste y los aparatos con acceso, cada uno con su papelera. En la tele, el estado del servidor en Ajustes, la
  cabecera y el Inicio.
- **Saltos al momento:** volver atrás 10 o 20 s en la tele y el móvil ya no vuelve a cargar el vídeo; varias
  pulsaciones seguidas se juntan en un solo salto; y en Chrome el audio recuperado vuelve en menos de un tercio de
  segundo, también con muchas pulsaciones seguidas, sin oírse el de Twitch.
- **El servidor, mejor:** guarda las 180 grabaciones más recientes (antes borraba por días), rellena solo los huecos de
  una grabación con el audio del VOD que Twitch va generando, avisa de lo que va mal y se pone al día sin cortar un
  directo.
- La dirección vieja (DuckDNS con la clave) deja de funcionar: los aparatos que aún no se hayan actualizado suenan con
  el audio de Twitch hasta que se actualicen.

## 2026-12-09 · Extensión y seguir por donde ibas, parte 2c-2: el salto con las flechas (Servidor 6)

- Medido con la cuenta del usuario contra el servidor de verdad (la medida se queda: `Depuracion.kt`, «Medir los
  saltos» en `docs/HERRAMIENTAS.md`). En la tele y el móvil, saltar atrás volvía a bajar el vídeo de Twitch y el audio:
  de 0,8 a 2,5 s. Ahora guardan los últimos 20 s vistos y atrás 10 o 20 s no baja nada (de 0,36 a 0,82 s en la tele
  virtual, de 0,40 a 0,57 s en el móvil). La tele ya no espera 0,3 s antes de cada salto: salta con la primera
  pulsación y solo junta las seguidas.
- La extensión, tras saltar lejos, pide primero solo el trozo de ese segundo (antes, tres a la vez) y suena en cuanto
  llega, sin esperar a su reloj; con muchas pulsaciones seguidas no encola los trozos de por medio (antes se oía Twitch
  unos 0,8 s al saltar varios minutos con las flechas).
- El móvil junta los toques seguidos de sus botones de 10 s en un solo salto, como la tele: seis atrás seguidos, de
  2,05 s a 1,5 s hasta volver a sonar.
- Medido por casos (una pulsación, seis seguidas y varios minutos, adelante y atrás) en la tele, el móvil y Chrome con
  las flechas del teclado: el audio de Twitch ya no se oye en ningún caso, solo un silencio corto mientras carga el
  vídeo. Lo que más tarda en los saltos largos de la tele y el móvil es el vídeo de Twitch en 1440p (11 MB cada 10 s,
  1,2 s cada trozo); el audio del servidor llega antes.
- El servidor, tras unos segundos sin pedir nada, volvía a empezar cada conexión despacio (un trozo, 0,52 s en vez de
  0,12-0,2 s): `actualizar.sh --red` lo quita, sin reiniciar nada, e `instalar.sh` ya lo pone. Puesto en el servidor
  el mismo día, durante un directo y con el sí del usuario: un trozo tras una pausa, de 0,52 s a 0,11 s.
- La distancia a us-east1 (100 ms de ida y vuelta) pesa sobre todo en el primer salto tras abrir un vídeo: un trozo en
  frío tarda 0,73 s, y en Madrid serían unos 0,2-0,3 s (Servidor 5).
- Capturas de la tele y el móvil contra el servidor de verdad: Ajustes y «Servidor y aparatos», sin la pantalla de la
  dirección.
- Publicada la 0.4.0 con el sí del usuario y, en cuanto la release tuvo su APK, quitado lo viejo del servidor
  (`--quitar-lo-viejo`, sin directo): la dirección vieja con la clave da 404, el dominio de DuckDNS ya no responde y
  `/audio/` sin permiso sigue dando 401; el grabador, en marcha.

## 2026-12-09 · Extensión y seguir por donde ibas, parte 2c-1: el servidor y la dirección dentro

- El grabador (2.1.0) guarda las 180 grabaciones más recientes entre todos los canales, en vez de borrar por días; si
  el disco llega antes al 90 %, borra las más antiguas hasta bajar de ahí. Nunca una que se está grabando.
- La app y la extensión traen dentro la dirección del servidor (del secreto `RESWITCH_SERVIDOR` de GitHub, nunca en
  git): ya no hay que escribirla. Para pruebas, un modo escondido (un enlace por adb en la app, Alt+S en la extensión).
- Poner en el servidor de una vez, con vuelta atrás: el grabador, la puerta, Caddy con el audio con permiso y las
  cuentas, comprobando que responde; si algo falla, vuelve solo. Lo viejo (DuckDNS y la dirección con la clave) sigue
  hasta publicar, y se quita entonces con su propio paso (`--quitar-lo-viejo`), también con vuelta atrás.
- El check vigila que la dirección, la IP o el dominio viejo del servidor no entran en git (Pruebas 5).
- Puesta en el servidor el mismo día, durante un directo y con el sí del usuario: el grabador 2.1.0 siguió grabando
  sin hueco, la puerta responde y lo viejo (DuckDNS con la clave) sigue sirviendo. Sin publicar. El salto con las
  flechas, en 2c-2.

## 2026-12-09 · Extensión y seguir por donde ibas, parte 2b-2b: la app entra con Twitch (Servidor 4)

- La app de la tele y el móvil entra en tu servidor con la cuenta de Twitch que ya tiene abierta, sin clave: el
  servidor le da un permiso propio, que va en todo lo que pide (también en cada trozo de audio del reproductor). Si el
  permiso deja de valer, vuelve a entrar sola una vez; si cambias de cuenta, entra con la nueva.
- En los Ajustes del móvil, «Servidor y aparatos»: si el servidor funciona y qué graba, el espacio libre, con qué cuenta
  entraste y los aparatos con acceso de los dos, cada uno con su papelera. La dirección, de momento, como última fila.
- En la tele, el estado del servidor en Ajustes, la cabecera y el Inicio («Tu cuenta no tiene acceso», «El grabador
  está parado»…).
- El enlace que guarda el servidor (`audiovod://servidor`) pregunta antes de cambiar nada (S8).
- Probado contra la puerta de pruebas del PC, también con tu cuenta en la tele virtual. Sin publicar: hace falta poner
  la puerta en el servidor (parte 2c).
- El disco del servidor pasa a 150 GB (ampliado en la consola y extendido sin parar el grabador).

## 2026-12-08 · Extensión y seguir por donde ibas, parte 2b-2a: la extensión entra con Twitch (Servidor 4)

- La extensión entra en tu servidor con la cuenta de Twitch abierta en Chrome (su cookie), sin escribir ninguna clave,
  y guarda el permiso que le da el servidor; si cambias de cuenta en Twitch, vuelve a entrar sola.
- Todo lo del servidor lo pide la parte interna de la extensión: la página de Twitch ya no ve la dirección, el permiso
  ni las peticiones (S9). Tras no poder entrar, no lo reintenta en cada trozo (el límite del servidor es por IP), un
  fallo pasajero no tira el permiso, y los trozos ya bajados se aprovechan al saltar en el vídeo.
- La ventana nueva, como en Design: bienvenida con «Entrar con Twitch», el estado del servidor y tu cuenta, y «Esta
  cuenta de Twitch no tiene acceso». Hasta 2c se sigue escribiendo la dirección (Chrome pide permiso para ella).
- `tools/puerta_local.py`: una puerta de pruebas en el PC, con Twitch fingido o de verdad. Las pruebas de la extensión
  (`tools/pruebas/extension-entrar.test.js`), en el check.
- 2b-2 se partió en dos chats: la app y S8 van en 2b-2b.

## 2026-12-08 · Extensión y seguir por donde ibas, parte 2b-1: entrar con Twitch, el servidor (Servidor 4)

- Comprobado que Twitch (validate) acepta la sesión de Chrome (la cookie `auth-token`), con
  `herramientas/probar_sesion_twitch.py`, que la pide sin enseñarla ni guardarla; la de la tele y el móvil ya la
  comprueba la app al entrar.
- Propuesta «Servidor y aparatos» aprobada en Design: el estado del servidor, tu cuenta y los aparatos de los dos
  hermanos, con su papelera, en Ajustes del móvil; la ventana de la extensión, con «Entrar con Twitch».
- La puerta del servidor (`servidor/puerta.py`): cada aparato entra con su sesión de Twitch, solo las cuentas
  admitidas, y recibe un permiso propio; las grabaciones nuevas (`/audio/`) solo con permiso y sin CORS abierto. Las
  cuentas, con `actualizar.sh --cuenta`. Con sus pruebas, en el check. Sin poner aún en el servidor.
- Solo entran las sesiones de la web y de la app de tele de Twitch (no un token dado a otra web), y la revisión dejó
  la puerta más firme: si `cuentas.json` se rompe sigue con la última lista buena, un fallo al guardar no da el permiso
  y un 401 de Caddy ya no sale como guardable.
- El registro del dominio propio va siempre en «solo DNS», nunca con el proxy de Cloudflare, que en España bloquean
  durante el fútbol: si lo encuentra en naranja, lo corrige (con su prueba).

## 2026-12-08 · Extensión y seguir por donde ibas, parte 2a: el grabador (Servidor 4, Pruebas 2)

- Pruebas del grabador (S5): listas HLS, tramas TS y fMP4, trozos, reconexiones, índice y limpieza, con trozos de
  muestra fabricados en la prueba; en el check. La lectura de formatos, aparte, en `servidor/formatos.py`.
- `actualizar.sh` (S4): se niega con un directo grabándose, prueba el grabador nuevo, guarda el anterior, comprueba que
  arranca (si no, vuelve solo) y recarga Caddy sin cortar; `--volver` lo deshace. El grabador dice su versión (2.0.0).
- El grabador avisa de lo que va mal (S1, S3): el motivo de cada fallo de streamlink, un error si un canal lleva más de
  2,5 min en directo sin grabarse y `estado.json` con todo; streamlink se pone al día solo cada semana, sin directo.
- Menos huecos (S6): con la dirección caducada pide otra en el acto y ya no se para a buscar el VOD al acabar o al
  apagar; las grabaciones de las últimas 72 h sin VOD lo vuelven a buscar cada 12 min (S2).
- Cambiar canales u opciones ya no necesita reiniciar (S7). Detalles (S10): escritura forzada a disco, un `info.json`
  roto se aparta en vez de pisarse, la sesión de Twitch fuera de la orden de streamlink, y Caddy con caché larga de
  los trozos, compresión y cabeceras de seguridad.
- Los huecos de la grabación (un reinicio, una actualización, un corte, los anuncios) se rellenan solos con el audio del
  VOD que Twitch va generando durante el directo, antes de silenciarlo (S11, idea del usuario): comprobado con un
  directo público que ese VOD se lee sin sesión, va unos 11 s por detrás, no lleva nada silenciado y sus marcas de
  tiempo son las de la grabación. Así el grabador se puede poner al día aunque haya directo
  (`actualizar.sh --aunque-haya-directo`).
- Varios dominios en el servidor (`actualizar.sh --dominio`) y el registro del dominio propio al día solo en Cloudflare
  (`cloudflare_dns.py`, cada 5 min), con el token que pone el usuario (`actualizar.sh --cloudflare`).
- Puesto en el servidor el 2026-12-08, durante un directo y con el sí del usuario (`actualizar.sh
  --aunque-haya-directo`): el reinicio duró unos 5 s y no dejó hueco (la lista del directo aún tenía esos trozos), y
  S11 rellenó a los 9 s de arrancar el hueco de 18 s que esa grabación tenía al principio. Sin huecos después.
- El usuario puso el token de Cloudflare en el servidor (`actualizar.sh --cloudflare`, 2026-12-08): el dominio propio
  apunta al servidor y responde por HTTPS con su certificado (comprobado desde fuera).

## 2026-12-08 · Extensión y seguir por donde ibas, parte 1 (Seguir donde lo dejé 1 y 2, Móvil nuevo 36 y 37)

- La tele y el móvil leen y guardan en tu cuenta de Twitch el punto de cada VOD: lo dejado en la web empieza ahí en
  la tele, y al revés (comprobado con la cuenta del usuario). «Seguir viendo» de la tele pregunta por los últimos VOD
  de tus canales seguidos. `PosicionTwitch` y su prueba.
- La extensión, rediseñada entera: el botón de Reswitch en el reproductor de Twitch con su panel, los tramos
  silenciados en la barra (recuperados en morado, sin grabación en rojo), la marca en las miniaturas y la ventana solo
  para configurar, con bienvenida. Prueba de su lógica en `tools/pruebas`.
- El instalador de la extensión la deja al día sola: una tarea de Windows baja cada versión nueva a su carpeta y
  Chrome la usa al reiniciarse.
- El análisis del servidor, en `docs/REVISION.md` («El servidor»); sus mejoras van en la parte 2.

## 0.3.5 · 2026-12-08 · Título que se encoge y lupa nueva

- **El título de cada pantalla de Ajustes se encoge al bajar:** el nombre grande se hace pequeño y se queda arriba,
  junto a la flecha y la lupa, y al volver arriba se hace grande otra vez.
- **Una lupa nueva para buscar ajustes:** al tocarla, el buscador crece hasta ocupar la pantalla, con el teclado ya
  puesto. Lo encontrado sale mientras escribes, sin importar tildes: los interruptores se cambian ahí mismo y lo que
  abre una pantalla lleva a ella. Se cierra con la flecha o con el gesto de atrás, que lo encoge siguiendo el dedo.
- Funciona en claro y en oscuro, con la letra del móvil muy grande y, en la tele, con el mando.

## 2026-12-08 · Título que se encoge y lupa nueva (Móvil nuevo 32 y 33)

- **El título de cada pantalla de Ajustes se encoge al bajar** y se queda arriba, pequeño, junto a la flecha y la lupa,
  con la barra en otro tono que el fondo (`LargeFlexibleTopAppBar`, en `BarraAjustes.kt`). Propuesto y aprobado en Design.
- **La lupa abre el buscador de Material a pantalla completa**, que crece desde ella, con el teclado puesto; lo
  encontrado se cambia ahí mismo o lleva a su pantalla, y se cierra con la flecha o con el gesto de atrás, que lo
  encoge siguiendo el dedo. Sustituye a la lupa que cambiaba la pantalla por un campo de texto.
- Probado en el móvil virtual (claro, oscuro, letra al 200 %) y en la tele virtual con el mando.

## 0.3.4 · 2026-12-08 · Material 3 Expressive

- **Ajustes, con las piezas nuevas de Material 3 Expressive:** las filas se redondean un poco al pulsarlas, los
  botones se cuadran al pulsarlos y las esperas («Comprobando…», la descarga de una versión) llevan una onda.
- **Colores completos:** los errores salen en el rojo de Twitch, en claro y en oscuro, y el resto de colores de apoyo
  en los grises de la app. En claro, el interruptor apagado se ve un poco más.
- **Moverse por Ajustes:** el paso entre pantallas es más ágil, y el gesto de atrás deja ver la pantalla de debajo
  creciendo un poco, como en el resto de Android, sin tapar la barra de gestos.
- **Vibración al guardar:** al escribir la dirección del servidor o un número, un toque de «hecho» si vale y otro de
  «no» si está mal.
- Con la letra del móvil muy grande, Ajustes se sigue leyendo entero.

## 2026-12-08 · Material 3 1.5.0 y lo pequeño de la skill (Móvil nuevo 16 y 22 a 31)

- **Material 3 Expressive estable** (material3 1.5.0, fijado sobre la BOM de antes): el tema de Ajustes pasa a
  `MaterialExpressiveTheme` con los mismos colores, letra y redondeo, y los muelles de Material dentro de cada pantalla.
- **Ajustes con las piezas de Material:** los bloques son la lista segmentada (las uniones se redondean un poco al
  pulsar), los botones se cuadran un poco al pulsarlos y «Comprobando…» y la descarga de una versión llevan la espera
  ondulada.
- **El paso entre pantallas, con las curvas de Material**, y el gesto de atrás como lo pide Android: la pantalla de
  debajo crece del 110 % al 100 % mientras la de arriba se encoge (sin pintar encima de la barra de gestos).
- **Vibración al guardar:** un toque de «hecho» al guardar la dirección del servidor o un número, y uno de «no» si está
  mal.
- Ajustes probados con la letra al 200 % (arreglado el punto de «Conectado»); contrastes del tema claro medidos en la
  guía (la bola del interruptor apagado, en claro, oscurecida un punto para llegar a 3:1); los últimos redondeos
  sueltos, al tema. La paleta completa, aprobada en Design: los errores en el rojo de «En directo» y los
  colores de apoyo en los grises de la paleta.

## 2026-12-08 · Skill nueva de Material 3 Expressive (Móvil nuevo 17 a 21)

- **La skill de Material 3 Expressive, sustituida** por la de sanikantv (MIT, commit `816a53d`), puesta al día con
  material3 1.5.0 estable y con seis apartados nuevos con sus fuentes oficiales: atrás predictivo, transiciones,
  vibración, accesibilidad y movimiento reducido, estados al pulsar y con foco, y la tele con mando.
- **La guía de diseño, adaptada** a la skill nueva, y una lista de lo que la skill haría mejor en lo ya hecho, para
  que decidas.
- Los redondeos sueltos de los campos de texto de Ajustes se leen del tema (nada cambia en pantalla).

## 0.3.3 · 2026-12-08 · Tema claro y animaciones

- **Tema claro en el móvil:** en Ajustes → Aspecto → Tema eliges «Automático» (viene puesto: claro de día y oscuro de
  noche, como el móvil), «Claro» u «Oscuro». Cambia toda la app al momento. Si tu móvil está en modo claro, la verás en
  claro al actualizar; con «Oscuro» queda como antes. La tele sigue siempre en oscuro.
- **Ajustes se mueve:** cada pantalla entra deslizándose y vuelve animada, y el gesto de atrás encoge la pantalla
  siguiendo el dedo; si lo sueltas antes, vuelve. Si en Android quitas las animaciones, cambia al momento.
- **Los interruptores de Ajustes dan un toque corto** al encenderlos y al apagarlos.

## 2026-12-08 · Tema claro y movimiento (Móvil nuevo 13 y 15)

- **Tema claro en el móvil:** Ajustes → Aspecto → Tema, con «Automático» (viene puesto; sigue al modo del móvil),
  «Claro» y «Oscuro». Cambia toda la app al momento, también las pantallas de Xtra que quedan. La tele, siempre oscura.
- **Ajustes se mueve:** cada pantalla entra deslizándose y vuelve animada, y el gesto de atrás de Android la encoge
  siguiendo el dedo (atrás predictivo). Si en Android quitas las animaciones, cambia al momento.
- **Los interruptores de Ajustes dan un toque corto** al encenderlos y al apagarlos.

## 0.3.2 · 2026-12-08 · Todos los ajustes, en los de Reswitch

- **Todos los ajustes del móvil, con el aspecto de Reswitch:** además de la pantalla principal, ahora hay
  Reproductor (con Carga del vídeo), Botones del reproductor (con el menú ⋮), Chat, Listas y pantallas y Descargas.
  Lo que tenías puesto se queda igual.
- **Ordenar las pestañas** de cada pantalla (abajo, Siguiendo, Guardado, canal, juego y búsqueda): con flechas, un
  círculo para la que se abre primero y un interruptor para las que se ven.
- **Lupa en Ajustes:** busca entre todos los ajustes, sin importar tildes, y se cambian ahí mismo.
- **Copia de seguridad** (guardar y recuperar) y **«Buscar versión nueva ahora»** en la pantalla principal.
- Ya no hay «Todos los ajustes» de Xtra: en la tele, Ajustes → «Todos los ajustes» abre estos.
- Fuera lo que en Reswitch no hacía nada o era técnico (intermediarios, token de la API, depurar, tema, idioma…).
- «Calidad al empezar» dice «La última que usaste» en lugar de «Valor guardado».

## 2026-12-08 · Todos los ajustes (lote 2)

- **Todos los ajustes, ya en los de Reswitch:** pantallas nuevas Chat (tamaño, nombres, emotes, 7TV, puntos,
  traducir) y Listas y pantallas (pestañas, columnas, lo que se ve en las listas, canales y búsquedas), con el mismo
  aspecto. Las pestañas se ordenan con flechas, un círculo marca la que se abre primero y un interruptor si se ve.
- **Copia de seguridad** (guardar y recuperar) y **«Buscar versión nueva ahora»** en la pantalla principal.
- **Lupa** arriba en Ajustes: busca entre todos los ajustes, sin importar tildes, y se cambian ahí mismo.
- Fuera «Otros ajustes»: ningún menú lleva ya a los ajustes de Xtra (en la tele, «Todos los ajustes» abre estos).
- Pruebas nuevas: las pestañas se leen y se guardan como Xtra, y el buscador encuentra cada fila.

## 2026-12-08 · Todos los ajustes (lote 1)

- **Ajustes del móvil, ampliados:** la pantalla principal con la calidad con datos móviles, seguir sonando al salir,
  la ventana flotante y los avisos de directos, y subpantallas nuevas con el aspecto de Reswitch: Reproductor (con
  Carga del vídeo), Botones del reproductor (con el menú ⋮) y Descargas. Cada ajuste guarda donde lo hacía Xtra.
- «Calidad al empezar» dice «La última que usaste» en lugar de «Valor guardado».
- Quitados los ajustes que en Reswitch no hacen nada o son técnicos (intermediarios, token de la API, depurar, tema,
  idioma…): vuelven a su valor seguro al abrir la app. El chat, las listas y pantallas y la copia de seguridad siguen
  en «Otros ajustes» hasta el lote 2.
- Prueba nueva: cada ajuste de Xtra está en los nuestros, quitado o apuntado para el lote 2.

## 0.3.1 · 2026-12-08 · Icono nuevo y Ajustes del móvil

- **Icono nuevo, la A, «Hueco cosido»:** una onda en barras claras con el tramo que Twitch silenció cosido en zigzag
  morado. En el móvil, la tele (en el menú de apps y arriba en la app), las notificaciones y Chrome (recarga la
  extensión para verlo).
- **Ajustes del móvil nuevos**, de Reswitch: por bloques (audio recuperado, cuenta, reproducción, aplicación), con el
  aspecto oscuro y los morados pastel. Lo demás sigue en «Todos los ajustes».
- **Interruptor «Audio de mi servidor»** en los Ajustes del móvil: apagado, los vídeos suenan con el audio de Twitch
  y la dirección se queda guardada; al encenderlo vuelve el audio completo sin escribir nada.
- Se actualiza encima de la 0.3.0, sin perder el servidor ni la sesión.

## 2026-12-08 · Base del móvil nuevo

- La skill `m3-expressive` (Material 3 Expressive, licencia MIT) en `.claude/skills/`, y la guía de diseño de
  Reswitch encima, en `docs/DISENO.md`.
- `CLAUDE.md`: del motor de Xtra se usa todo y sus pantallas se van sustituyendo; las propuestas de diseño, primero en
  Design y luego con capturas.
- Aspecto elegido en Design (Ajustes del móvil e Inicio de la tele): oscuro, con los fondos y grises de Twitch, morados
  pastel de su escala solo donde hace falta, iconos sin color y la píldora del icono para el audio recuperado.

## 0.3.0 · 2026-12-08 · Ahora se llama Reswitch

- **Reswitch es una app nueva para Android** (`com.mvrex.reswitch`), firmada con una firma propia registrada en Google,
  en lugar de la de pruebas de Xtra. No se instala encima de AudioVOD: se instala Reswitch, se pone el servidor, se
  vuelve a entrar en Twitch y se desinstala la de antes, paso a paso en
  [Pasar de AudioVOD a Reswitch](https://github.com/Mvrex/Reswitch/blob/main/docs/MUDANZA.md). La de antes ya no recibe
  versiones. Las grabaciones están en el servidor y no se pierden.
- **El archivo de la app en cada versión es `Reswitch.apk`**, y la app solo se actualiza con ese.
- **El proyecto está en `github.com/Mvrex/Reswitch`**; la app, la interfaz de móvil y la extensión buscan ahí las
  versiones nuevas. La dirección de antes era `github.com/Juaancu08/AudioVOD`.
- **Nombre e icono nuevos:** la app y la extensión se llaman Reswitch y llevan el icono nuevo, un interruptor encendido
  con una onda dentro: bajo el icono del móvil, en el cartel del menú de apps de la tele, en la cabecera de la app, en
  las notificaciones del móvil, en el icono temático de Android 13 o posterior y en Chrome.
- **Extensión de Chrome:** se actualiza como siempre, encima de la que tienes y sin perder nada: abre
  `instalar-extension.cmd` de esta versión y pulsa recargar en `chrome://extensions`. Hasta que la recargas, su tarjeta
  dice «Audio VOD».

## 0.2.3 · 2026-12-07 · El móvil tras cerrar la app a la fuerza

- **Móvil:** al volver a abrir la app tras cerrarla a la fuerza, el VOD que sonaba con el audio completo sigue con él (o
  con el de Twitch y el aviso, si el servidor no responde), en vez de quedarse en «Error del reproductor. Reintentando».

## 0.2.2 · 2026-12-07 · Sin cortes al minimizar Chrome

- **Extensión de Chrome:** con Chrome minimizado, el audio recuperado ya no se corta. Chrome daba por muda la salida de
  sonido de la extensión y, al minimizar, frenaba el vídeo; el audio se recolocaba cada 2 s.

## 0.2.1 · 2026-12-07 · Grabaciones con huecos

- **Si a una grabación le falta un trozo** (por ejemplo, el servidor se cortó a mitad de directo), en ese tramo suena
  el audio de Twitch y al acabar vuelve la grabación, sincronizada. En el móvil es nuevo: antes, con un solo hueco
  sonaba el audio de Twitch en todo el VOD. En la tele y el móvil hay un salto corto en cada cambio.

## 0.2.0 · 2026-12-07 · Audio en el móvil

- **El móvil dice qué audio suena:** en el reproductor, «Audio completo» (tu servidor) o «Audio de Twitch»; en las
  listas, los VOD con grabación llevan la etiqueta «Audio completo»; en Ajustes, «Servidor de grabaciones» dice si está
  conectado y cuántas grabaciones hay, y deja cambiar o quitar la dirección.
- **Si el servidor se cae a mitad de vídeo**, el vídeo sigue con el audio de Twitch y avisa «Sin conexión con tu
  servidor: suena el audio de Twitch», en la tele y en el móvil.
- **El móvil ofrece 1440p (2K)** en directos y VOD, como la tele. Los directos del móvil ya no pasan por servidores
  contra anuncios: salen los anuncios de Twitch (decisión del usuario).

## 0.1.1 · 2026-12-06 · Prueba de actualización

- **Versión de prueba:** sirve para comprobar que las actualizaciones llegan solas. No cambia nada respecto a la 0.1.0.
- En la tele, Ajustes avisa de la versión nueva y la instala. Al instalarse, AudioVOD se cierra: vuelve a abrirla desde
  el inicio de la tele. Sigue con el servidor y la sesión de Twitch puestos.

## 0.1.0 · 2026-12-06 · Primera versión

- **La numeración empieza de nuevo en la 0.1.0.** Si tienes una AudioVOD 1.x, desinstálala antes: no deja instalar
  esta encima. Después hay que volver a poner la dirección del servidor y, si la usas, la sesión de Twitch.
- **La app no lleva dentro la dirección del servidor.** La primera vez la pide (Ajustes → Servidor de grabaciones). En
  el móvil también puedes copiarla y compartirla con «AudioVOD: servidor».
- **Actualizaciones desde GitHub.** La app de tele avisa en Ajustes cuando hay una versión nueva y la instala. La primera
  vez pide permiso para instalar apps: actívalo y vuelve atrás, y sigue sola. Al instalarse se cierra: vuelve a abrirla
  desde el inicio de la tele. La interfaz de móvil (Xtra) busca versiones nuevas una vez al día.
- **Extensión de Chrome:** avisa de las versiones nuevas en su ventana. Corrige el eco al minimizar Chrome.

## 2026-12-06 · Actualizaciones solas

- La numeración vuelve a empezar en la 0.1.0 (decisión del usuario): la release v1.3.0 y su etiqueta, borradas; sus
  notas pasan a la 0.1.0.
- Probado en la tele virtual, contra la 1.3.0 publicada, que la app de tele, la interfaz de móvil y la extensión
  encuentran la versión nueva, y que la tele la instala conservando el servidor y los ajustes.
- App de tele: pide antes el permiso de instalar (antes la primera actualización se cortaba al darlo), Android la llama
  «AudioVOD» y no «Xtra», y Ajustes avisa de que se cerrará al instalarse (volver a abrirse sola no lo deja Android).
- Interfaz de móvil: busca versión nueva cada día, no cada siete.

## 2026-12-06 · Método

- AudioVOD trabaja con el método de Nexus y AceFlow: `CLAUDE.md` con las reglas, `docs/` con la lista, el plano, el
  plan, las herramientas, la revisión y este historial, y una comprobación de un solo comando (`tools/check.ps1`).
- `ESTADO.md` y `NOVEDADES.md`, repartidos en `docs/` y borrados. Las notas de cada release salen ahora de este archivo;
  cómo instalar, del `LEEME.md`.

## Hasta 2026-12-06

- **1.3.0 (6/12):** la primera release en GitHub, con las actualizaciones desde GitHub y sin la dirección del servidor
  dentro del APK. Se borró ese mismo día al volver a empezar en la 0.1.0.

- **Repositorio único y público (6/12):** el grabador, la extensión y la app en `github.com/Juaancu08/AudioVOD`, con la
  historia rehecha sin datos privados y el correo anónimo. Publicar es subir una etiqueta: GitHub compila y crea la
  release. `instalar-extension.cmd` instala o actualiza la extensión desde la última release.
- **Mudanza (6/12):** el proyecto pasa al Windows nuevo; los datos de la instalación, a `privado/`.
- **Extensión 1.2.1:** el eco al minimizar Chrome, corregido leyendo el código (no se pudo reproducir).
- **App de tele, interfaz «A · Cartelera»:** pestañas Inicio, Siguiendo, Explorar, Buscar y Ajustes; página de canal con
  directos anteriores y clips; categorías; directos en vivo con el chat de Xtra; reproductor con controles flotantes,
  tramos silenciados en la barra, miniaturas de vista previa, saltos que aceleran al mantener pulsado, chat sincronizado
  en los VOD y panel de calidad, audio y velocidad. Vídeo en 1440p (HEVC y AV1) con sesión de Twitch iniciada.
- **El mismo APK en el móvil (23/11)** abre la interfaz normal de Xtra y usa el audio del servidor si hay grabación.
- **App de tele sobre Xtra (22–23/11):** el audio del servidor como pista de la lista HLS de Twitch, con la marca de
  tiempo de cada trozo; desfase medido en el emulador, menos de 0,5 ms. Instalada en la tele TCL.
- **Servidor y extensión (21–22/11):** grabador en una máquina de Google Cloud (el montaje en Oracle no se llegó a
  usar), grabando desde el segundo 0 y sin huecos en las grabaciones revisadas; extensión de Chrome que pone el audio en
  la página del VOD.
