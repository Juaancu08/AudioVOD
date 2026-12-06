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
en `docs/ARQUITECTURA.md` y una comprobación de un solo comando (`tools/check.ps1`, hoy en `CHECK: BIEN`). La 1.3.0
está publicada en GitHub; la tele y el Chromecast siguen con la versión vieja, que no sabe actualizarse sola.

**Siguiente (propuesta de Claude, a falta de tu sí).** «Actualizaciones solas»: llevar la 1.3.0 a la tele y al
Chromecast y comprobar con una versión de prueba que, a partir de ahí, todo se actualiza solo. Es lo que hace que
cualquier arreglo posterior llegue a todos los aparatos sin tocarlos.

**Espera por ti.**

1. ¿Qué objetivo va primero? La propuesta es «Actualizaciones solas»; después, «En la tele de verdad» y «Audio».
2. La 1.3.0 en la tele y el Chromecast: ¿la instalo yo en segundo plano (sin abrir nada) o lo haces tú? La dirección del
   servidor hay que ponerla una vez en cada uno: tú en Ajustes, o yo por adb sin enseñarla.
3. De las funciones de Xtra que faltan en la tele (objetivo «Funciones de Xtra en la tele»), ¿cuáles quieres y en qué
   orden? ¿Alguna sobra?
4. De los detalles de la interfaz (objetivo «Detalles de la interfaz»), ¿cuáles quieres? ¿Alguna idea más?
5. El `LEEME.md` explica montar el servidor en Oracle, que no se usó. ¿Lo reescribo para Google Cloud (por si tu hermano
   o alguien monta el suyo) o basta con instalar la app y la extensión?
6. ¿Hacemos una revisión del código entera, como en AceFlow, antes de seguir añadiendo cosas? (objetivo «Revisión»).

**A saber.** La comprobación va con `powershell -File tools/check.ps1`. Todavía no hay pruebas automáticas: el check
compila y mira la sintaxis (objetivo «Pruebas»).

## Actualizaciones solas

> Que la tele, el Chromecast, los móviles y Chrome tengan siempre la última versión sin hacer nada.

- [ ] Tele · La 1.3.0 instalada en la tele TCL y en el Chromecast, con el servidor puesto (cuando puedas)
  > Las versiones viejas no saben actualizarse: esta vez es a mano (Espera por ti, 2). Hecho cuando los dos abren
  > AudioVOD 1.3.0 con las grabaciones cargadas.
- [ ] Tele · Una versión nueva llega sola a la app de tele
  > Hecho cuando, con la 1.3.0 en la tele virtual y una versión de prueba publicada, la app avisa en Ajustes, la
  > instala y sigue con el servidor puesto y la sesión de Twitch.
- [ ] Móvil · Una versión nueva llega sola a la interfaz de móvil (Xtra)
  > Hecho cuando la interfaz de Xtra encuentra la versión de prueba en la release y la instala.
- [~] PC · El instalador de la extensión baja la última versión de GitHub (cuando puedas)
  > Solo se probó con un archivo local. Para ti: en el otro Windows, al abrir `instalar-extension.cmd` la extensión queda
  > cargada en Chrome con la versión de la última release.
- [ ] Chrome · La extensión avisa de una versión nueva
  > Hecho cuando, con la 1.3.0 cargada y una versión de prueba publicada, su ventana lo avisa.

## En la tele de verdad

> Probado en la tele virtual, no en la TCL.

- [~] Tele · El chat de los VOD, sincronizado con el vídeo (cuando puedas)
  > Para ti: en un VOD con chat, los mensajes salen a la vez que en el vídeo, también tras saltar.
- [~] Tele · Las miniaturas al moverse por la barra (cuando puedas)
  > Para ti: al mover la barra del reproductor sale la imagen de ese momento.
