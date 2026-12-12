# Tareas de AudioVOD

Todo lo pendiente, por objetivos y en orden: lo de arriba es lo siguiente. Lo terminado pasa a `docs/HISTORIAL.md`;
lo de largo plazo está en `docs/PLAN.md`.

- `[ ]` por hacer · `[>]` en curso · `[~]` hecho, falta que lo pruebes tú · `[x]` comprobado · `[-]` descartado
- Una línea que empieza por `> ` justo debajo de una tarea es su nota: **cuándo está hecha**.
- Delante de cada tarea, su zona (Tele, Móvil, Chrome, Servidor, PC…). **Interno** = no se ve ni se oye: lo comprueban
  las pruebas.
- Lo que se ve, se oye o se toca solo pasa a `[x]` cuando tú dices que está bien.
- Cada tarea vive en un solo sitio: su objetivo.
- El número de una tarea es su puesto dentro de su objetivo. Lo nuevo va al final y lo hecho no se quita hasta cerrar el
  objetivo: así los números no cambian («de Tele, el 1 y el 3 bien»).
- Una tarea que acaba en «(cuando puedas)» necesita la tele o el Chromecast de verdad, un móvil de verdad, un directo o a
  tu hermano: no frena el objetivo siguiente.
- Un lote son de 3 a 6 tareas seguidas de un mismo objetivo. Un objetivo abierto cada vez.

## Ahora

**Método montado (2026-12-06).** AudioVOD trabaja como Nexus y AceFlow: reglas en `CLAUDE.md`, la lista aquí, el plano
en `docs/ARQUITECTURA.md` y una comprobación de un solo comando (`tools/check.ps1`, hoy en `CHECK: BIEN`).

**Vuelta a la 0.1.0 (decidido por ti el 2026-12-06, `docs/PLAN.md`).** La numeración empieza de nuevo: la release
v1.3.0 y su etiqueta se borraron y la primera versión publicada es la 0.1.0. La tele TCL queda fuera (decidido por ti el 2026-12-06,
`docs/PLAN.md`): solo hace de pantalla del Chromecast.

**Lote «Audio» publicado en la 0.2.0 (2026-12-07).**

**Lote «Audio 3» (grabaciones con huecos), publicado en la 0.2.1 (2026-12-07).** Audio 3 y las pruebas 1 y 5. Lo
nuevo que se oye está en el móvil: en un hueco suena Twitch y después vuelve la grabación, como en la tele. La medida
de sincronía de este lote encontró Audio 9.

**Lote «Audio 4» (Audio 1 y Audio 9), publicado en la 0.2.2 (2026-12-07).** Lo que se oye es nuevo en Chrome: minimizado, el
audio recuperado ya no se corta (Audio 1, para probar). Audio 9 era un error de la medida: la grabación cuadra con el
vídeo.

**Lote «Audio 11», publicado en la 0.2.3 (2026-12-07):** el reproductor del móvil ya no se queda en «Error del
reproductor» al volver a abrir la app tras cerrarla a la fuerza (Audio 11, para probar).

**Lote «Nombre e icono» (2026-12-08):** la app y la extensión se llaman Reswitch y llevan el icono C (Nombre e icono
1 y 2).

**Lote «Mudanza» (2026-12-08, Móvil nuevo 8):** Reswitch pasa a ser una app con paquete (`com.mvrex.reswitch`) y firma
propios, y el proyecto a `github.com/Mvrex/Reswitch`. Publicado con «Nombre e icono» en la 0.3.0 (2026-12-08); el
cambio en cada aparato lo haces tú, con `docs/MUDANZA.md`.

**Lote «Icono A y Ajustes del móvil» (2026-12-08, Móvil nuevo 3 y 9):** el icono A en todas partes y los Ajustes del
móvil nuevos, con el interruptor del servidor. Publicado en la 0.3.1 (2026-12-08). Para probar: Móvil nuevo 3 y 9.
Lo siguiente: Móvil nuevo 10 y 11, rehacer en nuestros Ajustes todos los de Xtra.

**Lote «Todos los ajustes» 1 (2026-12-08, Móvil nuevo 10 y 11):** los ajustes del reproductor, sus botones y las
descargas, rehechos en nuestros Ajustes; lo quitado vuelve a su valor seguro.

**Lote «Todos los ajustes» 2 (2026-12-08, Móvil nuevo 10):** Chat, Listas y pantallas (con las pestañas), la copia de
seguridad, «Buscar versión nueva» y la lupa, en nuestros Ajustes; fuera «Otros ajustes». Publicado con el lote 1 en
la 0.3.2 (2026-12-08). Para probar: Móvil nuevo 10 (su nota) y 11.

**Lote «Tema claro» (2026-12-08, Móvil nuevo 13 y 15):** el móvil con tema claro y oscuro, elegido en Ajustes → Aspecto →
Tema (Automático viene puesto); la tele, siempre oscura. Y el movimiento de Ajustes (entrar, volver y atrás
predictivo). Publicado en la 0.3.3 (2026-12-08). Para probar: Móvil nuevo 13 y 15.

**Lote «Base del móvil nuevo» (2026-12-08, Móvil nuevo 1 y 2):** la skill de Material 3 Expressive en el proyecto,
la guía de diseño encima (`docs/DISENO.md`) y el aspecto elegido en Design: oscuro, con los colores de Twitch y los
morados en pastel.

**Lote «Skill nueva de Material 3 Expressive» (2026-12-08, Móvil nuevo 17 a 21):** la skill de sanikantv en lugar de
la vieja, al día con material3 1.5.0 y con seis apartados nuevos; la guía adaptada. La lista de lo que la skill haría
mejor en lo ya hecho te la pasa el ayudante: decides tú qué se hace.

**Decidido el 2026-12-07 y el 2026-12-08 (`docs/PLAN.md`):** el nombre Reswitch (objetivo «Nombre e icono») y
el logo A, «Hueco cosido», que sustituye a la C de la 0.3.0 (Móvil nuevo 9), un móvil con carrocería propia al estilo
Material 3 Expressive, con la tele del mismo aspecto oscuro (objetivo «Móvil nuevo»). Van después de «Audio», en ese orden.

**Lote «Material 3 1.5.0 y lo pequeño de la skill» (2026-12-08, Móvil nuevo 16 y 22 a 31):** la app con Material 3
Expressive estable (material3 1.5.0) y, en Ajustes del móvil, la lista de Material, botones que cambian de forma al
pulsar, esperas onduladas, las curvas de Material entre pantallas, el gesto de atrás como pide Android y vibración al
guardar. Publicado en la 0.3.4 (2026-12-08). Para probar: Móvil nuevo 22 a 28 y 30.

**Lote «Título que se encoge y lupa nueva» (2026-12-08, Móvil nuevo 32 y 33):** en los Ajustes del móvil, el título
grande se encoge al bajar y la lupa abre el buscador de Material a pantalla completa, como en la propuesta aprobada en
Design. Publicado en la 0.3.5 (2026-12-08). Para probar: Móvil nuevo 32 y 33.

**Lote «Extensión y seguir por donde ibas» (2026-12-08), publicado en la 0.4.0 (2026-12-09), en dos partes y una sola versión al final**
(decidido por ti, `docs/PLAN.md`). Va antes de las propuestas de la tele (Móvil nuevo 35), que se retrasan un lote.
- **Parte 1:** seguir por donde ibas (Seguir donde lo dejé 1 y 2), la extensión rediseñada (Móvil nuevo 36) y su
  instalador nuevo (Móvil nuevo 37). Se cierra con check, revisión y commit, sin publicar.
- **Parte 2, en un chat nuevo:** el servidor (Servidor 2 a 4 y Conectar fácil). El análisis está en `docs/REVISION.md`
  («El servidor»); el grabador del servidor es el del repositorio. Lo decidido por ti (`docs/PLAN.md`):
  1. Todas las mejoras S1 a S10, empezando por S4 (actualizar sin cortar un directo, con vuelta atrás) y S5 (pruebas).
  2. Conectarse con la cuenta de Twitch: el aparato manda al servidor la sesión de Twitch que ya tiene; el servidor la
     comprueba con Twitch (validate), solo admite las dos cuentas de los hermanos, la descarta sin guardarla y da al
     aparato un permiso propio. La extensión, con la sesión de Twitch de Chrome. Todos los aparatos entran solo así:
     sin página de activación ni código corto (decidido por ti el 2026-12-08). Primero, comprobar que el validate de
     Twitch acepta esas sesiones; si algún aparato no puede usar la suya, se te pregunta antes de buscar otra salida. La
     lista de aparatos (con su botón para quitar uno) y el estado del servidor, en nuestros Ajustes de la app (y en la
     ventana de la extensión si encaja), antes en Design.
  3. La dirección del servidor, dentro de la app y la extensión al compilar, desde un secreto de GitHub (nunca en git;
     el secreto lo crea el usuario: preparar el script o los pasos), con un modo escondido de cambiarla a mano.
  4. Que el audio cargue al momento al saltar con las flechas (tele, móvil y extensión): medir antes dónde se va el
     tiempo y dejar su prueba.
  5. La dirección con el nombre de Reswitch: solo el dominio propio de Cloudflare que compraste (su nombre, en
     `privado/PRIVADO.md`); DuckDNS se quita del todo. La app y la extensión nuevas traen esa dirección dentro y entran
     con Twitch: fuera la pantalla de escribir la dirección, salvo el modo escondido de pruebas. DuckDNS se quita del
     servidor (su actualización, su parte en Caddy y su token) en el mismo paso en que se pone allí lo de 2c, sin
     esperar a que se actualicen los aparatos (decidido por ti el 2026-12-08): hasta que cada uno se actualice, suena el
     audio de Twitch. Ese paso hace las dos cosas a la vez, con su vuelta atrás. Su cuenta la borras tú. Si cambia la IP, el servidor actualiza él mismo su registro en Cloudflare con un
     token limitado a esa zona y a editar DNS, que creas tú y pones en el servidor sin que pase por Claude: preparar los
     pasos y un script, como con la firma.
  Todo se programa y se prueba en local. Al final, la pregunta de la versión (con todo el lote) y, aparte, «¿Lo pongo
  en el servidor?», sin directo en marcha.
  **La parte 2 va en tres chats, cada uno cerrado con check, revisión y commit, sin publicar** (método decidido por el
  ayudante el 2026-12-08); la versión, una sola al final de 2c:
  - **2a · El grabador** (solo el servidor): las pruebas del grabador (S5) primero; `actualizar.sh` con vuelta atrás
    (S4); S1, S2, S6, S7 y S10; el `estado.json` (S3, solo el dato); y el script que actualiza el registro en Cloudflare
    con los pasos para que pongas tú el token, con Caddy sirviendo los dos dominios mientras dure el cambio. Y S11, idea
    tuya: rellenar un hueco de la grabación (un reinicio, una actualización o un corte) con el audio del VOD que Twitch
    va generando durante el directo, antes de que lo silencie (primero se comprueba con datos que es fiable). **2a se
    pone en el servidor nada más cerrarla, aunque haya directo** (decidido por ti el 2026-12-08: el hueco lo rellena
    S11); DuckDNS sigue hasta 2c. El token de Cloudflare ya está puesto en el servidor (lo puso el usuario el
    2026-12-08 con `actualizar.sh --cloudflare`): el dominio propio apunta al servidor y responde por HTTPS.
  - **2b · Entrar con Twitch** (punto 2): antes, un script que lanzas tú en tu ventana, como `vod_1440.py` (pide la
    sesión con `getpass`, no la escribe en ningún archivo ni en el registro), y dice solo si Twitch la acepta y de qué
    cuenta. Luego Design (la lista de aparatos y el estado del servidor en Ajustes), el servicio de permisos del
    servidor, la app y la extensión, y S8 y S9. Va en dos chats:
    - **2b-1 · El script, Design y la puerta del servidor** (cerrada el 2026-12-08 con check, revisión y commit; sin
      poner en el servidor). Validate acepta la sesión de Chrome (cookie `auth-token`) y la de la app de tele y móvil
      (`Datos.comprobarCodigo` ya la valida). Propuesta «Servidor y aparatos» aprobada en Design (lámina `Aparatos`,
      enganchada a `Prototipo`; la ventana de la extensión, en `ExtVentana`) con las cuatro decisiones de
      `docs/PLAN.md`. La puerta: `servidor/puerta.py` (`docs/ARQUITECTURA.md`, «La puerta»).
    - **2b-2 · La app, la extensión y S8**, partida en dos chats (no cabía en uno):
      - **2b-2a · La extensión** (2026-12-08). La parte interna
        (`fondo.js`) entra con la cookie `auth-token` de Chrome, guarda su permiso y pide índice, estado, info y
        trozos por las páginas de Twitch, que ya no ven la dirección, el permiso ni las peticiones (S9). La ventana,
        como en `ExtVentana`: bienvenida con «Entrar con Twitch», el estado del servidor y la cuenta, y «Esta cuenta
        no tiene acceso». Entonces aún se escribía la dirección (se quitó en 2c-1: va dentro de la extensión). Probada contra
        `tools/puerta_local.py`; con el servidor de verdad no funciona hasta poner allí la puerta (2c). **No se
        publica ninguna versión hasta poner la puerta en el servidor** (al final de 2c): la extensión publicada se
        bajaría sola y dejaría de sonar en vuestro Chrome. Falta ver, en un Chrome con ventana, la pregunta del permiso
        de Chrome para la dirección (en 2c desaparece: la dirección irá en el manifiesto).
      - **2b-2b · La app y S8** (2026-12-09). La app entra con la sesión de Twitch de Xtra y guarda su permiso
        (`Puerta.kt`, la lógica en `AccesoServidor.kt` con su prueba); índice, info, `estado.json`, aparatos y los
        trozos del reproductor (también el modo combinado de la tele) van con el permiso. En el móvil, «Servidor y
        aparatos» como en Design, con la dirección como última fila; en la tele, el estado del servidor en Ajustes,
        la cabecera y el Inicio. S8: el enlace pregunta antes. Se ve con el servidor de verdad desde que se ponga allí
        la puerta (2c): en el móvil, Ajustes → Servidor y aparatos; en la tele, Ajustes. **No se publica ninguna
        versión hasta entonces.** Lo que se pidió:
        1. App (tele y móvil): al tener sesión de Twitch, `POST /entrar` con `{"twitch": <GQL_TOKEN2>, "aparato":
           {"tipo": "movil"|"tele", "nombre": <modelo>, "id": <el suyo, si ya tenía>}}`; guardar `permiso` e `id`;
           pedir el audio por `/audio/…` con `Authorization: Bearer <permiso>` (también los trozos que pide el
           reproductor, en `FuenteAvod`, y en el modo combinado de la tele); con 401, volver a entrar una vez; con
           403, «Tu cuenta no tiene acceso». Mientras la dirección no vaya dentro (2c), se usa la de Ajustes sin la
           clave. Tras no poder entrar, no reintentar en cada trozo (el límite de la puerta es por IP: la de casa).
        2. Móvil: la pantalla «Servidor y aparatos» de Design (estado de `/audio/estado.json`, la cuenta y
           `GET`/`DELETE /aparatos`), en lugar de la fila «Dirección del servidor» (que se quitó en 2c-1: la dirección va
           dentro de la app); con su vibración y atrás predictivo.
        3. Tele: solo el estado del servidor en sus Ajustes (decisión 4).
        4. S8: el enlace que guarda el servidor (`GuardarServidorActivity`) pregunta antes de cambiar nada y usa
           `cambiarServidor()`.
        5. Probar contra `tools/puerta_local.py` y, con tu cuenta, en la tele virtual (`--twitch-de-verdad`).
      Antes de poner nada en el servidor: las cuentas admitidas con `actualizar.sh --cuenta` (la del usuario, en
      `privado/PRIVADO.md`; la del hermano, que la dé el usuario: el número lo dice `probar_sesion_twitch.py`).
  - **2c · La dirección dentro de la app y la extensión** (puntos 3 y 5) **y el salto con las flechas** (punto 4: medir
    en la tele, el móvil y la extensión, luego arreglar, con su prueba). Y en el grabador (decidido por ti el 2026-12-09,
    `docs/PLAN.md`): deja de borrar por días (`dias_retencion` se quita, con su migración en `config.json`) y guarda las
    180 grabaciones más recientes entre todos los canales, con un seguro: si el disco llega al 90 % antes, se borran las
    más antiguas hasta bajar de ahí. Nunca una en curso; el número y el porcentaje, en `config.json`; con su prueba. Hoy
    hay 11 grabaciones (6,7 GB, unos 600 MB cada una) y el disco tiene 145 GB útiles (150 GB). Va en dos chats
    (no cabía en uno), cada uno cerrado con check, revisión y commit:
    - **2c-1 · El servidor y la dirección dentro** (2026-12-09). Las 180 grabaciones y el 90 % (grabador 2.1.0, con
      `--migrar-config` para el `config.json` de antes). La dirección dentro de la app y la extensión desde el secreto
      `RESWITCH_SERVIDOR` (lo creas tú con `tools/secreto-servidor.ps1`), sin pantalla para escribirla; el modo
      escondido de pruebas es un enlace por adb en la app y Alt+S en la ventana de la extensión. Y el paso «poner en
      el servidor» de una vez, con su vuelta atrás: `actualizar.sh --poner --cuenta … --cuenta …` pone el grabador, la
      puerta, Caddy con `/audio/` con permiso y las dos cuentas, y comprueba Caddy 2.5 o más (el servidor tiene la
      2.6.2), que `/audio/` y `/aparatos` sin permiso den 401 sin caché y que lo viejo siga sirviendo; si algo falla,
      vuelve solo a lo de antes. **Lo viejo convive** (decidido por el ayudante el 2026-12-09): DuckDNS y la ruta con
      la clave siguen hasta publicar, para que los aparatos de hoy no se queden sin audio. **Quitar lo viejo es otro
      paso, justo al publicar la versión (final de 2c-2):** `actualizar.sh --quitar-lo-viejo <DuckDNS>`, sin tocar el
      grabador, con comprobación (la ruta vieja da 404) y vuelta atrás (`--volver-lo-viejo`). En el servidor DuckDNS
      solo está en Caddy: no hay ninguna actualización ni token suyo (mirado el 2026-12-09). **Puesta en el servidor el 2026-12-09**
      durante un directo, con tu sí: grabador 2.1.0, puerta y las dos cuentas; las comprobaciones dieron 401 sin caché
      en `/audio/` y `/aparatos`, y DuckDNS con la clave sigue sirviendo. El reinicio no dejó hueco.
    - **2c-2 · El salto con las flechas** (punto 4, 2026-12-09; Servidor 6). Medido con tu cuenta contra el servidor
      de verdad: en la tele y el móvil lo lento era volver a bajar el vídeo de Twitch al saltar atrás (de 0,8 a 2,5 s),
      no el audio; en la extensión, el trozo del salto compartía la conexión con otros dos; y el servidor «se enfría»
      a los pocos segundos sin pedir nada (un trozo, 0,52 s en vez de 0,12-0,2 s). El cambio: la tele y el móvil
      guardan los últimos 20 s vistos (atrás, de 0,36 a 0,82 s en la tele virtual), la tele salta con la primera
      pulsación, la extensión pide primero el trozo del salto y suena en cuanto llega, y `actualizar.sh --red` quita el
      enfriamiento (puesto en el servidor con tu sí el 2026-12-09). Qué mirar, en Servidor 6; los números de la distancia, en
      Servidor 5. Las capturas de la tele y el móvil contra el servidor de verdad, en las notas del ayudante
      (`capturas-2c2`). Cierra con «¿Publico la versión X.Y.Z?», con todo el
      lote, y al publicarla, `--quitar-lo-viejo`. Publicada la 0.4.0 con tu sí el 2026-12-09 (el secreto
      `RESWITCH_SERVIDOR`, creado por ti, funcionó) y quitado lo viejo del servidor el mismo día: falta que borres tu
      cuenta de DuckDNS.

