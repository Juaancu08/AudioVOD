# Revisión del código

Lo que encuentra la revisión del código, de más grave a menos; cada hallazgo con su arreglo y, entre paréntesis, la
tarea de `docs/TAREAS.md` que lo recoge. Los números (R1, R2…) no cambian aunque se arreglen: un hallazgo arreglado se
queda con «*Hecho (fecha):*» y lo que se hizo.

## Qué se ha comprobado

**Revisión entera del 2026-12-11 (Revisión, 1), sobre la 0.5.0.** Ocho lectores con contexto limpio, uno por parte,
leyeron línea a línea todo lo nuestro: el grabador y sus scripts (`servidor/`), la extensión, el motor del reproductor
y el servicio, los datos, la puerta y el actualizador, la interfaz de la tele, el reproductor del móvil, los Ajustes y
el Inicio del móvil, y las herramientas, el check y la publicación. De Xtra, lo que tocamos (los enganches de
`tv/AUDIOVOD.md`) y lo que el motor usa de `ExoPlayerService`. Cada hallazgo de abajo está comprobado en el código; los
que dependen de algo que no se puede ver leyendo lo dicen («sin confirmar»).

- **Pasan:** las pruebas del grabador (97), de la extensión (59) y el check entero.
- **Privacidad:** nada privado en git ni en la historia de nuestros commits (sin IP, dominio, rutas de este PC, claves
  ni correos reales); `privado/` nunca ha estado en git. Lo que sí sobra está en R19.
- **Lo difícil está bien:** el audio del servidor se decide en un solo sitio (`EleccionAudio`, en el motor); la página
  de Twitch no ve dirección, permiso ni sesión; la sesión de Twitch no se guarda en ningún sitio; las claves y tipos de
  los Ajustes cuadran con los de Xtra; los enganches en archivos de Xtra son mínimos y están apuntados.
- **No revisado:** el servidor en marcha (graba de verdad; se revisó su código en el repositorio), el resto de Xtra que
  no tocamos, y nada probado en un aparato: lo que depende de un aparato, de Chrome o del formato que da Twitch hoy
  dice «sin confirmar».

## Lo grave (se pierde una grabación, el audio no cuadra, la app se cae o no se actualiza)

**R5 · Con «Apagar a una hora» y la app fuera, el vídeo vuelve a sonar solo, desde el principio.** El temporizador del
servicio vacía el reproductor (`ExoPlayerService.kt:2674-2680`) y no avisa al motor, que sigue vivo: el `tic` ve la
posición 0 y, si la grabación empieza con un hueco, recarga y `cargar` pone a sonar (`Reproductor.kt:493`); además se
guarda la posición 0 para volver a abrir. *Arreglo:* en modo motor, el temporizador pide al motor que pause; el motor no
recarga con el reproductor vacío (Audio, 13).

**R6 · Una pausa no se respeta al recargar ni al salir mientras carga.** `cargar` acaba siempre con
`playWhenReady = !empezarEnPausa`, que solo vale en la primera carga (`Reproductor.kt:493-494`). Con el vídeo en pausa,
cruzar un hueco o cambiar el interruptor del audio lo pone a sonar; en el móvil, bloquear la pantalla nada más abrir
un VOD (con «Seguir sonando» apagado) lo deja sonando, porque `onStop` no hace nada sin motor o el `cargar` en curso
deshace la pausa (`ReproductorMovil.kt:244-262`). *Arreglo:* el motor recuerda si debe sonar y `cargar` lo respeta;
sin motor aún, el modelo apunta «empezar en pausa» (Audio, 14).

**R7 · La tele abre un VOD sin su grabación si se pulsa antes de que llegue el índice.** `Modelo.reproducir` busca la
grabación en el Inicio, vacío hasta que responde el servidor (`TvActivity.kt:102-104`, `DatosInicio.kt:52`), y el motor
la fija para todo el vídeo. «Continuar» tiene el foco a los 80 ms: abrir la app y pulsar OK suena con los silencios
de Twitch hasta el final. El móvil espera el índice hasta 4 s (`ReproductorMovil.kt:78-91`): dos formas. *Arreglo:* que
la grabación la busque el motor al abrir, igual en la tele y el móvil (Audio, 15).

**R8 · Un corte de red cualquiera deja el audio de Twitch hasta el final del vídeo.** `onPlayerError` culpa siempre al
servidor (`Reproductor.kt:304-316`): lo marca caído para todo el vídeo, sin reintentar. Pasar del wifi a los datos
basta. *Arreglo:* marcarlo caído solo si el error viene del servidor; si no, recargar (Audio, 16).

**R9 · El grabador deja de guardar hacia las 25–26 h de directo.** La marca de tiempo del audio da la vuelta (33 bits
en TS, `formatos.py:268`, a las 26,5 h; 32 bits en fMP4 con `tfdt` v0, `:198-199`, a las 24,8 h) y desde ahí cada trozo
se descarta por «línea de tiempo distinta» (`canal.py`, `Canal.procesar`). Solo en maratones; sin confirmar qué formato da
Twitch hoy. *Arreglo:* corregir la vuelta, con su prueba (Servidor, 7). *Hecho (2026-12-11, grabador 2.2.0, puesto en
el servidor el 2026-12-12 con el 2.2.1):* cada trozo dice cada cuánto da la vuelta su marca y `formatos.desenrollar` la pone donde debería
caer (lo que dice la lista o lo ya grabado); igual en el relleno con el VOD y en el ancla exacta. Pruebas en
`test_aguante.py` (TS con y sin el tiempo de la lista, fMP4 de 32 bits, reconexión, relleno y ancla tras la vuelta).
La app ya enmascara la marca a 33 bits al ponerla en el audio, y la extensión solo resta el ancla: las dos valen.

