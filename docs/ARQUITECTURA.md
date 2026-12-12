# Arquitectura de AudioVOD

El plano: qué partes hay, qué hace cada una, dónde va lo nuevo y qué existe ya. Se reescribe cuando cambia algo de
fondo; lo que se ha hecho va a `docs/HISTORIAL.md`. Los datos concretos de la instalación (dirección, equipos) no van
aquí porque el repositorio es público: están en `privado/PRIVADO.md`.

## La idea

Twitch silencia en los VOD los tramos con música con derechos. Un servidor propio graba **solo el audio** de cada
directo mientras se emite y lo sirve por HTTPS a los aparatos que entran con la cuenta de Twitch de uno de los dos
hermanos. Al ver el VOD, la extensión de Chrome o la app de Android
lo vuelven a poner en su segundo exacto. Solo se recupera lo que se grabó: el grabador tiene que estar encendido durante
el directo.

```
 Twitch (directo) ──► servidor: grabador.py ──► trozos .aac + info.json + indice.json
                       (Google Cloud, Caddy, puerta)  │  https://<dominio>/audio/… (con permiso)
                                                      ▼
 Twitch (VOD) ──────────────────────────────► Chrome: extensión      (pone su <audio> y silencia el vídeo)
                                            └► tele y móvil: app     (añade la grabación como pista de audio)
 GitHub (releases) ──► actualizaciones de la app, de la interfaz de móvil y de la extensión
```

## Las partes

| Parte | Carpeta | Qué hace |
|---|---|---|
| Grabador | `servidor/grabador.py` (la configuración, los canales en marcha y el bucle principal), `servidor/canal.py` (cada canal: grabar, buscar el VOD y rellenar), `servidor/grabaciones.py` (el índice y cada grabación en disco), `servidor/red.py` (lo que se pide a Twitch), `servidor/formatos.py`, `servidor/disco.py` | Vigila los canales de `config.json` (lo relee cada minuto), pide el directo con `streamlink` y guarda el audio en trozos de unos 30 s, con su marca de tiempo original (`formatos.py` lee las listas HLS y los trozos TS y fMP4). Esa marca da la vuelta a las 26,5 h (TS) o a las 24,8 h (fMP4 con `tfdt` de 32 bits): se guarda «desenrollada» (`desenrollar`), en línea recta, también en el relleno y en el ancla exacta. Si el formato del audio cambia a mitad de emisión, sigue en una grabación aparte de la misma emisión (carpeta `…-2`, con `sigue_a`, la misma hora, el mismo VOD y la misma ancla, también tras un reinicio; `indice.json` publica solo la primera, que la app y la extensión aún no saben juntar: Audio 20). Busca el VOD y guarda el ancla, rellena los huecos con el audio del VOD en curso (S11: Twitch no lo silencia hasta que acaba el directo; nunca usa lo `-muted`) y repasa cada 12 min las grabaciones de 72 h sin VOD, sin ancla o con huecos. Mantiene `indice.json` y `estado.json`; guarda las 180 grabaciones más recientes entre todos los canales (`grabaciones_maximas`) y, si el disco llega al 90 % (`disco_maximo_pct`), borra las más antiguas hasta bajar de ahí; nunca una en curso. Deja de guardar si el disco se llena, y arranca aunque no pueda escribir, para llegar a hacer sitio. Sin canales en `config.json` sigue en marcha, esperando a que se añada alguno. Si la lista del directo falla 3 veces o 20 s, pide otra dirección. Escribe siempre entero o nada con `disco.py` (lo usan también la puerta y los scripts). `--migrar-config` pone al día un `config.json` de antes. Lleva su `VERSION`. Para oírlo en el PC, su carpeta con `tools/puerta_local.py`. Pruebas en `servidor/pruebas` (lo que aguanta: `test_aguante.py`). |
| Instalador y actualizador del servidor | `servidor/instalar.sh`, `servidor/actualizar.sh`, `servidor/comun.sh` | `instalar.sh` monta el grabador en un Ubuntu: entorno de Python con `streamlink`, servicios `audio-vod` y `audio-vod-puerta`, temporizadores y Caddy con HTTPS. `actualizar.sh` pone uno nuevo sin cortar un directo, en un solo paso con su vuelta atrás: grabador, `config.json`, puerta, Caddy y, si se piden, cuentas admitidas y dominios quitados; después comprueba que responde (`comprobar_puesta`: Caddy 2.5 o más, la puerta en marcha, `/audio/` y `/aparatos` sin permiso dan 401 sin caché) y, si algo falla, vuelve solo a todo lo de antes: lo que había, repuesto, y la puerta parada si la trajo esa actualización (`volver_sin_preguntar`, en `comun.sh`; las cuentas se quedan: las pone el usuario). Las cuentas se escriben con sus permisos puestos antes del cambio, para que la puerta nunca las encuentre sin poder leerlas. También cambia los dominios y guarda el token de Cloudflare. Lo común, en `comun.sh`. Los dos se niegan con un directo grabándose. |
| La puerta | `servidor/puerta.py` | Cada aparato entra con la sesión de Twitch que ya tiene (`POST /entrar`): se comprueba con Twitch (validate), solo entran las cuentas de `cuentas.json` (por su número), con sesiones de la web o de la app de tele de Twitch, y se descarta sin guardarla; el aparato recibe un permiso propio (se guarda su huella). Caddy le pregunta (`/permiso`) antes de servir cada archivo de `/audio/…`. También la lista de aparatos y quitar uno (`/aparatos`). Servicio `audio-vod-puerta`, solo en 127.0.0.1:8090. |
| Registro del dominio | `servidor/cloudflare_dns.py` | Cada 5 min (temporizador `audio-vod-dns`), deja el registro del dominio propio en Cloudflare con la IP del servidor. Sin token, no hace nada. |
| Extensión de Chrome | `extension/` | La dirección del servidor, en `direccion.js` (vacía en git; la pone `publicar.yml` desde el secreto `RESWITCH_SERVIDOR`, con su permiso en el manifiesto). En las páginas de twitch.tv: `content.js` es el motor del sonido (si el VOD tiene grabación, reproduce un `<audio>` propio igualado al vídeo y silencia el del vídeo con Web Audio) y el aviso que sale unos segundos sobre el vídeo; `reproductor.js`, el botón de Reswitch en los controles con su panel (qué suena, interruptor, ajuste fino, avisos) y los tramos silenciados en la barra; `listas.js`, la marca en las miniaturas con grabación; `logica.js`, lo que tiene lógica de esas dos y dónde va cada trozo (`colocarTrozos`, la misma regla que `ListasHls.audio` de la app, con el mismo caso en las dos pruebas); sus estilos, en `reswitch.css`. La ventana (`popup.html`, `popup.js`) es solo para configurar: bienvenida con «Entrar con Twitch», el estado del servidor y la cuenta, «Esta cuenta no tiene acceso», últimas grabaciones, versión nueva y diagnóstico; Alt+S abre el modo escondido de pruebas (otra dirección, solo en ese Chrome). `fondo.js`, la parte interna, entra en el servidor con la cookie de Twitch de Chrome y es la única que habla con él (con 401 entra otra vez una sola; si el permiso es de hace menos de un minuto, no: cuenta como fallo, como en la app; si se cierra la sesión de Twitch, olvida el permiso): los scripts de la extensión en Twitch le piden índice, estado, info y trozos por mensajes, sin manejar la dirección ni el permiso, y la página de Twitch no ve nada de eso ni las peticiones (S9); también pone el punto del icono mientras no se ha entrado. Lo que tiene lógica de eso, en `servidor.js` (con su prueba). Manifest V3. |
| App de tele y móvil | `tv/` | Xtra (subárbol de git) con lo propio en `tv/app/src/main/java/com/github/andreyasadchy/xtra/tv/`. En la tele abre una interfaz propia para el mando (`TvActivity`); en el móvil, la de Xtra con nuestro Inicio y su barra de abajo, nuestros Ajustes y nuestro reproductor (el mismo motor que la tele). Detalle archivo por archivo en `tv/AUDIOVOD.md`. |
| Herramientas | `herramientas/` | `vod_1440.py` (+ `descargar_1440.cmd`): descarga un VOD en 1440p con el audio completo (la sesión de Twitch va a streamlink en un archivo temporal, con `conf_sesion` del grabador, nunca en la orden); `servir_video.js`: sirve ese vídeo por la red de casa para VLC o Kodi. |
| Publicación | `.github/workflows/publicar.yml`, `.github/workflows/probar-firma.yml`, `.github/actions/compilar`, `.github/actions/preparar`, `instalar-extension.cmd`, `VERSION` | Al subir una etiqueta (que tiene que estar en `main`), GitHub pasa las pruebas de la app y la extensión, mete la dirección del servidor (secreto `RESWITCH_SERVIDOR`) en la app y la extensión, compila, firma con la firma de Reswitch (sus secretos), comprueba la huella (`tools/huella-firma.txt`) y crea la release. La firma está en un trabajo sin permiso de escribir y la release la crea otro que no la ve; las acciones de otros, fijadas por SHA. «Probar firma», lanzado a mano, hace lo mismo sin publicar. `instalar-extension.cmd` baja la extensión de la última release a `%LOCALAPPDATA%\AudioVOD\extension`, guía la primera carga en Chrome y, con `actualizar.ps1 -Instalar`, deja una copia fija del actualizador junto a la carpeta y crea la tarea de Windows «Reswitch\Actualizar la extension», que la lanza cada 10 minutos y al iniciar sesión (GitHub, como mucho una vez por hora). La versión nueva se pone en la misma carpeta solo con Chrome cerrado: con Chrome abierto se deja al lado (`extension-nueva`) con su número en `pendiente.json`, y la ventana dice «Versión X lista» (con Chrome abierto, la extensión lee del disco lo que abre después, como su ventana: comprobado en un Chrome aparte). Chrome la usa al abrirse. La tarea no ejecuta el actualizador que llega con cada versión: quien publicara una versión cambiaría la extensión, pero no lo que corre en Windows (salvo al volver a abrir el instalador, que pone la copia fija del zip, y una vez al pasar desde la tarea vieja, que ejecutaba el de la carpeta). No se recarga sola: `chrome.runtime.reload()` deja bloqueada una extensión descomprimida (comprobado en Chrome for Testing). |
| Firma y dirección | `tools/crear-firma.ps1`, `tools/secretos-github.ps1`, `tools/secreto-servidor.ps1`, `tools/portapapeles.ps1` | Crean la firma de Reswitch (solo en `privado/firma/`) y preparan los secretos de GitHub: la firma y la dirección del servidor (de `privado/servidor.txt`), copiadas al portapapeles sin su historial (`portapapeles.ps1`). Los lanza el usuario. |
| Comprobación | `tools/check.ps1`, `tools/vigilar_privado.py` | Ver `docs/HERRAMIENTAS.md`. `vigilar_privado.py` busca lo privado en lo que va a git. |

