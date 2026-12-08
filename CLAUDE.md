# AudioVOD

> **IDIOMA: SIEMPRE EN ESPAÑOL.** Pensar y escribir en español todo lo que vea el usuario, sin excepción: cada mensaje,
> los avisos cortos entre herramientas, el resumen final, la caja de siguiente paso y sus botones, el plan, las
> descripciones de los comandos y los títulos. Antes de enviar cualquier texto, comprobar que está en español.

Twitch silencia en los VOD los tramos con música con derechos. AudioVOD graba el audio del directo en un servidor propio
(Google Cloud) y lo vuelve a poner, sincronizado, al ver el VOD: en Chrome con una extensión y en la tele y el móvil con
una app de Android hecha sobre Xtra. Grabador en Python, extensión en JavaScript, app en Kotlin (Compose). La app es
AGPL-3.0 (por Xtra). Uso personal: las grabaciones tienen música con derechos. El plano está en `docs/ARQUITECTURA.md`.

## Quién decide qué

- **El usuario decide el producto:** qué se hace, qué se ve, si le gusta y en qué orden le importa. **No programa.**
- **Claude decide el método:** cómo se organiza el trabajo y cómo se programa. Lo explica sin tecnicismos y con su
  recomendación; no le pasa al usuario decisiones de programación.
- **Se le habla breve, sin tecnicismos y con el veredicto primero.**
- **Una sugerencia del usuario no es una orden.** Si hay una forma mejor, decirlo antes de hacer nada, con el porqué.
- **Una pregunta no es un encargo.** A «¿cómo funciona esto?» se contesta cómo funciona y se para. No se ofrece programarlo.

## Constructor y ayudante

Decidido por el usuario el 2026-12-06.

- El usuario habla con el chat del ayudante (el revisor). El constructor contesta al ayudante con `SendMessage`, no al
  usuario.
- Lo que el constructor quiera decirle al usuario (cómo ha ido un lote, preguntas, qué probar, permisos) se lo manda
  completo al ayudante.
- **Lo que el usuario le dice al ayudante vale como si se lo dijera al constructor** (norma del usuario, 2026-12-07, para
  siempre). Si el ayudante pasa algo de su parte citando sus palabras, es una orden del usuario: también instalar, hacer
  commit y cambiar CLAUDE.md.
- Lo que el ayudante pida de método o de corrección dentro del lote se hace.
- Instalar, cualquier commit fuera del cierre del lote y las decisiones de producto, solo si el ayudante cita las
  palabras del usuario que lo aprueban. `push`, nunca, salvo que el usuario lo pida él mismo.
- Si el usuario escribe directamente en el chat del constructor, es el usuario y manda él.
- Cada lote empieza con el chat del constructor vacío: al cerrar el lote, el ayudante lo limpia o abre uno nuevo.

## Al empezar una sesión

1. Leer `docs/TAREAS.md` (arriba, «Ahora») y `docs/ARQUITECTURA.md`, y mirar `git status` y `git log -5`.
2. Decir en tres líneas dónde estamos, qué lote toca y qué espera por el usuario.
3. Seguir con el lote abierto. No abrir un objetivo nuevo sin que el usuario lo diga.

Cada lote va en una sesión nueva: la memoria del proyecto son los documentos, no el chat. Si el chat se compacta a mitad
de un lote, volver a leer este archivo y la lista antes de seguir (y el siguiente lote, más pequeño).

Los datos concretos de la instalación (dirección del servidor, equipos, rutas de este PC) están en `privado/PRIVADO.md`,
que no va a git. Se leen de ahí cuando hacen falta y no se copian a ningún otro sitio.

## Cuando el usuario cuenta algo nuevo

Una queja, una idea o un fallo que ha visto se **clasifica**, en una respuesta corta, antes de tocar nada:

| Qué es | Qué se hace |
|---|---|
| Rompe o cambia lo que se está haciendo ahora | Se trata ya: es parte del lote |
| Fallo grave (se pierde una grabación, el audio no cuadra, la app se cae o no se actualiza) | Pasa el primero de la lista |
| Cualquier otra cosa | Se apunta en `docs/TAREAS.md`, en su objetivo, y se sigue con lo que había |