**R10 · Un cambio de formato del audio a mitad de emisión pierde el resto de la grabación.** El `dt` queda fijado en
`info.json` y todo lo que llega después se descarta, no solo «ese tramo» como dice el aviso (`canal.py`, `Canal.rellenar`).
Frecuencia sin confirmar. *Arreglo:* con otro formato, abrir una grabación nueva (Servidor, 8). *Hecho (2026-12-11,
puesto en el servidor el 2026-12-12):* la de antes se cierra y lo que llega sigue en otra de la misma emisión (carpeta `…-2`,
con `sigue_a`, la misma hora, el mismo VOD y la misma ancla), también si el grabador se reinició entre medias; al
reconectar vuelve a la de su formato. `indice.json` publica solo la primera (en directo mientras se graba cualquier
parte): la segunda queda guardada, se limpia y se repasa, pero aún no suena (Audio, 20).

**R11 · Con el disco lleno, el grabador no arranca.** `Indice.__init__` escribe `indice.json` sin capturar el fallo
(`grabaciones.py`, `Indice`); systemd lo relanza cada 10 s y `liberar()`, que haría sitio, nunca llega a correr. *Arreglo:*
capturarlo para que el bucle libere (Servidor, 9). *Hecho (2026-12-11, puesto en el servidor el 2026-12-12):* arranca
aunque no pueda escribir, lo que quedó en directo cuenta como terminado para poder borrarlo, el bucle libera antes de
limpiar y `limpiar` solo escribe si borra; lo escrito a medias se borra (`disco.py`, y al arrancar los restos de un
apagado brusco). Con su prueba, también del bucle entero (`main`) con el disco lleno.

**R12 · Si una instalación falla, el actualizador se queda bloqueado hasta que se cierra la app.** `instalando` nunca
vuelve a `false` (`ActualizacionSola.kt:82, 226, 236-243`; el receptor solo avisa, `Actualizador.kt:253-260`): ni se
instala al salir ni responde «Actualizar» en Ajustes, y la cabecera sigue diciendo «se instala al salir». En la tele el
proceso dura días. *Arreglo:* el receptor avisa a `ActualizacionSola` del fallo, que limpia y reintenta en 1 h; la
regla, sin Android y con prueba (Actualizaciones solas, 14).

**R13 · Cierre al abrir un enlace con un vídeo por restaurar** (amplía Revisión, 2). `MainActivity` minimiza o cierra
un fragmento cuyo `commit()` aún no se ha hecho: con el de Xtra falla `PlayerFragment.minimize` (el cierre ya visto);
con el nuestro, `closePlayer` falla por su `findFragmentById(...)!!` (`MainActivity.kt:468-471`, `:987-991`;
`ReproductorEnApp.kt:71`). *Arreglo:* no minimizar ni cerrar un fragmento sin vista (Revisión, 2).

## Media

**R14 · Recuperar una copia de seguridad puede no recuperar nada o machacar la base de datos.** El código es de Xtra
(`SettingsViewModel.kt:454-487`), llamado desde nuestro diálogo (`PantallaAjustes.kt:145-154`): si se elige primero el
archivo de la base, la app se reinicia antes de copiar los ajustes; si solo se elige el de ajustes, la app no se
reinicia y los ajustes en memoria lo pisan al siguiente cambio; y con un proveedor cuyas direcciones no acaban en
«.xml» (sin confirmar), el de ajustes se copia encima de la base. *Arreglo:* leer el nombre real de cada archivo,
ajustes antes que la base, los dos o ninguno, y reiniciar siempre (Revisión, 11). *Hecho (2026-12-12):*
`RecuperarCopia` (nuestro) sustituye a `restoreSettings`: qué archivo es cuál se mira por dentro (la cabecera de SQLite
y el `<map>` de las preferencias), no por el nombre; con uno solo, dos iguales o uno ajeno avisa y no toca nada; copia
los dos junto a los de verdad y luego los pone en su sitio cambiándoles el nombre (no se quedan a medias) y vuelve a abrir la app siempre; con los avisos de directos apagados en la copia, quita su
tarea. Con su prueba (`RecuperarCopiaTest`) y probado en el móvil virtual: elegida primero la base, se recuperan los dos.

**R15 · La descarga de una versión nueva se corta al salir de la app; al volver, otra consulta a GitHub y otra vez de
cero** (`ActualizacionSola.kt:151-164`, `:196-204`). Gasta el cupo de GitHub de toda la casa y datos móviles.
*Arreglo:* recordar la versión encontrada 6 h y que la descarga no dependa de la app abierta (Actualizaciones solas, 15).
*Hecho (2026-12-12):* lo mirado cuenta en cuanto GitHub contesta, y la versión encontrada se recuerda con su enlace; la
descarga va aparte de la vigilancia y no se corta al salir (`tocaDescargar`, con su prueba; tras un fallo, a la hora).
De paso, `teleViendo` ya no retiene la actividad de la tele. Sin probar de punta a punta en un aparato.