## Cómo cuadra el audio (lo esencial)

- Las tramas AAC del directo y del VOD llevan la misma marca de tiempo interna (el audio del VOD puede ir recodificado,
  pero cada trama cae en el mismo sitio: medido el 2026-12-08). **Tiempo del VOD = marca del trozo − ancla.** El ancla (unos 62–64 s) se lee del primer trozo de audio del VOD y se guarda en `info.json`
  (`ancla`, `ancla_exacta`).
- Cada trozo dura unos 32 s (1500 tramas de 1024/48000 s).
- Twitch marca los segmentos silenciados con `muted` en su nombre dentro de la lista del VOD: de ahí salen los «tramos
  silenciados» que se pintan en la barra.
- **Extensión:** un `<audio>` propio, el del vídeo a ganancia 0 con Web Audio, y se mantiene igualado al vídeo.
- **App:** mete la grabación como pista de audio de la propia lista HLS de Twitch (`avod://lista/maestra.m3u8`) y
  antepone a cada trozo `.aac` una etiqueta ID3 PRIV `com.apple.streaming.transportStreamTimestamp` con su marca
  (`FuenteAvod.kt`). Así comparte reloj con el vídeo. Medido en el emulador contra el vídeo (`tools/medir-sincronia.js`):
  menos de 1 ms. En los VOD en fMP4, el audio de cada trozo de Twitch empieza entre 16 y 32 ms después de lo que dice
  la lista, y el reproductor toma la base de cada carga de su primera muestra: dos cargas del mismo VOD cuentan el
  tiempo distinto (vídeo y audio a la vez), y al cambiar de audio en un hueco la posición se mueve esos ms.
- **Extensión en segundo plano:** la salida de Web Audio lleva una señal constante mínima (una millonésima). Si quedara
  en silencio absoluto, Chrome la pasaría a un reloj de ahorro que, con la ventana minimizada, va al 65 % y frena el
  vídeo.

## Los datos

**En el servidor** (rutas genéricas; la máquina, en `privado/PRIVADO.md`):