**Lote «Propuestas de la tele» (2026-12-09, Móvil nuevo):** las pantallas de la tele que faltaban, aprobadas en
Design con cuatro cambios (`docs/PLAN.md`).

**Lote «La tele, lote A» (2026-12-09, Móvil nuevo 4 y 15):** la tele con los colores, la letra y las formas del móvil
(la cabecera con las cinco pestañas, el Inicio y cómo baja, las tarjetas con el icono redondo de Reswitch y el anillo de
foco), sus Ajustes como lista única con el mismo catálogo que el móvil y, al abrir el reproductor, el foco ya en Pausa.
Sin publicar: la tele nueva sale con el lote B.

**Lote «La tele, lote B» (2026-12-09, Móvil nuevo 4):** Siguiendo, Explorar, la categoría, Buscar y el canal como en
Design, y el reproductor de la tele entero (tramos en dos colores con su leyenda, «Sigues donde lo dejaste», panel de
Calidad, Audio y Velocidad, avisos y destello), partido en motor, `CaraReproductor` y pantalla para el reproductor único.
Con A y B, la tele nueva está lista para publicar cuando digas. Qué mirar, en la nota de Móvil nuevo 4.

**Lote «Actualizaciones que llegan solas» (2026-12-09, Actualizaciones solas 10 a 13):** el Chromecast no se
actualizaba porque la tele solo avisaba «Versión X en Ajustes» (nadie lo pulsaba), miraba una vez por arranque y a la
app le faltaba el permiso de Android para actualizarse sin preguntar. Ahora la tele y el móvil miran cada 6 horas,
descargan la versión nueva y la instalan solas al salir de la app; si GitHub no deja mirar, van por su página (sin
cupo), y la extensión igual. El instalador de la extensión ya no da por hecho que está en Chrome. Sin publicar.

**Lote «Los ajustes, conectados al reproductor de la tele» (2026-12-09, Móvil nuevo 39):** cada ajuste del reproductor
que sale en los Ajustes de la tele cambia ya lo que hace su reproductor (saltos, velocidades, calidad al empezar, 1440p,
pausar solo, pantalla encendida, dónde te quedaste, carga del vídeo, directos y quitar el chat); los tres que allí no se
pueden conectar bien, escondidos (pregunta 9). La lectura de los ajustes vive en el motor, lista para el reproductor
único. Sin publicar. Qué mirar, en la nota de Móvil nuevo 39.

**Lote «Reproductor único, la propuesta» (2026-12-09, Móvil nuevo 38), solo Design:** la cara del móvil del
reproductor único, en la página «Móvil · Reproductor» del lienzo de aspecto y en `Prototipo` (ahora abre vídeos), con
el plan de cómo se programaría en 3 lotes (en la nota de la tarea). No se programa nada hasta tu visto bueno; lo
decidido sin ti, pregunta 10.

**Publicada la 0.4.1 (2026-12-09, con tu sí):** los lotes A y B de la tele, «Actualizaciones que llegan solas» y «Los
ajustes, conectados al reproductor de la tele». En los aparatos con la 0.4.0 se pone una vez a mano; las siguientes llegan
solas.

**Lote «Motor único» (2026-12-09, reproductor único, lote 1), solo por dentro:** la tele reproduce con el reproductor
del servicio de Xtra y la tele y el móvil deciden el audio del servidor en un solo sitio. Nada cambia a la vista; la
sincronía y los saltos, medidos igual que en la 0.4.1. Sin publicar.

**Lote «La tele igual que Design» (2026-12-09, Móvil nuevo 42):** la tele como sus láminas de Design: chat del
reproductor, iconos finos, saltos con su número, panel de calidad, ritmo de las filas, Explorar sin carátulas cortadas
y los retoques menores. Qué mirar, en la nota de Móvil nuevo 42.

**Publicada la 0.4.2 (2026-12-09, con tu sí):** «Motor único» y «La tele igual que Design», con la opción C de las
franjas (`docs/PLAN.md`). Llega sola a los aparatos con la 0.4.1.

**Lote «El móvil de pie», primera mitad (2026-12-11, reproductor único, lote 2a; Móvil nuevo 38):** el móvil reproduce
los VOD, los directos y los clips con nuestro reproductor (lámina `MovilReproductor`), sobre el mismo motor que la tele:
el vídeo con sus botones, la barra con los tramos y su leyenda, debajo el título, la insignia y el chat, la hoja
«Calidad y opciones» y el reproductor pequeño con su ✕. Tumbado, la ventana flotante, la notificación y seguir sonando
con la pantalla apagada siguen funcionando. El lote 2 se partió en dos (no cabía en una sesión). Qué mirar, en la nota
de Móvil nuevo 38.

**Lote «El móvil de pie», segunda mitad (2026-12-11, reproductor único, lote 2b; Móvil nuevo 38):** el menú ⋮ entero,
con lo que traía Xtra y sus diálogos; «Apagar a una hora» con su diálogo de la lámina; los gestos (dos toques a un lado
con su destello, dos toques en el centro tumbado para el chat y arrastrar el vídeo hacia abajo); y los botones que se
eligen en «Botones del reproductor». Con las dos mitades, el reproductor del móvil hace todo lo que hacía el de Xtra.
Qué mirar, en la nota de Móvil nuevo 38.

**Lote «Tumbado y fuera de la app» (2026-12-11, reproductor único, lote 3; Móvil nuevo 38):** la notificación y la
pantalla de bloqueo dicen qué audio suena, sus botones saltan con el motor, la ventana flotante y las hojas tumbadas como
sus láminas, y el reproductor de Xtra ya no decide nada del audio de tu servidor (un solo sitio para la tele y el
móvil). Con los tres lotes, el reproductor único está hecho. Qué mirar, en la nota de Móvil nuevo 38.

**Lote «Inicio del móvil, la propuesta» (2026-12-11, Móvil nuevo 47), solo Design:** la pantalla que sustituye a la
portada de Xtra, en la página «Móvil · Inicio (propuesta)» del lienzo de aspecto y en `Prototipo`, que ahora abre en
ese Inicio. Con el visto bueno provisional del ayudante (pregunta 12) se programó en el lote siguiente (Móvil nuevo 48).

**Lote «Inicio del móvil» (2026-12-11, Móvil nuevo 48):** el móvil abre en el Inicio de Reswitch, como la lámina
`MovilInicio`, con la barra de abajo nueva (Inicio, Siguiendo, Explorar y Guardado). Los datos y las reglas del Inicio
son los mismos que los de la tele. Qué mirar, en la nota de Móvil nuevo 48; lo decidido sin ti, en la
pregunta 12.

**Publicada la 0.5.0 (2026-12-11, con tu sí):** «Arreglos pequeños», «El móvil de pie» (las dos mitades),
«Tumbado y fuera de la app» e «Inicio del móvil». Llega sola a los aparatos con la 0.4.1 o la 0.4.2.

**Lote «Revisión del código entero» (2026-12-11, Revisión 1):** 34 hallazgos en `docs/REVISION.md`, nueve graves;
cada arreglo, en su objetivo. El orden de arreglo, en la pregunta 13.

**Lote «El audio que suena solo o sin grabación» (2026-12-11, Audio 13 a 16), el primero de los arreglos de la
revisión:** «Apagar a una hora» pausa donde iba, una pausa se respeta al recargar y al bloquear nada más abrir, la tele
abre un VOD con su grabación aunque el Inicio aún no tenga el índice, y un corte de red ya no deja el audio de Twitch
hasta el final. Para ti: Audio 13 a 16.

**Lote «La app que se cae o no se actualiza, y lo privado» (2026-12-11, el lote 2 de la pregunta 13):** una
instalación fallida ya no para el actualizador, abrir un enlace con un vídeo por restaurar ya no cierra la app, fuera
el «instalar» de Xtra que otra app podía usar, el permiso del servidor no sale del aparato en las copias y fuera de git
las capturas viejas. Para ti: Actualizaciones solas 14 y Revisión 2. Lo siguiente: el lote 3 de la pregunta 13.

**Lote «El grabador» (2026-12-11, el lote 3 de la pregunta 13; Servidor 7 a 10):** el grabador sigue guardando tras
26 h de directo, con un cambio de formato del audio sigue en una grabación aparte, arranca con el disco lleno para
hacer sitio, y los detalles del grabador y la puerta (R30): grabador 2.2.0 y puerta 1.0.1, puestos en el servidor el
2026-12-12 con el 2.2.1. Lo siguiente: el lote 4 de la pregunta 13.

**Lote «La publicación y el check» (2026-12-12, el lote 4 de la pregunta 13; Revisión 7, 8 y 10):** GitHub publica en
tres pasos (pruebas, compilar con la firma sin poder escribir y publicar sin la firma), con sus piezas fijadas y solo
desde `main`; el check busca de verdad lo privado (claves, tokens, rutas, correos, el usuario SSH) también en lo
preparado con `git add`, y `vod_1440` vuelve a arrancar sin enseñar tu sesión. Para ti: Revisión 7 y 10. Lo siguiente:
el lote 5 de la pregunta 13.

**Lote «La extensión» (2026-12-12, el lote 5 de la pregunta 13; Audio 18 y 19):** la extensión ya no gasta el límite
de entradas de la casa con un permiso rechazado, al pasar a otro VOD no suena el anterior, a 1,5× no suena aguda, los
detalles de R31, y el actualizador pone la versión nueva solo con Chrome cerrado y con una copia fija. Para ti: Audio
19, cuando haya versión publicada. Lo siguiente: el lote 6 de la pregunta 13.

**Lote «Lo medio de la tele y el móvil», 6a (2026-12-12, el lote 6 de la pregunta 13, partido en dos; Actualizaciones
solas 15, Revisión 5, 11 y 12):** recuperar una copia de seguridad recupera los dos archivos en cualquier orden (o
ninguno, con un aviso), el Inicio de la tele pide a Twitch solo lo que falta y de 4 en 4, la cabecera y Ajustes de la
tele dicen lo mismo del servidor, la versión nueva se descarga sin volver a preguntar a GitHub y sin cortarse al salir,
y los detalles de la tele de R28. Para ti: Revisión 11 y 12. Lo siguiente, 6b: Audio 17, Revisión 13 y 14.

**Lote «Lo medio de la tele y el móvil», 6b (2026-12-12, la segunda mitad del lote 6 de la pregunta 13; Audio 17,
Revisión 13 y 14):** la notificación del móvil mueve la barra y la velocidad con el reproductor de Reswitch, abrir un
VOD no espera al servidor colgado, el vídeo vuelve por donde iba (y en pausa) si Android cierra la app, cambiar el modo
oscuro no lo pausa, la ventana flotante solo sale con el reproductor grande, la lupa de Ajustes deja la fila de debajo al
día, cambiar de cuenta vuelve a empezar la app y la copia lleva «Audio de mi servidor». Para ti: Audio 17, Revisión 13
y 14. Lo siguiente: el lote 7 de la pregunta 13.

**Lote «Limpieza», 7a (2026-12-12, el lote 7 de la pregunta 13, partido en dos; Revisión 15 y 16):** fuera el código
que no usa nadie y las dos formas de lo mismo de R32, y `ARQUITECTURA.md`, `HERRAMIENTAS.md` y `tv/AUDIOVOD.md` dicen lo
que hay; del `LEEME.md`, solo lo que era falso (la pregunta 3 sigue esperando). Nada cambia de lo que ves: no hay nada
que probar a mano. Para ti, la pregunta 15 (Revisión 18). Lo siguiente, 7b: partir los archivos grandes (Más adelante 1).

**Lote «Limpieza», 7b (2026-12-12, Más adelante 1):** partidos, solo moviendo, los archivos grandes de la app que
se podían partir sin reescribir: `CaraMovil.kt`, `Pantallas.kt`, `PantallaReproductor.kt`, `AjustesActivity.kt` y los
modelos de `Datos.kt`. Nada cambia de lo que ves.

**Lote «Limpieza», 7c (2026-12-12, Más adelante 1):** `grabador.py` partido, solo moviendo, en `canal.py`,
`grabaciones.py` y `red.py` (grabador 2.2.1, puesto en el servidor el 2026-12-12). `content.js`,
`Reproductor.kt`, `CatalogoAjustes.kt` y el `Repositorio` se quedan enteros (R3). Nada cambia de lo que ves.

**Lote «El último minuto» (2026-12-12, Revisión 18, tu respuesta a la pregunta 15):** un vídeo al que le queda menos
de 1 minuto cuenta como visto en todo, en la tele y el móvil, con una sola regla. Para ti: Revisión 18.

**Publicada la 0.5.1 (2026-12-12)**, con los lotes de la revisión y el último minuto; el grabador 2.2.1 y la puerta
1.0.1, puestos en el servidor el mismo día.

**Espera por ti.**

1. De las funciones de Xtra que faltan en la tele (objetivo «Funciones de Xtra en la tele»), ¿cuáles quieres y en qué
   orden? ¿Alguna sobra?
2. De los detalles de la interfaz (objetivo «Detalles de la interfaz»), ¿cuáles quieres? ¿Alguna idea más?
3. El `LEEME.md` explica montar el servidor en Oracle, que no se usó. ¿Lo reescribo para Google Cloud (por si tu hermano
   o alguien monta el suyo) o basta con instalar la app y la extensión?
4. Contestada el 2026-12-11 («vamos con revision del codigo entero»): la revisión va antes de seguir con el móvil
   (`docs/PLAN.md`).
5. Decidido provisionalmente en el lote A de la tele (dormías; cámbialo si no te gusta): en los Ajustes de la tele no
   salen, por no servir allí, la calidad con datos móviles, seguir sonando en segundo plano y con la pantalla apagada,
   la ventana flotante, los botones del reproductor del móvil, los avisos de directos, la copia de seguridad, las
   columnas con el móvil de pie, la barra de la notificación, mover el reproductor pequeño, las esquinas redondeadas y
   la zona de la cámara. Tampoco la fila «Dirección del servidor» que salía en Design: desde la 0.4.0 la dirección va
   dentro de la app. Lo demás, como en el móvil (Chat, Listas y pantallas y Descargas, enteros, porque sirven para
   Xtra clásico).
6. Decidido provisionalmente: elegir una opción o escribir un número en los Ajustes de la tele se hace con el mismo
   diálogo que en el móvil (no había lámina en Design), con el foco más marcado para el mando. Y la imagen de portada
   del Inicio va redondeada a 16, como en la lámina `TeleInicio` (la guía decía 28).
7. Decidido provisionalmente en el lote B de la tele (dormías; cámbialo si no te gusta): en el reproductor, con los
   controles ocultos, OK sigue pausando (o reanudando) además de enseñar los controles, como hasta ahora; el prototipo
   solo los enseñaba. El apartado «Audio» del engranaje no sale si tu servidor se ha caído (elegirlo no haría nada; el
   prototipo lo enseñaba). Y «Sigues donde lo dejaste» sale solo si ibas por el segundo 10 o más.
8. Decidido provisionalmente en el lote «Actualizaciones que llegan solas» (dormías; cámbialo si no te gusta): con
   «Actualizar sola» encendido, la tele y el móvil instalan la versión nueva sin preguntar **al salir de la app** (al
   inicio de la tele o del móvil, o si salta el salvapantallas o se apaga la pantalla), nunca con un vídeo abierto
   (aunque esté en pausa o sonando en segundo plano): entonces espera a que se cierre. La cabecera de la tele dice
   «0.4.1 se instala al salir». Si el aparato no deja instalar sin preguntar, el móvil avisa una vez por versión. La
   extensión, si no puede mirar, lo dice en su ventana («No se pudo mirar si hay versión nueva» y el motivo).
9. Decidido provisionalmente en el lote «Los ajustes, conectados al reproductor de la tele» (dormías; cámbialo si no te
   gusta): en los Ajustes de la tele ya no salen «Tapar la imagen durante los anuncios» (el reproductor de la tele aún
   no reconoce los anuncios: queda apuntado, Móvil nuevo 41), «Ancho con el móvil tumbado» y «Seguir conectado con la
   app en segundo plano» del chat (en la tele no hay móvil tumbado ni segundo plano); y en «Calidad al empezar» no se
   ofrecen «Solo audio» ni «Solo el chat». Con «La última que usaste» y ninguna usada aún, empieza en automática (el
   móvil empezaría en 720p60). Los saltos de Ajustes son los de las flechas con los controles ocultos y los botones de
   atrás y adelante; moverse por la barra y las teclas de avance rápido siguen saltando 30 s. La carga del vídeo de
   fábrica (como poco 15 s por adelantado, como en el móvil) ahora vale también en la tele, que antes cargaba siempre 50 s.
   Con lo de fábrica, como en el móvil, la tele ya no se pausa cuando otra app pone sonido (antes sí) y en los directos
   va 2 s por detrás (antes, lo que pedía Twitch). Mantener una flecha en la barra ya no baja a saltos de 10 s tras el
   primero de 30. El engranaje enseña todas las velocidades de Ajustes en una fila que se desplaza con el mando, con cuatro a la vista (antes, cuatro fijas) y los
   botones dicen los segundos elegidos: un retoque de lo aprobado en Design, sin lámina nueva.