**R16 · `MainActivity` (exportada) sigue atendiendo la acción de instalar de Xtra** (`MainActivity.kt:795-809`): otra
app instalada puede hacer que Reswitch abra, con su identidad, pantallas no exportadas. El daño concreto, sin confirmar.
*Arreglo:* quitar esa rama (el nuestro usa `ReceptorInstalacion`, no exportado) (Actualizaciones solas, 16).

**R17 · El permiso del aparato va en la copia de seguridad de Google y al pasar de móvil.** Las reglas de copia meten
todas las preferencias menos `prefs2.xml` (`res/xml/backup_rules.xml`, `data_extraction_rules.xml`), también
`audiovod_tv.xml` (permiso, su `id` y la cuenta); y sin apartado `<device-transfer>`, al pasar a otro móvil va todo,
también la sesión de Twitch. Un móvil restaurado con el viejo en uso: se echan el uno al otro en cada petición (comprobado
en `servidor/puerta.py:179-185`) y gastan el límite de entradas de la casa. *Arreglo:* excluir `audiovod_tv.xml` en los
dos archivos y en `<device-transfer>`, con una prueba que lo vigile (Revisión, 9).

**R18 · La extensión vuelve a entrar en cada petición si el servidor rechaza un permiso recién dado** (`fondo.js:163-166`):
cada trozo, cada pestaña. Acaba gastando el límite de entradas de toda la casa y deja sin entrar a la tele y los
móviles. La app tiene la regla «permiso de menos de un minuto: cuenta como fallo» y `ARQUITECTURA.md` dice que la
extensión hace lo mismo; no la tiene. *Arreglo:* la misma regla, con su prueba (Audio, 18). *Hecho (2026-12-12):* con
`PERMISO_RECIENTE_MS` en `fondo.js` y su prueba (cinco pedidos con 401, una entrada).

**R19 · Sobran en el repositorio público 16 capturas viejas (`capturas/`)** que nada usa, con nombres y caras del chat de
otras personas, un mensaje privado ajeno que salía en un directo e imágenes con derechos. Sin la dirección del servidor
ni la cuenta del usuario. *Arreglo:* quitarlas de git (Revisión, 6).

**R20 · La publicación compila con acciones de GitHub sin fijar en el mismo trabajo que tiene la firma.**
`actions/checkout@v5`, `setup-java@v5` y `gradle/actions/setup-gradle@v4` van por etiqueta (que su dueño puede mover),
con la firma, su contraseña y un permiso de escritura en el mismo trabajo (`publicar.yml:21-28`, `action.yml:19,34`).
Si alguien moviera una etiqueta, podría llevarse la firma o cambiar el APK que se instala solo en todos los aparatos.
Además: ninguna prueba se pasa antes de publicar, no se mira que la etiqueta esté en `main` y la dirección normalizada no
se enmascara en el registro (`publicar.yml:55-60`). *Arreglo:* acciones fijadas por SHA, compilar sin permiso de
escritura y publicar en un trabajo aparte, las pruebas antes de compilar y `::add-mask::` (Revisión, 7).
*Hecho (2026-12-12):* acciones por SHA (el check lo vigila), `checkout` sin credencial guardada, tres trabajos (pruebas
sin secretos; compilar con la firma y solo lectura; publicar con escritura y sin la firma), la etiqueta tiene que estar
en `main` y la dirección, tapada en los registros de GitHub (dentro del APK y de la extensión de la release sigue
estando, como se decidió el 2026-12-08: escondida, no cifrada). Sin lanzar aún en GitHub.

**R21 · El check vigila lo privado mucho menos de lo que dice.** Solo busca el dominio, la IP y el dominio viejo leídos
de `privado/`, y las rutas de archivos privados (`check.ps1:50-99`): no el usuario SSH, claves SSH, tokens, rutas de
este PC, correos ni lo ya preparado con `git add` (`--cached`); sin `privado/` acaba en BIEN con un aviso; y un error de
`git grep` se lee como «nada encontrado» (`:84`). Además da BIEN con `herramientas/vod_1440.py` roto (importa de
`grabador` lo que ahora está en `formatos.py`; el check solo mira la sintaxis) y no mira los `.ps1` que corren cada hora
en los PC. *Arreglo:* esos patrones, `--cached`, MAL sin `privado/` salvo que se pida, importar las herramientas y la
sintaxis de los `.ps1` (Revisión, 8). *Hecho (2026-12-12):* `tools/vigilar_privado.py` (con una prueba por patrón),
MAL sin `privado/` salvo `-SinPrivado` o si `PRIVADO.md` cambia de forma, un fallo de `git grep` es MAL, las
herramientas se importan, los `.ps1` se leen, la versión con partes de menos de 100 y el paquete del APK.