| Qué | Dónde |
|---|---|
| Código y entorno | `/opt/audio-vod/` (`grabador.py`, `canal.py`, `grabaciones.py`, `red.py`, `formatos.py`, `disco.py`, `cloudflare_dns.py`, `puerta.py`, `comun.sh`, `actualizar.sh`), `/opt/audio-vod/venv`; el grabador anterior, en `/opt/audio-vod/anterior` |
| Configuración | `/etc/audio-vod/config.json`, `/etc/audio-vod/dominios` (uno por línea), `/etc/audio-vod/cloudflare.json` (solo root), `/etc/audio-vod/cuentas.json` (las cuentas de Twitch admitidas, por su número; `actualizar.sh --cuenta`); los aparatos con permiso, en `/var/lib/audio-vod/puerta/aparatos.json` (solo la huella de cada permiso; la puerta solo puede escribir en esa carpeta) |
| Grabaciones | `/var/lib/audio-vod/datos`: `indice.json`, `estado.json` y `<canal>/<fecha>/info.json` con sus trozos `.aac` |
| Servicio y registro | systemd `audio-vod` (`journalctl -u audio-vod`), temporizadores `audio-vod-streamlink` y `audio-vod-dns`, y la puerta `audio-vod-puerta`; Caddy sirve `https://<dominio>/audio/…` solo con permiso, en todos los dominios (la ruta vieja con la clave ya no existe). Lo de antes de la última actualización, para `--volver`, en `/opt/audio-vod/anterior` (grabador, servicios, `config.json`, cuentas, dominios y Caddyfile) |

Formato de `estado.json` (cada 30 s): `{v, version, latido, arranque, gb_libres, sin_espacio, canales: {<canal>:
{en_directo, grabando, ultimo_audio, cortes, sin_grabar_desde, ultimo_error: {t, texto}}}}`.

Formato de `info.json`: `{v, canal, inicio, vod_id, ancla, ancla_exacta, dt, trozos: [[nombre, marca_en_segundos,
n_tramas]], en_directo, actualizado, rellenos}`; `rellenos` son los nombres de los trozos puestos desde el VOD en curso
(y `indice.json` lleva entonces `rellenado_s`, los segundos rellenados).

**En cada aparato Android:** preferencias `audiovod_tv`: `servidor_a_mano` (solo en el modo escondido de pruebas: otra dirección; la que se usa sin ella va dentro de la app, `BuildConfig.RESWITCH_SERVIDOR`; la `servidor` de antes se borra al abrir),
`recientes` (seguir viendo) y `tramos_<vod>` (tramos silenciados en caché); preferencias `audiovod_puerta`: `puerta_*`
(el permiso del aparato para ese servidor, su `id`, la huella de la sesión con la que entró y cómo fue la última
entrada, para Ajustes; ver `Puerta.kt`; hasta la 0.5.0 iban en `audiovod_tv`: al actualizar se pasan solas y, en una instalación nueva, se tiran, porque vienen de la copia de otro aparato). La sesión de Twitch es
la de Xtra (`GQL_TOKEN2`) y no se copia a ningún otro sitio. Ni la sesión, ni el permiso, ni la instalación a medias de
una versión (`reswitch_actualizacion`) van en la copia de seguridad de Google ni al pasar a otro móvil
(`res/xml/backup_rules.xml` y `data_extraction_rules.xml`; lo vigila `CopiaSeguridadTest`).

**En Chrome:** `chrome.storage.local` de la extensión: `servidorAMano` (solo en el modo escondido de pruebas; la `servidor` de antes se borra al instalarse), `acceso`
(`{estado, cuenta, detalle}`: dentro, sin_servidor, sin_permiso, sin_sesion, sin_acceso o error; sin secretos),
`puertas` (`{<origen>: {permiso, id, huella de la sesión, fallo, limite}}`, solo para `fondo.js`; cada servidor el suyo),
`servidorPendiente` (la dirección de pruebas para la que se pidió permiso a Chrome), `activo`, `ajusteMs`, `indicador`, `ultimaVersion`.
La sesión de Twitch no se guarda: se lee de la cookie al entrar.

**En tu cuenta de Twitch:** el punto donde te quedaste en cada VOD (el mismo que guarda la web). La app lo lee al abrir un
VOD y lo manda mientras se ve; ver «Ya existe», «Seguir viendo y posición».

## Por dónde pasa un VOD en la app

1. `DatosInicio.refrescar()` (el Inicio de la tele y el del móvil) pide `indice.json` al servidor (a través de `IndiceServidor`, que lo guarda unos minutos) y lo cruza con los vídeos de Twitch:
   al abrir la app y al volver al Inicio (`DatosInicio.alVolver`: en la tele, de un vídeo o de otra app; en el móvil,
   de otra app, de otra pestaña o de Ajustes): con otra cuenta de Twitch, todo de nuevo; con otro servidor (o
   encendido o apagado), las grabaciones; si no, solo si el índice tiene más de 2 minutos (`refrescarSiViejo`: las
   grabaciones nuevas, sin recargar las filas de Twitch). En el móvil, deslizar hacia abajo lo recarga todo. De cada
   grabación se pide a Twitch solo lo que falta (`ReglasInicio.quePedir`: el vídeo si no se tiene; los tramos si no
   están guardados, o cada media hora como mucho mientras el VOD tiene menos de 48 h, que es cuando Twitch aún silencia;
   todo, si sigue en directo o acaba de terminar; lo que falló, no antes de media hora salvo con «Reintentar»), como mucho 4 grabaciones a la vez. Una recarga para la anterior. En la tele, Siguiendo
   cruza las grabaciones con los canales que sigues, pedidos una vez por recarga entera (`ReglasInicio.canalesSiguiendo`).
2. Al reproducir, `Repositorio.analizarVod()` lee la lista del VOD (calidades y tramos `muted`), `info()` el
   `info.json`, y `listaHls()` arma la lista de audio con los huecos donde no hay grabación (`ListasHls.audio`).
3. `ListasHls.maestraConAudio()` añade esa pista a la lista maestra de Twitch y `FuenteAvod` sirve las listas
   `avod://` y los trozos con su etiqueta ID3.