10. Decidido provisionalmente en la propuesta del reproductor del móvil (dormías; cámbialo si no te gusta). Puedes
   contestar por letras:
   a. Dos toques a un lado del vídeo saltan 10 s; con el móvil tumbado, el chat se abre con dos toques en el centro
      (en Xtra, en cualquier sitio).
   b. De pie, el título, el canal, la insignia y la leyenda de los tramos van debajo del vídeo (en Xtra, encima).
   c. Calidad, audio y velocidad van en una hoja que sube desde abajo; tocar la insignia también la abre.
   d. El audio se cambia con un interruptor, «Audio de tu servidor» (en la tele son dos opciones).
   e. De pie y con los botones a la vista no sale el aviso del tramo (ya lo dicen la barra y la leyenda), pero sí
      «Sigues donde lo dejaste».
   f. El reproductor pequeño lleva una ✕ además de deslizarlo para cerrarlo.
   g. La notificación dice qué audio suena junto al canal.
   h. Los botones encendidos de fábrica son los mismos que en Xtra.
   i. El programa va en 3 lotes (Móvil nuevo 38).
   **Visto bueno del ayudante mientras dormías (2026-12-11), provisional: cámbialo si no te gusta.** Con a–i se
   programó la primera mitad del lote 2. En 10c, desde que «Audio completo» solo sale si no falta ningún tramo, la
   hoja se abre siempre desde su botón (la tuerca y la velocidad); la insignia es un atajo más.
   **Provisional, del lote 2b (2026-12-11; cámbialo si no te gusta).** Decidido por el ayudante: con el audio de tu
   servidor apagado o el servidor caído, la leyenda dice «13 tramos silenciados», sin «sin grabación» (que solo sale
   si de verdad no la hay). Decidido por el constructor, siguiendo la lámina o, donde no dice nada, a Xtra: «Apagar a
   una hora» va de 5 en 5 minutos (en Xtra, de 1 en 1), empieza en lo último que elegiste (30 min la primera vez) y
   sale también en los clips (en Xtra, no); con «Elegir la hora con un reloj» en Ajustes sale el reloj de Xtra, como
   antes. Descargar, Lista de espectadores, Capítulos y Volumen son los diálogos de Xtra, sin lámina, con los colores y la
   letra de Reswitch (pedido por el ayudante). Dos toques seguidos a un lado suman los segundos en el destello («20 s»). Al arrastrar el vídeo hacia abajo
   baja solo el vídeo y, al soltarlo pasado un cuarto, se hace pequeño. «Buscar el vídeo de este directo», si lo
   encuentra, lo abre con el reproductor de Xtra (es un vídeo oculto, sin número, que el nuestro no sabe abrir). Lo que
   Xtra decía con un aviso de Android («Sigues a…», «Se para dentro de…») lo dice el aviso del reproductor. Tumbado, un
   directo lleva «● En directo» junto al título y abajo «… personas viendo · 2:14:05 en directo», como la lámina (en 2a
   faltaba).
   **También provisional, decidido por el ayudante (2026-12-11):** de pie y con los botones a la vista, los avisos
   («Sigues donde lo dejaste», «Sin conexión con tu servidor») van debajo de la raya de la información, encima del
   chat, sin tapar título, canal, insignia ni leyenda (en la lámina, encima del título). Tumbado, como en la lámina.
   **Provisional, del lote 3 (2026-12-11; cámbialo si no te gusta).** La notificación dice «Audio de tu servidor» (en la
   lámina, «Audio completo», que desde la pregunta 11 solo sale si no falta ningún tramo) y lo dice aunque en ese
   momento suene Twitch en un hueco de la grabación, como la insignia. Tumbado con el chat al lado, la calidad en
   letras junto a la tuerca no sale (no dejaba sitio al título); sigue en la hoja.
11. Decidido provisionalmente por el ayudante en el lote «Arreglos pequeños y limpieza de la lista» (dormías; cámbialo
   si no te gusta): sin conexión con el servidor, el Inicio de la tele ya no enseña el bloque «Sin conexión con el
   servidor» encima de «Populares»; lo dice solo el indicador de la cabecera y, sin vídeo en la portada, la portada con
   «Reintentar» (`docs/PLAN.md`). «Reintentar» sigue también en Ajustes. Y la insignia «Audio completo» (la de la
   portada del Inicio y la de arriba del reproductor, en la tele y en el móvil) sale solo si la grabación recupera
   todos los tramos silenciados; si falta alguno, la portada enseña solo la línea («5 min recuperados en 1 tramo · 3 sin
   grabación»). Las tarjetas, la fila y las etiquetas siguen marcando «hay grabación», y el título de la fila «Con
   audio completo» se queda aunque alguna grabación tenga huecos (puedes querer otro nombre).
12. Decidido provisionalmente en la propuesta del Inicio del móvil (dormías; cámbialo si no te gusta; Móvil nuevo 47).
   Puedes contestar por letras:
   a. Abajo, cuatro pestañas: Inicio, Siguiendo, Explorar (la de «Juegos» de Xtra) y Guardado. Buscar y Ajustes van
      arriba a la derecha: la lupa abre el buscador a pantalla completa, como en Ajustes, y Ajustes sigue entrando
      desde la derecha con su flecha. En la tele son cinco pestañas arriba; aquí, los mismos nombres e iconos.
   b. Guardado (marcadores y descargas) se queda; «Popular» deja de ser pestaña: sus directos salen en el Inicio.
   c. Las filas, en el orden y con los nombres de la tele; «En directo ahora» lleva debajo «Canales que sigues» (en
      una línea no cabía). Populares, al final, en lista hacia abajo y con clips.
   d. El estado del servidor solo sale si falla: «Sin conexión», arriba, en rojo suave, que lleva a Ajustes. Si va
      bien no se dice nada (en la tele, la cabecera lo dice siempre).
   e. Sin servidor, la portada sigue (por dónde ibas lo saben Twitch y el móvil) sin la insignia ni los tramos, y no
      sale «Con audio completo».
   f. Sin sesión de Twitch, en lugar de la portada, «Entra con tu cuenta de Twitch» con su botón; debajo, solo
      Populares. Vacío: «Todavía no hay grabaciones», como la tele, y Populares.
   g. En la portada, el tiempo («1:12:40 de 3:38:07») va sobre la miniatura, junto a su barra; la tele lo pone en una
      línea aparte.
   h. La barra de arriba no se encoge al bajar: es la portada de la app y no tiene título grande.
   i. Ajustes → Listas y pantallas → «Pestañas de abajo» pasará a ordenar Siguiendo, Explorar y Guardado (Inicio,
      siempre la primera); se retoca al programarlo.
   **Visto bueno del ayudante mientras dormías (2026-12-11), provisional, a a–i tal como están: cámbialo si no te
   gusta.**
   **Provisional, del lote «Inicio del móvil» (2026-12-11; cámbialo si no te gusta).** La app abre siempre en el
   Inicio: «Abrir la app en Siguiendo» sale de Ajustes. Populares enseña 6 directos y 2 clips (los más vistos de hoy
   del juego del directo más visto: Twitch no da los de todo el sitio) y debajo «Ver más directos populares», la lista
   entera de Xtra con sus filtros, para no perder la pestaña «Popular». Deslizar hacia abajo recarga el Inicio. Sin
   sesión de Twitch no sale «Sin conexión» (sin sesión no se puede entrar en tu servidor: lo dice el aviso de entrar).
   En «vacío», las filas de tus canales salen si las hay (en la lámina, no). La lupa abre de momento el buscador de
   Xtra (Móvil nuevo 49). El reproductor pequeño va a 12 de la barra (lámina `MovilInicio`; `MovilVideos` decía 24),
   en todas las pantallas. Con tu servidor caído, la portada de la tele tampoco dice ya lo recuperado (la misma regla
   en la tele y el móvil, pregunta 12e). «Sin conexión» abre Ajustes ya en «Servidor y aparatos»; atrás vuelve a la
   portada de Ajustes y otra vez atrás, al Inicio. La insignia «Audio completo» de la portada es la del reproductor
   del móvil (6 entre el icono y el texto; la lámina pone 8).
13. Contestada el 2026-12-11 («vale, arregla todo»): los siete lotes, en este orden, antes de seguir con el móvil
    (Móvil nuevo 49; `docs/PLAN.md`).
    1. El audio que suena solo o sin grabación: Audio 13 a 16.
    2. La app que se cae o no se actualiza, y lo privado: Actualizaciones solas 14 y 16, Revisión 2, 6 y 9.
    3. El grabador: Servidor 7 a 10; luego, con tu sí y sin directo, al servidor.
    4. La publicación y el check: Revisión 7, 8 y 10.
    5. La extensión: Audio 18 y 19.
    6. Lo medio de la tele y el móvil: Audio 17, Actualizaciones solas 15, Revisión 5 y 11 a 14. En dos partes: 6a
       (Actualizaciones solas 15, Revisión 5, 11 y 12) y 6b (Audio 17, Revisión 13 y 14).
    7. Limpieza, documentos y archivos grandes: Revisión 15 y 16, Más adelante 1, Documentación 1. Las pruebas que
       faltan (Pruebas 7) van con cada lote.
14. Contestada el 2026-12-12 («sí, bórralas también de la historia»): las capturas viejas (Revisión 6) ya no están
    en la historia de GitHub. Lo que GitHub aún guarda de antes, en Revisión 17.
15. Contestada el 2026-12-12 («sí, pon el último minuto en todo»): el último minuto cuenta como visto en todo
    (Revisión 18; `docs/PLAN.md`).

**A saber.** La comprobación va con `powershell -File tools/check.ps1`: compila, mira la sintaxis y pasa las pruebas
automáticas (las primeras, de este lote; faltan las del objetivo «Pruebas»).

## Actualizaciones solas

> Que la tele, el Chromecast, los móviles y Chrome tengan siempre la última versión sin hacer nada.

- [x] Tele · La 0.1.0 instalada en el Chromecast y el móvil, y la extensión en Chrome, con el servidor puesto
  > La tele TCL queda fuera: según dijiste, en ella ya no se puede instalar la app.
- [x] Tele · Una versión nueva llega sola a la app de tele
  > Hecho cuando el Chromecast con la 0.1.0 avisa en Ajustes, instala la 0.1.1 y sigue con el servidor puesto y la
  > sesión de Twitch.
- [x] Móvil · Una versión nueva llega sola a la interfaz de móvil (Xtra)
  > Hecho cuando la interfaz de Xtra encuentra la 0.1.1 de prueba en la release y la instala.
- [~] PC · El instalador de la extensión baja la última versión de GitHub (cuando puedas)
  > Solo se probó con un archivo local. Para ti: en el otro Windows, al abrir `instalar-extension.cmd` la extensión queda
  > cargada en Chrome con la versión de la última release.
- [x] Chrome · La extensión avisa de una versión nueva
  > Hecho cuando, con la 0.1.0 cargada y la 0.1.1 de prueba publicada, su ventana lo avisa.
- [x] Tele · La primera actualización en cada aparato no se corta al dar el permiso de instalar
  > Para ti: sin el permiso, «Actualizar» abre el ajuste de Android con el aviso «Para actualizarse, AudioVOD necesita
  > permiso para instalar apps»; al activarlo y volver atrás, la instalación sigue sola (al pasar a la 0.1.1).
- [~] Tele · Los avisos de Android al actualizar dicen «AudioVOD», no «Xtra»
  > Para ti: el ajuste del permiso y la pregunta «¿Actualizar esta app?» nombran AudioVOD (al pasar a la 0.1.1).
- [~] Tele · Mientras descarga una versión nueva, Ajustes avisa de que AudioVOD se cerrará al instalarse
  > Volver a abrirse sola no se puede: Android no deja que una app se abra desde segundo plano (probado en la tele
  > virtual de dos formas). Para ti: al pulsar «Actualizar», debajo sale «Al instalarse, AudioVOD se cerrará: vuelve a
  > abrirla desde el inicio de la tele».
- [-] Móvil · La interfaz de móvil busca versión nueva cada día, no cada siete (cuando puedas)
  > Sustituida por la 10: el actualizador de Xtra ya no se usa; el móvil mira cada 6 horas con `ActualizacionSola`.
- [x] Interno · El móvil busca versión sola con el actualizador de Xtra y a mano con el de la tele: dejar solo el de la tele
  > Hecho cuando al abrir la app del móvil busca como la tele (comparando el número de versión) y el de Xtra ya no se
  > usa. Hecho con `ActualizacionSola`, la misma en la tele y el móvil. Visto en la revisión del lote «Todos los ajustes» 2.
- [~] Tele · Buscar versión nueva funciona aunque GitHub no deje mirar (tele, móvil y extensión)
  > Visto el 2026-12-09 en el móvil con la 0.3.5: «no se pudo mirar», porque el cupo de GitHub sin sesión (60 consultas
  > por hora por conexión) se gastó vigilando la publicación desde este PC, y es la misma conexión de casa para todos los
  > aparatos. Hecho cuando, si la consulta de GitHub falla (403, 429 o sin respuesta), `Actualizador.kt` y la extensión
  > miran la versión por un camino sin cupo (`github.com/Mvrex/Reswitch/releases/latest`, que lleva a `/tag/vX.Y.Z`), y
  > si aun así falla el aviso dice por qué («GitHub no deja mirar ahora, prueba en un rato»); con su prueba.
  > Probado con un GitHub de mentira con el cupo gastado: la tele y el móvil virtuales encontraron y descargaron la
  > versión nueva, y `actualizar.ps1` la bajó a una carpeta de pruebas. Para ti: con el cupo gastado, «Buscar versión
  > nueva ahora» (Ajustes) encuentra la versión o dice el motivo, y la ventana de la extensión igual (cuando puedas).
- [~] Tele · El Chromecast no se actualiza solo
  > Visto el 2026-12-09: seguía en la 0.3.2 aunque se publicaron la 0.3.3, la 0.3.4, la 0.3.5 y la 0.4.0; el ayudante le
  > instaló la 0.4.0 a mano (`adb install -r`). Antes de arreglar, averiguar con datos por qué: si solo mira al abrir
  > Ajustes, si la app no llega a abrirse, si es el cupo de GitHub (tarea anterior) o el permiso de instalar. Hecho
  > cuando una versión nueva llega sola al Chromecast.
  > Causa, con datos del Chromecast (solo lectura): la app se abrió con la 0.3.2 cuando ya estaba la 0.3.5 y no pasó
  > nada, porque la tele solo avisaba «Versión X en Ajustes» y había que entrar y pulsar «Actualizar»; además miraba
  > una sola vez por arranque (el Chromecast deja la app abierta horas), callaba si GitHub fallaba y a la app le
  > faltaba `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, así que Android preguntaba. El permiso de instalar sí lo tenía.
  > Ahora mira cada 6 horas, la descarga y la instala sola al salir de la app (en la tele virtual, de la 0.4.0 a una
  > 0.4.1 de prueba, sin preguntar nada; con un directo abierto esperó, y al cerrarlo y salir se instaló). El Chromecast
  > ya tiene la 0.4.1, la primera con esto (puesta por adb el 2026-12-09). Falta ver que la versión siguiente llega
  > sola: al salir de Reswitch la cabecera dice «X se instala al salir» y se instala sin tocar nada (cuando puedas).
- [~] Chrome · El instalador de la extensión da por hecho que está en Chrome si existe su carpeta
  > Visto el 2026-12-09: dijo «Ya la tenías en Chrome» porque existía `%LOCALAPPDATA%\AudioVOD\extension`, pero en tu
  > Chrome no estaba cargada (no salía en `chrome://extensions`) y tuviste que hacer «Cargar descomprimida» a mano.
  > Hecho cuando el instalador no lo da por hecho por la carpeta: enseña siempre los pasos de «Cargar descomprimida» y
  > cómo comprobar en `chrome://extensions` que sale Reswitch.
  > Para ti: al abrir `instalar-extension.cmd` con la carpeta ya puesta, dice que mires si sale la tarjeta de Reswitch y,
  > si no, los pasos de «Cargar descomprimida» (cuando puedas).
- [~] Tele y móvil · Una instalación que falla no deja el actualizador bloqueado (R12, grave)
  > Hecho cuando, tras una instalación fallida o cancelada, «Actualizar» de Ajustes vuelve a funcionar, la cabecera no
  > dice «se instala al salir» y se reintenta sola en 1 h; la regla de qué hacer con cada respuesta de Android, con su
  > prueba.
  > La regla, en `ActualizacionSola.trasInstalar` (`RespuestaInstaladorTest`); un fallo de la que se instala sola tira
  > la descarga y vuelve a mirar a la hora. Para ti, con la versión nueva (cuando puedas): si Android pregunta
  > «¿Actualizar esta app?» y cancelas, «Actualizar» de Ajustes vuelve a descargarla e instalarla.
- [x] Interno · La descarga de una versión nueva no vuelve a empezar ni gasta el cupo de GitHub cada vez que vuelves (R15)
  > Hecho cuando salir y volver a la app no hace otra consulta a GitHub si se miró hace menos de 6 h y la descarga sigue
  > aunque se salga.
  > Lo mirado cuenta en cuanto GitHub contesta y la versión se recuerda con su enlace; la descarga va aparte y no se
  > corta al salir (`ActualizacionSola.tocaDescargar`, con su prueba en `BuscarVersionTest`). No probado de punta a punta
  > en un aparato: se verá con la próxima versión publicada.
- [x] Interno · Fuera la rama de instalar de Xtra en `MainActivity`, que otra app puede usar (R16)
  > Hecho cuando `MainActivity` no atiende `INSTALL_UPDATE` y la actualización sigue funcionando con `ReceptorInstalacion`.
  > Quitada; lo que la usaba era el actualizador de Xtra, que ya no se llama.

## Conectar fácil

> Que poner el servidor en un aparato o en Chrome no obligue a recordar una dirección de 32 letras y números. Lo pidió
> el usuario el 2026-12-06. Resuelto de otra forma en la 0.4.0 (decidido por ti el 2026-12-08, `docs/PLAN.md`): la
> dirección va dentro de la app y la extensión, y cada aparato entra con su cuenta de Twitch. Se cierra con el objetivo.

- [-] Servidor · Una clave fácil de recordar (cuatro palabras) en lugar de la de 32 letras y números
  > Sustituida en la 0.4.0: ya no hay clave; cada aparato entra con su cuenta de Twitch (la puerta del servidor).
  > Hecho cuando el servidor acepta la clave nueva, la vieja sigue valiendo hasta que todos los aparatos (también los
  > de tu hermano) tienen la nueva, y muchos intentos fallidos seguidos se bloquean. Se toca el servidor: con tu sí y
  > nunca durante un directo.
- [-] Tele · Basta escribir «nombre/palabras», sin `https://` ni `.duckdns.org`
  > Sustituida en la 0.4.0: no se escribe nada; la dirección va dentro de la app y la extensión, y DuckDNS ya no existe.
  > Hecho cuando en Ajustes de la app (tele y móvil) y en la extensión escribir solo eso conecta. Hoy la app ya acepta
  > la dirección sin `https://`; la extensión no.
- [-] Tele · Pasar el servidor de un aparato a otro sin escribirlo
  > Sustituida en la 0.4.0: cada aparato ya trae la dirección y entra con la sesión de Twitch que tiene.
  > Hecho cuando un aparato que ya lo tiene puesto enseña un código QR, y al leerlo con la cámara del móvil la app del
  > móvil queda conectada.

## Seguir donde lo dejé