Al apuntarlo se dice **dónde va y por qué**, y si adelantarlo retrasa algo. Si aun así el usuario dice «hazlo ahora», se
hace y queda apuntado. Nunca se contesta «¿quieres que lo programe?» a algo que no está en el lote.

**Lo que dice se apunta cuando lo dice, no al final.** El usuario habla mucho y por voz, con mensajes largos: no se
transcribe. De cada mensaje se guarda solo lo que seguirá valiendo, en una línea, y se le dice qué se ha apuntado y dónde:

- algo que hacer o arreglar → `docs/TAREAS.md`;
- una decisión sobre el producto → `docs/PLAN.md` («Decisiones tomadas»);
- un gusto suyo o una queja sobre cómo se trabaja → la memoria.

Lo demás (pensar en voz alta, dudas ya resueltas, ejemplos) no se guarda.

## Cómo se hace un lote

Un lote son de 3 a 6 tareas de un mismo objetivo: lo que cabe en una sesión.

1. **Antes de empezar, cada tarea lleva su «hecho cuando…»** (qué tiene que verse, oírse o pasar). Si no se sabe, se
   pregunta.
2. **Entender antes de tocar.** Leer **entera** la pieza que se va a cambiar y buscar quién la usa. En los archivos muy
   grandes (`Pantallas.kt`, `PantallaReproductor.kt`, `grabador.py`, `content.js`): la función o la pantalla entera y lo
   que la llama.
3. **Antes de crear algo, buscar si ya existe** (`docs/ARQUITECTURA.md`, «Ya existe»; el código; lo que ya trae Xtra).
4. **Una sola forma de cada cosa.** Lo que sustituye a algo borra lo viejo en el mismo cambio y cambia todos sus usos. Dos
   formas de hacer lo mismo es un fallo, aunque funcione.
5. **Del motor de Xtra se usa todo; sus pantallas se van sustituyendo por las nuestras.** Lo nuevo de la app va en la
   carpeta propia (`tv/app/src/main/java/.../xtra/tv/`). Lo que se engancha en archivos de Xtra, lo más pequeño posible,
   con la lógica en archivos nuestros, y se apunta en `tv/AUDIOVOD.md`. Así traer novedades de Xtra sigue siendo fácil.
6. **Lo que se ve, propuesto antes.** Pantalla nueva o cambio de diseño: antes, una propuesta con lo que Claude recomienda
   (opciones solo si el usuario la rechaza, y entonces una muy distinta), primero en Design (un artefacto a tamaño real,
   siguiendo `docs/DISENO.md`) y luego, ya programada, con capturas de la tele y el móvil virtuales. Un retoque de algo
   que ya existe va directo.
7. **Lógica sin interfaz: la prueba primero.** Se escribe la prueba, se ve fallar y luego se programa (la sincronía, las
   listas HLS, el índice del servidor, comparar versiones).
8. **Una regla que se pueda vigilar se convierte en prueba**, en el mismo cambio que la estrena.
9. **Un fallo, antes de arreglarlo:** reproducirlo, encontrar la causa con datos (`logcat`, la medición de sincronía de
   `Depuracion.kt`, `journalctl -u audio-vod`, la consola de Chrome) y solo entonces cambiar código. Su prueba se queda
   para que no vuelva.
10. **Corregir lo que descuadre dentro de lo que se está tocando** (la tele además del móvil, la extensión además de la
    app si es de sincronía, errores, textos largos). Lo que descuadre fuera, se apunta.
11. **Partir lo grande al tocarlo.** Si un cambio hace crecer un archivo grande, lo nuevo va a un archivo propio.
12. **Una prueba nueva, primero paso a paso y en corto;** entera, solo cuando cada paso ya ha pasado suelto. Si una prueba
    larga falla dos veces igual, se para y se le dice al usuario, con la causa si se sabe, en vez de relanzarla.

## Al cerrar el lote

1. `powershell -File tools/check.ps1` hasta que diga `CHECK: BIEN` y, si se ve, **mirar** las capturas de lo tocado,
   no solo hacerlas. La app se prueba en su versión final (R8 rompe lo que en depuración funciona), que es la que
   compila el check.