4. **Un solo reproductor:** el del servicio de Xtra (`ExoPlayerService`), en la tele y en el móvil. Lo construye
   `MotorServicio.configurar` con los Ajustes del reproductor (carga, lo ya visto para volver atrás, pausar solo, saltos).
   La grabación como pista (`AudioServidor.preparar`) y qué suena en cada segundo (`EleccionAudio`: huecos, interruptor
   y caída del servidor) se deciden en un solo sitio para los dos, y dónde empieza un vídeo, en `Repositorio.inicio`.
   Si el VOD llega sin su grabación (la tele, antes de que el Inicio tenga el índice; el móvil, siempre), la busca la
   primera carga del motor en el índice (`ReglasMotor.grabacion`, como mucho 4 s; luego, con lo ya conocido), a la vez
   que pide la lista del VOD a Twitch: los tramos se cuentan cuando se sabe las dos cosas. Adónde
   salta cada carga (al abrir, nunca al último minuto, que cuenta como visto también en «Seguir viendo» y en lo que se manda a Twitch: `cercaDelFinal`, la única regla; al recargar, donde iba), cuándo puede cambiar de audio (con
   el reproductor cargado) y qué hacer si falla (`ReglasMotor.alFallar`: solo un fallo de algo pedido a tu servidor,
   `EleccionAudio.delServidor`, pasa a Twitch hasta el final; otro, como un corte de red, recarga en el mismo punto
   hasta 4 veces, y si sonaba la grabación, después a Twitch) están en `ReglasMotor` (sin Android, con su prueba),
   como qué hace Play/Pausa mientras carga (`alPulsar`). Si el vídeo debe sonar lo guarda el motor (`quiereSonar`:
   Play, pausa, el temporizador, salir con «Seguir sonando» apagado) y cada carga lo respeta (`sonarAlCargar`).
   El reproductor de la tele va en tres piezas, para que luego sirvan de cara de la tele del reproductor único:
   el motor, `EstadoReproductor` (`Reproductor.kt`, sin nada de pantalla), toma el reproductor del servicio al
   conectarse (`MotorServicio.Conexion`; el servicio, en modo motor, no carga nada por su cuenta ni enseña aviso, y se
   cierra al salir del vídeo) y lleva calidades, velocidad, saltos,
   tramos (con su color, `tramosBarra`), avisos y la posición guardada, y lee al abrir cada vídeo los Ajustes del
   reproductor (`AjustesReproductor`, sin Android y probado en el PC, el mismo en la tele y el móvil); `CaraReproductor` (sin Android, probado en el PC)
   decide cómo se cuenta (los tramos recuperados o sin grabación, la leyenda, los avisos y su duración); y
   `PantallaReproductor.kt` solo lo pinta (con sus piezas, la barra y el panel de opciones en `PiezasReproductor.kt`,
   `BarraReproductor.kt` y `OpcionesReproductor.kt`).
5. **En el móvil, el mismo motor con su cara** (desde el lote 2a): `MainActivity` abre los VOD, directos y clips con
   `ReproductorEnApp.fragmento`, que da el nuestro (`ReproductorMovil`, lo de Android: abrirlo, minimizarlo, la ventana
   flotante, seguir sonando fuera y cerrarlo) y su cara (`CaraMovil`, la lámina `MovilReproductor`). El motor
   (`EstadoReproductor`) se conecta al servicio con su aviso (`MotorServicio.Aviso`): en el móvil el servicio enseña
   la notificación y la sesión multimedia de siempre (`avisoDelMotor`), con «[canal] · [qué audio suena]» junto al título
   (`CaraReproductor.audioNotificacion`, al día al cambiar el interruptor o caerse el servidor), y lo que manda (sus
   botones de 10 s y los de los auriculares, su barra, su velocidad y «Apagar a una hora») va al motor
   (`MotorServicio.Mandos`), que es el único que toca el reproductor. El motor avanza en el modelo del fragmento, no en
   la pantalla, así que los huecos se cruzan también sonando fuera. Lo descargado y el reproductor alternativo siguen
   con la pantalla de Xtra (`ExoPlayerFragment`, `MediaPlayerFragment`). Las listas de Twitch (VOD y directo) se piden
   con `Repositorio.listaVod()` y `urlDirecto()`: así sale el 1440p, que Twitch solo da con la sesión y pidiendo
   HEVC/AV1. Los proxies de anuncios de Xtra quedan apagados y escondidos (decisión del usuario en `docs/PLAN.md`).
   Los archivos de Xtra ya no deciden nada del audio del servidor (lote 3 del reproductor único): los huecos, la caída
   del servidor y qué suena se deciden solo en el motor, para la tele y el móvil (una prueba lo vigila).
6. **Huecos de la grabación:** en ellos suena el audio de Twitch y al salir vuelve la grabación, cargando la otra
   lista en el mismo punto (hay un salto corto en cada cambio). La regla, con sus márgenes (3 s antes del hueco,
   0,5 s después), es `ListasHls.enHueco`, y cuándo cambiar lo decide `EleccionAudio`, en `EstadoReproductor.tic`
   (tele y móvil). La extensión lo decide en cada momento por su
   cuenta: sin trozo para ese segundo, devuelve el sonido del vídeo.
7. Si el servidor cae a mitad de vídeo, el vídeo sigue con el audio de Twitch y avisa con
   `CaraReproductor.avisoSinServidor()`, en `Reproductor.kt` (tele y móvil). Un fallo que no es del servidor (la red,
   Twitch) no lo da por caído: recarga en el mismo punto (`ReglasMotor.alFallar`).
8. **Al volver a abrir el móvil tras cerrarse la app**, `ReproductorMovil` guarda cada 10 s lo que suena y por dónde va
   como lo guardaba Xtra (`PlaybackState`), y `MainActivity` lo vuelve a abrir con él, en pausa si lo estaba. Mientras
   carga no guarda el 0 del reproductor sino lo de antes (`MedioMovil.posicionParaVolver`). Si Android cierra la app
   para ahorrar memoria, el fragmento vuelve con sus argumentos, que se ponen al día al salir (`onSaveInstanceState`:
   por dónde iba, la pausa y si estaba grande o pequeño). Al cerrarlo el usuario se borra. Si Android rehace la pantalla
   (cambiar el tema con un vídeo abierto), el vídeo no se pausa. La ventana flotante solo entra sola al salir con el
   reproductor grande. La tele no restaura el reproductor.

## Dónde va lo nuevo

