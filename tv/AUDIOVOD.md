# AudioVOD sobre Xtra

Esta carpeta es [Xtra](https://github.com/crackededed/Xtra) (AGPL-3.0) con dos añadidos:

1. Una interfaz para Android TV, pensada para el mando.
2. El audio del servidor de AudioVOD en los VOD de Twitch que Twitch ha silenciado, con un reproductor nuestro
   (el mismo motor en la tele y el móvil) sobre el servicio de reproducción de Xtra.

Vive dentro del repositorio de AudioVOD como subárbol de git. Nunca se sube nada a Xtra.

El método de trabajo está en `../CLAUDE.md`; lo pendiente, en `../docs/TAREAS.md`; cómo instalar en la tele, en
`../docs/HERRAMIENTAS.md`.

## Dónde está cada cosa

Todo lo propio vive en `app/src/main/java/com/github/andreyasadchy/xtra/tv/`:

| Archivo | Contenido |
|---|---|
| `TvActivity.kt` | Actividad de tele, modelo de datos en memoria y navegación entre pantallas. Al abrirse pone la app en español si en el aparato no se eligió otro idioma (así lo que pinta Xtra, como los avisos del chat, también sale en español) |
| `FilasTele.kt` | Cómo se colocan las filas de tarjetas que se desplazan con el mando: los márgenes de la lámina, el sitio del anillo de foco y `MargenFila`, que avanza de tarjeta en tarjeta sin dejar ninguna cortada |
| `Pantallas.kt` | La cabecera de la tele con sus pestañas, las piezas comunes de sus pantallas (filas, rejillas, tarjetas de VOD, directo y grabación), Siguiendo, Explorar y la página de categoría |
| `InicioTele.kt` | La pestaña Inicio de la tele (`TeleInicio`): la portada (o su aviso) y las filas, con el desplazamiento que deja a la vista la fila de antes al bajar |
| `BuscarTele.kt` | La pestaña Buscar de la tele (`TeleBuscar`): el teclado propio para el mando y los canales encontrados |
| `CanalTele.kt` | La página de un canal en la tele (`TeleCanal`): su directo, los directos anteriores y los clips |
| `SesionTele.kt` | Entrar con Twitch en la tele: el código de twitch.tv/activate, que se renueva solo antes de caducar |
| `DatosInicio.kt` | Los datos del Inicio, los mismos en la tele (`Modelo.inicio`) y el móvil (`ModeloInicioMovil`): grabaciones cruzadas con Twitch, lo que se dice del servidor, «Seguir viendo», directos y vídeos de tus canales y populares |
| `ReglasInicio.kt` | Sin Android, probado en el PC: qué enseña el Inicio (tele y móvil) con esos datos: la portada y su tiempo, lo recuperado, «Sin conexión», la fila de grabaciones, el aviso en lugar de la portada (también el de la tele), el indicador del servidor de la cabecera de la tele, qué pedir a Twitch de cada grabación y los canales de Siguiendo |
| `InicioMovil.kt` | El Inicio del móvil (lámina `MovilInicio`), primera pantalla de la app: su fragmento (`InicioMovilFragment`) en la navegación de Xtra, su modelo con los clips populares y lo que hace con lo de Xtra (abrir vídeos con su reproductor, buscar, Ajustes, entrar con Twitch, la lista entera de populares) |
| `PantallaInicioMovil.kt` | Lo que se ve del Inicio del móvil: la barra de arriba, la portada o el aviso, las filas y Populares. Solo pinta |
| `BarraAbajoMovil.kt` | La barra de abajo del móvil (Inicio, Siguiendo, Explorar, Guardado) en lugar de la de Xtra, que se queda escondida llevando la navegación; y el Inicio como primera pantalla del grafo de Xtra |
| `AjustesTele.kt` | La pestaña Ajustes de la tele: los Ajustes del móvil (`PantallaAjustes`, el mismo catálogo y la misma lógica) pintados para el mando, con las filas grandes y el anillo de foco (`FilaTele`), la pantalla centrada con «‹ Ajustes» (`PantallaDeAjustesTele`) y el foco que vuelve a la fila de la que se salió |
| `PantallaReproductor.kt` | La pantalla del reproductor de la tele (`TeleReproductor` en Design): el vídeo, los controles, las teclas del mando, los avisos, el destello al saltar y el chat al lado. Solo pinta; sus piezas, la barra y el panel de opciones, en los tres siguientes |
| `PiezasReproductor.kt` | Piezas del reproductor de la tele: la rueda de carga, el aviso flotante, el chat de Xtra incrustado (`ChatXtra`) y los botones redondos translúcidos |
| `BarraReproductor.kt` | La barra del tiempo del reproductor de la tele: reloj, leyenda, tramos en dos colores y la miniatura al buscar |
| `OpcionesReproductor.kt` | El panel de Calidad, Audio y Velocidad del reproductor de la tele (`TeleReproOpciones`) |
| `Reproductor.kt` | El motor del reproductor, el mismo en la tele y el móvil (`EstadoReproductor`, sin nada de pantalla), sobre el reproductor del servicio de Xtra: modos de carga, calidades, saltos, tramos, huecos de la grabación y caída del servidor, avisos, posición y, en el móvil, lo que dice la notificación |
| `ReproductorMovil.kt` | El reproductor del móvil (lámina `MovilReproductor`), en lugar de `ExoPlayerFragment` de Xtra para los VOD, directos y clips: su modelo con el motor (`EstadoReproductor` con el aviso del servicio), minimizar, la ventana flotante (lámina `MovilFlotante`: solo audio y pausa con los iconos de trazo de Reswitch), seguir sonando fuera de la app, guardar lo que suena para volver tras cerrarse la app y cerrar. Lo de Android; lo que se ve, en `CaraMovil.kt` |
| `CaraMovil.kt` | Lo que se ve del reproductor del móvil, el armazón: dónde va cada cosa de pie, tumbado, pequeño y en ventana, el vídeo, el reproductor pequeño con su ✕, el error, los avisos y el chat debajo (o al lado tumbado). Los botones, lo de debajo del vídeo y «Calidad y opciones», en los tres siguientes. Solo pinta: lo que lee y guarda en Ajustes lo pide a `AccionesMovil` |
| `ControlesMovil.kt` | Los botones del reproductor del móvil sobre el vídeo (arriba, centro y abajo), de pie y tumbado, con la barra del tiempo y sus tramos. Solo pinta |
| `InfoMovil.kt` | Lo de debajo del vídeo en el móvil de pie (título, canal, insignia, leyenda o «En directo») y las piezas que comparte con los botones (la pastilla, el avatar, la línea del directo). Solo pinta |
| `OpcionesMovil.kt` | La hoja «Calidad y opciones» del reproductor del móvil: calidad, audio de tu servidor y velocidad. Solo pinta |
| `TemaDialogos.kt` | Los diálogos de Xtra que abre el reproductor del móvil (descargar, capítulos, volumen, espectadores), con los colores de Reswitch en claro y oscuro y la letra Inter: los estilos `Reswitch…` de `res/values/audiovod.xml` encima del tema de Xtra |
| `CaraMovilMas.kt` | Lo que la lámina añade a la cara del móvil: la hoja que sube desde abajo (`HojaDeAbajo`, la de «Calidad y opciones» y la de «Más opciones»: de pie hasta 660 de alto; tumbado centrada, de 560 × 380 y sin las barras de Android), la hoja «Más opciones» del menú ⋮, el diálogo «Apagar a una hora» y el destello de los dos toques. Solo pinta |
| `BotonesMovil.kt` | Qué botones, qué menú ⋮ y qué gestos tiene el reproductor del móvil según «Botones del reproductor» de Ajustes (las claves de Xtra), y los textos de «Apagar a una hora». Sin Android, con su prueba |
| `AccionesMovil.kt` | Lo que hacen el menú ⋮ y los botones opcionales del móvil con lo de Xtra tal cual: su `PlayerViewModel` (seguir, guardar, capítulos, buscar el vídeo de un directo), sus diálogos (descargar, espectadores, capítulos, volumen), su temporizador e «Igualar el volumen». También lo que la cara lee y guarda en Ajustes (la forma de la imagen, los dos toques para el chat, el reloj o nuestro diálogo del temporizador). Y `PermisoBloqueo`, el permiso de bloquear la pantalla al acabar el temporizador (también para Ajustes) |
| `ReproductorEnApp.kt` | Lo que `MainActivity` y `ChatFragment` le piden al reproductor del móvil, sea el nuestro o el de Xtra (`PlayerFragment`), y con cuál se abre cada vídeo (`fragmento`) |
| `ChatReproductor.kt` | El chat de Xtra junto al reproductor, el mismo en la tele y el móvil: qué chat se abre para cada vídeo, los datos del VOD que llegan aparte (`extrasVod`) y cómo lo mueve el reproductor en un VOD (`MoverChatVod`) |
| `MedioMovil.kt` | Sin Android, probado en el PC: qué abre el reproductor del móvil con lo que pide Xtra (`PlaybackState` → `Medio`, sin la grabación: la busca el motor) y cuándo se usa el nuestro |
| `ReglasMotor.kt` | Sin Android, probado en el PC: lo que decide el motor (tele y móvil) al cargar, al avanzar y al fallar: adónde salta cada carga, cuándo puede cambiar de audio, de dónde saca la grabación de un VOD (`grabacion`) y qué hace con un fallo (`alFallar`) |
| `AudioServidor.kt` | El audio del servidor en un VOD, el mismo en la tele y el móvil: la grabación (`AudioServidor.preparar`, una vez por vídeo), la maestra de Twitch con nuestra pista y lo que sirve `FuenteAvod` (en cada carga; en el modo combinado, los trozos con el permiso, `fabricaTrozos`), y qué suena en cada momento (`EleccionAudio`, sin Android, con su prueba: huecos, interruptor y caída del servidor) |
| `MotorServicio.kt` | El reproductor único es el del servicio de Xtra: cómo lo construye el servicio según los Ajustes del reproductor (`configurar`) y la conexión del motor con el servicio (`Conexion`), que lo cierra al soltarlo. En el móvil, la notificación del servicio (título, «[canal] · [qué audio suena]» con `CaraReproductor.lineaNotificacion`, al día si cambia: `avisar`) y lo que el servicio le manda al motor en vez de tocar el reproductor (`Mandos`: los saltos de la notificación y de los auriculares, su barra, su velocidad, «Apagar a una hora» y que Xtra lo vuelva a coger) |
| `AjustesReproductor.kt` | Sin Android, probado en el PC: lo que el reproductor hace según sus Ajustes (saltos, velocidades, calidad al empezar, 1440p, pausar solo, pantalla encendida, dónde te quedaste, carga del vídeo, directos y quitar el chat), con los valores de fábrica del catálogo. Lo lee el motor al abrir cada vídeo |
| `AspectoChat.kt` | El chat de Xtra con el aspecto de nuestros reproductores: en la tele (`TeleReproductor`, Inter 15, medido en la escala de la tele, 1280 de ancho como `Lienzo`) y en el del móvil (`MovilReproductor`, Inter con 20 de interlínea para 14, márgenes 12/16); en los dos, nombres en negrita y los resaltes (primera vez, recompensas, menciones) con colores del tema. Lo llama `ChatFragment`; fuera de nuestros reproductores el chat sigue con sus Ajustes |
| `CaraReproductor.kt` | Sin Android, probado en el PC: cómo cuenta el reproductor lo que pasa (tramos recuperados o sin grabación, la leyenda, los avisos y cuánto duran) y el reloj (`reloj`) |
| `Datos.kt` | `Repositorio`: servidor de AudioVOD (índice, info de cada grabación, aparatos), consultas a Twitch a través de Xtra, posiciones y vistos recientemente |
| `Modelos.kt` | Los datos con los que trabaja la app: grabaciones, vídeos, directos, canales, juegos, clips, tramos y lo que se saca de las listas de Twitch |
| `ListasHls.kt` | Sin Android, probado en el PC (`app/src/test`): lista de audio con sus huecos, lista maestra con nuestra pista y la regla de cuándo suena Twitch en un hueco |
| `FuenteAvod.kt` | Fuente de datos que sirve las listas `avod://` y antepone la etiqueta ID3 a cada trozo |
| `IndiceServidor.kt` | Las grabaciones del servidor guardadas unos minutos (`grabaciones`, `conocidas`; las usan el Inicio de la tele y del móvil, el motor al abrir un VOD y «Servidor y aparatos») y, en el móvil, la etiqueta «Audio completo» de las tarjetas de VOD de las listas de Xtra (`etiquetar`). La regla de cuándo se reutiliza o se vuelve a pedir, en `GuardaIndice.kt` (sin Android, con su prueba: cinco minutos; con el servidor caído, un minuto sin pedir; un fallo que llega cuando el motor ya no espera también cuenta; una petición que alguien ya dejó de esperar por lenta no se vuelve a esperar; una solo lenta, sí). Nada del reproductor: el audio del servidor lo decide el motor |
| `CatalogoAjustes.kt` | Interfaz de móvil: todos los Ajustes en un solo sitio, sin Android (lo lee la prueba en el PC): pantallas, bloques y filas, la clave de Xtra de cada una con su valor de fábrica, lo quitado con su valor seguro y el buscador (`buscar`, sin tildes ni mayúsculas) |
| `AjustesActivity.kt` | La actividad de Ajustes del móvil, con `PantallaAjustes` dentro, y el desvío desde los ajustes de Xtra (`desviar`) |
| `PantallaAjustes.kt` | Los Ajustes, nuestros, pintados desde `CatalogoAjustes` (principal y subpantallas): en el móvil, dentro de `AjustesActivity`; en la tele, en la pestaña Ajustes (`AjustesTele.kt`). Con las filas propias (servidor, cuenta, 1440p, actualizar sola, Xtra clásico en la tele, acerca de), lo que sale al buscar (solo el móvil), la copia de seguridad y lo que hacía Xtra al cambiar cada ajuste |
| `RecuperarCopia.kt` | Recuperar la copia de seguridad de Ajustes (la guarda Xtra): qué archivo es cuál se mira por dentro, los dos o ninguno, primero los ajustes y la app se vuelve a abrir siempre. Sustituye a `restoreSettings` de Xtra (sin tocar su archivo); la regla, probada en el PC (`RecuperarCopiaTest`) |
| `AjustesAcciones.kt` | Lo que hacen algunas filas de Ajustes: ordenar las pestañas, el idioma de la traducción del chat, los idiomas descargados y «Buscar versión nueva» (con `Actualizador`) |
| `Pestanas.kt` | Las pestañas de cada pantalla (orden, la que se abre primero, cuáles se ven), leídas y guardadas como Xtra (probado en el PC); las de abajo del móvil, sin «Popular» y sin elegir la primera (Inicio va siempre delante) |
| `FilasAjustes.kt` | Las piezas de los Ajustes: bloque, fila, interruptor, las filas del catálogo con sus diálogos y `FormatoAjustes` (números y velocidades, probado en el PC). En la tele (`LocalAjustesTele`), el bloque y la fila se pintan con las piezas de `AjustesTele.kt` |
| `AjustesMovil.kt` | Al arrancar, devuelve los ajustes quitados a su valor seguro (`forzar`) |
| `TemaReswitch.kt` | El aspecto de Reswitch (Material 3 Expressive en el móvil): las dos paletas (oscura y clara), letra y formas de `docs/DISENO.md`; la tele toma de aquí la oscura |
| `Navegacion.kt` | El movimiento entre pantallas (`PilaAnimada`): entrar, volver y, en el móvil, el atrás predictivo que sigue al dedo (en la tele, la tecla Atrás vuelve sin más) |
| `BarraAjustes.kt` | Cada pantalla de Ajustes del móvil con la barra grande de Material que encoge el título al bajar (`PantallaDeAjustes`), y la lupa con el buscador a pantalla completa (`LupaDeAjustes`, `BuscadorDeAjustes`) |
| `TemaMovil.kt` | Claro u oscuro: la fila «Tema» (Automático, Claro, Oscuro) y la regla que siguen nuestras pantallas y las de Xtra; la tele, siempre oscura (probado en el PC) |
| `Componentes.kt`, `Iconos.kt`, `Tema.kt` | Las piezas de la tele: botones, tarjetas (con `focoDeRetorno`, que devuelve el foco a la que se abrió; `pedirFoco` e `intentarFoco`, la única forma de pedir el foco, también en los diálogos del móvil), el icono redondo de Reswitch (`IconoReswitch`, el dibujo real del icono de la app), el anillo de foco, iconos, los colores (`Col`, sacados de `Reswitch.oscuro`), tipografías y formatos |
| `Depuracion.kt` | Medición de sincronía (sonido y fotogramas) y de los saltos (descargas y cuándo vuelve a sonar) en la tele y el móvil, desactivadas salvo que se pidan por adb |
| `Saltos.kt` | Sin Android, probado en el PC: lo ya visto que guardan los reproductores para volver atrás sin bajarlo otra vez y cuándo se juntan las pulsaciones seguidas (`Juntador`, el del móvil) |
| `Actualizador.kt` | Busca versiones nuevas en las releases de GitHub (solo `Reswitch.apk`, `ARCHIVO_APK`), también con el cupo de su consulta gastado (por la página `releases/latest`, probado en el PC), las descarga (`preparar`) y las instala (`confirmar`) |
| `ActualizacionSola.kt` | La única forma de actualizarse sola, en la tele y el móvil: mira cada 6 horas con la app abierta, descarga y la instala al salir de la app sin preguntar |
| `VersionNueva.kt` | Buscar e instalar a mano una versión nueva con su estado (en la tele y en Ajustes del móvil), dentro del ViewModel de cada uno |
| `GuardarServidorActivity.kt` | El modo escondido de pruebas: otra dirección del servidor con el enlace `audiovod://servidor?url=…` (por adb), que pregunta antes; sin `url`, vuelve a la que trae la app |
| `Puerta.kt` | Entrar en el servidor con la sesión de Twitch de la app y guardar el permiso del aparato; pedir con él (y volver a entrar una vez con 401) |
| `AccesoServidor.kt` | Sin Android, probado en el PC: el origen de la dirección, qué hacer con cada respuesta de la puerta, cuándo reintentar, la lista de aparatos y lo que se dice del servidor |
| `PantallaAparatos.kt` | Interfaz de móvil: «Servidor y aparatos» en Ajustes (estado del servidor, tu cuenta, los aparatos con su papelera y la dirección), y la única forma de decir cómo está el servidor (`servidorDentro`, `servidorTrasFallo`), también para el Inicio |

Recursos propios (fuera de esa carpeta): `res/values/audiovod.xml` (estilo de la etiqueta del móvil y de los diálogos),
`res/drawable/audiovod_insignia.xml` (su fondo), `res/drawable/reswitch_*.xml` (los iconos de trazo de la ventana
flotante y de los saltos de la notificación, de las láminas `MovilFlotante` y `MovilNotificacion`), y `res/drawable/tv_banner.xml` (el cartel de la tele) y
`res/drawable/marca_reswitch.xml` (la marca de la cabecera), que salen de `../tools/iconos/GenerarIconos.java`.

Archivos de Xtra tocados, a propósito pocos:

- `app/build.gradle.kts` y `gradle/libs.versions.toml`: Compose (con Material 3 para el móvil: material3 1.5.0 fijado sobre la BOM), paquete `com.mvrex.reswitch` (hasta la 0.2.3,
  `com.audiovod.tv`), la firma de Reswitch en la versión final (de `../privado/firma/firma.properties` o, en GitHub, de
  sus secretos; sin ella no se empaqueta), versión leída del archivo `VERSION` de la raíz y lo de las pruebas del PC
  (JUnit, `org.json` y `isReturnDefaultValues`). La depuración sigue firmada con `debug-keystore.jks`, la de Xtra.
- `app/src/main/AndroidManifest.xml`: `TvActivity` como entrada desde el inicio de Android TV, el nombre de la app
  («Reswitch», el que enseña Android al instalar y en el inicio del móvil), las actividades y receptores propios y el
  permiso `UPDATE_PACKAGES_WITHOUT_USER_ACTION` (actualizarse sin preguntar).
- `ui/player/ExoPlayerService.kt`: nada del audio del servidor (desde el lote 3 del reproductor único lo decide el
  motor; el reproductor de Xtra, que solo abre lo descargado y lo que el nuestro no sabe abrir, suena como en Xtra).
  La posición donde empieza un VOD sale de `Repositorio.inicio`, como en la tele (`Repositorio.posicion`: la de tu cuenta de Twitch y, si no, la del
  aparato), y `savePosition` y `updateSavedPosition` la mandan también a Twitch con `Repositorio.avisarTwitch`.
  Al construir el reproductor, `Depuracion.preparar` y `Depuracion.vigilar` enganchan las medidas de sincronía y de saltos (solo hacen algo si se activan por adb), y `MotorServicio.configurar` pone la carga, lo último visto (`Saltos.ATRAS_MS`), pausar solo y los saltos según `AjustesReproductor`. `reproductorDelMotor()` da el reproductor a nuestro motor (tele y móvil): en ese modo el servicio no añade la escucha de Xtra ni carga nada, y no activa la sesión multimedia ni enseña aviso salvo que el motor se lo pida (el móvil, con `avisoDelMotor`, más abajo); si Xtra ya lo tenía, el motor para del todo lo de Xtra (temporizadores, aviso, sesión, reproductor secundario); también para lo que Xtra tuviera en marcha (cargar su vídeo, `trabajoStart`, el reproductor secundario y la espera de los anuncios); si luego Xtra vuelve a arrancarlo, avisa al motor (`mandosMotor.perder`, la tele sale del vídeo), recupera su escucha y carga como siempre; al soltarlo el motor (`soltarMotor`) el servicio se cierra. Cada motor lo pide con su conexión como dueño (`reproductorDelMotor(dueno)`, `duenoMotor`): si un vídeo nuestro se abre mientras se cierra el anterior, se para lo del anterior, y el que se va solo lo suelta si sigue siendo suyo (`esDelMotor`, `soltarMotor(dueno)`). `onTaskRemoved` no guarda la posición de Xtra en modo motor. Con nuestro motor, lo que el servicio recibe va a él por `mandosMotor` (`MotorServicio.Mandos`), sin tocar el reproductor: `seekBack` y `seekForward` (los botones de 10 s de la notificación y de los auriculares; el motor junta los toques seguidos), `seekTo` (la barra de la notificación), `onSetPlaybackSpeed` (la velocidad desde la sesión multimedia) y el temporizador (`setSleepTimer`), que pausa con él en vez de guardar la posición de Xtra y vaciar el reproductor; sin el motor, como en Xtra. Con el motor, esos dos botones de la notificación llevan las flechas circulares de Reswitch. Las listas del VOD y del directo se
  piden con `Repositorio.listaVod` y `urlDirecto`,
  como en la tele, y sin los intermediarios contra anuncios de Xtra: piden la lista sin la sesión y Twitch entonces no
  da el 1440p. El código de Xtra de los intermediarios y del `integrity` del VOD se queda sin borrar aunque ya no se
  usa: así el archivo cambia poco y traer novedades de Xtra sigue siendo fácil. Solo afecta al reproductor normal
  (ExoPlayer): el alternativo (`MediaPlayerService`) y las descargas siguen como en Xtra (apuntado en `docs/TAREAS.md`).
- `ui/main/MainActivity.kt` (además de lo de abajo): en `initNavigation`, `BarraAbajoMovil.prepararGrafo` (el Inicio
  nuestro, primera pantalla siempre) y `BarraAbajoMovil.enganchar` (nuestra barra de abajo en `navBarContainer`; la de
  Xtra se queda escondida y sigue navegando). Su manera de elegir la primera pantalla y sus pestañas se quedan sin
  borrar, aunque ya no deciden nada.
- `ui/main/MainActivity.kt` (además de lo de abajo): abre los vídeos con `ReproductorEnApp.fragmento` (el nuestro para
  VOD, directos y clips; el de Xtra para lo descargado y su reproductor alternativo) y pide minimizar, maximizar, cerrar
  y la ventana flotante con `ReproductorEnApp.de`, así trata igual a los dos.
- `ui/chat/ChatFragment.kt` (además de lo de abajo): dentro del reproductor nuestro, pide la posición a su anfitrión
  (`AnfitrionChat`), lo minimiza al abrir un canal, cambia de canal en las incursiones y le dice los espectadores.
- `ui/player/ExoPlayerService.kt` (además de lo de abajo): `avisoDelMotor`, la notificación y la sesión multimedia de
  Xtra también con nuestro motor en el móvil (`MotorServicio.Conexion` con su aviso; en ese modo `channelName` guarda
  «[canal] · [qué audio suena]», lo que enseña la notificación); `igualarDelMotor`, «Igualar el
  volumen» de Xtra (su `DynamicsProcessing`) con nuestro motor, que no lleva la escucha de Xtra.
- `ui/player/PlayerVolumeDialog.kt` y `ui/player/PlayerGamesDialogAdapter.kt`: los diálogos «Volumen» y «Capítulos» de
  Xtra hablan también con nuestro reproductor del móvil (`DialogosDeXtra`), no solo con `PlayerFragment`.
- `ui/download/DownloadDialog.kt` y `ui/player/PlayerGamesDialog.kt`: arman su vista con el contexto del diálogo
  (`TemaDialogos.contexto` y el `inflater` que les llega), así salen con los colores y la letra de Reswitch cuando los
  abre nuestro reproductor; con el de Xtra, como siempre.
- `ui/common/VideosAdapter.kt`, `ui/saved/bookmarks/BookmarksAdapter.kt` y `res/layout/fragment_videos_list_item.xml`:
  la etiqueta «Audio completo» en las tarjetas de VOD, también en las de los guardados (marcadores).
- `ui/settings/SettingsActivity.kt`: al abrirse desde un menú de Xtra, cambia siempre sus ajustes por los nuestros
  (`AjustesActivity.desviar`, que le pasa el encargo de devolver el resultado). Sus pantallas ya no se ven nunca.
- `ui/main/MainActivity.kt`: tras `migrateSettings`, `AjustesMovil.forzar` devuelve los ajustes quitados a su valor
  seguro y `ActualizacionSola.arrancar` se encarga de las versiones nuevas; la llamada a `checkUpdates` de Xtra se quitó
  (su código se queda, sin usar), y también la rama `INTENT_INSTALL_UPDATE` de `handleIntent` (R16: la actividad está
  exportada y abría el `Intent` que le pasara cualquier app; `MainViewModel` y `SettingsViewModel` aún construyen ese
  `Intent` en su actualizador, que no se llama: si una novedad de Xtra lo vuelve a usar, su instalación no haría nada).
  Antes de minimizar y cerrar el reproductor para abrir un
  enlace, o de cambiarlo por uno restaurado, `executePendingTransactions()`: el restaurado podía no tener vista aún y
  `PlayerFragment.minimize` se caía (R13); y `closePlayer` no usa `!!` si no hay fragmento. Y si nuestros Ajustes
  vuelven con `AjustesActivity.CUENTA_CAMBIADA` (se entró o se salió de la cuenta), `restartActivity()`, como al
  cambiar de cuenta desde los de Xtra (R29).
- `res/xml/backup_rules.xml` y `res/xml/data_extraction_rules.xml`: fuera de la copia de Google y del paso a otro móvil
  (`<device-transfer>`, nuevo) el permiso del servidor (`audiovod_puerta.xml`) y la instalación a medias de una versión
  (`reswitch_actualizacion.xml`), además de la sesión de Twitch (`prefs2.xml`), que Xtra ya sacaba de la copia (R17).
  Lo vigila `CopiaSeguridadTest`.
- `ui/chat/ChatFragment.kt`: el chat de un VOD puede pedir la posición a su anfitrión (la actividad de tele o el
  reproductor del móvil). En nuestros reproductores, los nombres van en negrita (`AspectoChat.negrita`); en la tele,
  además, el tamaño de letra y de emotes e insignias es el de su lámina (`letra`, `medida`); y `AspectoChat.preparar`
  pone los márgenes, la separación, la letra Inter y el color de los resaltes, en la tele y en el reproductor del móvil.
  En el resto del móvil, lo de sus Ajustes.
- `util/ContextExtensions.kt`: `applyTheme` toma su tema (su «Oscuro» o su «Claro») de `TemaMovil.temaXtra` en vez de
  sus ajustes de tema, que ya no se ven. Así las pantallas de Xtra siguen la fila «Tema» de Reswitch.
- El icono, sustituido por el de Reswitch con `../tools/iconos/GenerarIconos.java` (nunca a mano):
  `res/drawable/ic_launcher_foreground.xml` y `ic_launcher_monochrome.xml`, `res/drawable/notification_icon.xml`
  (el de las notificaciones), `res/mipmap-*/ic_launcher.png` (Android 7), el color `ic_launcher_background` y
  `res/mipmap-anydpi-v26/ic_launcher.xml`, que toma el primer plano de `drawable`. Los PNG de Xtra
  `ic_launcher_foreground` y `notification_icon` se borraron: al traer novedades de Xtra, si vuelven, se borran.
- `ui/settings/SettingsActivity.kt` y `res/xml/update_preferences.xml`: la dirección de versiones de Xtra apunta a las
  releases de Reswitch (`Actualizador.REPOSITORIO`; en el XML, escrita y vigilada por el check, que no deja ninguna
  dirección de versiones de otro repositorio). Ya no se usan: esas pantallas no se abren y el actualizador de Xtra no
  se llama.

## Compilar

Hace falta Java 21, el SDK de Android con la plataforma `android-37.0` y un `local.properties`
hecho a partir de `local.properties.ejemplo` (solo la ruta del SDK). Las versiones que se publican las
compila GitHub al subir una etiqueta: ver `../docs/HERRAMIENTAS.md`.

```powershell
$env:JAVA_HOME = "<carpeta de Java 21>"; .\gradlew.bat :app:assembleRelease
```

El APK queda en `app/build/outputs/apk/release/app-release.apk`, firmado con la firma de Reswitch: sin
`../privado/firma/` no se compila la versión final (`../docs/HERRAMIENTAS.md`, «La firma de Reswitch»). No lleva
la dirección del servidor de `../privado/servidor.txt` (en GitHub, del secreto `RESWITCH_SERVIDOR`); sin ella, la app
sale sin servidor. Nada privado va a git.

## Traer novedades de Xtra

Desde la raíz del repositorio de AudioVOD (no desde esta carpeta):

```powershell
git fetch xtra; git subtree pull --prefix=tv xtra master --squash
```

Los conflictos, si los hay, estarán en los archivos de Xtra listados arriba.