> Que el punto donde te quedas en un VOD sea el mismo en todas partes, también en la web de Twitch. Hoy la app guarda la
> posición solo en cada aparato (como Xtra) y Twitch guarda la suya en tu cuenta. Lo pidió el usuario el 2026-12-06.
> Va en el lote «Extensión y seguir por donde ibas», antes de las propuestas de la tele (decidido por ti el
> 2026-12-08, `docs/PLAN.md`). Cada hermano, con lo suyo: según su cuenta de Twitch. Se prueba con tu cuenta en la
> tele virtual: inicias sesión tú con el código (decidido por ti el 2026-12-08: «la mía mismo»).

- [x] Interno · Comprobar si Twitch deja leer y guardar desde la app el punto donde te quedaste en un VOD
  > Hecho cuando se sabe, con datos, qué guarda la web de Twitch y cómo, qué trae ya Xtra y qué pasa con la sesión de la
  > tele, y si la app puede leerlo y guardarlo con la sesión de cada cuenta. Comprobado el 2026-12-08 con tu cuenta en
  > la tele virtual: con la sesión de la app se lee y se guarda el punto de cada VOD (`viewingHistory` y
  > `updateUserViewedVideo`, del GQL interno de Twitch). La lista de lo visto de tu cuenta (`viewedVideos`) llega vacía,
  > por las dos formas de pedirla. Nada en el servidor.
- [~] Tele · El punto donde te quedas en un VOD es el mismo en Chrome, la tele y el móvil (cuando puedas, el móvil)
  > Hecho cuando un VOD dejado en un punto en la web aparece en ese punto en «Continuar» de la tele y del móvil, y al
  > revés, con su prueba automática (`PosicionTwitchTest`). Comprobado con tu cuenta el 2026-12-08: el VOD que dejaste
  > en la web en 3:15:00 salió primero en «Seguir viendo» de la tele virtual en 3:15:02 y «Continuar» empezó ahí;
  > dejado en la tele en 3:20:12, tu Chrome empezó ahí («perfecto, funciona lo del vod»). «Seguir viendo» pregunta a
  > Twitch por los últimos VOD de tus canales seguidos y los vistos en la tele (la lista de Twitch de lo visto llega
  > vacía): un VOD de un canal que no sigues, visto solo en la web, no sale en la fila, pero al abrirlo empieza en su
  > punto. Falta, para ti, el móvil: en un VOD que dejaste a medias en Chrome o en la tele, la app del móvil empieza ahí.

## En el Chromecast

> Probado en la tele virtual, no en el Chromecast (la tele de verdad; la TCL queda fuera).

- [~] Tele · El chat de los VOD, sincronizado con el vídeo (cuando puedas)
  > Para ti: en un VOD con chat, los mensajes salen a la vez que en el vídeo, también tras saltar.
- [~] Tele · Las miniaturas al moverse por la barra (cuando puedas)
  > Para ti: al mover la barra del reproductor sale la imagen de ese momento.
- [~] Tele · Al volver del reproductor, el foco vuelve a la tarjeta de la que saliste (cuando puedas)
- [~] Tele · Mantener pulsado izquierda o derecha salta cada vez más rápido (cuando puedas)
- [~] Tele · La fila «Con audio completo» no se desplaza al llegar grabaciones nuevas
  > Hecho cuando, al llegar una grabación nueva con la app abierta, la fila sigue donde estaba y con el foco en su sitio.
  > Antes, con la app abierta, las grabaciones nuevas no llegaban hasta volver a abrirla. Ahora el Inicio vuelve a
  > pedirlas al volver de un vídeo o de otra app, si hace más de 2 minutos. Probado en la tele virtual con el servidor de
  > pruebas: la nueva entra delante y el foco sigue en su tarjeta. Para ti, en el Chromecast: con Reswitch abierto
  > mientras se graba un directo nuevo, al volver de un vídeo sale su tarjeta y el foco no salta (cuando puedas).

## Audio

> Que el audio recuperado suene en todos los sitios y no falle con grabaciones raras.

- [x] Chrome · Al minimizar Chrome, el audio recuperado se corta y vuelve
  > Reproducido en un Chrome aparte: a los 15 s de minimizar, Chrome daba por muda la salida de sonido de la extensión
  > (el vídeo a volumen 0), la pasaba a un reloj de ahorro que iba al 65 % y frenaba el vídeo; el audio se recolocaba
  > cada 2 s. Ahora la salida lleva una señal mínima inaudible: 35 s minimizado sin un corte, con la grabación de
  > prueba. Para ti, con la versión nueva en tu Chrome: con un VOD con audio recuperado, minimizar Chrome un minuto o
  > más y volver: el audio no se corta en ningún momento ni suena doble o con eco (el arreglo anterior contra el eco
  > se ha quitado porque no era la causa).
- [x] Móvil · El audio del servidor en un móvil de verdad
  > Comprobado por ti en un móvil de verdad: en un VOD silenciado, en la interfaz de móvil, se oye la música.
- [~] Móvil · Una grabación con huecos: en el hueco suena Twitch y después vuelve la grabación (cuando puedas)
  > Comprobado con una grabación de prueba con un hueco del segundo 100 al 140 en la tele y el móvil virtuales y en
  > Chrome, y vigilado por las pruebas del check. Para ti, cuando una grabación de verdad tenga un hueco (el servidor
  > se cortó a mitad de directo): en el móvil, la tele y Chrome, en ese tramo la señal pasa a «Audio de Twitch» (en
  > Chrome, «Tramo sin grabación») y al acabar vuelve «Audio completo»; en la tele y el móvil, con un salto corto.
- [~] Tele · Si el servidor se cae a mitad de vídeo, el vídeo sigue con el audio de Twitch y lo avisa (cuando puedas)
  > Probado en la tele y el móvil virtuales cortando un servidor de pruebas. Para ti: si un día el servidor no
  > responde a mitad de un VOD, el vídeo sigue, sale «Sin conexión con tu servidor: suena el audio de Twitch» y la señal
  > pasa a «Audio de Twitch». En la tele hay un salto corto al cambiar.
- [x] Móvil · En el reproductor, una señal dice si suena el audio de tu servidor o el de Twitch, como en la tele
  > Para ti: en la interfaz de móvil, arriba en el reproductor, un VOD con grabación dice «Audio completo» y uno sin
  > grabación dice «Audio de Twitch».
- [x] Móvil · En las listas de vídeos, los VOD con grabación llevan la etiqueta «Audio completo»
  > Para ti: en los vídeos de un canal grabado, los VOD con grabación llevan la etiqueta azul arriba a la derecha y los
  > demás no.
- [x] Móvil · En Ajustes se ve el estado del servidor («Conectado · N grabaciones», «Sin conexión», «Sin configurar»), como en la tele
  > Para ti: en Ajustes de la interfaz de móvil, la primera fila «Audio de mi servidor» dice «Conectado · N
  > grabaciones». En «Dirección del servidor» puedes cambiarla o quitarla; si la nueva no responde, no se guarda.
- [x] Móvil · En la interfaz de móvil sale la calidad 1440p (2K), como en la tele
  > En los directos, el móvil pedía la lista a servidores contra anuncios, sin tu sesión, y Twitch así no da el 1440p.
  > Ahora pide directos y VOD como la tele (en los directos salen anuncios, decidido por ti, `docs/PLAN.md`). Para ti,
  > con la versión nueva: en un directo y en un VOD de un canal que emita en 1440p, el engranaje del reproductor ofrece «1440p60» y, al
  > elegirlo, se ve.
- [x] Interno · En la tele y el móvil, la grabación suena unos 30 ms por detrás del audio de Twitch en un VOD de ahora
  > No había desfase: fallaba la forma de medir. En los VOD en fMP4, el audio de cada trozo de Twitch empieza entre 16
  > y 32 ms después de lo que dice la lista y el reproductor toma la base de cada carga de su primera muestra; comparar
  > el mismo sonido en dos cargas daba ese cambio de base. Ahora `Depuracion.kt` anota también el vídeo y
  > `tools/medir-sincronia.js` mide contra él: −0,07 y −0,26 ms en la tele virtual y −0,11 ms en el móvil virtual (la
  > forma vieja daba 15,9 y 26,6), con la grabación de prueba: hecha con el propio grabador a partir de un VOD de
  > verdad, con las mismas tramas y marcas que una del servidor.
- [-] Tele, móvil o Chrome · A veces la boca y la voz no van del todo a la par (lip sync)
  > Dijiste el 2026-12-07 que va bien, y la medida da menos de 1 ms entre la grabación y el vídeo en la tele y el
  > móvil.
- [~] Móvil · Tras cerrar la app a la fuerza, el reproductor restaurado se queda en «Error del reproductor. Reintentando» (cuando puedas)
  > Pasaba con el servidor encendido y apagado: Xtra guarda la lista que estaba cargada y sus calidades y, al volver a
  > abrir la app, las reutiliza; eran las nuestras, que solo viven en memoria y se pierden al cerrar. Desde el
  > reproductor único (lotes 2a y 3) ya no se reutiliza nada de Xtra: nuestro reproductor guarda solo qué vídeo y por
  > dónde iba y, al volver, el motor lo prepara como al abrirlo. Comprobado en el móvil virtual el 2026-12-11 con la
  > grabación de prueba: vuelve por donde iba y, al pasar al tramo grabado, suena la grabación; sin servidor, el motor
  > sigue con el de Twitch y lo avisa. La interfaz de la tele no restaura el reproductor, así que no le pasa. Para ti: con un VOD con
  > audio completo sonando en el móvil, cerrar la app a la fuerza (Ajustes de Android → Apps → Reswitch → Forzar
  > detención) y volver a abrirla: el vídeo sigue donde estaba con el audio completo; y si ese día el servidor no
  > responde, sigue con el audio de Twitch y sale «Sin conexión con tu servidor: suena el audio de Twitch».
- [~] Móvil · Si el servidor se cae a mitad de vídeo y luego eliges «Solo audio» (o el audio sigue en segundo plano), el reproductor se queda en «Error del reproductor»
  > Lo vio la revisión del lote «Audio 11», sin reproducirlo aún: tras la caída, el «Solo audio» de las calidades sigue
  > apuntando a la grabación. Hecho cuando, en ese caso, el «Solo audio» suena con el audio de Twitch.
  > Causa, en el código: las calidades de Xtra salían de nuestra lista, así que su «Solo audio» era la pista de la
  > grabación, y tras la caída seguía siéndolo. Desde el reproductor único (lote 3) ya no puede pasar: «Solo audio» quita
  > la imagen de lo que esté sonando, y la caída la decide el motor (`EleccionAudio`, con su prueba), que sigue con el
  > de Twitch hasta el final. Para ti, en el móvil: con un VOD con «Audio
  > completo», si un día el servidor no responde a mitad de vídeo, sale el aviso y, al elegir «Solo audio» en el
  > engranaje, se sigue oyendo (con el audio de Twitch) (cuando puedas).
- [~] Tele y móvil · Con «Apagar a una hora», el vídeo no vuelve a sonar solo (R5, grave) (cuando puedas)
  > Hecho cuando, en el móvil virtual con la pantalla apagada, al acabar un temporizador de 1 minuto el vídeo se queda
  > en pausa donde iba (no en el 0:00) y no vuelve a sonar.
  > Ahora el temporizador del servicio pausa con el motor (`pausaDelMotor`) y el motor no cambia de audio con el
  > reproductor vacío (`ReglasMotor.puedeCambiarAudio`, con su prueba). Visto en el móvil virtual (el diálogo empieza
  > en 5 minutos): con la pantalla apagada, a los 5 min queda en pausa en el 11:15 y 40 s después sigue igual. Para ti,
  > en el móvil: pon «Apagar a una hora» y apaga la pantalla; al acabar se para y no vuelve a sonar. Al volver a la
  > app el reproductor se cierra, como antes, y el vídeo sigue en «Seguir viendo» donde se paró.
- [~] Tele y móvil · Una pausa se respeta al recargar y al salir mientras carga (R6, grave) (cuando puedas)
  > Hecho cuando, en pausa, cruzar un hueco de la grabación o cambiar el interruptor del audio no lo pone a sonar, y en
  > el móvil, abrir un VOD y bloquear la pantalla enseguida (con «Seguir sonando» apagado) no lo deja sonando. Con su
  > prueba.
  > El motor guarda si debe sonar (`quiereSonar`) y cada carga lo respeta; antes de sonar pregunta si la app está a la
  > vista (Android puede abrir el reproductor mientras se apaga la pantalla sin avisarle de que sale). Visto en el móvil
  > virtual: en pausa, saltar a un tramo sin grabación y volver a uno grabado deja la pausa; abrir un VOD y bloquear al
  > segundo, 6 de 6 en pausa (antes, 2 de 4 sonando), y con «Seguir sonando» encendido sigue sonando. Para ti, en el
  > móvil y la tele: con un VOD con «Audio completo» en pausa, salta hasta un tramo rojo (sin grabación) y vuelve: no
  > arranca solo; en el móvil, abre un VOD y bloquea enseguida: no suena.
- [~] Tele · Un VOD abierto nada más abrir la app suena con su grabación (R7, grave) (cuando puedas)
  > Hecho cuando la grabación la busca el motor al abrir, igual en la tele y el móvil, y en la tele virtual, abrir la
  > app y pulsar «Continuar» enseguida suena con la grabación. Con su prueba.
  > La busca el motor (`ReglasMotor.grabacion`, con su prueba) en el índice que comparten ya el Inicio de los dos y el
  > reproductor (`AvodMovil`). Visto en la tele virtual con el índice retrasado 3 s: «Continuar» pulsado antes suena
  > con la grabación. Para ti, en el Chromecast: abre Reswitch y pulsa «Continuar» en cuanto salga, con un VOD que
  > tenga grabación: sale «Audio completo» (o la leyenda de recuperados) y en un tramo silenciado se oye la música.
- [~] Tele y móvil · Un corte de red no deja el audio de Twitch hasta el final del vídeo (R8, grave) (cuando puedas)
  > Hecho cuando solo un fallo del servidor lo da por caído y, con otro fallo de red, el vídeo recarga y vuelve a sonar
  > la grabación. Con su prueba de qué errores son del servidor.
  > `EleccionAudio.delServidor` mira de dónde viene el fallo; uno de la red o de Twitch recarga en el mismo punto hasta
  > 4 veces, esperando 2, 4, 8 y 16 s (`ReglasMotor.alFallar` y `esperaReintento`, con su prueba). Visto en el móvil
  > virtual: sin red hasta que falla y con red 5 s después, sigue con la grabación donde iba; y con el servidor de
  > pruebas apagado, pasa a Twitch con su aviso, como antes. Para ti, en el móvil: con un VOD con «Audio completo»,
  > pasa del wifi a los datos a mitad de vídeo: no sale «Sin conexión con tu servidor» y sigue sonando la grabación.
- [~] Tele y móvil · Más del motor: recargar cerca del final, cambiar de vídeo deprisa, Play y Pausa del mando, la
  notificación (R24)
  > Hecho cuando cada caso de R24 en `docs/REVISION.md` está arreglado en el motor, con su prueba donde se pueda.
  > Ya hechos con Audio 13 a 16, por tocar las mismas líneas: recargar en los últimos 15 s sigue donde iba
  > (`ReglasMotor.salto`, con su prueba), el motor que se va no suelta el reproductor del vídeo abierto después, Play y
  > Pausa desde fuera cuentan como lo pedido, los saltos de la notificación no hacen nada en un directo y, si Xtra
  > recoge el reproductor, la carga en marcha se para. Quedan: la notificación cambia la velocidad y salta sin pasar
  > por el motor (revisión del motor, 1.8) y las cargas de Xtra que siguen al pasar el servicio al motor (1.7). Y, de
  > la revisión del lote: mientras el motor busca la grabación (hasta 4 s) la leyenda y la notificación dicen «sin
  > grabación»; con el servidor colgado se esperan 4 s en cada VOD, porque `AvodMovil` no apunta el fallo si se acaba
  > el tiempo; y `AvodMovil` lo usan ya la tele y el motor, pero su nombre dice «Móvil».
  > Hecho en el lote 6b (`docs/REVISION.md`, R24): la barra y la velocidad de la notificación van por el motor, lo de
  > Xtra en marcha se para, la grabación se busca a la vez que la lista de Twitch (los tramos no se cuentan antes), un
  > servidor caído o colgado no hace esperar 4 s en cada VOD, y `AvodMovil` es `IndiceServidor`. En la tele y el móvil
  > virtuales los VOD abren igual. Para ti, en el móvil (cuando puedas): con un VOD sonando, mueve la barra de la
  > notificación (y, si tu móvil lo deja, cambia allí la velocidad): el vídeo salta adonde la dejas y el chat sigue al
  > vídeo; y abre un VOD con grabación: suena el audio de tu servidor igual de rápido o más.
- [x] Chrome · La extensión no vuelve a entrar en cada petición si el servidor rechaza su permiso (R18)
  > Hecho cuando sigue la regla de la app (un permiso de menos de un minuto rechazado cuenta como fallo) y su prueba
  > hace cinco peticiones seguidas con 401 y ve una sola entrada.
- [~] Chrome · Cambiar de VOD sin recargar, la velocidad y los detalles de la extensión (R26 y R31)
  > Hecho cuando el VOD nuevo no oye nada del anterior, a 1,5× la grabación no suena aguda y cada detalle de R31 está
  > arreglado; lo de `actualizar.ps1`, comprobado en Chrome for Testing.
  > Las pruebas lo ven en el navegador simulado y en un Chrome aparte (la ventana de la extensión lee del disco la
  > versión nueva antes de reiniciar: por eso el actualizador ya solo la pone con Chrome cerrado). Para ti, en Chrome,
  > cuando haya una versión publicada con esto (cuando puedas): en un VOD con grabación, en un tramo silenciado, abre
  > otro VOD desde la columna de la derecha: desde el primer segundo suena el audio del VOD nuevo, nunca el del
  > anterior; pon el vídeo a 1,5× (si Twitch lo ofrece): las voces de la grabación suenan normales, no agudas; y,
  > con Chrome abierto, la ventana de Reswitch dice «Versión X lista» y, tras dejar Chrome cerrado unos 10 minutos (o
  > al encender el PC) y abrirlo, ya es la nueva.
  > Queda sin confirmar: si el trabajador de fondo de Chrome lee el `fondo.js` nuevo antes de reiniciar (en la prueba
  > no se consiguió pararlo). Y dos casos raros sin arreglar: con Chrome siempre en segundo plano («seguir ejecutando
  > aplicaciones») la versión nueva solo llega al encender el PC; y si se cierra la sesión de Twitch justo mientras la
  > extensión entra, esa entrada vuelve a guardar el permiso.