**R22 · El estado del servidor se comprueba en dos sitios** (amplía Revisión, 5): `DatosInicio` (cabecera e Inicio) y
`PantallaAparatos.comprobarServidor` (Ajustes), que en la tele pide el índice otra vez en cada visita y puede decir otra
cosa. `ARQUITECTURA.md` dice que es uno. *Arreglo:* una sola función; la tele pasa a Ajustes lo del `Modelo` (Revisión, 5). *Hecho (2026-12-12):*
`servidorDentro` y `servidorTrasFallo` son la única forma de decir cómo está; la tele guarda el `EstadoDelServidor` en
`DatosInicio.servidor` y su pestaña Ajustes lo enseña sin volver a pedirlo; el indicador de la cabecera sale de
`ReglasInicio.indicador`, con su prueba.

**R23 · El Inicio pide a Twitch unas 4 consultas por grabación en cada recarga entera, todas a la vez; la tele, además,
pide los canales seguidos (hasta 5 páginas) una vez por cada grabación que llega** (`DatosInicio.kt:104-126`,
`TvActivity.kt:59, 126-137`). Con 180 grabaciones, cientos de consultas al abrir; Twitch puede frenarlas y fallar otras
filas, y la última respuesta pisa a las demás. *Arreglo:* pedir solo lo que falta, con un tope de 4 a la vez, y los
seguidos una vez (Revisión, 12). *Hecho (2026-12-12):* `ReglasInicio.quePedir` (con su prueba): el vídeo si falta, los
tramos si no están guardados o, mientras el VOD tiene menos de 48 h (Twitch aún puede silenciar), cada media hora como
mucho; en directo, todo; recién terminada, todo una vez; lo que falló (un VOD ya borrado), no antes de media hora salvo con «Reintentar». Cuatro grabaciones a la vez, una recarga para la anterior, y los seguidos, una vez por
recarga entera, cruzados sin pedir nada (`ReglasInicio.canalesSiguiendo`).

**R24 · Más del reproductor (tele y móvil):** recargar en los últimos 15 s manda el vídeo al principio (la regla de
abrir, aplicada también al recargar, `Reproductor.kt:492`); el motor que se va puede parar el vídeo siguiente si se abre
otro en 240 ms; Play y Pausa del mando y la barra de la notificación se saltan el motor; los botones de la notificación
en un directo saltan al principio de la ventana; Xtra puede cargar su vídeo encima del nuestro si recupera el
reproductor mientras el motor carga (sin confirmar). *Arreglo:* cada uno en el motor, con su prueba (Audio, 17).
*Hecho (2026-12-11 y 2026-12-12):* los cinco primeros con Audio 13 a 16. En el lote 6b, lo que quedaba: la barra y la
velocidad de la notificación pasan por el motor como sus saltos (`MotorServicio.Mandos`, una sola puerta en el servicio
en vez de tres; lo vigila `ReglasMotorTest`); al pasar el servicio de Xtra al motor se para lo que Xtra tenía en marcha
(su carga, el reproductor secundario y la espera de los anuncios); la grabación se busca a la vez que la lista del VOD
en Twitch, así la espera al índice no retrasa el vídeo y los tramos no se cuentan hasta saber si hay grabación; un
fallo del índice que llega cuando el motor ya no espera se apunta igual, y una petición que el motor ya dejó de esperar no se vuelve a esperar (una solo lenta, sí)
(`GuardaIndice`, con su prueba); `AvodMovil` pasa a llamarse `IndiceServidor`.

**R25 · Más del móvil:** tras cerrarse la app por memoria, el vídeo vuelve en la posición y el estado con que se abrió;
lo guardado para volver puede ser «posición 0 y en pausa» (primer guardado antes de cargar, `ReproductorMovil.kt:98-127`);
cada chat de nuestros reproductores deja un oyente que no se quita (`AspectoChat.kt:114-117`, fuga de memoria también
en la tele); en Android 12 o más, salir con el reproductor pequeño abre la ventana flotante (Xtra la apaga al
minimizar; sin confirmar en marcha); cambiar el modo oscuro con un vídeo abierto lo pausa. *Arreglo:* cada uno con su
prueba donde se pueda (Revisión, 13). *Hecho (2026-12-12):* lo guardado para volver no es el 0 de una carga
(`MedioMovil.posicionParaVolver`, con su prueba) y los argumentos del fragmento se ponen al día al salir
(`onSaveInstanceState`: posición, pausa y si estaba grande); el oyente del chat se quita al soltar la lista (lo vigila
`OyentesTest`); la ventana flotante solo entra sola con el reproductor grande (`setAutoEnterEnabled`); y al rehacer la
pantalla (el tema) no se pausa ni se agranda.

**R26 · La extensión:** al cambiar de VOD sin recargar, durante hasta 1 s sigue la sesión del anterior sobre el vídeo
nuevo (`content.js:600-615`, sin confirmar en Chrome); a 1,5× o 2× la grabación suena aguda (`preservesPitch = false`
para toda la velocidad, `content.js:202`); `actualizar.ps1` promete que Chrome sigue con la versión vieja entera hasta
reiniciar, y el `fondo.js` nuevo se lee antes (sin confirmar), y la tarea de cada hora ejecuta el `actualizar.ps1`
bajado sin comprobarlo. *Arreglo:* mirar el VOD en cada `tick`, tono solo con la corrección fina, y comprobar lo de
`actualizar.ps1` en Chrome for Testing (Audio, 19). *Hecho (2026-12-12):* `tick` mira el VOD y el tono se conserva fuera
de 1×, con su prueba (`extension-cambio-vod.test.js`). Comprobado en un Chrome aparte (sin ventana, perfil propio):
con la carpeta cambiada, la ventana de la extensión ya abre la versión nueva; el trabajador de fondo siguió con la
vieja, pero no se consiguió pararlo, así que eso queda sin confirmar. Ahora la versión nueva solo se pone con Chrome
cerrado (con Chrome abierto, espera al lado) y la tarea ejecuta una copia fija del actualizador, con su prueba
(`test_actualizar_extension.py`).