- [~] Tele · Al volver del reproductor, el foco vuelve a la tarjeta de la que saliste (cuando puedas)
- [~] Tele · Mantener pulsado izquierda o derecha salta cada vez más rápido (cuando puedas)
- [ ] Tele · La fila «Con audio completo» no se desplaza al llegar grabaciones nuevas
  > Hecho cuando, al llegar una grabación nueva con la app abierta, la fila sigue donde estaba y con el foco en su sitio.

## Audio

> Que el audio recuperado suene en todos los sitios y no falle con grabaciones raras.

- [~] Chrome · Sin eco al minimizar Chrome (cuando puedas)
  > Se arregló leyendo el código, sin poder reproducirlo. Para ti: con un VOD con audio recuperado, minimizar Chrome y
  > volver no hace que el audio suene dos veces.
- [~] Móvil · El audio del servidor en un móvil de verdad (cuando puedas)
  > Probado solo en el emulador. Para ti: en un VOD silenciado, en la interfaz de móvil, se oye la música.
- [ ] Interno · Una grabación con huecos: en el hueco suena Twitch y después vuelve la grabación
  > Hay código para ello, sin probar. Hecho cuando una prueba con una grabación con un hueco lo comprueba en la app y en
  > la extensión.
- [ ] Interno · Si el servidor se cae a mitad de vídeo, el vídeo sigue con el audio de Twitch y lo avisa
  > Hay código para ello, sin probar. Hecho cuando se prueba cortando el servidor de pruebas a mitad de un VOD.

## Servidor

- [ ] Servidor · Saber cuánto crédito de Google Cloud queda y hasta cuándo llega (cuando puedas)
  > Lo miras tú en tu cuenta de Google Cloud (Claude no entra). Hecho cuando está apuntado en `privado/PRIVADO.md` con
  > la fecha en que se acaba y qué pasa entonces.

## Pruebas

> Hoy no hay ninguna prueba automática: el check solo compila y mira la sintaxis. Cada prueba nueva entra en
> `tools/check.ps1`.

- [ ] Interno · Pruebas de la sincronía en la app: la lista de audio con sus huecos y la etiqueta de tiempo de cada trozo
  > `Repositorio.listaHls`, `maestraConAudio` y `FuenteAvod.etiquetaId3`, con un `info.json` de muestra.
- [ ] Interno · Pruebas del grabador: leer las tramas de audio, su marca de tiempo y el índice, con trozos de muestra
- [ ] Interno · Pruebas de comparar versiones, en la app (`Actualizador.esMasNueva`) y en la extensión (`masNueva`)
- [ ] Interno · Pruebas de la extensión: colocar el audio en su segundo del VOD y respetar los huecos
- [ ] Interno · El check vigila que la dirección del servidor no entra en git
  > Leyéndola de `privado/PRIVADO.md` (si está) y buscándola en lo que va a git, sin enseñarla.

## Revisión

- [ ] Interno · Revisar el código entero y apuntar lo encontrado en `docs/REVISION.md`, con su arreglo y su tarea
  > Espera por ti, 6.

## Funciones de Xtra en la tele

> Hoy solo están en «Xtra clásico». Orden por decidir (Espera por ti, 3).

- [ ] Tele · Escribir en el chat
- [ ] Tele · Descargas
- [ ] Tele · Marcadores y guardados
- [ ] Tele · Seguir o dejar de seguir canales
- [ ] Tele · Filtros y orden de las listas
- [ ] Tele · Lista de espectadores
- [ ] Tele · Temporizador de apagado

## Detalles de la interfaz

> Cuáles se hacen, por decidir (Espera por ti, 4).

- [ ] Tele · Chat de los directos más pequeño o translúcido
- [ ] Tele · Una fila «Seguir viendo» con varios vídeos
- [ ] Tele · Icono del inicio de la tele con el nombre

## Documentación

- [ ] PC · El `LEEME.md` explica el montaje real en Google Cloud (Espera por ti, 5)

## Más adelante

- [ ] Interno · Partir los archivos grandes cuando se toquen: `Pantallas.kt`, `PantallaReproductor.kt`, `grabador.py`,
  `content.js`