- [ ] Tele, Móvil y Chrome · Suena también la segunda parte de una emisión cuyo audio cambió de formato a mitad (R10)
  > Desde el grabador 2.2.0, lo que llega con otro formato se guarda en otra grabación de la misma emisión (carpeta
  > `…-2`, con `sigue_a`), que no sale en `indice.json`: la app y la extensión ven solo la primera. Hecho cuando, con una grabación de
  > prueba en dos partes, la segunda suena en su sitio en el móvil, la tele y Chrome. Solo si pasa: no se sabe si
  > Twitch lo da así alguna vez.
- [ ] Chrome · Al salir de un VOD con el reproductor pequeño de Twitch, ¿sigue la grabación?
  > Lo vio la revisión de la extensión: al ir a otra página, Twitch deja el VOD sonando en la esquina y vuelve el audio
  > silenciado de Twitch, porque la extensión solo actúa en `/videos/…`. Por decidir si se sigue con la grabación
  > ahí. Y una pestaña abierta no ve los huecos que el grabador rellena después hasta recargarla (aceptable).
- [ ] Móvil y tele · El VOD de un directo que sigue en marcha se abre por el final
  > Visto en el lote 6b en el móvil virtual: abierto desde la lista de vídeos del canal sin haberlo visto antes,
  > empieza en el borde de lo emitido, no en el principio como en twitch.tv. Hecho cuando se abre desde el principio
  > (o por donde ibas) también mientras el directo sigue.

## Nombre e icono

> Un nombre propio sin la marca de Twitch (Reswitch) y un logo con más detalle (`docs/PLAN.md`). El paquete
> y la firma cambian en «Mudanza» (objetivo «Móvil nuevo»).

- [~] Tele · Tres versiones detalladas del logo en Design, vistas a tamaño real
  > Elegida la C (el interruptor con la onda) y después cambiada por la A, «Hueco cosido» (Móvil nuevo 9). Para ti: el
  > icono, visto ya en tus aparatos con la tarea 2.
- [~] Tele · El nombre y el icono nuevos en la app (tele y móvil), la extensión y los documentos
  > Probado en la tele y el móvil virtuales y en un Chrome aparte, también la actualización desde la 0.2.3. Para ti,
  > al publicar la versión: en la tele, el cartel «Reswitch» en el menú de apps y la cabecera de la app; en el móvil,
  > el icono y el nombre bajo él y el icono pequeño de las notificaciones; en Chrome, tras recargar la tarjeta, el
  > nombre y el icono en la barra.

## Móvil nuevo

> El móvil con carrocería propia en Compose, al estilo Material 3 Expressive, y la tele con el mismo aspecto oscuro
> (`docs/PLAN.md`). El reproductor sigue siendo el de Xtra con lo nuestro dentro.

- [x] Interno · La base escrita: la skill, la guía de diseño y las reglas nuevas en `CLAUDE.md`
  > Hecho cuando la skill m3-expressive (solo su `SKILL.md`, con su licencia MIT) está en `.claude/skills/` y se carga
  > en una sesión, la guía de diseño (`docs/DISENO.md`) parte de ella, `CLAUDE.md` dice que del motor de Xtra se usa
  > todo y sus pantallas se van sustituyendo, y que las propuestas van primero en Design y luego con capturas.
- [x] Móvil · Propuestas del aspecto en Design (Ajustes del móvil e Inicio de la tele)
  > Hecho cuando eliges una y sus valores exactos (colores, redondeo, letra) están en la guía. Elegida la propuesta A
  > en pastel, con el icono de la app como marca de audio completo; los valores, en `docs/DISENO.md`.
- [~] Móvil · Ajustes del móvil, nuestra, en Expressive, con el interruptor del servidor
  > Probado en el móvil virtual con un servidor de prueba: «Conectado · 1 grabación», apagado dice «Apagado · suena el
  > audio de Twitch» y la dirección sigue guardada. Los menús de Xtra abren estos. Para ti, en el móvil, ⋮ → Ajustes: los bloques como en la propuesta; al apagar «Audio de mi servidor», los VOD
  > suenan con Twitch, y al encenderlo vuelve el audio completo sin escribir nada. La calidad al empezar, seguir sonando
  > con la pantalla apagada y actualizar sola hacen lo mismo que antes en los ajustes de Xtra. No está hecha hasta
  > Móvil nuevo 10: todos los ajustes de Xtra rehechos aquí (decidido por ti, `docs/PLAN.md`).
- [~] Tele · La tele con los mismos colores y formas
  > Con la misma estética que el móvil, no solo los colores: la misma letra, las mismas formas, piezas y colores,
  > adaptados al mando y a la pantalla grande (foco bien visible, tamaños de tele). Tus palabras (2026-12-08): «la
  > tele la quiero con la misma estetica que la app no solo que cambien los colores». Se propone primero en Design.
  > Ajustes de la tele (decidido por ti, `docs/PLAN.md`): una sola lista con todos los ajustes, los de la tele y los
  > del móvil, del mismo catálogo; sin «Todos los ajustes» ni dos columnas; se esconden los que en la tele no sirven.
  > Los del reproductor que sirven en la tele se conectan a su reproductor para que funcionen de verdad. El orden
  > (decidido por ti el 2026-12-08, `docs/PLAN.md`): primero las propuestas de las pantallas que faltan (tarea de las
  > propuestas de la tele, al final de este objetivo); luego dos lotes de programar: A, Inicio, Ajustes como lista
  > única, el foco al abrir el reproductor y el anillo de foco; B, las demás pantallas. La tele nueva se publica solo
  > con los dos lotes hechos, para que nunca se vea a medias. Conectar los ajustes al reproductor de la tele va aparte
  > (tarea «Los ajustes del reproductor, conectados al reproductor de la tele», al final de este objetivo).
  > Con el icono redondo de Reswitch en las tarjetas (`docs/DISENO.md`), hecho con el dibujo real del icono de la app.
  > Con el anillo de foco de Material en las filas de Ajustes cuando se abren en la tele (hoy solo un velo muy suave;
  > punto 10 de la lista de la skill, decidido por ti el 2026-12-08 para este lote).
  > Qué se programa de Design (página «Tele» del lienzo de aspecto, propuestas aprobadas por ti el 2026-12-09):
  > **lote A**, `TeleCabecera` (las cinco pestañas, que se abren al pasar el foco), `TeleInicio` (y `TeleInicioBajar`),
  > `TeleAjustes`, `TeleAjustesRepro` y `TeleFoco` (con el anillo en las filas), y del reproductor solo el foco al
  > abrir: en Pausa, claro, con anillo y su nombre encima (`TeleReproductor`); **lote B**, `TeleSiguiendo`,
  > `TeleExplorar`, `TeleCategoria`, `TeleBuscar` (caja redonda), `TeleCanal` y el resto de `TeleReproductor` (con
  > `TeleReproDirecto` y `TeleReproOpciones`): tramos en dos colores con la leyenda en la línea del tiempo, el aviso
  > «Sigues donde lo dejaste» de 4 s, avisos, panel de opciones y saltos. Títulos de pantalla a 40 en los dos lotes.
  > Cómo moverse por todo: `TelePrototipo`. Los dos lotes están programados y vistos en la tele virtual (2026-12-09)
  > con cuentas fingidas y una grabación de prueba de un VOD de verdad; sin una cuenta de Twitch de verdad no se han
  > visto la portada con «Continuar» y «Desde el principio», las filas de tus canales, Siguiendo con sesión (sus
  > directos, la rejilla de canales con el punto rojo y «Se graba»), el chat de un VOD ni el 1440p del panel. Qué mirar,
  > con la versión nueva: la cabecera (pestañas en píldora que se abren al pasar), el Inicio (la portada, las tarjetas
  > con el icono redondo, y al bajar, la fila con el foco queda la segunda), el anillo claro en tarjetas y filas;
  > Ajustes: una sola lista como en Design, Reproductor y las demás pantallas dentro, el estado del servidor en la
  > primera fila, y al volver con Atrás el foco en la fila de la que saliste; Siguiendo, Explorar (y una categoría),
  > Buscar (caja redonda; al volver de un canal, el foco en ese canal) y un canal, como en Design. En el reproductor,
  > con un VOD grabado: la barra con lo silenciado en morado (lo recupera tu servidor) y en rojo (sin grabación), con
  > la leyenda a la derecha del tiempo; al abrirlo por donde ibas, «Sigues donde lo dejaste · h:mm:ss» unos 4 s; arriba
  > «Audio completo» (o «Audio de Twitch» en gris en un hueco); el engranaje abre Calidad, Audio y Velocidad, y al bajar
  > a Velocidad el foco cae en la elegida; con los controles ocultos, las flechas saltan 10 s con un destello y la
  > barra fina abajo. En un directo, el chat a la derecha y «En directo» en rojo.
- [-] Móvil · El interruptor de audio (servidor o Twitch) en el menú del reproductor del móvil
  > Dentro del reproductor único (la última tarea de este objetivo).
- [-] Móvil · Los tramos silenciados marcados en la barra del reproductor
  > Dentro del reproductor único (la última tarea de este objetivo).
- [ ] Móvil · Las demás pantallas del móvil, en el orden que digas
  > Las tarjetas, con el icono redondo de Reswitch como en la tele (`docs/DISENO.md`), hecho con el dibujo real.
- [~] Tele · Mudanza: nombre interno propio y firma propia (cuando puedas)
  > Paquete `com.mvrex.reswitch` y firma propia, creada por ti con `tools/crear-firma.ps1`; vive solo en
  > `privado/firma/` y con copia de seguridad: perderla impide actualizar para siempre. Paquete registrado con su
  > huella en tu consola de Google (cuenta gratis de distribución limitada, creada el 2026-12-08). Sin versión puente:
  > la 0.3.0 ya es Reswitch (`Reswitch.apk`) y la cambias tú a mano (`docs/MUDANZA.md`). Probado en la tele y el móvil
  > virtuales: la 0.3.0 arranca con el servidor puesto y se actualiza sola a una 0.3.1 de prueba con su firma, sin
  > perderlo. Registrado en Google, con los secretos de GitHub puestos y «Probar firma» en verde. Falta, por tu
  > parte, en la tele y el móvil (los tuyos y los de tu hermano): Reswitch con su
  > servidor y la sesión de Twitch, AudioVOD desinstalada y, con la versión siguiente, que Reswitch se actualiza sola.
  > Autorizar tus aparatos en la consola, sin prisa (obligatorio en España desde 2027). En el Chromecast, Reswitch
  > 0.3.1 ya está instalada (2026-12-08), con el permiso de actualizarse y el servidor puesto: falta entrar en Twitch,
  > probarla y desinstalar AudioVOD.
- [~] Tele · El icono A (Hueco cosido) en la app (tele y móvil), el cartel de la tele, la extensión y los documentos
  > Visto en el móvil virtual (icono) y en la tele virtual (cartel y cabecera), con la 0.3.0 publicada instalada y la
  > nueva puesta encima sin desinstalar. La extensión, solo en la hoja de iconos a tamaño real (no cargada en un Chrome
  > aparte). Para ti, al publicar: el icono del móvil, el pequeño de las notificaciones, el cartel y la cabecera de la
  > tele, y en Chrome, tras recargar la extensión, el icono de la barra.
- [~] Móvil · Todos los ajustes de Xtra, rehechos en nuestros Ajustes, y fuera «Todos los ajustes»
  > Decidido por ti (`docs/PLAN.md`): ninguno se queda con el aspecto viejo. Hecho cuando cada ajuste de Xtra que se
  > usa está en nuestros Ajustes, con el mismo aspecto, y no queda ningún camino a los de Xtra. Va en dos lotes: el 1,
  > la pantalla principal nueva, Reproductor (con Carga del vídeo), Botones del reproductor, Descargas y la prueba de
  > las claves; el 2, Chat, Listas y pantallas, la copia de seguridad, el buscador y fuera «Todos los ajustes». Probado
  > en el móvil virtual (copia guardada y recuperada, pestañas que la app aplica, lupa) y en la tele virtual. Para ti,
  > en el móvil, ⋮ → Ajustes: Reproductor (con Carga del vídeo), Botones del reproductor, Chat, Listas y pantallas y
  > Descargas, con lo que tenías puesto igual; en Listas y pantallas → Pestañas de abajo, cambia el orden y guarda: la
  > barra de abajo cambia; la lupa de arriba encuentra cualquier ajuste («pausa», «emotes»); Guardar una copia y
  > Recuperar una copia; ya no hay «Otros ajustes». En Chat, el bloque «Traducir» (solo sale en un móvil de verdad).
  > En la tele son los mismos, en la pestaña Ajustes (lote A de la tele).
- [~] Móvil · «Calidad al empezar» dice «La última que usaste» en lugar de «Valor guardado»
  > Para ti: en Ajustes, «Calidad al empezar» y «Calidad con datos móviles».
- [ ] Móvil · Recuperar una copia con solo el archivo de ajustes no se ve hasta cerrar la app (viene de Xtra)
  > Hecho cuando, al elegir solo el de ajustes, Reswitch se vuelve a abrir con ellos, y una copia elegida desde
  > «Descargas» (direcciones sin «.xml») se reconoce bien. Con los dos archivos ya va. Visto en la revisión del lote
  > «Todos los ajustes» 2.
- [~] Móvil · Tema claro además del oscuro, con el ajuste «Automático» (sigue al sistema), «Claro» y «Oscuro»
  > Idea tuya (2026-12-08): «podriamos hacer claro y oscuro». Paleta clara aprobada en Design y puesta en la guía; la
  > tele sigue siempre en oscuro. Probado en el móvil y la tele virtuales. Para ti, en el móvil, ⋮ → Ajustes →
  > Aspecto → Tema: con «Claro» u «Oscuro» cambia al momento toda la app (Ajustes y, al volver, Inicio y las demás
  > pantallas de Xtra); con «Automático» (viene puesto) sigue al modo claro u oscuro del móvil: si tu móvil está en
  > claro, al actualizar la app se verá en claro («Oscuro» la deja como antes). Los demás ajustes siguen igual. En la
  > tele, nada cambia y la fila Tema no sale.
- [~] Tele · Al abrir el reproductor no se ve dónde está el foco hasta pulsar OK (cuando puedas)
  > Lo dijiste el 2026-12-08: «le tengo que dar al ok cuando sale el reproductor para ver el foco». Reproducido en la
  > tele virtual con la versión de ahora: al abrir un directo, ningún botón está marcado; al pulsar OK aparece el foco en
  > «Reproducir». Hecho cuando, al abrir el reproductor, el foco se ve ya en un botón sin pulsar nada. Va en el lote de
  > la tele (Móvil nuevo 4), con el foco del mando. La causa (medida el 2026-12-09): Pausa recibía el foco y lo perdía
  > 2 ms después, al acabar de irse la pantalla anterior, y Android se lo daba al fondo del reproductor. Ahora el fondo
  > se lo devuelve a Pausa mientras se ven los controles. Visto en la tele virtual con un directo. Para ti, con la
  > versión que salga con el lote B: al abrir un vídeo o un directo, Pausa ya está clara, con anillo y «Pausa» encima.
- [~] Móvil · Movimiento en Ajustes: transición al entrar y salir de cada pantalla y atrás predictivo
  > Lo dijiste el 2026-12-08: «cuando pasa a otra pantalla como por ejemplo reproductor no hace ninguna animacion, y
  > no tiene la animacion esa de cuando dejas pulsado volver». Probado en el móvil virtual. Para ti, en el móvil, ⋮ →
  > Ajustes → Reproductor: entra deslizándose; con la flecha vuelve animado; arrastrando despacio desde el borde, la
  > pantalla se encoge y sigue al dedo, y si sueltas antes, vuelve. En la principal de Ajustes, el gesto deja ver la
  > pantalla de la que venías. Va con el tema claro, antes de publicar.
- [x] Interno · Subir a la BOM con material3 1.5.0 y pasar nuestras pantallas del móvil a las piezas Expressive estables
  > Expressive es estable desde material3 1.5.0 (18-11-2026; BOM 2026.11.01 y posteriores); la app está en la BOM
  > 2026.09.00 (material3 1.4.0). Hecho cuando la app compila y pasa el check con la versión nueva, nuestras pantallas
  > del móvil usan las piezas y el movimiento Expressive (`MaterialExpressiveTheme`, `MaterialTheme.motionScheme` en
  > lugar de `Reswitch.movimiento`) y la tele sigue bien. Lo que sigue en pruebas en la 1.5.0, no (`docs/DISENO.md`).
  > Hecho así: material3 1.5.0 fijado sobre la BOM 2026.09.00 (Compose sigue en la 1.12; la BOM 2026.12.00 entera
  > pide compileSdk 37.1 y Xtra usa 37). Compila sin avisos nuevos; la tele y las pantallas de Xtra, vistas en los
  > aparatos virtuales. Lo que se ve de esta subida son las tareas 23 a 28.
- [x] Interno · La skill nueva de Material 3 Expressive (sanikantv) en lugar de la vieja
  > Tus palabras (2026-12-08): «lo que falte se investiga y se pone en la skill». Hecho cuando la skill nueva
  > (`SKILL.md` y `references/`, fijada a un commit y con su licencia MIT y su procedencia) está en `.claude/skills/`, se
  > carga en una sesión y la vieja ya no está. La copiaste tú a `.claude/skills/` (la sesión del constructor no puede
  > escribir ahí).
- [x] Interno · La skill, al día con material3 1.5.0 estable
  > Hecho cuando lo que dice de versiones y de piezas en pruebas cuadra con las notas oficiales de la 1.5.0 y la BOM
  > 2026.12.00, con una sola lista de piezas en pruebas; lo que no se pudo comprobar dice «sin comprobar».
- [x] Interno · La skill, con lo que le falta: atrás predictivo, transiciones, vibración, accesibilidad y movimiento reducido, capas de estado y tele con mando
  > Hecho cuando cada apartado está en `references/`, sacado de la documentación oficial de Android y Material, con su
  > fuente.
- [x] Interno · Contrastar con la skill nueva lo hecho (Ajustes del móvil, temas, movimiento, `TemaReswitch.kt`, la guía y la tele)
  > Hecho cuando hay una lista de lo que la skill hace mejor, con qué cambiaría, si se ve y cuánto trabajo es, para que
  > decidas. Lo que se ve no se toca sin tu sí.
- [x] Interno · `docs/DISENO.md` adaptada a la skill nueva
  > Hecho cuando la tabla «apartado por apartado» y las referencias hablan de la skill nueva y no queda ninguna a la
  > vieja.
- [~] Móvil · La paleta completa: el rojo de error de Twitch y los colores secundario y terciario, en claro y oscuro
  > De la lista de la skill (punto 1). Hoy salen del morado de muestra de Material: se nota en el rojo del error al
  > escribir mal la dirección del servidor o un número. Hecho cuando apruebas la propuesta en Design (lienzo de
  > aspecto) y, en el móvil, ese error sale en el rojo de Twitch en los dos temas. La propuesta está en el lienzo de
  > aspecto, fila «La paleta completa»: el rojo de «En directo» y los grises que ya hay, sin colores nuevos. Aprobada
  > por ti el 2026-12-08 y programada. Para ti, en el móvil, ⋮ → Ajustes → Servidor y aparatos → Dirección del servidor: escribe «x» y
  > pulsa «Guardar»: el error sale en rojo de Twitch (en claro y en oscuro).