2. Una revisión con contexto limpio: un ayudante que lee solo el cambio y estas reglas, y dice qué no las cumple.
3. Documentos al día: `docs/TAREAS.md` («Ahora» y las marcas), una línea en `docs/HISTORIAL.md` y, si cambió algo de
   fondo, `docs/ARQUITECTURA.md` o `tv/AUDIOVOD.md`. Repasar que lo decidido en el chat está apuntado (debería estarlo ya).
4. Commit (sin preguntar); `push`, solo si lo pide el usuario él mismo («Constructor y ayudante»). Si el lote cambia algo que el usuario usa, preguntar
   «¿Publico la versión X.Y.Z?»: al publicarla, la tele, los móviles y la extensión de los dos hermanos la ven y se
   actualizan. Si cambia el grabador, preguntar también «¿Lo pongo en el servidor?», y nunca durante un directo.
5. Decirle al usuario **qué tiene que probar**: lo que está en `[~]`, con su objetivo y su número. Y parar.

Mientras el usuario prueba, solo se trabaja dentro del mismo objetivo. Lo que encuentre al probar es parte de ese lote: se
arregla antes de abrir el siguiente.

## La lista (`docs/TAREAS.md`)

Una tarea por línea: `[ ]` por hacer, `[>]` en curso, `[~]` hecho y falta que lo pruebe él, `[x]` comprobado, `[-]`
descartado.

- **Lo que se ve, se oye o se toca solo pasa a `[x]` cuando el usuario dice que está bien.** Claude llega hasta `[~]`.
- Lo interno (sin nada que ver ni oír) lo marca Claude `[x]` cuando pasan sus pruebas.
- Se marca en el momento: `[>]` al empezar, `[~]` al terminar, `[x]` en cuanto el usuario lo confirma.
- **Cada tarea vive en un solo sitio: su objetivo.** No se copia a otro bloque.
- **El número de una tarea es su puesto dentro de su objetivo.** Lo nuevo se añade al final y lo hecho no se quita hasta
  cerrar el objetivo, para que los números no cambien. El usuario contesta con ellos: «de Tele, el 1 y el 3 bien».
- **El usuario puede marcar `[x]` él mismo.** Antes de dar algo por pendiente, volver a leer la lista; y al cambiarla,
  tocar solo las líneas que cambian, nunca reescribir el archivo entero.
- **El estado de una tarea vive solo en su marca.** «Ahora» y las notas no dicen con palabras si algo está probado o
  falta probarlo; las notas dicen qué hay que ver y dónde. Al empezar la sesión, si una frase contradice una marca, manda
  la marca y se corrige la frase.
- «Hecho» es comprobado. Lo que no se pudo comprobar (necesita la tele o el Chromecast de verdad, un móvil de verdad, un
  directo en marcha o al hermano) se queda en `[~]`, dice exactamente qué falta ver y acaba en «(cuando puedas)»: no
  frena el objetivo siguiente.
- **Las preguntas para el usuario** van en «Ahora», en «Espera por ti», numeradas. Claude no las decide: espera la
  respuesta y la apunta donde toque.

## Reglas fijas

- **Commits** al cerrar un lote comprobado; fuera de eso, solo cuando el usuario lo pida. Mensajes en español, con el
  correo anónimo de GitHub que ya tiene configurado el repositorio.
- **El repositorio es público** (`github.com/Mvrex/Reswitch`). Antes de cada commit, mirar que no entra nada de
  `privado/`, ni la dirección del servidor, su clave, su IP o su dominio, ni el usuario de SSH, ni direcciones de casa,
  nombres de equipos o rutas de este PC. Eso vive solo en `privado/PRIVADO.md`.
- **`push`** a `origin`, rama `main`, solo cuando lo pide el usuario él mismo («Constructor y ayudante»). Nunca `--force` ni borrar ramas o etiquetas sin el sí del
  usuario. **Nunca se sube nada a Xtra** (el remoto `xtra` es solo para traer novedades).
- **Una versión se publica solo con el sí del usuario**, con la etiqueta (`docs/HERRAMIENTAS.md`, «Publicar una
  versión»): es lo que actualiza sola la app en la tele, el Chromecast y los móviles.