**R27 · `herramientas/vod_1440.py` no arranca desde el grabador 2.0.0, y pone la sesión de Twitch en la línea de
órdenes** (`vod_1440.py:22`, `:45-49`), donde la ve cualquier programa del PC; el grabador ya lo evita. Y
`tools/secreto-servidor.ps1` copia la dirección al portapapeles normal (historial de Win+V). *Arreglo:* arreglarla o
quitarla con lo que la acompaña (`descargar_1440.cmd`, `servir_video.js`); la sesión, en un archivo temporal; el
portapapeles como `secretos-github.ps1` (Revisión, 10). *Hecho (2026-12-12):* arreglada (importa de `formatos`), la
sesión en un archivo temporal que se borra (`conf_sesion` del grabador, la misma para los dos), y los dos scripts del portapapeles con `tools/portapapeles.ps1`. Sin
probar una descarga entera.

## Menor

**R28 · Más de la tele:** «Seguir viendo» enseña la posición de antes al volver de un vídeo (se lee antes de acabar de
guardarla); Atrás durante la animación actúa sobre la pantalla que se va; dos tarjetas con la misma clave de retorno en
el Inicio; el código de entrar con Twitch no caduca; `catch (e: Exception)` que se traga la cancelación; las
miniaturas de la barra, todas en memoria y sin validar la rejilla de Twitch (división por cero si da 0, sin confirmar);
el aviso de la portada se decide distinto que en el móvil (`InicioTele.kt:146-168` frente a `ReglasInicio.aviso`).
*Arreglo:* lo del aviso en `ReglasInicio`; lo demás, uno a uno (Revisión, 12). *Hecho (2026-12-12):* «Seguir viendo»
se pone al día cuando el reproductor acaba de guardar (`escucharRecientes` en el `Modelo`); solo la pantalla de arriba
atiende Atrás (`LocalPantallaActiva`, también en `PilaAnimada`); las tarjetas de directo llevan su fila en la clave; el
código de twitch.tv/activate se cambia por otro a los 25 min; las consultas de la tele usan `DatosInicio.intento` (la
cancelación ya no se toma por un fallo); las miniaturas, solo la hoja que se busca y la siguiente (como mucho 4) y una
rejilla sin sentido no da miniaturas (`VistaPrevia.de`, con su prueba); el aviso en lugar de la portada,
`ReglasInicio.aviso` para los dos.

**R29 · Más de los Ajustes del móvil:** con la lupa, una fila cambiada no se ve cambiada en la pantalla de debajo
(`FilasAjustes.kt:290`, cada fila lee su valor una sola vez); entrar o salir de la cuenta desde nuestros Ajustes hace
`recreate()` en vez del reinicio de Xtra (sin confirmar que se vea la cuenta anterior); «Traducir a» lleva su valor de
fábrica fuera del catálogo; la copia de seguridad no guarda «Audio de mi servidor». *Arreglo:* las filas escuchan las
preferencias; el cambio de cuenta reinicia como Xtra (Revisión, 14). *Hecho (2026-12-12):* las filas leen con
`preferencia`, al día si cambia lo guardado; el cambio de cuenta devuelve `CUENTA_CAMBIADA` y `MainActivity` hace
`restartActivity()`; «Traducir a», «1440p cuando lo haya» y «Actualizar sola» llevan su valor de fábrica en el catálogo
(lo vigila `CatalogoAjustesTest`); «Audio de mi servidor» pasa a las preferencias de Xtra, que van en la copia (se
mueve solo al abrir; lo vigila `CopiaSeguridadTest`).

**R30 · Más del grabador y la puerta:** quitar una cuenta puede no valer hasta reiniciar la puerta si coincide con una
petición (`puerta.py:145` apunta la marca antes de leer; `comun.sh:383-388` deja el archivo un instante sin permiso);
sin canales, bucle de reinicios; se pide `videos/None` al buscar el ancla exacta; dos rellenos pueden pisarse
`info.json`; hasta 2 min sin audio con fallos 5xx antes de reconectar; cuatro escrituras atómicas distintas; volver
atrás no deshace lo nuevo de una actualización (y el comentario de `actualizar.sh:151` lo dice al revés); textos viejos
(«secreto SERVIDOR»). *Arreglo:* uno a uno, con prueba los de la puerta y el ancla (Servidor, 10). *Hecho
(2026-12-11, grabador 2.2.0 y puerta 1.0.1, puestos en el servidor el 2026-12-12):* la puerta solo apunta la marca de
`cuentas.json` si lo ha leído, y las cuentas se escriben con sus permisos puestos antes del cambio; sin canales en
`config.json` el grabador sigue en marcha; el VOD y el relleno leen y escriben siempre en la grabación viva; un relleno
a la vez por carpeta; la lista del directo pide otra dirección tras 3 fallos o 20 s; una sola escritura atómica
(`servidor/disco.py`, con el temporal ya con sus permisos, y una prueba que vigila que no haya otra; también
`quitar_dominio`); volver atrás para la puerta si la trajo la actualización y, al volver otra vez, la deja activada
(las cuentas se quedan: las pone el usuario; con prueba, con `systemctl` de mentira); los textos. Sin confirmar, y muy
improbable: si el directo da la marca en 32 bits (fMP4) y el VOD en 33 (TS) y se empezó a grabar pasada la vuelta, el
ancla exacta quedaría desviada. Las pruebas, en `test_aguante.py` y `test_scripts.py`.