- [~] Móvil · Los bloques de Ajustes con la pieza de Material (`SegmentedListItem`)
  > Punto 2. Para ti, en el móvil, ⋮ → Ajustes: los bloques se ven igual que antes; al mantener pulsada una fila de en
  > medio, sus esquinas de dentro se redondean un poco. Con TalkBack, una fila con interruptor se anuncia como
  > interruptor. Hecho cuando los bloques se ven igual que ahora (separación 2, redondeo 20 por fuera y 4 por dentro) y la
  > fila cambia un poco de forma al pulsarla.
- [~] Móvil · Los botones cambian de forma al pulsarlos (flecha de volver, lupa y botones de los diálogos)
  > Punto 3. Hecho cuando, al pulsar, la esquina del botón se redondea distinto y vuelve al soltar. Para ti: mantén
  > pulsado «Guardar» o «Cancelar» de un diálogo de Ajustes: la píldora se cuadra un poco.
- [~] Móvil · Barras de progreso onduladas al descargar una versión y al comprobar el servidor
  > Punto 4. Hecho cuando «Buscar versión nueva» al descargar y «Comprobando…» al poner el servidor enseñan la barra
  > ondulada. Vista la rueda de «Comprobando…» en el móvil virtual; la barra de la descarga, para ti, con la próxima
  > versión (cuando puedas).
- [~] Móvil · El paso entre pantallas de Ajustes con las curvas de Material
  > Punto 5. Hecho cuando entrar y volver van con las curvas y duraciones de Material (algo más rápido al salir y más
  > suave al llegar), sin rebote. Para ti: entra y sal de Ajustes → Reproductor varias veces.
- [~] Móvil · El gesto de atrás como lo pide Android: la pantalla de debajo crece a la vez
  > Punto 6. Hecho cuando, al arrastrar desde el borde, la de arriba se encoge al 90 % y la de debajo pasa de 110 % a
  > 100 %, con el principio del gesto suavizado. Para ti: en Ajustes → Reproductor, arrastra despacio desde el borde.
- [~] Móvil · Vibración de «hecho» al guardar y de «no» si está mal
  > Punto 9. Hecho cuando guardar bien la dirección del servidor o un número da un toque de «hecho», y uno mal, uno de
  > «no». El móvil virtual no vibra: para ti, en Ajustes → Reproductor, escribe una letra en un número y pulsa
  > «Guardar» (vibra «no»); luego un número bueno (vibra «hecho»).
- [x] Interno · Los tres redondeos sueltos (filas de los diálogos de elegir y píldora de las pestañas), al tema
  > Punto 13. Hecho cuando ningún redondeo de Ajustes está escrito fuera de `TemaReswitch.kt`. Con los mismos valores
  > (12 y píldora): nada cambia en pantalla.
- [~] Móvil · Ajustes con la letra del móvil al 200 %
  > Punto 15. Hecho cuando, con la letra del sistema al 200 %, ningún texto de Ajustes se corta ni se monta, con
  > capturas. Probado en el móvil virtual: nada se corta; arreglado el punto de «Conectado», que quedaba en medio de
  > un texto de varias líneas y ahora va en la primera. Para ti, si quieres: Ajustes de Android → Pantalla → Tamaño
  > de la letra al máximo, y mira nuestros Ajustes.
- [x] Interno · Los contrastes del tema claro, medidos y apuntados en la guía
  > Punto 16. Hecho cuando la tabla de colores de `docs/DISENO.md` da el contraste de cada texto del tema claro y todos
  > llegan a 4,5:1 (o lo que no llegue está arreglado). Todos los textos llegan. La bola del interruptor apagado sobre
  > su pista se quedaba en 2,96:1 (pide 3:1): oscurecida un punto en claro, de `#848494` a `#828292` (3,04:1), con tu sí
  > del 2026-12-08.
- [~] Móvil · El título grande de cada pantalla de Ajustes se encoge al bajar y se queda arriba
  > Punto 7 (`LargeFlexibleTopAppBar`). Hecho cuando apruebas la propuesta en Design (en la lámina de cada pantalla y
  > en el prototipo, bajando en una pantalla) y, en el móvil, en todas las pantallas de Ajustes: al bajar, el título
  > grande se hace pequeño y se queda arriba junto a la flecha y la lupa, con la barra en otro tono que el fondo; al
  > volver arriba, se hace grande otra vez. En claro y en oscuro, con capturas o una grabación corta. Propuesta
  > aprobada por ti el 2026-12-08. Probado en el móvil virtual (claro, oscuro, letra al 200 %) y en la tele virtual con
  > el mando. Para ti, en el móvil, ⋮ → Ajustes: baja en la principal y en Reproductor y vuelve arriba.
- [~] Móvil · La lupa de Ajustes con el buscador de Material, a pantalla completa
  > Punto 8 (`SearchBar`). Hecho cuando apruebas la propuesta en Design (la lámina Buscador y el prototipo, abriendo la
  > lupa) y, en el móvil, la lupa abre el buscador a pantalla completa creciendo desde ella, con el teclado puesto;
  > los resultados salen mientras escribes, se cambian ahí mismo y los que abren una pantalla llevan a ella; la
  > flecha, la tecla atrás y el gesto de atrás
  > (que sigue al dedo) lo cierran. En claro y en oscuro, con capturas o una grabación corta. Propuesta aprobada por ti
  > el 2026-12-08. Probado en el móvil y la tele virtuales. Para ti, en el móvil: toca la lupa, escribe «pausa»,
  > cambia un interruptor desde ahí, toca «Reproductor» (lleva a su pantalla) y, otra vez en la lupa, arrastra despacio
  > desde el borde: se encoge con el dedo y, al soltar, se cierra.
- [ ] Interno · Pruebas de accesibilidad automáticas en el check (tamaño de toque, contraste, etiquetas)
  > Punto 14. Hecho cuando el check falla si una fila o botón de Ajustes es menor de 48, un texto no llega al contraste
  > o un botón de icono no tiene descripción.
- [x] Tele · Las propuestas en Design de las pantallas de la tele que faltan
  > Siguiendo, Explorar, Buscar, la página del canal y el reproductor de la tele, cada una como lámina única enganchada
  > a `TelePrototipo.dc.html`, con la estética del móvil adaptada al mando. Va antes de programar la tele (Móvil nuevo
  > 4, decidido por ti el 2026-12-08). Hecho cuando apruebas cada propuesta en Design. Propuesta en el lienzo de
  > aspecto, página «Tele», filas «Las pantallas de la tele que faltaban» y «El reproductor de la tele», con su nota
  > de qué tocar; todas enganchadas a `TelePrototipo`. Aprobadas por ti el 2026-12-09, con los cuatro cambios
  > (`docs/PLAN.md`); qué se programa en cada lote, en la tarea «La tele con los mismos colores y formas».
- [~] Chrome · La extensión, rediseñada entera
  > Idea tuya (2026-12-08): «la extensión la tenemos olvidada, no se puede modernizar al nuevo estilo?»; y, al ver la
  > primera propuesta (solo el aspecto), «quiero un rediseño completo de la extensión» (`docs/PLAN.md`). Un botón de
  > Reswitch en los controles del reproductor de Twitch con su panel, los tramos silenciados en su barra, la marca de
  > audio completo en sus listas y la ventana de Chrome solo para configurar, con bienvenida. Va en el lote «Extensión y
  > seguir por donde ibas», antes de las propuestas de la tele. Se propone antes en Design, en la página «Extensión»
  > del lienzo (láminas únicas y prototipo, con el contenido de verdad). Hecho cuando apruebas la propuesta y, en un
  > Chrome de pruebas aparte (nunca el tuyo), todo se ve como en ella, sobre Twitch en claro y en oscuro y la ventana
  > según Chrome, y nada pierde función (el servidor, el interruptor, el ajuste fino, el aviso, las grabaciones, la
  > versión nueva y el diagnóstico). Propuesta aprobada por ti el 2026-12-08 («me gusta»). Twitch dice sin sesión qué
  > silenció en cada VOD (`muteInfo`). Probado en un Chrome aparte con una grabación de prueba local: la ventana
  > (bienvenida, poner el servidor con su error, normal) en claro y en oscuro; en un VOD, el botón junto al engranaje,
  > su panel, los tramos en la barra y el aviso; en la lista del canal, la marca. Cambio respecto a la propuesta: la
  > marca de las miniaturas va arriba a la derecha, porque a la izquierda Twitch pone la duración. Para ti, con la
  > versión nueva en tu Chrome: la ventana te enseña el servidor y las últimas grabaciones; en un VOD grabado, el botón
  > de Reswitch junto al engranaje abre el panel (interruptor, ajuste fino, avisos); en la barra del vídeo, en morado lo
  > silenciado que recupera tu grabación y en rojo lo que no; en la lista de vídeos de un canal grabado, el icono redondo
  > en las miniaturas con grabación.
- [~] Chrome · Un instalador de la extensión mejor, que la mantiene al día sola (cuando puedas)
  > Tus palabras (2026-12-08): «¿se puede hacer un instalador mejor para la extensión?» y «¿se puede hacer como parte
  > de este lote?» (la tienda de Chrome tarda en revisar cada versión; seguimos sin ella, en modo desarrollador). Un
  > doble clic que baja la última versión a una carpeta fija y guía la primera carga; una tarea de Windows que mantiene
  > esa carpeta al día; y la extensión, al ver una versión nueva en su carpeta, se recarga sola sin reiniciar Chrome.
  > Hecho cuando, en un Windows o un perfil de Chrome de pruebas, instalar es un doble clic y unos pocos pasos guiados,
  > y una versión nueva llega sola sin repetir la instalación. Hecho así: el instalador baja la última versión, la deja
  > en la carpeta fija con `actualizar.ps1` y crea la tarea de Windows «Reswitch\Actualizar la extension» (cada hora,
  > sin ventana, sin ser administrador), que deja ahí cada versión nueva; Chrome la usa al reiniciarse y la ventana lo
  > avisa («Versión X lista: cierra Chrome del todo y vuelve a abrirlo»). Que se recargue sola sin reiniciar Chrome no
  > se puede: probado en Chrome for Testing, `chrome.runtime.reload()` deja la extensión bloqueada. Probado en una
  > carpeta y con una tarea de pruebas (ya borrada): pasa de una versión vieja a la última, quita lo que sobra y el
  > manifiesto va el último; en Chrome for Testing, al reiniciar, carga la versión nueva. Para ti, cuando se publique:
  > abre el `instalar-extension.cmd` nuevo una vez; con la versión siguiente, al cerrar y abrir Chrome, la extensión
  > ya es la nueva sin hacer nada.

- [~] Tele · Reproductor único para la tele y el móvil
  > Decidido por ti el 2026-12-09 («apunta el reproductor único en la lista»). Un motor nuestro, en archivos propios de
  > nuestra carpeta, con la sincronía con el servidor, los huecos, seguir por donde ibas y los tramos. Usa tal cual,
  > sin copiarlas, las piezas de Xtra que funcionan bien: el servicio para seguir sonando con la pantalla apagada y su
  > notificación, la ventana flotante, los anuncios y el temporizador. Dos pantallas nuestras: la de la tele, con el
  > mando, y la del móvil, táctil, con el interruptor de audio y los tramos en la barra. El reproductor de Xtra se queda
  > desviado, sin borrarlo, como los Ajustes, y se quitan los enganches de `AvodMovil`. Hecho cuando la tele y el
  > móvil reproducen con el mismo motor y las dos pantallas aprobadas, sin perder nada de lo de hoy.
  > **La cara del móvil, propuesta en Design (2026-12-09).** Para ti: mira la página «Móvil · Reproductor» del
  > lienzo de aspecto (lámina única `MovilReproductor`, con sus estados de pie, tumbado, en claro, la hoja «Calidad y
  > opciones», el menú ⋮, el temporizador y los gestos; y `MovilVideos` con el reproductor pequeño, `MovilFlotante` y
  > `MovilNotificacion`), enganchada a `Prototipo`, que ahora abre vídeos. La cara de la tele es la ya aprobada
  > (`TeleReproductor`). Qué cambia respecto a Xtra, en la nota naranja de esa página; lo decidido sin ti, pregunta 10.
  > Dime si te vale: hasta entonces no se programa nada.
  > **Cómo se programaría (plan, 3 lotes; antes se calculaban 1 o 2, pero el móvil necesita uno solo para el motor):**
  > - De Xtra, tal cual: `ExoPlayerService` (el reproductor, seguir sonando con la pantalla apagada, la notificación,
  >   los anuncios y el temporizador, `setSleepTimer`), la ventana flotante de `MainActivity`, el chat (`ChatFragment`,
  >   como ya hace la tele con `ChatXtra`) y los diálogos de Descargar, Compartir, Capítulos, Volumen y espectadores.
  > - Al motor (sin pantalla, el mismo en los dos): `EstadoReproductor` deja de crear su propio reproductor y usa el del
  >   servicio de Xtra, en la tele y en el móvil; se queda lo de `AvodMovil` (preparar, huecos, sin servidor y volver
  >   tras cerrarse la app), así que los huecos se deciden en un solo sitio (entonces, en dos: `EstadoReproductor.tic`
  >   y `AvodMovil.vigilar`; hecho en el lote 3). `CaraReproductor` y `AjustesReproductor`, los de hoy, para las dos caras.
  > - Cara de la tele: `PantallaReproductor.kt`, como hoy, sobre el motor. Cara del móvil: un fragmento nuestro en
  >   Compose, en archivos propios, que sustituye a `ExoPlayerFragment` (desvío en `MainActivity`, como los Ajustes;
  >   `PlayerFragment` se queda sin borrar). Lo que Xtra hace dentro de `PlayerFragment` y no sirve sin él (arrastrar
  >   para el reproductor pequeño, los dos toques, los botones de la ventana flotante) se rehace en la cara.
  > - Lote 1, «Motor único» (interno): el servicio de Xtra en la tele y `AvodMovil` dentro del motor, con sus pruebas.
  >   Hecho cuando la tele reproduce igual que hoy (sincronía medida con `Depuracion`, capturas) y el reproductor de
  >   Xtra del móvil va sobre el motor sin cambiar lo que se ve. Si la detección de anuncios del servicio vale en la
  >   tele, entra Móvil nuevo 41.
  >   **Lo que hizo el lote 1 (2026-12-09):** la tele usa el reproductor del servicio de Xtra (`MotorServicio`), que se cierra al salir
  >   del vídeo sin dejar aviso ni servicio; el servicio construye su reproductor con `AjustesReproductor` para la tele y
  >   el móvil; la grabación, los huecos y la caída del servidor se deciden en `AudioServidor` y `EleccionAudio` (con su
  >   prueba), que usan la tele y `AvodMovil`; y dónde empieza un vídeo, en `Repositorio.inicio`. El móvil sigue cargando
  >   con Xtra (su menú de calidades y «solo audio» dependen de eso): usará `EstadoReproductor` entero con su cara nueva
  >   (lote 2). Medido en la tele y el móvil virtuales, antes (0.4.1) y después, sin cambios: desfase −0,1 a −0,4 ms en
  >   los dos (−0,24 ms exacto en el móvil) y saltos que vuelven a sonar en 0,3–0,7 s (tele) y 0,5–1 s (móvil, calidad
  >   original). La detección de anuncios del servicio es de la lógica de Xtra, que la tele no usa: Móvil nuevo 41 sigue
  >   aparte.
  > - Lote 2, «El móvil de pie»: el fragmento con el vídeo, los botones de «Botones del reproductor», los tramos, la
  >   insignia, la hoja «Calidad y opciones», el menú ⋮, el temporizador, el chat debajo, los gestos y el reproductor
  >   pequeño. Hecho cuando el móvil virtual, de pie, se ve y se maneja como `MovilReproductor` (capturas en claro y
  >   oscuro) y suena igual que hoy.
  > - Lote 3, «Tumbado y fuera de la app»: el chat al lado, la ventana flotante, la notificación (con qué audio suena),
  >   volver tras cerrarse la app y quitar los enganches de `AvodMovil` de los archivos de Xtra (`tv/AUDIOVOD.md`).
  >   Hecho cuando el móvil virtual tumbado, en la ventana flotante y con la pantalla apagada hace lo de las láminas, y
  >   nada de lo de hoy falta.
  > **Lo que hizo el lote 2a (2026-12-11, la primera mitad de «El móvil de pie»):** `ReproductorMovil` (el fragmento,
  >   lo de Android) y `CaraMovil` (lo que se ve) sustituyen a `ExoPlayerFragment` para los VOD, los directos y los
  >   clips (`ReproductorEnApp.fragmento`); lo descargado y el reproductor alternativo de Xtra siguen con su pantalla.
  >   El motor es `EstadoReproductor`, el de la tele, con el servicio de Xtra, que en el móvil enseña su notificación
  >   (`avisoDelMotor`). Probado en el móvil virtual, de pie y tumbado, en claro y oscuro, con una grabación de
  >   prueba: suena la grabación (modo pista) y en sus huecos Twitch; directos, clips, ventana flotante, pantalla
  >   apagada y volver a abrirlo tras cerrarse la app. **Para ti (cuando se publique):** abre un VOD con grabación en
  >   el móvil: el vídeo arriba con sus botones; debajo el título, la insignia y la leyenda de los tramos, y el chat;
  >   la tuerca (o «1×», o la insignia) abre «Calidad y opciones»; la flecha de arriba o «atrás» lo hacen pequeño, y
  >   su ✕ o deslizarlo a un lado lo cierran. Lo que falta (lote 2b): el menú ⋮, «Apagar a una hora», los dos toques
  >   para saltar con su destello, arrastrar el vídeo hacia abajo, y los botones opcionales de «Botones del
  >   reproductor» (descargar, seguir, solo audio, subtítulos, capítulos, volumen, igualar el volumen). **La sincronía
  >   no se pudo medir** en el móvil virtual: la grabación de prueba sale de la pista de solo audio del VOD, que Twitch
  >   codifica distinto que el audio del vídeo, y `medir-sincronia.js` no encuentra sonidos iguales. El camino del
  >   audio es el mismo que midió la tele en el lote 1 (−0,1 a −0,4 ms); falta medirlo con el servidor de verdad y tu
  >   cuenta (cuando puedas). El chat del reproductor (tele y móvil) va con el aspecto de la lámina (`AspectoChat`):
  >   Inter, nombres en negrita, márgenes y los resaltes en el morado del tema (las menciones, en su rojo); la caja para escribir en el chat de un
  >   directo es la de Xtra y solo sale con sesión de Twitch: en el móvil virtual no hay sesión de verdad y no se pudo
  >   ver (cuando puedas: con tu cuenta, abre un directo y mira que la caja sale debajo del chat). Los botones de la
  >   notificación y de los auriculares, que entonces saltaban con lo de Xtra, pasan por el motor desde el lote 3.
  > **Lo que hizo el lote 2b (2026-12-11, la segunda mitad de «El móvil de pie»):** el menú ⋮ («Más opciones», con las
  >   filas de Xtra y sus ajustes de «Lo que sale en el menú»), «Apagar a una hora» (el temporizador de Xtra: lo lleva
  >   la app y, sonando fuera, el servicio), los dos toques con su destello, dos toques en el centro tumbado para el
  >   chat, arrastrar hacia abajo, y todos los botones de «Botones del reproductor» (`BotonesMovil`, con su prueba;
  >   `AccionesMovil`; `CaraMovilMas.kt`). Probado en el móvil virtual, de pie y tumbado, en claro y oscuro, con un VOD
  >   con grabación de prueba y un directo: el menú, el temporizador puesto, cambiado y parado, el aviso, Descargar,
  >   Capítulos (salta al capítulo), Volumen, la Lista de espectadores, el destello, arrastrar hasta el reproductor
  >   pequeño, igualar el volumen y solo audio, «Ir al directo», la pausa en los directos y la leyenda con el audio del
  >   servidor apagado. **Para ti (cuando se publique):** en un VOD, el ⋮ de arriba a la derecha abre «Más opciones»;
  >   «Apagar a una hora» pone el tiempo con − y +, y el aviso dice cuándo se para (la luna de «Botones del reproductor»
  >   sale morada mientras corre); dos toques a la derecha o a la izquierda del vídeo saltan con un destello; tumbado,
  >   dos toques en el centro abren el chat; de pie, arrastra el vídeo hacia abajo y se hace pequeño; en Ajustes →
  >   Reproductor → Botones del reproductor, enciende alguno (descargar, seguir, solo audio…) y sale en el reproductor.
  >   Sin probar en el móvil virtual (no tiene sesión de Twitch de verdad): seguir al canal y escribir en el chat
  >   (cuando puedas, con tu cuenta).
  > **Lo que hizo el lote 3 (2026-12-11, «Tumbado y fuera de la app»):** la notificación dice junto al canal qué
  >   audio suena («Audio de tu servidor», «Audio de Twitch» o «En directo»; `CaraReproductor.audioNotificacion`, con su
  >   prueba) y cambia al momento con el interruptor o la caída del servidor; sus botones de 10 s y los de los
  >   auriculares saltan con el motor (`saltoDelMotor`, juntando toques), con las flechas circulares de la lámina; la
  >   ventana flotante, con los iconos de trazo de `MovilFlotante`; las dos hojas, en una sola pieza (`HojaDeAbajo`) con
  >   el alto de la lámina (de pie 660, tumbado 560 × 380) y, tumbado, sin la barra de Android encima. Los enganches de
  >   `AvodMovil` en `ExoPlayerService` y `PlayerFragment` se quitaron: los huecos, la caída y qué suena se deciden solo
  >   en el motor (lo vigila `EleccionAudioTest`); `AvodMovil` se queda con el índice y la etiqueta de las tarjetas.
  >   Probado en el móvil virtual con la grabación de prueba: tumbado con y sin chat (VOD y directo), las dos hojas
  >   tumbadas, la ventana flotante con solo audio y pausa, la notificación en claro y oscuro con «Audio de tu
  >   servidor», «Audio de Twitch» y «En directo», la pantalla apagada sonando, la pantalla de bloqueo, dos toques de
  >   «adelante» de la notificación (llegan al motor) y volver tras cerrar la app a la fuerza. **Para ti (cuando se
  >   publique):** con un VOD con grabación sonando, baja la cortina: debajo del título dice «[canal] · Audio de tu
  >   servidor»; apaga «Audio de tu servidor» en la tuerca y pasa a «Audio de Twitch»; las flechas de la notificación
  >   saltan 10 s; sal de la app con el vídeo grande y sale la ventana flotante con solo audio y pausa. Lo que dibuja
  >   Android no se puede cambiar: el color de la tarjeta (sale del avatar del canal, no el blanco o gris de la lámina),
  >   dónde pone los botones de la ventana flotante y su rueda de ajustes. Un directo enseña también las flechas de
  >   10 s en la notificación (como Xtra; la lámina no las pone).
  > - Lo que se desvía de Xtra: `ExoPlayerFragment` y `PlayerFragment` (la pantalla del reproductor); su servicio,
  >   su ventana flotante y sus diálogos siguen. Con cuidado: R8 (se prueba la versión final), la memoria del servicio
  >   en el Chromecast y el reproductor pequeño, que en Xtra vive dentro de `PlayerFragment`.