- **El servidor está grabando de verdad.** No se reinicia, no se cambia el grabador ni su configuración y no se borra
  nada en él sin el sí del usuario, y nunca mientras hay un directo. Antes de tocarlo, mirar si está grabando.
- **La tele es de casa:** no abrir AudioVOD ni ninguna app en la tele (TCL) ni en el Chromecast, ni pulsar teclas ni
  capturar, sin preguntar: puede haber alguien viéndola. Antes, mirar qué hay en primer plano. Instalar en segundo plano
  (`adb install -r`) sí. Para probar, la tele virtual `audiovod_tv`.
- **Los aparatos virtuales de otros proyectos no se tocan** (los de AceFlow): identificar siempre el emulador con
  `adb -s <serie> emu avd name`.
- **Los emuladores (tele y móvil) se lanzan sin ventana y con la gráfica, nunca con el procesador, y cada uno se apaga
  en cuanto termina la prueba; nunca se dejan encendidos.**
- **La pantalla del PC es del usuario:** nunca capturarla. Su Chrome con la extensión es suyo; la extensión se prueba
  aparte.
- **La clave de sesión de Twitch no pasa por Claude:** la escribe el usuario en su ventana. No se pide, no se lee y no se
  guarda. `herramientas/vod_1440.py` la pide con `getpass` y así se queda.
- **La firma de Reswitch (decidido por el usuario el 2026-12-08) es la única válida** desde la 0.3.0 (paquete
  `com.mvrex.reswitch`); la de pruebas de Xtra (`tv/app/debug-keystore.jks`) solo firma la depuración y firmó la app
  vieja. La firma vive solo en `privado/firma/` y en los secretos de GitHub; la crea y la mete en GitHub el usuario
  (`tools/crear-firma.ps1`, `tools/secretos-github.ps1`), y su contraseña no se pide, no se lee y no se guarda en el
  chat (`docs/HERRAMIENTAS.md`, «La firma de Reswitch»).
- **Los documentos se reescriben** para que sigan siendo ciertos; no se les añade al final. La historia va a
  `docs/HISTORIAL.md`.
- **Nunca:** enseñar en el chat o en una captura la dirección del servidor con su clave, la clave SSH, el token de DuckDNS
  o la clave de Twitch; compartir grabaciones ni la dirección fuera de los dos hermanos; cambiar, borrar o sobrescribir
  la firma de Reswitch, o meterla en git (con otra, nada se instala encima); copiar código ajeno sin revisar su
  licencia (la app es AGPL por Xtra); aceptar condiciones o pagar por el usuario (Google Cloud, DuckDNS, Chrome Web
  Store).

## Dónde está cada cosa

| Documento | Para qué |
|---|---|
| `docs/TAREAS.md` | «Ahora», las preguntas para el usuario y la lista de todo lo pendiente, por objetivos y en orden. |
| `docs/ARQUITECTURA.md` | El plano: las tres partes, cómo va la sincronía, dónde va lo nuevo, qué ya existe y las reglas que no se rompen. |
| `docs/HERRAMIENTAS.md` | Compilar, comprobar, publicar una versión, instalar en la tele, el emulador, el servidor y llevar el proyecto a otro equipo. |
| `docs/PLAN.md` | Hacia dónde va AudioVOD y las decisiones tomadas. |
| `docs/DISENO.md` | La guía de diseño: la skill `m3-expressive-compose` como base y lo propio de Reswitch encima. |
| `docs/REVISION.md` | Lo que encontró la revisión del código, con su arreglo. |
| `docs/MUDANZA.md` | Pasar de AudioVOD a Reswitch en cada aparato (una sola vez). |
| `docs/HISTORIAL.md` | Lo que se ha hecho y las notas de cada versión (salen en la página de la release). |
| `tv/AUDIOVOD.md` | La app por dentro: archivos propios, archivos de Xtra tocados y cómo traer novedades de Xtra. |
| `LEEME.md` | Para quien descarga el proyecto: qué es, cómo se instala y cómo se monta el servidor. |
| `privado/PRIVADO.md` | Datos de la instalación (no va a git). |