| Si es… | Va en… |
|---|---|
| Una pantalla o pieza de la tele | Su archivo en la carpeta propia de `tv/`; piezas comunes en `Componentes.kt`, colores, letras y formatos en `Tema.kt`, iconos en `Iconos.kt`. Pantalla grande nueva, archivo nuevo, como `InicioTele.kt` o `BuscarTele.kt` (no más líneas en `Pantallas.kt`, que lleva la cabecera, las piezas comunes, Siguiendo y Explorar). |
| Datos de Twitch o del servidor para la app | Un método de `Repositorio` (`Datos.kt`); lo de Twitch, a través de los repositorios de Xtra. Los datos que maneja (`Grabacion`, `Video`, `Directo`…), en `Modelos.kt`. |
| Estado que comparten las pantallas de la tele | `Modelo` (`TvActivity.kt`); lo del Inicio, en `DatosInicio`, compartido con el móvil. |
| Algo del reproductor | Lo que decide el audio del servidor (tele y móvil), en `AudioServidor.kt` con su prueba; cómo se construye el reproductor, en `MotorServicio`; lo que pasa, en `EstadoReproductor` (`Reproductor.kt`); cómo se cuenta (textos, colores de los tramos, la insignia, avisos), en `CaraReproductor.kt` con su prueba; lo que se ve, en `PantallaReproductor.kt` (tele; sus piezas, la barra y las opciones, en `PiezasReproductor.kt`, `BarraReproductor.kt` y `OpcionesReproductor.kt`) y `CaraMovil.kt` (móvil; los botones, lo de debajo del vídeo y «Calidad y opciones», en `ControlesMovil.kt`, `InfoMovil.kt` y `OpcionesMovil.kt`); lo de Android del móvil, en `ReproductorMovil.kt`. |
| Algo del Inicio | Datos, en `DatosInicio`; qué se enseña, en `ReglasInicio` (con su prueba); lo que se ve, en `InicioTele.kt` (tele) y `PantallaInicioMovil.kt` (móvil). |
| Algo de la interfaz de móvil | Pantalla nueva o rediseñada: nuestra, en la carpeta propia, con el aspecto de `docs/DISENO.md`, y sustituye a la de Xtra. Un añadido a una pantalla de Xtra que aún no se ha sustituido: el enganche mínimo en su archivo, llamando a código propio (como `IndiceServidor`), apuntado en `tv/AUDIOVOD.md`. |
| Algo de la extensión | El sonido en la página del VOD, `content.js`; el botón y su panel, `reproductor.js`; las marcas de las miniaturas, `listas.js`; lo que tiene lógica de esas tres, `logica.js` (con su prueba); hablar con el servidor, `fondo.js` con su lógica en `servidor.js`; la ventana, `popup.js` y `popup.html`; ponerse al día, `actualizar.ps1`. |
| Algo del grabador | `grabador.py`, y si cambia la instalación, `instalar.sh` (que debe poder repetirse sin perder nada). |
| Un dato privado de la instalación | `privado/PRIVADO.md`. Nunca en git. |

## Ya existe (no repetirlo)

- **Dirección del servidor:** va dentro de la app y de la extensión, metida al publicar desde el secreto
  `RESWITCH_SERVIDOR` (en este PC, de `privado/servidor.txt`; en la app, `BuildConfig.RESWITCH_SERVIDOR`; en la
  extensión, `direccion.js`). Cuál se usa lo decide `AccesoServidor.direccionEnUso` (app) y
  `ReswitchServidor.direccionEnUso` (extensión): la de dentro, salvo la del modo escondido de pruebas. Ese modo, en la
  app, es el enlace `audiovod://servidor?url=<dirección>` (sin `url`, vuelve a la de dentro), solo por adb, que
  pregunta antes (`GuardarServidorActivity`, S8; `cambiarServidor()` la guarda solo si es un servidor con puerta); en
  la extensión, Alt+S en su ventana. La que se usa es `Repositorio.direccionServidor`, y para pedir,
  `Repositorio.servidor` (`<origen>/audio`): vacía si el interruptor «Audio de mi servidor» (`servidorActivo`, solo en
  los Ajustes del móvil; en las preferencias de Xtra, así va en «Guardar una copia») está apagado. No hay pantalla para escribirla.
- **Entrar en el servidor (app):** `Puerta` entra con la sesión de Twitch de Xtra (`POST /entrar`), guarda el permiso y
  lo pone en todo lo que pide (`Puerta.pedir`, y en el reproductor con `FuenteAvod.Llave`, también en el modo
  combinado de la tele); con 401 entra otra vez una sola (si el permiso es de hace menos de un minuto, no: cuenta
  como fallo), y tras no poder entrar no reintenta en 10 minutos (salvo con «Reintentar» en la tele). Si la sesión de
  Twitch cambia, entra con la nueva; si se cierra, olvida el permiso. La sesión solo viaja por https. Lo que tiene lógica (origen, qué hacer con cada
  respuesta, cuándo reintentar, la lista de aparatos y lo que se dice del servidor: `resumen()`), en
  `AccesoServidor` (con su prueba), lo mismo que la extensión. Lo que se sabe del servidor (`EstadoDelServidor`) se
  calcula solo con `servidorDentro` y `servidorTrasFallo` (`PantallaAparatos.kt`). La tele lo pide una vez, con el
  índice del Inicio (`DatosInicio.servidor`), y lo enseñan su cabecera (`ReglasInicio.indicador`), el Inicio y, sin
  volver a pedirlo, la fila del servidor y «Servidor y aparatos» de su pestaña Ajustes (`AjustesEnLaTele.servidor`). En
  el móvil, Ajustes es otra actividad y lo comprueba al abrirse (`comprobarServidor`): la fila «Audio de mi servidor» y
  «Servidor y aparatos» (estado, cuenta, aparatos con su papelera y la dirección); en su Inicio, «Sin conexión» si
  falla (`ReglasInicio.sinConexion`).
- **Copia de seguridad (Ajustes del móvil):** la guarda Xtra (`SettingsViewModel.backupSettings`: sus ajustes y su base
  de datos); la recupera `RecuperarCopia` (con su prueba): mira por dentro qué archivo es cuál, recupera los dos o
  ninguno (los deja al lado y los pone en su sitio cambiándoles el nombre) y vuelve a abrir la app siempre. El `restoreSettings` de Xtra ya no se usa.
- **Ajustes (móvil y tele):** todos en `CatalogoAjustes` (pantallas, filas, clave de Xtra y valor de fábrica, lo quitado
  con su valor seguro y el buscador); `PantallaAjustes` (`PantallaAjustes.kt`) los pinta con las piezas de
  `FilasAjustes.kt` y `AjustesAcciones.kt` (cada fila, también las hechas a mano, lee lo guardado con `preferencia`, que la tiene al día si
  cambia en otro sitio, como desde la lupa; las filas hechas a mano llevan también su valor de fábrica en el catálogo). Al
  entrar o salir de la cuenta, la app vuelve a empezar como en Xtra (`AjustesActivity.CUENTA_CAMBIADA`). En el móvil, en su actividad; en la tele, la misma pantalla en la pestaña
  Ajustes (`AjustesTele.kt`), con aspecto de tele y sin lo que solo sirve en el móvil (`Requisito.soloMovil`, que
  mira `cumple`; `AjustesTeleTest` vigila con él que salga lo de las láminas de Design). Los ajustes de Xtra ya no
  se abren nunca: sus menús llevan a estos. Un ajuste nuevo va en el catálogo; la prueba `CatalogoAjustesTest` avisa si
  Xtra trae uno que no está.