- [~] Tele · Los ajustes del reproductor, conectados al reproductor de la tele
  > Decidido por ti el 2026-12-08 (`docs/PLAN.md`, «Los ajustes del reproductor, de verdad en la tele»); antes estaba
  > dentro de «La tele con los mismos colores y formas». Hecho cuando los ajustes del reproductor que salen en los
  > Ajustes de la tele (saltos, velocidades, calidad al empezar…) cambian de verdad lo que hace su reproductor.
  > Conectados, cada uno con su prueba (`AjustesReproductorTest`): Retroceder y Avanzar, Velocidades que se ofrecen,
  > Calidad al empezar (y la última que usaste se recuerda), los tres de «Pausar solo», Recordar dónde te quedaste,
  > Carga del vídeo (también la de los directos) y Quitar el chat; el 1440p y lo demás del chat ya funcionaban (el
  > 1440p ahora se lee en el mismo sitio). Falta ver con un directo de verdad que ir 2 s por detrás no da parones
  > (cuando puedas). Escondidos en la tele los que no se pueden conectar bien (pregunta 9 de «Espera por ti»). Para ti, con la
  > versión nueva, en la tele: en Ajustes → Reproductor pon Retroceder en 5 y abre un VOD: el botón dice «Atrás 5 s» y la
  > flecha izquierda con los controles ocultos salta 5 s; el engranaje enseña todas las velocidades de Ajustes (once, en
  > tres filas); elige 480p en el engranaje, sal y abre otro vídeo: empieza en 480p; con «Recordar dónde te quedaste»
  > apagado, un vídeo empezado vuelve a empezar por el principio; con Chat → «Quitar el chat», no hay chat ni su botón.
- [~] Tele · En la portada del Inicio, «N min recuperados en N tramos» cuenta también lo que no tiene grabación
  > Visto en el lote B (2026-12-09) con una grabación de prueba de los primeros 10 minutos: la portada decía «17 min
  > recuperados en 4 tramos», y el reproductor, bien, «1 recuperado y 3 sin grabación». Hecho cuando la portada cuenta
  > como el reproductor (`CaraReproductor`), con lo que la grabación cubre de verdad.
  > Ahora cuenta solo lo recuperado y dice lo que falta: «5 min recuperados en 1 tramo · 3 sin grabación», o «1 tramo
  > silenciado sin grabación» si la grabación no llega a ninguno (visto así en la tele virtual). Para ti, en el
  > Chromecast: en la portada, la línea de los tramos dice lo mismo que la leyenda del reproductor de ese vídeo.
- [ ] Tele · «Tapar la imagen durante los anuncios», también en la tele
  > Visto en el lote «Los ajustes, conectados al reproductor de la tele» (2026-12-09): el reproductor de la tele no
  > reconoce los anuncios de un directo, así que la fila está escondida allí. Hecho cuando la tele reconoce los
  > anuncios como el móvil (la lista del directo los marca), tapa la imagen mientras duran y la fila vuelve a salir.
  > Necesita un directo con anuncios para probarlo. Mejor dentro del reproductor único.
- [~] Tele · La tele igual que Design: todas las diferencias entre la 0.4.1 y las láminas, arregladas
  > Decidido por ti el 2026-12-09 («sí», a arreglar todas las diferencias): retoques de lo aprobado, sin lámina nueva.
  > Hecho cuando, en la tele virtual, cada pantalla se ve como su lámina de la página «Tele» del lienzo de aspecto
  > (captura junto a lámina): 1. el chat del reproductor en Inter 15, nombres en negrita, márgenes de 24/20 y nuestros
  > avisos en español; 2. iconos de trazo fino de 2 (casa, corazón, Ajustes, bocadillo, tuerca y los demás); 3. atrás y
  > adelante con la flecha circular y el número de Ajustes dentro, también en el destello; 4. «Calidad y opciones» sin
  > el códec y no el doble de alto, con las once velocidades; 5. 14 entre el título de una fila y sus tarjetas, 20 tras
  > la portada, sin la quinta tarjeta cortada si la lámina no la corta, y en Explorar el margen de 64 al mover el foco;
  > 6. «Falta entrar con Twitch» con «Reintentar» como nuestras piezas, la fecha en el subtítulo del VOD, el chat sin
  > franjas negras y con el degradado, el estado de Ajustes en un color, un texto para el mando en vez de «toca para
  > entrar», los textos de Ajustes como la lámina (sin «Dirección del servidor»), Siguiendo y Ajustes a la altura de la
  > lámina y el avatar con foco un 6 % más grande; 7. el panel del directo y el destello, comparados y arreglados igual.
  > Hecho en la tele virtual (2026-12-09), comparado con el código de cada lámina. Además: la app en la tele va en
  > español aunque el aparato no lo esté (los avisos del chat de Xtra), y el chat mide en la escala de la tele (antes
  > salía un tercio más grande). Con el chat abierto, el vídeo sigue entero con franjas arriba y abajo y los degradados
  > de la lámina encima (elegido por ti, `docs/PLAN.md`). Los iconos de Ajustes cambian también en el móvil. Para ti, con la versión nueva, en la
  > tele: la cabecera y Ajustes con iconos de línea fina; en el Inicio, de título a tarjetas poco hueco y ninguna
  > tarjeta cortada a la derecha; en Explorar, al mover el foco por Categorías, ninguna carátula cortada a la izquierda;
  > en un VOD, atrás y adelante con su número dentro, la fecha bajo el título, el engranaje sin «H.264» y con las
  > velocidades en una fila, y el chat con letra más pequeña y nombres en negrita.
- [~] Tele y móvil · «Audio completo» solo si la grabación recupera todos los tramos silenciados
  > Pedido por el ayudante el 2026-12-11 al ver la portada con «Audio completo» junto a «1 tramo silenciado sin
  > grabación» (regla provisional, pregunta 11). Hecho cuando la insignia de la portada del Inicio y la de arriba del
  > reproductor (tele) y la señal del reproductor del móvil dicen «Audio completo» solo si no falta ningún tramo; si
  > falta alguno no sale (si suena Twitch, sigue «Audio de Twitch»). Las tarjetas siguen marcando que hay grabación.
  > Con su prueba; visto en la tele virtual (con y sin un tramo sin grabación). De paso, la portada ya no aplasta los
  > botones cuando lleva insignia, barra de progreso y título en dos líneas, y con menos de 1 minuto dice «menos de 1
  > min recuperado». Para ti, en el Chromecast y el móvil: en un VOD al que le falte grabación de algún tramo
  > silenciado no sale «Audio completo» ni en la portada ni arriba en el reproductor; en uno grabado entero, sí
  > (cuando puedas).
- [~] Tele y móvil · Con el servidor caído al abrir un vídeo, la leyenda no da todos los tramos por recuperados
  > Visto en el lote 2a (2026-12-11): si el servidor no responde al abrir un VOD que tiene grabación, el motor no
  > conoce los huecos de la grabación y pintaba todos los tramos en morado («13 tramos silenciados recuperados»),
  > aunque sonaba Twitch. Arreglado en el mismo lote (pedido por el ayudante): sin el audio del servidor (no responde
  > al abrir o se cae a mitad) ningún tramo cuenta como recuperado, en la tele y el móvil. Probado en el móvil virtual
  > con la puerta de pruebas parada: «Audio de Twitch», los tramos en rojo y «13 tramos silenciados» (desde el lote 2b,
  > sin «sin grabación»: la grabación existe, aunque no suene).
  > Igual con «Audio de tu servidor» apagado; y en un hueco de la grabación (suena Twitch un momento) la insignia ya
  > no pasa a «Audio de Twitch»: insignia y leyenda dicen siempre lo mismo (`CaraReproductor.insignia`, `huecosBarra`).
  > Para ti, cuando pase de verdad: la barra y la leyenda no dicen «recuperados» si el servidor no contesta.
- [ ] Móvil · Un clip abierto desde un enlace sale sin título ni canal
  > Visto en el lote 2a: al abrir `clips.twitch.tv/…`, Xtra pasa el clip sin título ni canal y el reproductor solo
  > puede decir «Clip». Hecho cuando el reproductor pide sus datos a Twitch y enseña título, canal y fecha.
- [ ] Interno · «A resource failed to call close» al abrir un vídeo en el móvil
  > Visto en el lote 2a: unas 28 líneas de aviso de Android al abrir un VOD, sin rastro de quién las causa (no son
  > errores). Hecho cuando se sabe de dónde salen (comparando con la 0.4.2) y, si son nuestras, se cierran.
- [~] Móvil · Propuesta en Design del Inicio del móvil (sustituye a la portada de Xtra)
  > Hecho cuando das el visto bueno a la página «Móvil · Inicio (propuesta)» del lienzo de aspecto: la lámina única
  > `MovilInicio` (de pie, claro y oscuro; con grabaciones, sin conexión con el servidor, sin sesión de Twitch, vacío y
  > textos largos) y el prototipo del móvil, que ya abre en ese Inicio (Play en «Prototipo · el móvil»; el tweak
  > «inicio» elige el estado). Es lo de `TeleInicio` hecho para el dedo, con la barra de abajo Inicio, Siguiendo,
  > Explorar y Guardado, y la lupa y el engranaje arriba. Lo decidido sin ti, pregunta 12. Programado con el visto bueno
  > provisional del ayudante (Móvil nuevo 48): si cambias algo de la pregunta 12, se retoca allí.
- [~] Móvil · El Inicio del móvil, programado como la lámina `MovilInicio` (sustituye a la portada de Xtra)
  > Hecho cuando la app del móvil abre siempre en el Inicio de Reswitch: arriba la marca, «Sin conexión» si falla tu
  > servidor (lleva a «Servidor y aparatos»), la lupa y el engranaje; la portada «Seguir viendo» con el tiempo sobre la
  > miniatura, lo recuperado y «Continuar» / «Desde el principio»; las filas de la tele; Populares al final en lista
  > (6 directos y 2 clips del día) con «Ver más directos populares», que abre la lista entera de Xtra con sus filtros;
  > y la barra de abajo Inicio, Siguiendo, Explorar y Guardado, con el reproductor pequeño encima. Visto en el móvil
  > virtual en claro y oscuro con grabaciones, sin servidor, sin sesión, vacío, textos largos, tumbado y con la letra
  > al 200 %. Para ti, en tu móvil: que abre en el Inicio, que «Seguir viendo» es lo último que viste, que las
  > pestañas de abajo llevan a Siguiendo, Explorar y Guardado (aún las de Xtra) y que un vídeo se abre con nuestro
  > reproductor y se hace pequeño encima de la barra (cuando puedas).
- [ ] Móvil · Siguiendo, Explorar, Guardado y el buscador, nuestros (hoy, los de Xtra bajo la barra nueva)
  > Hecho cuando cada una tiene su propuesta aprobada en Design y está programada. La lupa del Inicio abre hoy el
  > buscador de Xtra (pantalla entera con sus pestañas), no el de Material de la pregunta 12a.

## Servidor

- [x] Servidor · Saber cuánto crédito de Google Cloud queda y hasta cuándo llega (cuando puedas)
  > Lo miras tú en tu cuenta de Google Cloud (Claude no entra). Hecho cuando está apuntado en `privado/PRIVADO.md` con
  > la fecha en que se acaba y qué pasa entonces.
- [x] Interno · Analizar el grabador y proponer mejoras, y una forma de conectarse sin copiar el enlace largo
  > Tus palabras (2026-12-08): «es una versión muy primitiva de lo que hicimos y podría estar mejor… el link es muy
  > largo y tengo que estar siempre copiando y poniendo». Hecho cuando tienes una lista de mejoras (qué falla hoy, qué
  > ganas, riesgo y trabajo) y una forma recomendada de conectarse que vale para la tele, el móvil y la extensión sin
  > bajar la seguridad, y eliges qué se hace. Sin tocar el servidor (solo mirar su estado).
- [x] Interno · Comprobar que el código del repositorio es el que corre en el servidor
  > Hecho cuando se sabe, solo mirando, si el grabador del servidor es igual al del repositorio. Comprobado el
  > 2026-12-08 (solo lectura): es el mismo archivo, byte a byte; streamlink 8.6.3.
- [>] Servidor · Las mejoras que elijas, programadas aquí y probadas en local
  > Hecho cuando cada mejora elegida tiene su prueba, pasa el check y funciona en un servidor de pruebas local, nunca en
  > el de verdad. Ponerlo en el servidor es aparte: solo con tu sí, sin directo en marcha y con forma de volver atrás.
  > Si se perdiera una grabación, el respaldo es tu copia de Stream Recorder, que se subiría con tu sí.
- [ ] Servidor · Decidir en enero dónde vive el servidor
  > Hoy, la e2-micro de Google en us-east1, pagada con el crédito de Google Cloud de tu suscripción (el gasto y el
  > crédito, en `privado/PRIVADO.md`). Aguanta unos 6 canales a la vez (por la memoria); el límite real es el disco con
  > 30 días de retención; desde el 2026-12-09 el disco es de 150 GB (145 GB útiles) y ya no limita (caben de sobra las 180 grabaciones
  > que guardará desde 2c). Lo deciden la medición del salto con las flechas y el gasto de diciembre entero, que miras
  > tú a principios de enero y pasas en una captura. La medición (2026-12-09, desde España): ida y vuelta a us-east1,
  > 100 ms; un trozo de audio, 0,73 s con conexión nueva, 0,52 s con la conexión abierta tras una pausa (0,12-0,2 s con
  > `--red`); en Madrid (20-30 ms) el primero bajaría a unos 0,2-0,3 s. Con `--red`, la distancia solo pesa en el
  > primer salto tras abrir un vídeo (unos 0,5 s). Recomendación de Claude: por los saltos no hace falta mudarse; que
  > decida el precio. Opciones: quedarse como está;
  > la e2-micro en Madrid (unos 9–10 € al mes, casi todo con el crédito); o Hetzner (unos 4–5 € al mes de tu bolsillo,
  > 4 GB de memoria, en Europa: 12 canales o el servidor para más cosas; precios por comprobar en su web). Hecho cuando
  > eliges con esos datos.