**R31 · Más de la extensión:** el primer trozo se descarta si empieza milésimas antes del segundo 0 (la app tolera
50 ms: dos reglas); `/entrar` y las listas sin plazo; dos plazos de 20 s para la misma descarga; al cerrar la sesión de
Twitch no olvida el permiso (la app sí); el panel dice «Ponlo en el icono…» para «sin servidor», de cuando se escribía
la dirección; `reproductor.js` no mira si Twitch responde con error (Audio, 19). *Hecho (2026-12-12):* cada uno con su
prueba: la regla de colocar trozos, una sola en las dos partes (`ReswitchLogica.colocarTrozos` y `ListasHls.audio`,
con el mismo caso en las dos pruebas); plazo de 15 s en `/entrar` y las listas; el plazo de `content.js` solo por si
`fondo.js` no contesta (25 s); al cerrar la sesión de Twitch se olvida el permiso; el panel usa el texto de
`textoAcceso`; `reproductor.js` reintenta si Twitch contesta con error; y el error de formato ya no se pisa.

**R32 · Código muerto y dos formas de lo mismo:** `grabador.py --servir` y `grabacion_con_hueco.py --servir` (ya no
sirven sin la puerta; los documentos aún los explican); lo de la ruta vieja con la clave en `comun.sh` y
`actualizar.sh` (quitado del servidor el 2026-12-10); `VersionNueva.cancelar`, `escalaFoco`, `anilloFoco(Boolean)`,
`Ico.Enlace`, `AVISO_SIN_SERVIDOR` (solo en pruebas); cinco copias de «pedir el foco con reintentos» en la tele; el
modo combinado monta el acceso al servidor aparte de `AudioServidor`; dos reglas de «cerca del final» (60 s y 15 s);
el nombre de una calidad en dos sitios; dos sitios eligen el tema de Xtra; `CaraMovil` («solo pinta») lee y escribe
Ajustes; `fonttools` en `requisitos.txt` sin usar. *Arreglo:* al tocar cada parte (Revisión, 15). *Hecho en parte
(2026-12-11):* fuera `grabador.py --servir` (los documentos apuntan a `tools/puerta_local.py`), y `primera_marca` ya
no es un segundo camino (usa `audio_de_trozo`); fuera también `tools/grabacion_con_hueco.py --servir`, con una
prueba de que la herramienta arranca.
*Hecho (lote 7a, 2026-12-12):* fuera la ruta vieja con la clave de `comun.sh` y `actualizar.sh` (`--quitar-lo-viejo` y
`--volver-lo-viejo`; solo en el repositorio: el servidor ya no la tiene desde que se publicó la 0.4.0, y la prueba vigila que no
vuelva aunque quede el archivo de la clave), `escalaFoco`, `anilloFoco(Boolean)`, `Ico.Enlace`, `AVISO_SIN_SERVIDOR`
(el texto, en la prueba) y `fonttools`. Las cinco copias de pedir el foco son `pedirFoco`/`intentarFoco`; el modo
combinado pide sus trozos a `AudioServidor.fabricaTrozos`; el nombre de una calidad, `nombreCalidad`; el tema de Xtra lo elige solo
`applyTheme` (también en `AjustesActivity`); y `CaraMovil` pide a `AccionesMovil` lo que lee y guarda en Ajustes.
`VersionNueva.cancelar` se queda: lo usa el botón «Cancelar» de la descarga (la revisión no vio el `::cancelar`). Las
dos reglas de «cerca del final» son ya una (2026-12-12, pregunta 15): el último minuto en todo, `ReglasMotor.cercaDelFinal`
(Revisión, 18).

**R33 · Documentos que no dicen lo que hay:** `ARQUITECTURA.md` (el móvil «reutilizará» `AjustesReproductor` y ya lo
usa; la fila de Ajustes de la tele; `DialogoAjustes`; la fila de la extensión en «Dónde va lo nuevo» sin `fondo.js`,
`servidor.js`, `logica.js`, `listas.js` ni `reproductor.js`; `vod_1440` dada por buena), `HERRAMIENTAS.md` (servir sin
la puerta) y `LEEME.md` (R4). *Arreglo:* reescribirlos (Revisión, 16). *Hecho (lote 7a, 2026-12-12):* lo que quedaba
de `ARQUITECTURA.md` (el móvil ya usa `AjustesReproductor`, `DialogoAjustes` en `FilasAjustes.kt`, la ruta vieja) y de
`HERRAMIENTAS.md` (la ruta vieja), y `tv/AUDIOVOD.md` al día con lo de R32. Del `LEEME.md`, solo lo falso (la dirección
con la clave, «Probar conexión», la dirección a mano y el ajuste fino); reescribirlo para Google Cloud espera la
pregunta 3 (Documentación, 1).