- **Ajustes del reproductor, en el reproductor:** `AjustesReproductor` (lo pide `Repositorio.ajustesReproductor()`) lee
  del catálogo y de lo guardado los saltos, las velocidades, la calidad al empezar (y guarda la última que se usa), el
  1440p (`codecs`, el único sitio de lo nuestro que lo lee; Xtra lo lee por su cuenta), pausar solo, la pantalla encendida, dónde te quedaste, la carga del vídeo
  y de los directos, y quitar el chat. Lo usan los dos reproductores, el de la tele y el del móvil. Lo que el reproductor de la tele no puede hacer va con `Requisito.MOVIL` en el catálogo (no sale en la
  tele), y las opciones de una elección que allí no sirven, en `Eleccion.soloMovil`. Cuánto salta cada pulsación al
  mantener la tecla: `Saltos.paso`.
- **Reproductor único:** un solo reproductor, el del servicio de Xtra, construido por `MotorServicio.configurar`; la
  tele lo pide con `MotorServicio.Conexion` (si Xtra lo vuelve a coger, la tele sale del vídeo). El audio del servidor
  de un VOD, `AudioServidor` (la grabación una vez; la maestra con nuestra pista y lo que sirve `FuenteAvod`, en cada
  carga), y qué suena en cada momento, `EleccionAudio` (huecos, interruptor y caída del servidor), para la tele y el
  móvil. En el móvil, `ReproductorMovil` con `CaraMovil`; lo que la actividad de Xtra y su chat le piden al
  reproductor (minimizar, cerrar, la ventana flotante), `ReproductorEnApp`, para el nuestro y el de Xtra; qué se abre
  con cada uno, `MedioMovil` (con su prueba). La insignia de arriba, en los dos, `CaraReproductor.insignia`. En el
  móvil, qué botones, qué menú ⋮ y qué gestos salen según «Botones del reproductor», `BotonesMovil` (sin Android, con
  su prueba); lo que hace cada uno con lo de Xtra (su `PlayerViewModel` y sus diálogos de descargar, espectadores,
  capítulos y volumen), `AccionesMovil`; y lo que añade la lámina a la cara (la hoja «Más opciones», el diálogo
  «Apagar a una hora» y el destello), `CaraMovilMas.kt`. El temporizador es el de Xtra: lo lleva la actividad
  (`MainActivity.setSleepTimer`) y, sonando fuera de la app, el servicio (`EstadoReproductor.temporizadorServicio`),
  que al acabar pausa con el motor (`MotorServicio.Mandos.dormir`) en vez de vaciar el reproductor.
- **El Inicio (tele y móvil):** los datos, en `DatosInicio` (grabaciones cruzadas con Twitch, lo que se dice del
  servidor, «Seguir viendo», directos y vídeos de tus canales y populares; la tele lo tiene en `Modelo.inicio`, el
  móvil en `ModeloInicioMovil`), y qué se enseña con ellos, en `ReglasInicio` (sin Android, con su prueba: la portada,
  lo recuperado, «Sin conexión», la fila de grabaciones, el aviso en lugar de la portada en la tele y el móvil, el
  indicador de la cabecera de la tele, qué se pide a Twitch y los canales de Siguiendo). Lo pintan `InicioTele.kt`
  (tele, `TeleInicio`) y `PantallaInicioMovil.kt` (móvil, `MovilInicio`). En el móvil, el Inicio es la primera
  pantalla de la navegación de Xtra (`InicioMovilFragment`), con la barra de abajo nuestra (`BarraAbajoMovil`: Inicio
  y, según «Pestañas de abajo», Siguiendo, Explorar y Guardado, que siguen siendo las de Xtra).
- **El índice de grabaciones (tele y móvil):** `IndiceServidor` guarda el índice del servidor (5 minutos; `grabaciones`,
  `conocidas`; la regla, en `GuardaIndice`, con su prueba: con el servidor caído o colgado no se vuelve a esperar), que usan el Inicio de los dos, el motor al abrir un VOD (`ReglasMotor.grabacion`) y «Servidor y
  aparatos», y en el móvil marca las tarjetas de VOD de Xtra con `etiquetar()`
  (que hay grabación). Qué audio suena lo dicen la insignia y la leyenda del reproductor (`CaraReproductor`) y la
  notificación.
- **Actualizaciones de la extensión:** `actualizar.ps1` (dentro de la extensión; la tarea de Windows lanza su copia
  fija), que también pone la primera copia, la copia fija y la tarea (`-Desde`, `-Instalar`, desde
  `instalar-extension.cmd`); la ventana avisa con «Versión X lista» cuando hay una nueva esperando a que se cierre
  Chrome (`pendiente.json`). Prueba: `test_actualizar_extension.py`. Sin Chrome Web Store (`docs/PLAN.md`). El instalador no da por hecho que la
  extensión está en Chrome por existir la carpeta: siempre enseña cómo comprobarlo y cargarla.
- **Buscar versión (sin depender del cupo de GitHub):** `Actualizador.buscar()` en la app y `ReswitchVersion.buscar()`
  (`extension/version.js`, con `masNueva()`) en la extensión, y `Ultima` en `actualizar.ps1`: primero la consulta de
  GitHub (`api.github.com/…/releases/latest`); si falla (su cupo sin sesión, 60 por hora, es de toda la conexión de
  casa), la página `github.com/…/releases/latest`, que lleva a `/releases/tag/vX.Y.Z` (el APK y el zip tienen nombre
  fijo, así que basta el número); si tampoco, el motivo (`MOTIVO_CUPO`, `MOTIVO_CONEXION`). Pruebas: `BuscarVersionTest`
  y `extension-version.test.js`.
- **Actualizaciones de la app:** una sola forma sola, `ActualizacionSola` (tele y móvil, la arrancan `TvActivity` y
  `MainActivity`): con la app abierta mira cada 6 horas (la única consulta a GitHub) y recuerda la versión encontrada
  con su enlace; si es nueva y Android deja instalar sin preguntar (12 o más, el permiso de instalar y
  `UPDATE_PACKAGES_WITHOUT_USER_ACTION` en el manifiesto), la descarga sin volver a mirar (`tocaDescargar`; tras un
  fallo, a la hora) y sin cortarla al salir de la app (`Actualizador.preparar()`, una sesión de `PackageInstaller` sin
  confirmar, que sobrevive a cerrar la app) y la
  instala al salir de la app (`confirmar()`), nunca con un vídeo abierto (la tele lo dice con `teleViendo`; en el móvil,
  el servicio del reproductor en marcha, que desde el motor único también usa la tele): espera a que se cierre. Girar la pantalla no cuenta como salir. Si
  no deja, avisa (la cabecera de la tele y, en el móvil, un aviso una vez por versión). `Actualizador.enCurso`: las
  descargas en marcha, que la limpieza de sesiones no toca. A mano, `VersionNueva` (Ajustes de la tele y del móvil: buscar, preguntar, descargar; con la descarga ya
  lista, la instala sin bajarla otra vez). `puedeInstalar()`, `pedirPermiso()` y `ReceptorInstalacion` (la pregunta de
  Android que llega en segundo plano se enseña al volver). El actualizador de Xtra ya no se usa. Android no deja que la
  app se vuelva a abrir sola tras actualizarse.