- [~] Tele, Móvil y Chrome · El audio carga al momento al saltar con las flechas (cuando puedas)
  > Para ti: en el Chromecast, un VOD con «Audio completo», atrás 10 s con la flecha: vuelve a sonar casi al momento, sin
  > la rueda de carga; en el móvil, igual con el botón de 10 s; y en Chrome, al saltar lejos en un VOD, «Audio
  > recuperado» llega en menos de un segundo. En el Chromecast, mirar
  > también que el vídeo en 1440p no va a saltos (ahora guarda 20 s más en memoria). Medir: `docs/HERRAMIENTAS.md`,
  > «Medir los saltos».
- [~] Servidor · La grabación sigue guardando tras 25 h de directo (R9, grave en maratones)
  > Hecho cuando el grabador corrige la vuelta de la marca de tiempo (TS y fMP4), con su prueba con muestras que la dan.
  > Puesto en el servidor el 2026-12-12 (grabador 2.2.1; sus pruebas, en `test_aguante.py`). Para ti,
  > cuando haya un maratón de más de 26 h: su VOD suena con «Audio completo» también pasadas las 26 h (cuando puedas).
- [~] Servidor · Un cambio de formato del audio no pierde el resto de la emisión (R10, grave si pasa)
  > Hecho cuando, con otro formato, el grabador abre una grabación nueva y sigue guardando, con su prueba, y está puesto
  > en el servidor (grabador 2.2.0). Que esa segunda parte suene es Audio 20.
- [~] Servidor · Con el disco lleno, el grabador arranca y hace sitio (R11, grave si pasa)
  > Hecho cuando, con `indice.json` imposible de escribir, el grabador arranca y libera grabaciones viejas, con su prueba,
  > y está puesto en el servidor (grabador 2.2.0).
- [~] Servidor · Los detalles del grabador y la puerta (R30)
  > Hecho cuando cada caso de R30 en `docs/REVISION.md` está arreglado; quitar una cuenta vale siempre, con su prueba,
  > y está puesto en el servidor (grabador 2.2.0, puerta 1.0.1).
- [ ] Servidor · Borrar del servidor la copia de lo viejo (`/opt/audio-vod/lo-viejo`), con tu sí y sin directo
  > `--quitar-lo-viejo` guardó ahí la clave vieja y el Caddyfile de antes para poder volver; la orden ya no existe (lote
  > 7a). Hecho cuando la carpeta ya no está y el servidor sigue respondiendo (`actualizar.sh --comprobar`).

## Pruebas

> Las pruebas están en `tools/pruebas` (extensión) y `tv/app/src/test` (app). Cada prueba nueva entra en
> `tools/check.ps1`.

- [x] Interno · Pruebas de la sincronía en la app: la lista de audio con sus huecos y la etiqueta de tiempo de cada trozo
  > `ListasHls.audio`, `ListasHls.maestraConAudio` y `FuenteAvod.etiquetaId3`, con un `info.json` de muestra.
- [x] Interno · Pruebas del grabador: leer las tramas de audio, su marca de tiempo y el índice, con trozos de muestra
- [ ] Interno · Pruebas de comparar versiones, en la app (`Actualizador.esMasNueva`) y en la extensión (`masNueva`) (R34)
- [x] Interno · Pruebas del audio en el móvil: la caché del índice (`IndiceServidor.grabaciones`)
  > Hecha en el lote 6b: `GuardaIndiceTest` (la regla, en `GuardaIndice`; `AvodMovil` es ahora `IndiceServidor`).
- [x] Interno · Pruebas de la extensión: colocar el audio en su segundo del VOD y respetar los huecos
- [x] Interno · El check vigila que la dirección del servidor no entra en git
  > Leyéndola de `privado/servidor.txt` y `privado/PRIVADO.md` (si están) y buscándola en lo que va a git, sin
  > enseñarla. Hecho en 2c-1: también la IP y el dominio viejo, y que `extension/direccion.js` vaya vacía.
- [ ] Interno · Las pruebas que faltan según la revisión (R34)
  > Cada una entra con el lote que arregla lo suyo. Hecho cuando todo lo de R34 tiene prueba en el check.

## Revisión

- [x] Interno · Revisar el código entero y apuntar lo encontrado en `docs/REVISION.md`, con su arreglo y su tarea
  > Decidido por ti el 2026-12-11: va antes de Siguiendo, Explorar, Guardado y el buscador (Móvil nuevo 49). Hecho
  > cuando todo lo nuestro está leído línea a línea y cada hallazgo, comprobado en el código, está en
  > `docs/REVISION.md` con su arreglo y su tarea, en su objetivo.
- [~] Móvil · La interfaz de móvil se cerró una vez al abrir un enlace de Twitch
  > Visto por Claude el 2026-12-07 en el móvil virtual, justo después de forzar el cierre de la app por adb; no se
  > repitió. El fallo está dentro de Xtra (`PlayerFragment.minimize`). Hecho cuando se sabe si pasa en uso normal y,
  > si pasa, deja de pasar. Visto otra vez el 2026-12-11 en el móvil virtual: al abrir un enlace de un VOD justo tras
  > instalar una copia nueva y cerrar la app a la fuerza (`NullPointerException` en `PlayerFragment.getBinding`,
  > desde `minimize`, llamado por `MainActivity.onCreate`).
  > La revisión entera (R13) vio la causa: se minimiza o cierra un fragmento que aún no tiene vista, con el de Xtra y
  > con el nuestro (`closePlayer`). Hecho también cuando no se minimiza ni cierra un fragmento sin vista.
  > Arreglado así: antes de minimizar y cerrar, `MainActivity` termina de poner el restaurado; un reproductor de Xtra sin
  > vista no se minimiza (por cualquier camino) y `closePlayer` no se cae sin fragmento. En este lote no salió a
  > voluntad en el móvil virtual (23 intentos con la versión de antes, en caliente, en frío y tras instalar) y con el
  > arreglo abrir un enlace con un vídeo por restaurar funciona. Para ti, en el móvil (cuando puedas): abre un VOD, cierra
  > Reswitch del todo y abre otro VOD desde un enlace de Twitch: se abre el del enlace, sin cerrarse.
- [ ] Móvil · El reproductor alternativo de Xtra y las descargas de directos siguen usando los servidores contra anuncios
  > Lo vio la revisión del lote «Audio». El reproductor normal ya pide las listas como la tele; el alternativo
  > (`MediaPlayerService`) y las descargas (`StreamDownloadService`, `DownloadViewModel`) no, y su ajuste está
  > escondido. Hecho cuando piden igual que la tele, o se esconden si no hacen falta.
- [~] Móvil · Los VOD guardados (marcadores) llevan también la marca de audio completo (el icono redondo de Reswitch)
  > Lo vio la revisión del lote «Audio»: `BookmarksAdapter` usa la misma tarjeta pero no la marca. Hecho cuando, en
  > Guardados, un VOD con grabación lleva la etiqueta «Audio completo» como en la lista de vídeos y uno sin ella no.
  > Puesta la misma llamada que en la lista de vídeos. Sin ver en el móvil virtual (sin una sesión de Twitch de verdad no
  > carga): para ti, en el móvil, guarda un VOD con «Audio completo» y míralo en Guardados (cuando puedas).
- [x] Interno · En la tele, la cabecera y la fila del servidor de Ajustes comprueban el servidor cada una por su lado
  > Lo vio la revisión del lote A de la tele: pueden decir cosas distintas un momento. Hecho cuando la fila de Ajustes
  > usa el estado del `Modelo` de la tele (`resumenServidor`) en vez de pedirlo otra vez.
  > La revisión entera lo amplía (R22): también en el móvil son dos funciones; queda una.
  > Una sola forma (`servidorDentro` y `servidorTrasFallo`); la pestaña Ajustes de la tele enseña lo de su Inicio sin
  > pedirlo otra vez. Visto en la tele virtual: la cabecera y la fila dicen lo mismo.
- [x] Interno · Fuera las capturas viejas del repositorio (R19)
  > Hecho cuando `capturas/` no está en git (llevan caras, nombres y un mensaje privado de otras personas).
  > Quitadas del árbol; `.gitignore` las ignora y el check da MAL si vuelve a entrar algo en `capturas/`. Borradas
  > también de la historia el 2026-12-12 (pregunta 14): `main` y las etiquetas v0.1.0 a v0.5.0 reescritas y subidas a
  > la fuerza; las releases, intactas.
- [~] Interno · Publicar con las acciones de GitHub fijadas y la firma aparte del permiso de escribir (R20)
  > Hecho cuando las acciones van por SHA, la compilación no tiene permiso de escritura, las pruebas se pasan antes de
  > compilar, la etiqueta tiene que estar en `main` y la dirección va enmascarada en el registro; probado con
  > «Probar la firma».
  > Cambiado `publicar.yml` (tres trabajos: pruebas, compilar con la firma sin poder escribir, publicar sin la firma),
  > `probar-firma.yml` y las acciones de compilar; el check vigila los SHA. Leído el YAML y comprobados los SHA y las
  > opciones de cada acción, pero sin lanzarlo en GitHub. Para ti (cuando puedas): en GitHub, Actions → «Probar firma» →
  > Run workflow, y que acabe en verde. Lo de publicar se verá en la próxima versión: la etiqueta, después del commit
  > en `main`.
- [x] Interno · El check vigila de verdad lo privado y las herramientas (R21)
  > Hecho cuando el check busca también claves SSH, tokens, rutas de este PC, correos y el usuario SSH, mira lo ya
  > preparado con `git add`, da MAL sin `privado/` salvo que se pida, importa las herramientas de Python y mira la
  > sintaxis de los `.ps1`. Con una prueba de cada patrón que falle a propósito.
  > `tools/vigilar_privado.py` y sus 32 pruebas (`tools/pruebas/test_vigilar_privado.py`). Con un archivo de mentira
  > (clave SSH, ruta de este PC, correo y token) el check de antes daba BIEN y el de ahora da MAL; un `.ps1` roto, MAL.
- [x] Interno · El permiso del aparato fuera de la copia de seguridad de Google y del paso a otro móvil (R17)
  > Hecho cuando las reglas de copia excluyen `audiovod_tv.xml` (también al pasar de móvil) y una prueba lo vigila.
  > El permiso pasa a sus propias preferencias (`audiovod_puerta`, movido solo desde `audiovod_tv` al abrir), y son
  > esas las que se excluyen: así los demás ajustes de `audiovod_tv` («Audio de mi servidor») siguen en la copia. Fuera
  > también, al pasar a otro móvil, la sesión de Twitch, y la instalación a medias de una versión. `CopiaSeguridadTest`.
- [~] PC · `vod_1440` arreglada o quitada, sin la sesión de Twitch en la línea de órdenes (R27)
  > Hecho cuando `descargar_1440.cmd` funciona (o se quita con lo que la acompaña), la sesión va en un archivo temporal y
  > `secreto-servidor.ps1` no deja la dirección en el historial del portapapeles.
  > Arreglada: arranca otra vez (lo vigila `tools/pruebas/test_herramientas.py`), la sesión va en un archivo temporal
  > que se borra, y los dos scripts de secretos copian sin historial y vacían el portapapeles al acabar. Sin probar una
  > descarga entera (pide tu sesión). Para ti (cuando puedas): doble clic en `herramientas\descargar_1440.cmd` con un
  > VOD, y que llegue a descargar y unir el audio.
- [~] Móvil · Recuperar una copia de seguridad recupera los ajustes y no estropea la base (R14)
  > Hecho cuando, elegidos los dos archivos en cualquier orden, se recuperan los ajustes y la base, y la regla de qué
  > archivo es cuál tiene su prueba.
  > Con `RecuperarCopia` y su prueba. En el móvil virtual: guardada una copia, cambiado el tema y recuperada eligiendo
  > primero «database»: la app se vuelve a abrir con el tema de la copia; con un solo archivo avisa y no cambia nada.
  > Para ti, en el móvil (cuando puedas): Ajustes → Guardar una copia; cambia algo (el tema); Recuperar una copia,
  > elige los dos archivos y mira que vuelve lo de la copia.
- [~] Tele · El Inicio de la tele sin tormenta de consultas a Twitch y sin los detalles de R28 (R23 y R28)
  > Hecho cuando al abrir se pide a Twitch solo lo que falta (como mucho 4 a la vez, los seguidos una vez), el aviso
  > de la portada sale de `ReglasInicio`, como el móvil, y cada caso de R28 en `docs/REVISION.md` está arreglado.
  > Lo que se hizo, en `docs/REVISION.md` (R23 y R28), con sus pruebas. En la tele virtual (sin sesión de Twitch ni
  > servidor): «Seguir viendo» dice el minuto nuevo al volver de un vídeo, las miniaturas salen al moverse por la barra,
  > Ajustes dice lo mismo que la cabecera y el código de entrar sale. Para ti, en el Chromecast (cuando puedas): que el
  > Inicio abra igual de rápido o más, con las filas y Siguiendo completos, y que al volver de un vídeo la portada diga
  > por dónde ibas.
- [~] Móvil · El reproductor del móvil vuelve donde ibas tras cerrarse la app y sin fugas (R25)
  > Hecho cuando cada caso de R25 en `docs/REVISION.md` está arreglado; lo de Android 12, visto en el móvil virtual.
  > Arreglado en el lote 6b, con sus pruebas. En el móvil virtual (Android 15): cerrada la app por memoria con un VOD
  > en pausa, vuelve pequeño, por donde iba y en pausa; con el reproductor pequeño, salir no abre la ventana flotante
  > (grande, sí); y cambiar el modo oscuro no lo pausa ni lo agranda. Capturas en las notas del ayudante
  > (`capturas-lote-6b`). Para ti, en el móvil (cuando puedas): con un VOD pequeño, sal de la app (no sale la ventana
  > flotante); y con el tema en Automático, que el móvil pase a oscuro con un vídeo sonando: sigue sonando.
- [~] Móvil · Los Ajustes del móvil: la lupa, el cambio de cuenta y «Traducir a» (R29)
  > Hecho cuando una fila cambiada desde la lupa se ve cambiada debajo, el cambio de cuenta reinicia como Xtra,
  > «Traducir a» lleva su valor en el catálogo y la copia de seguridad guarda «Audio de mi servidor».
  > Arreglado en el lote 6b, con sus pruebas (`docs/REVISION.md`, R29). Visto en el móvil virtual: la fila cambiada
  > desde la lupa sale cambiada debajo. Sin ver el cambio de cuenta (pide tu sesión de Twitch). Para ti, en el móvil
  > (cuando puedas): en Ajustes, sal de tu cuenta de Twitch y vuelve a entrar: la app vuelve a empezar, sin nada de la
  > cuenta de antes en Siguiendo.
- [x] Interno · Fuera el código muerto y las dos formas de lo mismo de la revisión (R32)
  > Al tocar cada parte. Hecho cuando no queda nada de R32.
  > Hecho en el lote 7a (`docs/REVISION.md`, R32), con sus pruebas. `VersionNueva.cancelar` no era código muerto (es el
  > botón «Cancelar» de la descarga) y se queda. Las dos reglas de «cerca del final» cambian lo que ves: en Revisión 18.
- [x] Interno · Los documentos dicen lo que hay (R33)
  > Hecho cuando `ARQUITECTURA.md` y `HERRAMIENTAS.md` no tienen nada de R33.
  > Hecho en el lote 7a; del `LEEME.md`, solo lo falso (lo de Google Cloud espera la pregunta 3).
- [ ] PC · Pedir al soporte de GitHub que borre los commits viejos con las capturas
  > GitHub guarda un tiempo los commits de antes de reescribir la historia: quien tenga su número aún puede abrirlos.
  > Hecho cuando GitHub contesta que los ha borrado. Para ti (cuando puedas): en support.github.com/contact, con tu
  > sesión, pide que borren de Mvrex/Reswitch esos commits y sus vistas en caché. Los pasos y la lista de commits están
  > en `privado/soporte-github-capturas.md` (no va a git).
- [~] Tele y móvil · Una sola regla de «cerca del final»: el último minuto en todo (R32, pregunta 15)
  > Hecho cuando un vídeo dejado a menos de 1 minuto del final se abre desde el principio y sale de «Seguir viendo»
  > (lo vieras aquí o en otro aparato), en la tele y el móvil, con una sola regla y su prueba
  > (`ReglasMotor.cercaDelFinal`, `ReglasMotorTest`, `PosicionTwitchTest`). Para ti: deja un VOD a unos 30 s del final y
  > sal: en el Inicio ya no sale en «Seguir viendo» ni en la portada, y al abrirlo empieza desde el principio; con
  > 2 minutos por delante, sale con su barra y sigue donde lo dejaste.

## Funciones de Xtra en la tele

> Hoy solo están en «Xtra clásico». Orden por decidir (Espera por ti, 1).

- [ ] Tele · Escribir en el chat
- [ ] Tele · Descargas
- [ ] Tele · Marcadores y guardados
- [ ] Tele · Seguir o dejar de seguir canales
- [ ] Tele · Filtros y orden de las listas
- [ ] Tele · Lista de espectadores
- [ ] Tele · Temporizador de apagado

## Detalles de la interfaz

> Cuáles se hacen, por decidir (Espera por ti, 2).

- [ ] Tele · Chat de los directos más pequeño o translúcido
- [ ] Tele · Una fila «Seguir viendo» con varios vídeos
- [ ] Tele · Icono del inicio de la tele con el nombre
- [~] Tele · Sin conexión con el servidor, Inicio enseña el aviso dos veces (uno arriba y otro encima de «Populares»)
  > Hecho cuando el aviso sale una sola vez. Pasaba con un vídeo en la portada: el indicador de la cabecera y un bloque
  > con «Reintentar» encima de «Populares». Quitado el bloque (pregunta 11 de «Espera por ti»); igual con una copia sin
  > dirección del servidor. Para ti, en el Chromecast: con el servidor caído, el Inicio dice «Sin conexión» solo en la
  > cabecera (y en la portada, si no hay vídeo que enseñar) (cuando puedas).

## Documentación

- [ ] PC · El `LEEME.md` explica el montaje real en Google Cloud (Espera por ti, 3; R4)

## Más adelante

- [x] Interno · Partir los archivos grandes cuando se toquen: `CaraMovil.kt`, `grabador.py`, `Pantallas.kt`, `Datos.kt`,
  `PantallaReproductor.kt`, `Reproductor.kt`, `CatalogoAjustes.kt`, `content.js`, `AjustesActivity.kt` (R3)
  > Hecho cuando cada uno está partido por lo que hace sin cambiar nada de lo que se ve o, si partirlo ya no es mover,
  > queda apuntado por qué se queda entero. En el 7b, los cinco de la app
  > que se podían partir moviendo (`tv/AUDIOVOD.md`); en el 7c, `grabador.py` (con `canal.py`, `grabaciones.py` y
  > `red.py`). `Reproductor.kt`, `CatalogoAjustes.kt`, el `Repositorio` de `Datos.kt` y `content.js` se quedan enteros
  > (decidido el 2026-12-12, `docs/REVISION.md`, R3): cada uno es una sola clase u objeto y partirlo ya no sería mover.