## Lo que ya se sabía

**R1 · No había ninguna prueba automática.** *Hecho (2026-12-07 a 2026-12-11):* pruebas del grabador, de la extensión
y 18 archivos en la app, todas en el check. Lo que falta, R34.

**R2 · Nada vigilaba que la dirección del servidor no se colara en git.**
*Hecho (2c-1):* el check busca el dominio de `privado/servidor.txt`, la IP y el dominio viejo de `privado/PRIVADO.md`.
Lo que aún no vigila, R21.

**R3 · Archivos grandes.** Hoy: `CaraMovil.kt` (1038), `grabador.py` (956), `Pantallas.kt` (923), `Datos.kt` (859),
`PantallaReproductor.kt` (851), `Reproductor.kt` (717), `CatalogoAjustes.kt` (712), `content.js` (642) y
`AjustesActivity.kt` (601). Propuesto en la revisión: `CaraMovil` en controles e información aparte; `grabador.py`
en grabaciones, relleno y grabador; `Pantallas.kt` por pantalla (cabecera, Inicio, Explorar, Buscar, canal, sesión);
`Datos.kt` en modelos, servidor y posiciones; `PantallaReproductor.kt` con las teclas sin Android y la barra, las
opciones y las piezas aparte; `Reproductor.kt` con la elección de pistas y dónde reanudar aparte; `CatalogoAjustes.kt`
con las piezas, lo quitado y el buscador aparte; `content.js` en sonido, memoria y aviso.
*Arreglo:* partirlos al tocarlos, con lo nuevo en archivos propios (Más adelante, 1). Hecho en los lotes 7b y 7c, solo
moviendo. Se quedan enteros (decidido el 2026-12-12) `Reproductor.kt`, `CatalogoAjustes.kt`, el `Repositorio` de
`Datos.kt` y `content.js`: cada uno es una sola clase u objeto (`content.js`, un solo bloque cuya clase `Sesion` usa
directamente lo que comparte el bloque), y partirlo obligaría a abrir lo privado a otros archivos y a cambiar
cómo se nombran sus piezas en toda la app (en el `Repositorio`, además, a tocar archivos de Xtra que lo llaman); eso ya
no sería mover. Lo nuevo que crezca en ellos va a archivos propios.

**R4 · El `LEEME.md` explica un montaje que no se usa** y, desde la puerta, también cosas que ya no existen (la
dirección con la clave, «Probar conexión», `grabador.py --servir`). *Arreglo:* reescribirlo (Documentación, 1).

**R34 · Huecos de pruebas.** Sin prueba: `Actualizador.esMasNueva` (Pruebas, 3; hoy da por iguales `0.5.0-beta` y
`0.5.0`); en el grabador, `procesar` (el centro de la sincronía), `resolver_vod`, `sesion` y el bucle principal; en el
motor, dónde reanudar y si sonar al recargar, qué errores son del servidor y los saltos en directo; en la extensión,
cambiar de VOD sin recargar, la velocidad, la memoria de audio, el interruptor mientras suena y `reproductor.js`,
`listas.js`, `popup.js` y `actualizar.ps1`; en la app, `AjustesMovil.forzar`, las filas `Propio` del catálogo, las
reglas de copia, las teclas del reproductor de la tele y lo que guarda el móvil para volver. Ojo:
`servidor/pruebas/test_scripts.py` corre como root en el servidor durante `actualizar.sh`; una prueba nueva que llegue a
`systemctl` sin uno de mentira tocaría el de verdad. *Arreglo:* cada prueba en el lote que arregla lo suyo (Pruebas, 7).

## El servidor (análisis del 2026-12-08, objetivo «Servidor» 2)

Leído entero `servidor/grabador.py`, `instalar.sh` y `config.ejemplo.json`, y lo que usa el servidor en la app y la
extensión, sin tocar el servidor. Se comprobó, solo mirando, que el grabador del servidor es el del repositorio. Lo
difícil está bien (la sincronía por la marca de tiempo, no duplicar ni perder audio al reconectar, la escritura atómica,
los anuncios descartados, el freno por disco lleno, Caddy sin registro de accesos y sin listar carpetas, la clave de 128
bits). Lo que falta es avisar cuando algo va mal. Las mejoras, de más a menos útil; las elige el usuario:

- **S1 · Si streamlink falla, se pierde el directo entero sin dejar rastro** (`canal.py`, `Canal.streamlink` y `Canal.vuelta`): no se
  anota el error y se reintenta en silencio; streamlink solo se actualiza al reinstalar. Arreglo: anotar el error,
  avisar si un canal lleva 2–3 min en directo sin grabarse y actualizar streamlink cada semana sin directo.
  *Hecho (2026-12-08, sin poner aún en el servidor):* el motivo de cada fallo queda en el registro y en `estado.json`,
  error a los 2,5 min en directo sin grabarse (y se reintenta cada 15 s), streamlink al día cada semana sin directo
  (`actualizar.sh --streamlink`, temporizador).