- **Tramos silenciados:** `Repositorio.analizarVod()`, `tramos()`, con caché `tramosEnCache()` / `guardarTramos()`.
  Cómo se cuentan (recuperados o sin grabación, con los huecos de la grabación): `CaraReproductor.tramos`, su leyenda en
  el reproductor y `resumenPortada` en la portada del Inicio, tele y móvil (`ReglasInicio.recuperado`; los huecos, con `DatosInicio.cargarHuecos` y
  `AudioServidor.preparar`, solo de esa); una grabación que no se puede colocar en el VOD no recupera nada.
- **Seguir viendo y posición:** `Repositorio.inicio()` decide dónde empieza un VOD en la tele y el móvil (por el
  principio con «Recordar dónde te quedaste» apagado); `Repositorio.posicion()` da por dónde ibas: lo de tu cuenta de Twitch (como mucho
  3 s de espera) salvo que lo del aparato sea más nuevo, y sin sesión o si no responde, lo del aparato; `guardarPosicion()` lo guarda en el aparato y `avisarTwitch()` lo manda a
  Twitch (cada 30 s, al pausar y al cerrar; nunca el principio ni al acabar), en la tele (`Reproductor.guardar`) y en
  el móvil (`ExoPlayerService`). Las consultas a Twitch y sus reglas, en `PosicionTwitch` (con su prueba).
  «Seguir viendo» del Inicio, tele y móvil (`DatosInicio.recargarRecientes`), une `recientes()` del aparato con `vistosEnTwitch()`; se pone al día en cuanto el reproductor guarda la posición (`Repositorio.escucharRecientes`: en la tele, todo el rato, desde el `Modelo`; en el móvil, con el Inicio debajo) y al volver al Inicio (`recientesDelAparato`).
- **Extensión y servidor:** todo lo del servidor pasa por `fondo.js` (mensaje `{tipo: 'pedir', ruta, bytes}`, que
  entra con Twitch si hace falta y repite una vez con 401; `{tipo: 'entrar'}`, solo desde la ventana). Tras no poder
  entrar, las páginas no reintentan en 10 minutos (el límite de la puerta es por IP), y tras un 429 tampoco la ventana;
  un fallo pasajero no tira el permiso que había, y si Twitch reescribe la cookie con la misma sesión no se vuelve a
  entrar. Lo puro, en `servidor.js`
  (`origen`, `rutaValida`, `estadoServidor`, `textoAcceso`). **Puerta de pruebas en el PC:** `tools/puerta_local.py`.
- **Extensión en la página de Twitch:** el estado del VOD lo publica `content.js` (`window.__reswitch.estado()`); lo
  pintan `reproductor.js` y `listas.js` con la lógica de `logica.js`. Lo que Twitch silenció se lee sin sesión
  (`muteInfo`, con el identificador de la web).
- **Twitch:** canales seguidos, directos (seguidos, populares, por juego), búsqueda, clips, vídeos de un canal, inicio de
  sesión con código (`pedirCodigo()`, `comprobarCodigo()`), todo en `Repositorio`.
- **Piezas de la tele:** `Boton` (principal en morado o secundario), `TarjetaVideo`, `TarjetaCanal`, `TarjetaJuego`,
  `Miniatura`, `IconoReswitch` (la marca de audio completo, con el dibujo real del icono), `InsigniaAudio`,
  `InsigniaDirecto`, `BarraProgreso`, `Entrada` (aparición animada), `Estado`; las filas de Ajustes, `FilaTele`; foco
  con `anilloFoco` (claro y separado, también con esquinas distintas), `pedirFoco` e `intentarFoco` (la única forma de
  pedir el foco, con sus reintentos mientras la pantalla se monta; también los diálogos del móvil), `focoDeRetorno` y `Retorno`
  (volver a la tarjeta de la que se salió); `LocalPantallaActiva` (solo la pantalla de arriba de la pila atiende
  Atrás, también mientras la otra se va); `Texto`, `Col` (los colores de `Reswitch.oscuro`), `Grotesk`, `Inter`,
  `reloj()`, `duracionLarga()`, `diaCorto()`, `cifra()`.
- **Chat de Xtra junto al reproductor (tele y móvil):** qué chat se abre, los datos del VOD que llegan aparte y cómo lo
  mueve el reproductor, en `ChatReproductor.kt`; la tele lo incrusta con `ChatXtra` (`PiezasReproductor.kt`) y el
  móvil con `ChatMovil` (`CaraMovil.kt`), y los dos le dan la posición con `AnfitrionChat`.
- **Aspecto (móvil y tele):** las normas de Material 3 Expressive, en la skill del proyecto
  `.claude/skills/m3-expressive-compose/`, y lo propio de Reswitch encima, en `docs/DISENO.md`. Las dos paletas del móvil
  (oscura y clara), en `TemaReswitch.kt` (`Reswitch.oscuro`, `Reswitch.claro`, `LocalPaleta` para los colores propios);
  los diálogos, con `DialogoAjustes` (`FilasAjustes.kt`). **Claro u oscuro** lo decide solo `TemaMovil` (la fila «Tema», guardada en
  `reswitch_tema`; la tele, siempre oscura): lo usan nuestras pantallas y, con un enganche en `applyTheme`, las de Xtra y la ventana de nuestros Ajustes del móvil
  (`AjustesActivity` llama a `applyTheme`, una sola forma de elegir el tema de Xtra).
- **Movimiento entre pantallas del móvil:** `PilaAnimada` (`Navegacion.kt`), una pila de pantallas con su transición al
  entrar y volver y el atrás predictivo; sus curvas, en `Reswitch.transicion`. Toda pantalla nueva del móvil la usa
  (`docs/DISENO.md`, «Movimiento»). Dentro de una pantalla, los muelles de `MaterialTheme.motionScheme`.
- **Pantallas de Ajustes del móvil:** `PantallaDeAjustes` (`BarraAjustes.kt`), con su barra de título que se encoge, y el
  buscador de la lupa (`LupaDeAjustes`, `BuscadorDeAjustes`), que busca con `CatalogoAjustes.buscar`. Una pantalla
  nueva de Ajustes las usa.
- **Medir la sincronía:** `Depuracion.kt` (tele y móvil, por adb) y `tools/medir-sincronia.js`, que la calcula contra
  el vídeo (ver `docs/HERRAMIENTAS.md`). **Medir los saltos:** también `Depuracion.kt` (cada salto, sus descargas y
  cuándo vuelve a sonar), en la versión final.
- **Saltos con las flechas (tele y móvil):** `Saltos` (con su prueba): los dos reproductores guardan los últimos
  `ATRAS_MS` vistos para volver atrás sin bajarlos otra vez, y saltan con la primera pulsación y juntan solo las
  seguidas (`Saltos.Juntador`, en el motor: la tele, el móvil y los botones de la notificación). En la extensión, `asegurar()`
  (`content.js`) pide primero el trozo del segundo actual y los siguientes cuando ya está, y mientras el vídeo sigue
  buscando no encola otro.
- **Red del servidor:** `poner_red` (`comun.sh`; `actualizar.sh --red`): que una conexión no vuelva a empezar despacio
  tras una pausa, para que el audio llegue deprisa tras un salto.
- **Iconos:** todos (app, cartel de la tele, marca de la cabecera, notificación, icono temático y extensión) salen de
  `tools/iconos/GenerarIconos.java`; el check avisa si alguno no coincide con lo que genera.
- **Pruebas automáticas:** `tools/pruebas` (la extensión, en un navegador simulado, `navegador-simulado.js`; y las
  herramientas en Python, `test_*.py`) y `tv/app/src/test` (la app, en el PC); las lanza el check. **Grabación de prueba con un hueco:** `tools/grabacion_con_hueco.py`.
- **Grabador:** escritura atómica `escribir_atomico()` (`disco.py`, la única del servidor), índice `Indice` (`grabaciones.py`, con `limpiar`, las N más recientes, y `liberar`, por el porcentaje de disco, y
  `por_repasar()` para el repaso), lectura de tramas TS y fMP4 (`formatos.py`, con `desenrollar` para la vuelta de la marca), `resolver_vod()` para el ancla (`canal.py`), lo que se pide a Twitch en `red.py` (`http_get`, `gql`, `conf_sesion`), los
  canales en marcha en `Vigilante` y el estado en `estado()` (`grabador.py`). Trozos de muestra para las pruebas:
  `servidor/pruebas/muestras.py`.
- **Tocar el servidor:** siempre con `actualizar.sh` (nunca a mano): ya mira si hay un directo, guarda lo anterior y
  vuelve solo si falla.

## Reglas que conviene no romper

- **La dirección del servidor va en el APK y en la extensión publicada, nunca en git** (decidido por el usuario,
  `docs/PLAN.md`): llega del secreto `RESWITCH_SERVIDOR` al publicar, y en git `extension/direccion.js` va vacía. Queda
  escondida, no cifrada: la seguridad es la cuenta de Twitch. El check vigila que no entre en git la dirección, la IP,
  el dominio viejo ni el usuario SSH (los lee de `privado/`), ni claves, tokens, rutas de un PC o correos
  (`tools/vigilar_privado.py`).
- **Firma de la app:** la de Reswitch, desde la 0.3.0 (paquete `com.mvrex.reswitch`). Vive solo en `privado/firma/` y en
  los secretos de GitHub, con copia de seguridad del usuario; nunca en git (lo vigila el check). Con otra, Android no
  deja instalar encima y los aparatos no se actualizan; perderla obliga a reinstalar en todos. Registrada con su huella
  en la verificación de desarrolladores de Google. La de pruebas de Xtra (`tv/app/debug-keystore.jks`, pública) solo
  firma las compilaciones de depuración, y firmó la app vieja (`com.audiovod.tv`, hasta la 0.2.3).
- **Número de versión:** el archivo `VERSION` (X.Y.Z) es el de la app y la extensión. La app lo lee al compilar:
  `versionCode = 200000 + X·10000 + Y·100 + Z` y `BuildConfig.AUDIOVOD_VERSION`. Nunca baja. Se bajó una vez, a
  propósito, el 2026-12-06 (de la 1.3.0 a la 0.1.0, decisión del usuario en `docs/PLAN.md`): los aparatos con la 1.x
  se desinstalaron a mano. No se repite.
- **El nombre:** el producto se llama Reswitch (lo que ve el usuario) y la app, por dentro, `com.mvrex.reswitch`.
  El repositorio es `github.com/Mvrex/Reswitch` (2026-12-08; la dirección de antes, en `docs/HISTORIAL.md`, GitHub la
  redirige mientras nadie coja esa cuenta). El archivo de la extensión en la release, la carpeta donde `instalar-extension.cmd` la deja
  (`%LOCALAPPDATA%\AudioVOD`) y lo interno (registros, preferencias `audiovod_tv`, enlaces `audiovod://`) siguen como
  AudioVOD: cambiarlos deja a Chrome con otra extensión sin sus ajustes o rompe los instaladores ya descargados.
- **Nombres fijos en la release:** `Reswitch.apk` (`Actualizador.ARCHIVO_APK`; el check vigila que el flujo lo use),
  `AudioVOD-extension.zip`, `instalar-extension.cmd`, sin número, para que `latest/download/…` funcione. Hasta la 0.2.3
  la app era `AudioVOD-tv.apk`: la app vieja toma cualquier APK, así que avisará de la 0.3.0 y, si se acepta, Android
  instala Reswitch aparte (es otro paquete); la vieja se desinstala a mano (`docs/MUDANZA.md`). La app y la extensión buscan
  versiones en `api.github.com/repos/Mvrex/Reswitch/releases/latest` y en `github.com/Mvrex/Reswitch/releases/latest`: si el repositorio cambia de nombre o de dueño,
  hay que cambiarlo en todas (el check vigila que no quede la dirección vieja).
- **Compose:** BOM `2026.09.00` con material3 `1.5.0` fijado encima (Material 3 Expressive estable). Las BOM más nuevas exigen compileSdk 37.1 y Xtra usa 37. Java 21 para compilar.
- **Xtra:** directos populares con `StreamSort.VIEWER_COUNT`; con orden nulo vuelven vacíos.
- **Versión final:** la app se prueba compilada en `release`, con R8 (`isMinifyEnabled`), que rompe lo que en depuración
  funciona.
- **`tv/` es un subárbol de Xtra:** se trae con `git subtree pull --squash`; los archivos de Xtra tocados están en
  `tv/AUDIOVOD.md` y son donde saldrán los conflictos.