- **S2 · Sin el VOD, la grabación no la usa nadie** (`canal.py`, `Canal.resolver_vod`; `grabaciones.py`, `Indice.por_repasar`): se busca una sola vez al
  acabar y no al reiniciar. Arreglo: repasar cada 10–15 min las grabaciones de 48–72 h sin `vod_id` o sin ancla exacta.
  *Hecho (2026-12-08):* `Indice.por_repasar()` y `Vigilante.repasar()`, cada 12 min.
- **S3 · No hay un estado que la app y la extensión puedan leer**: solo `journalctl`. Arreglo: un `estado.json`
  (versión, canales, último audio, cortes, errores, GB libres, latido) y enseñarlo (lo que se ve, antes en Design).
  *Hecho el dato (2026-12-08):* `estado.json` cada 30 s. Enseñarlo va en la parte 2b, con Design.
- **S4 · Actualizar el grabador puede cortar un directo y no hay vuelta atrás** (`instalar.sh:111-112`, `79-99`, `34`):
  reinicia siempre, pisa el `Caddyfile` y no guarda el grabador anterior. Arreglo: `actualizar.sh` que se niega con un
  directo en marcha, comprueba la sintaxis, guarda el anterior y recarga Caddy; una `VERSION` en el grabador.
  *Hecho (2026-12-08):* `servidor/actualizar.sh` (y `--volver`), con lo común en `comun.sh`; `VERSION` 2.0.0.
- **S5 · Pruebas del grabador** (Pruebas, 2): `parse_lista`, las tramas TS y fMP4, `Grabacion.anadir`, `Indice.limpiar`.
  *Hecho (2026-12-08):* `servidor/pruebas`, en el check.
- **S6 · Huecos al reiniciar o reconectar**: al parar busca el VOD (hasta 90 s, `:731`, `:540`); al reconectar espera 8
  fallos (`:681-686`). Arreglo: no buscarlo al parar y pedir el enlace en el acto con un 403/404.
  *Hecho (2026-12-08):* con 403/404/410 pide otra dirección en el acto; el VOD se busca aparte y nunca al apagar.
- **S7 · Cambiar canales obliga a reiniciar** (`:796-799`). Arreglo: releer `config.json` sin tocar lo que graba.
  *Hecho (2026-12-08):* `Vigilante.poner()`, cada minuto.
- **S8 · `audiovod://servidor` cambia el servidor sin preguntar** (`GuardarServidorActivity.kt:24-29`, manifiesto
  `:75-91`): cualquier web o app puede hacerlo. Arreglo: preguntar y usar `cambiarServidor()`.
  *Hecho (2b-2b y 2c-1):* pregunta antes, y desde 2c-1 es solo el modo escondido de pruebas: sin BROWSABLE, una web ya
  no puede abrirlo (otra app instalada sí, y entonces pregunta).
- **S9 · La clave pasa por la página de Twitch** (`content.js`): se ve en las herramientas de Chrome. Arreglo: pedirlo
  desde la parte interna de la extensión y quitar el `*` de CORS.
  *En parte (2026-12-08):* la ruta nueva `/audio/` del servidor va sin CORS abierto y con el permiso de cada aparato
  (la puerta); la extensión lo pide todo desde `fondo.js` (2b-2a): la página no ve dirección, permiso ni peticiones.
  *Hecho:* la ruta vieja con la clave se quitó del servidor al publicar la 0.4.0 (con `--quitar-lo-viejo`, una orden
  que ya no existe desde el lote 7a, R32).
- **S10 · Detalles**: forzar a disco antes de renombrar (`:366-370`), no pisar un `info.json` roto (`:450-462`), caché
  larga de los `.aac`, compresión y cabeceras de seguridad en Caddy, la clave de Twitch fuera de la línea de órdenes.
  *Hecho (2026-12-08):* todo lo de la lista; la sesión de Twitch va en un archivo temporal de solo el grabador.

- **S11 · Un hueco de la grabación se pierde para siempre** (idea del usuario, 2026-12-08): un reinicio, una
  actualización, un corte o los anuncios dejan un hueco. Arreglo: rellenarlo con el audio del VOD en curso, que Twitch
  no silencia hasta que acaba el directo.
  *Hecho (2026-12-08):* `Canal.rellenar()` y `Grabacion.huecos()` / `rellenar()`, con su prueba; medido con un
  directo público (sin sesión, unos 11 s de retraso, nada silenciado, mismas marcas). Sin comprobar con un VOD solo
  para suscriptores: si el grabador no lo puede leer, el hueco se queda como estaba.

**Conectarse sin el enlace largo (recomendado):** un código corto de emparejar con QR, como twitch.tv/activate. El
aparato pide el nombre corto del servidor y enseña un código; se aprueba desde un móvil ya conectado; cada aparato
recibe un permiso propio que se puede quitar (Caddy lo comprueba con `forward_auth` contra un servicio pequeño aparte
del grabador, `servidor/api.py`, y sirve igual que hoy en `/d/<permiso>/…`, sin cambiar cómo leen la app y la
extensión). La dirección vieja sigue valiendo hasta que todos los aparatos se pasan solos. Descartadas: la clave de
cuatro palabras (una sola para todos y más débil), el QR con la dirección (la enseña y la tele no tiene cámara) y el
enlace `audiovod://` (no resuelve la tele).
