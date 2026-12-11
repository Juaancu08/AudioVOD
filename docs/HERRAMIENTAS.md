# Herramientas

Cómo se compila, se comprueba, se publica una versión, se instala y se prueba AudioVOD. Las direcciones y rutas
concretas de esta instalación están en `privado/PRIVADO.md`.

## Lo que hace falta en el PC

- **Java 21** (el 17 no vale). El check lo busca en `%USERPROFILE%\.jdks\ms-21` si no hay `JAVA_HOME`.
- **SDK de Android** en `%LOCALAPPDATA%\Android\Sdk` (o `ANDROID_HOME`), con la plataforma `android-37.0` y build-tools
  36 y 37. Para compilar a mano, `tv/local.properties` hecho a partir de `tv/local.properties.ejemplo` (solo la ruta del
  SDK). Gradle lo trae `tv/gradlew`.
- **Python 3** (el check lee el grabador) y **Node** (el check lee la extensión). Bash, si está (Git Bash), para mirar
  `instalar.sh`.
- **Para las herramientas de 1440p:** un entorno de Python en `herramientas/.venv`:
  `python -m venv herramientas\.venv` y `herramientas\.venv\Scripts\pip install -r herramientas\requisitos.txt`.

## Comprobar

```powershell
powershell -File tools/check.ps1
```

Mira que nada privado va a git, que `VERSION` y la versión de la extensión coinciden, que las acciones de GitHub van
fijadas, que el grabador, las herramientas (Python y PowerShell) y la extensión no tienen errores de sintaxis y que los
iconos son los que genera `tools/iconos/GenerarIconos.java`; pasa las pruebas automáticas y compila la versión final
de la app (con R8), con su firma y su paquete. Acaba en `CHECK: BIEN` o `CHECK: MAL` con lo que ha fallado. `-SinApp`
se salta la app y sus pruebas (menos de un minuto; los iconos sí, así que también necesita Java 21).

**Lo privado** lo busca `tools/vigilar_privado.py` en lo que va a git y en lo que entraría con el próximo commit (los
archivos nuevos sin ignorar y lo preparado con `git add`): la dirección del servidor, su IP, la de casa, el dominio
viejo y el usuario SSH (los lee de `privado/`), claves, tokens, rutas de un PC, correos que no sean anónimos y el nombre
de este equipo. Dice el archivo y el motivo, nunca el dato. Sin `privado/` da MAL; en un equipo que no lo tenga,
`-SinPrivado` busca solo los patrones. Si cambia la forma de `privado/PRIVADO.md` y ya no encuentra la IP o el usuario
SSH (`ssh … usuario@ip`), también da MAL: así no deja de vigilar sin decirlo. La app, con lo compilado ya hecho, tarda poco; desde cero, varios
minutos. Desde Bash:
`powershell.exe -NoProfile -ExecutionPolicy Bypass -File tools/check.ps1`.

**Pruebas automáticas** (las lanza el check):

- **Extensión y herramientas:** `node --test "tools/pruebas/*.test.js"` carga el `content.js` de verdad en un navegador
  simulado (`navegador-simulado.js`: vídeo, audio, Web Audio y servidor de mentira): huecos de la grabación, cada trozo
  en su segundo del VOD y la ventana minimizada (la salida de sonido nunca en silencio absoluto). También prueba
  `tools/medir-sincronia.js` con registros de mentira.
- **App:** `tv/app/src/test` (JUnit, en el PC, sin aparatos): la lista de audio con sus huecos, la lista maestra, la
  etiqueta de tiempo de cada trozo (`ListasHls`, `FuenteAvod`) y qué audio suena en cada momento, huecos y caída
  del servidor incluidos (`EleccionAudio`, el mismo en la tele y el móvil). A mano: `cd tv; .\gradlew.bat :app:testDebugUnitTest` (la variante final no tiene tarea de pruebas).
- **Herramientas:** `python -m unittest discover -s tools/pruebas -p "test_*.py"`: cada herramienta en Python se importa
  de verdad (no basta la sintaxis), `vod_1440` no pone la sesión de Twitch en la orden y `vigilar_privado.py` encuentra
  cada cosa que busca en un repositorio de mentira, sin avisos falsos con lo de Xtra.

## Compilar la app a mano

```powershell
cd tv
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\ms-21"; .\gradlew.bat :app:assembleRelease
```

El APK queda en `tv/app/build/outputs/apk/release/app-release.apk`, firmado con la firma de Reswitch
(`privado/firma/`, ver abajo): sin ella, la versión final no se compila y lo dice. Las de depuración
(`assembleDebug`, paquete `com.mvrex.reswitch.debug`) se firman con `tv/app/debug-keystore.jks`, la de pruebas de Xtra.
No lleva ningún dato privado. Los `*.apk` no van a git.

## La firma de Reswitch

Desde la 0.3.0 la app se firma con una clave propia (paquete `com.mvrex.reswitch`). Android solo instala una versión
nueva encima si lleva la misma firma: **perderla obliga a desinstalar y volver a instalar en todos los aparatos**, con
otro paquete, y Google no deja registrar el paquete sin ella.

- **Dónde vive:** solo en `privado/firma/` (fuera de git; el check vigila que ninguna clave entre) y en los secretos de
  GitHub. `reswitch.jks` es el almacén con la clave; `firma.properties`, su contraseña, para compilar en este PC;
  `huella-sha256.txt` y `reswitch-certificado.pem` son públicos.
- **Crearla (una vez, ya hecho):** `powershell -ExecutionPolicy Bypass -File tools\crear-firma.ps1`, en la ventana del
  usuario: la contraseña la escribe él y no pasa por Claude. No sobrescribe una firma que ya exista.
- **Copia de seguridad:** `privado\firma\reswitch.jks` en un USB o en la nube personal del usuario, y la contraseña en
  su gestor de contraseñas o en papel.
- **GitHub:** `powershell -ExecutionPolicy Bypass -File tools\secretos-github.ps1` deja el almacén copiado para pegarlo
  en Settings → Secrets and variables → Actions como `RESWITCH_ALMACEN`; `RESWITCH_CONTRASENA` la escribe el usuario.
  Sin los dos, la publicación falla y lo dice. GitHub no deja volver a leerlos: si se cambian, se vuelven a pegar. El
  script deja el almacén en el portapapeles sin pasar por su historial (Win+V) ni por la nube.
- **Probar la firma sin publicar:** en `github.com/Mvrex/Reswitch`, Actions → «Probar firma» → Run workflow
  (`.github/workflows/probar-firma.yml`). Compila con los secretos y comprueba la huella; verde si está bien, rojo con
  el motivo si no. No crea release ni guarda el APK. El check hace lo mismo en el PC con `privado/firma/`.
- **La huella pública** está en `tools/huella-firma.txt` (la registrada en Google); si alguna vez cambia la firma,
  se cambia ahí.
- **Google:** el paquete está registrado con la huella SHA-256 en la Android Developer Console del usuario (cuenta
  gratis de distribución limitada, hasta 50 aparatos autorizados). Los aparatos se autorizan en «Devices»: un nombre,
  el código QR escaneado con el propio aparato (o el enlace, que caduca a los 7 días) y el código que da el aparato.
  Por adb se puede instalar siempre sin registrar.
- **En otro PC:** copiar `privado/` entero (lleva la firma).
- **Si se pierde:** no hay forma de recuperarla. Se crea otra con otro paquete y, en cada aparato, se desinstala
  Reswitch y se instala la nueva (como en `docs/MUDANZA.md`). Si solo se pierde `firma.properties` pero se sabe la
  contraseña, se rehace a mano con las líneas `almacen=reswitch.jks`, `alias=reswitch` y `contrasena=…`.

## Publicar una versión

Solo con el sí del usuario: al publicarla, todos los aparatos la ven y se actualizan.

1. Subir el número en `VERSION` y en `extension/manifest.json` (el check falla si no coinciden). El secreto
   `RESWITCH_SERVIDOR` tiene que estar puesto («La dirección del servidor»).
2. En `docs/HISTORIAL.md`, una sección `## X.Y.Z · fecha · título` con lo que cambia para quien la instala. **Es el
   texto de la release:** el flujo la copia tal cual y falla si no la encuentra.
3. Commit y `git push` a `main`: **antes que la etiqueta** (o en el mismo `git push origin main vX.Y.Z`). Una etiqueta
   que no está en `main` no se publica.
4. `git tag vX.Y.Z` y `git push origin vX.Y.Z`.

GitHub lo hace solo (`.github/workflows/publicar.yml`), en tres trabajos, cada uno con lo justo:

1. **probar** (sin secretos, solo lectura): la etiqueta coincide con `VERSION` y está en `main`, y pasan las pruebas
   de la extensión y de la app. Si algo falla, para aquí.
2. **compilar** (la firma y la dirección, sin permiso de escribir en el repositorio): compila la app con la firma de sus
   secretos y comprueba que el APK lleva la firma registrada (`tools/huella-firma.txt`) y el paquete de Reswitch,
   empaqueta la extensión con ese número y deja `Reswitch.apk`, `AudioVOD-extension.zip`, `instalar-extension.cmd` y
   las notas de `docs/HISTORIAL.md` (más un enlace a `LEEME.md`) para el siguiente, guardados un día.
3. **publicar** (puede escribir, no ve la firma): crea la release con esos tres archivos y las notas.

Compilar y comprobar la firma es `.github/actions/compilar`, que comparte con «Probar firma»; preparar Java, el SDK y
Gradle, `.github/actions/preparar`. Si falla, los registros solo se ven con sesión en GitHub; las anotaciones de error
sí se leen sin sesión (`/check-runs/{id}/annotations` de la API).

**Las acciones de otros** (`actions/checkout`, `setup-java`, `setup-node`, `upload-artifact`, `download-artifact`,
`gradle/actions/setup-gradle`) van fijadas por el SHA de su versión, con la versión en un comentario: una etiqueta la
puede mover su dueño y llevarse la firma o cambiar el APK que se instala solo en todos los aparatos. El check da MAL si
alguna va por etiqueta o si un `checkout` deja la credencial guardada. Para subir una de versión, su SHA se saca sin la
API con `git ls-remote --tags https://github.com/<dueño>/<acción>.git` (la línea `^{}` si la hay, que es la del
commit) y se cambia junto con el comentario.

No se vigila la publicación consultando la API de GitHub en bucle desde casa: el cupo sin sesión (60 consultas por hora)
es de toda la conexión, y mientras esté gastado ningún aparato de casa puede buscar versión nueva. Se mira a mano en la
página de la release, de vez en cuando.

Después:

- **App (tele, Chromecast y móvil):** con la app abierta, mira cada 6 horas; la versión nueva se descarga sola y se
  instala al salir de la app, nunca con un vídeo abierto, sin preguntar (Android 12 o más, con el permiso de instalar
  apps; la cabecera de la tele dice «X se instala al salir»). Sin ese permiso o en Android 11, avisa y se actualiza
  desde Ajustes («Buscar versión nueva ahora»).
  Tras instalarse, se vuelve a abrir a mano (Android no deja que se abra sola). La 0.4.0 y anteriores aún no lo hacen:
  la primera versión con esto se pone desde Ajustes o por adb.
- **Extensión:** se pone al día sola con Chrome cerrado (la tarea de Windows, cada 10 minutos); la ventana avisa con
  «Versión X lista» mientras espera. A mano: cerrar Chrome y abrir `instalar-extension.cmd`.

## Instalar en la tele y el Chromecast

Por adb, con la dirección de cada uno de `privado/PRIVADO.md`. **Antes de abrir nada o pulsar teclas, preguntar y mirar
qué hay en primer plano** (`adb -s <aparato> shell dumpsys activity activities | findstr topResumedActivity`).

```powershell
adb -s <aparato> install -r Reswitch.apk
```

```powershell
adb -s <aparato> shell cmd package compile -m speed -f com.mvrex.reswitch
```

La segunda la deja compilada por adelantado para que vaya fluida (se pierde con cada instalación). La dirección del
servidor ya va dentro de la app («La dirección del servidor»): basta con entrar en Twitch.
La app de antes (AudioVOD, `com.audiovod.tv`, hasta la 0.2.3) es otra app para Android: se desinstala a mano
(`docs/MUDANZA.md`). Antes de instalar Reswitch en un aparato nuevo, el paquete tiene que estar registrado en Google
(«La firma de Reswitch»).

## Probar la app

- **Aparatos virtuales:** la tele `audiovod_tv` (Android TV 14, x86) y el móvil `audiovod_movil` (Android 15, Pixel 6,
  x86_64, en español). Se lanzan sin ventana y con la gráfica del PC:
  `emulator -avd <nombre> -no-window -no-audio -gpu host`. Con `-gpu swiftshader_indirect` (dibujo por procesador)
  gastan tres o cuatro veces más procesador: reproduciendo un vídeo, la tele un 34 % frente a un 12 % y el móvil un
  48 % frente a un 13 % (medido el 2026-12-07). Salen como `emulator-5554` o `5556` según lo que haya abierto:
  **identificarlos siempre** con `adb -s <serie> emu avd name` (los de AceFlow no se tocan).
- **Si el móvil virtual arranca sin red** (Xtra no carga nada y `adb shell nc -z -w 4 gql.twitch.tv 443` falla con
  «Network is unreachable»): `adb shell svc wifi disable` y luego `svc wifi enable` lo arreglan.
- **Se apagan en cuanto acaba la prueba** (`adb -s <serie> emu kill`, tras identificarlo): nunca se dejan encendidos.
- **Capturas:** `adb -s <serie> exec-out screencap -p > captura.png`. Si adb dice «unauthorized», la consola del
  emulador sirve igual: `adb -s <serie> emu screenrecord screenshot <carpeta>`. Si no se arregla, arrancar una vez con
  `-wipe-data` (acepta la clave de adb nueva; borra lo instalado).
- **Medir la sincronía** (tele y móvil, `Depuracion.kt`): con una copia compilada sin las líneas que quitan `Log.d`
  en `proguard-rules.pro`, `adb shell setprop log.tag.AudioVODsync DEBUG` y guardar
  `adb logcat -v epoch -s AudioVODsync:D > sync.log`. Hacer sonar el mismo tramo del VOD, unos 20 s, con el audio del
  servidor y con el de Twitch (en la tele, engranaje → Audio → Twitch y volver atrás; en el móvil, quitando el servidor
  en Ajustes). `node tools/medir-sincronia.js sync.log` da el desfase, que debe quedar por debajo de 1 ms. No vale
  comparar el mismo sonido en dos cargas sin más: en los VOD en fMP4 cada carga cuenta el tiempo desde una base que
  cambia entre 16 y 32 ms según el trozo por el que empieza (eso eran los «30 ms» del lote «Audio 3»); la herramienta
  mide el sonido contra los fotogramas de su propia carga.
- **Medir los saltos** (tele y móvil, `Depuracion.kt`, también en la versión final): `adb shell setprop
  log.tag.AudioVODsalto DEBUG` antes de abrir el vídeo y `adb logcat -v time -s AudioVODsalto:I`. Por cada salto anota
  cada pulsación, desde dónde y adónde salta, cada descarga (vídeo de Twitch o audio del servidor, con sus bytes y lo que tardó), y cuándo
  vuelve la imagen y suena, en milisegundos desde el salto. En la tele, con los controles escondidos, las flechas
  saltan 10 s. Las teclas de avance rápido van a la app que tenga Android como reproductor (en la tele virtual, la vieja
  `com.audiovod.tv` si sigue instalada): usar las flechas.
- **En 1440p:** hace falta sesión de Twitch iniciada (con un código en twitch.tv/activate) y el ajuste «Vídeo en 1440p
  (HEVC y AV1)».
- **La tele de verdad es el Chromecast con Google TV** (Android 14, armeabi-v7a, HEVC y AV1), conectado al PC por USB:
  solo instalar en segundo plano; abrir o capturar, preguntando (`CLAUDE.md`). La tele TCL de casa ya no se usa con la
  app (solo hace de pantalla del Chromecast) y la LG (webOS) no la admite.

## Cambiar el icono

El dibujo vive solo en `tools/iconos/GenerarIconos.java` (colores y medidas en la rejilla de 108 del icono de Android).
Se cambia ahí y se lanza desde la raíz con el Java 21: `java tools/iconos/GenerarIconos.java` reescribe los iconos de la
app y de la extensión, y `java tools/iconos/GenerarIconos.java <carpeta>` solo deja en esa carpeta una hoja con todos a
tamaño real, para verlos antes. A mano no se tocan: el check lo vigila.

## Probar una actualización sin publicar nada

Publicar una versión de prueba le llegaría a todos los aparatos, así que se prueba con copias que se hacen pasar por
viejas. Nada de esto va a git: se compila, se copia el APK fuera y se deja todo como estaba (`git diff` vacío).

- **Contra la última release de verdad:** compilar con `VERSION` en un número menor (p. ej. `0.0.9`), desinstalar de la
  tele virtual e instalar esa copia. La tele avisa de la versión publicada y se puede actualizar desde Ajustes.
- **Contra una versión nueva que aún no existe:** compilar la nueva con su número y servirla desde el PC con un
  `latest.json` como el de la API de GitHub (`tag_name` y un `assets` con el APK y su `browser_download_url` en
  `http://10.0.2.2:<puerto>/…`). La copia vieja se compila apuntando `Actualizador.ULTIMA` a ese `latest.json` y con
  `cleartextTrafficPermitted="true"` en `network_security_config.xml`. El servidor de Python (`http.server`) corta las
  descargas grandes hacia el emulador; uno de Node con `createReadStream(...).pipe(res)` va bien.
- **Con el cupo de GitHub gastado:** en la copia vieja, `ULTIMA` a una dirección que da 403 y `ULTIMA_WEB` a una que
  responde 302 con `Location: …/releases/tag/v0.4.1`; el APK se pide junto a ella (`…/releases/download/v0.4.1/
  Reswitch.apk`, que debe responder también a HEAD).
  Abrir la app (tele o móvil, el mismo APK), esperar en `logcat -s AudioVOD` a «está descargada» y pulsar Inicio:
  `dumpsys package com.mvrex.reswitch` debe dar la versión nueva, sin pregunta de Android.
- **Instalador de la extensión sin cupo:** `actualizar.ps1 -Destino <carpeta de pruebas> -Api <da 403> -Web <da 302 a
  …/tag/vX.Y.Z> -Paquete <zip de prueba>`.
- **Extensión:** en un Chrome sin ventana y con perfil propio (`--headless=new --remote-debugging-pipe
  --enable-unsafe-extension-debugging --user-data-dir=<carpeta>`), cargar una copia de `extension/` con la versión
  bajada (`Extensions.loadUnpacked` por el protocolo de depuración), abrir su `popup.html` y leer `#nueva`. Chrome ya no
  admite `--load-extension`. Para entrar con Twitch y lo que pinta en Twitch, la puerta de pruebas
  (`tools/puerta_local.py`, ver «Probar la extensión») con una grabación de prueba, y en la copia de la extensión
  `http://127.0.0.1/*` añadido a `host_permissions` (sin ventana, Chrome no puede enseñar la pregunta del permiso). La
  sesión fingida se pone desde una página de la extensión con `chrome.cookies.set` en `.twitch.tv` (así Chrome avisa del
  cambio como al entrar en twitch.tv; puesta por el canal de depuración, no avisa) y se quita antes de abrir un VOD: con
  ella, Twitch pide iniciar sesión. Así cargada, la extensión no aguanta un `chrome.runtime.reload` ni un reinicio de Chrome (sale «bloqueada»). Para
  probar que Chrome toma una versión nueva de la carpeta al reiniciarse: Chrome for Testing (la versión de pruebas de
  Google, que sí admite `--load-extension`), bajado a una carpeta temporal y borrado al acabar. Allí también se vio que
  `chrome.runtime.reload()` deja la extensión bloqueada, aunque no cambie nada.
- **Instalador de la extensión:** lo automático, `tools/pruebas/test_actualizar_extension.py` (lo lanza el check: el
  PowerShell de Windows sobre carpetas de prueba, sin red y sin tarea, con `-SinTarea` y `-Navegador` para fingir
  Chrome abierto o cerrado). A mano, `extension/actualizar.ps1 -Destino <carpeta de pruebas>` (nunca la carpeta de
  verdad, `%LOCALAPPDATA%\AudioVOD\extension`, de la que carga el Chrome del usuario, ni `-Instalar` sin `-SinTarea`:
  crearía la tarea de verdad); una tarea de prueba, con otro nombre, y se borra al acabar (también su carpeta en el
  Programador de tareas). `instalar-extension.cmd` entero no se lanza en este equipo: abre el Chrome
  del usuario.
- **El permiso de instalar:** una instalación nueva por adb no lo tiene; `adb shell appops set com.mvrex.reswitch
  REQUEST_INSTALL_PACKAGES allow` lo da sin pasar por la pantalla.
- **La firma:** las copias de prueba se compilan con la firma de verdad (`privado/firma/`): así la actualización de
  prueba se instala encima como lo hará la de verdad.

## Una grabación de prueba con un hueco

`python tools/grabacion_con_hueco.py --vod <id> --carpeta <carpeta vacía>` baja los primeros minutos de audio de un
VOD público con el propio grabador y quita un trozo del medio (dice en qué segundos queda el hueco). No toca el servidor
de verdad. Para oírla, esa carpeta con la puerta de pruebas (`tools/puerta_local.py --carpeta <carpeta> --puerto 8787`,
en «Probar la extensión»): la extensión la ve en `http://127.0.0.1:8787` y la tele y el móvil virtuales en
`http://10.0.2.2:8787`, con una copia de la app compilada con
`cleartextTrafficPermitted="true"` en `network_security_config.xml` (sin guardarla en git). Para ver en el registro
qué audio carga cada vez y medir la sincronía, esa copia se compila también sin las líneas que quitan `Log.d` en
`proguard-rules.pro`. Al entrar en un hueco y al salir, la app anota en el registro «hueco en el segundo N: suena
Twitch» y «fin del hueco en el segundo N: suena la grabación».

## Probar la extensión

En `chrome://extensions`, «Cargar descomprimida» con la carpeta `extension/`. El Chrome del usuario es suyo: para
probar, otro perfil de Chrome. La extensión entra en el servidor con Twitch, así que se prueba contra la puerta de
pruebas, que hace en el PC lo mismo que el servidor (Caddy y `puerta.py`) y nunca toca el de verdad:

```powershell
python tools/puerta_local.py --carpeta <carpeta con indice.json> --puerto 8787
```

La carpeta, la de `tools/grabacion_con_hueco.py`. En la extensión, con el modo escondido (Alt+S en
su ventana), la dirección `http://127.0.0.1:8787`. Twitch se finge: con la cookie `auth-token` de twitch.tv a `prueba-yo` entra una cuenta
admitida, con `prueba-otro` una sin acceso, y cualquier otra es una sesión que Twitch no acepta. Con
`--twitch-de-verdad --cuenta <número>` la sesión se comprueba con Twitch y solo entra esa cuenta: para probar con la
del usuario, que la pone él (la sesión no se lee, no se copia y no se guarda). La puerta frena tras 10 entradas en 10
minutos desde la misma IP, como la de verdad: si se repite mucho una prueba, se vuelve a arrancar.

**La app (tele y móvil) contra la misma puerta:** con el modo escondido,
`adb -s <aparato> shell am start -a android.intent.action.VIEW -d "audiovod://servidor?url=http://10.0.2.2:8787"` (y al
acabar, sin `?url=…`, vuelve a la de dentro), con una copia que admita http a
esa dirección (un `domain-config` con `cleartextTrafficPermitted` para `10.0.2.2` en `network_security_config.xml`,
que no va a git: se deshace con `git checkout` en cuanto acaba la prueba, porque dejaría la versión final aceptando
http). La sesión de Twitch solo se manda por https, salvo a `10.0.2.2`, `127.0.0.1` y `localhost`. Con Twitch fingido, la sesión se pone en la copia de depuración (`com.mvrex.reswitch.debug`), que deja
escribir sus preferencias con `run-as`: `GQL_TOKEN2` (`gql_token2` en `prefs2.xml`) a `prueba-yo`, `prueba-hermano` o
`prueba-otro`. Con la cuenta del usuario (`--twitch-de-verdad`), la versión final en la tele virtual: entra él con el
código de twitch.tv/activate, y al acabar se cierra su sesión en la app y se apaga la tele.

## El servidor

Una máquina pequeña de Google Cloud con Ubuntu; dirección, usuario y clave SSH en `privado/PRIVADO.md`. **Está grabando
de verdad:** nada se cambia sin el sí del usuario y nunca durante un directo.

| Para | Orden (en el servidor) |
|---|---|
| Ver qué hace | `sudo journalctl -u audio-vod -f`; su estado, en `estado.json` (junto a `indice.json`) |
| Cambiar canales u opciones | `sudo nano /etc/audio-vod/config.json`: el grabador lo relee solo en un minuto, sin cortar lo que graba |
| Poner un grabador nuevo | Copiar `servidor/` entera (con `pruebas/`) y `sudo bash servidor/actualizar.sh`: se niega con un directo, pasa las pruebas, guarda lo de ahora (grabador, `config.json`, dominios y Caddyfile), pone el grabador, la puerta y Caddy, comprueba que responden y, si algo falla, vuelve solo a todo lo de antes (y para la puerta si la trajo) |
| Poner varias cosas en un solo paso | `sudo bash servidor/actualizar.sh --poner --cuenta <número> <nombre> --cuenta … --quitar-dominio <nombre>`: lo mismo, y en el mismo paso (con la misma vuelta atrás) admite las cuentas y quita los dominios |
| Comprobar que responde | `sudo bash /opt/audio-vod/actualizar.sh --comprobar`: Caddy 2.5 o más, la puerta en marcha, `/audio/` y `/aparatos` sin permiso dan 401 sin caché, y la dirección vieja con la clave sirve mientras exista (y da 404 una vez quitada) |
| Quitar lo viejo (al publicar la versión con la dirección dentro) | `sudo bash /opt/audio-vod/actualizar.sh --quitar-lo-viejo <dominio de DuckDNS>`: quita la dirección con la clave y ese dominio, sin tocar el grabador (vale con directo), comprueba y, si falla, vuelve solo. Para deshacerlo: `--volver-lo-viejo` |
| Ponerlo aunque haya un directo | `sudo bash servidor/actualizar.sh --aunque-haya-directo`, solo con el sí del usuario: el reinicio deja un hueco de unos 15 s que el grabador nuevo rellena con el VOD en curso a los pocos minutos |
| Volver a lo de antes | `sudo bash /opt/audio-vod/actualizar.sh --volver` (con un directo, solo añadiendo `--aunque-haya-directo`): grabador, servicios, `config.json`, cuentas, dominios y Caddyfile de antes de la última actualización; si la puerta la trajo esa actualización, se para (las cuentas se quedan) |
| Que la red no se enfríe entre trozos | `sudo bash /opt/audio-vod/actualizar.sh --red` (`--quitar-red` lo vuelve al valor normal de Linux): sin reiniciar nada, vale con directo. Tras unos segundos sin pedir nada, Linux vuelve a empezar cada conexión despacio y un trozo de audio tras un salto tarda 0,52 s en vez de 0,12-0,2 s. `instalar.sh` ya lo pone |
| Añadir o quitar un dominio | `sudo bash /opt/audio-vod/actualizar.sh --dominio <nombre>` o `--quitar-dominio <nombre>`: reescribe Caddy y lo recarga sin cortar |
| Instalar en una máquina nueva | `sudo bash servidor/instalar.sh <canal> <dominio> [otro dominio]` |

Lo que no se puede probar en este PC (systemd, Caddy de verdad) lo comprueba `actualizar.sh` al ponerlo: si algo
falla, vuelve a lo de antes. Las pruebas del grabador y de lo que hacen los scripts sin systemd están en
`servidor/pruebas` y las pasa el check. Para probar el grabador de verdad en el PC, con un directo público cualquiera:
`python servidor/grabador.py --canal <canal> --carpeta <carpeta>` (con `streamlink` instalado), y para oírlo, esa
carpeta con la puerta de pruebas (`tools/puerta_local.py`, en «Probar la extensión»).

**El dominio propio en Cloudflare.** El servidor pone él mismo su IP en el registro del dominio cada 5 minutos
(`cloudflare_dns.py`). El token lo crea y lo pone el usuario, sin que pase por Claude:

1. En Cloudflare: el icono de la cuenta → *Perfil* → *Tokens de API* → *Crear token* → plantilla *Editar DNS de zona*.
   En *Recursos de zona*: *Incluir* → *Zona específica* → el dominio. *Continuar* y *Crear token*; copiarlo (solo se
   ve una vez).
2. En la página del dominio en Cloudflare, abajo a la derecha, copiar el *ID de zona*.
3. En el servidor: `sudo bash /opt/audio-vod/actualizar.sh --cloudflare`. Pide el nombre del dominio, el ID de zona y
   el token (no se ve al escribirlo); lo guarda en `/etc/audio-vod/cloudflare.json`, solo para root, y prueba en el
   acto que el registro apunta al servidor.

Si el token se pierde o se filtra: borrarlo en Cloudflare, crear otro y repetir el paso 3.

El registro va siempre en «solo DNS» (nube gris), nunca con el proxy de Cloudflare (nube naranja): en España bloquean
las IP de ese proxy durante el fútbol, y así el dominio apunta directo al servidor y no le afecta. Si alguien lo pasa a
naranja, `cloudflare_dns.py` lo vuelve a poner en gris a los 5 minutos (con su prueba).

Opciones de `config.json`: `canales`, `carpeta`, `grabaciones_maximas` (180, entre todos los canales; 0 = no borrar),
`disco_maximo_pct` (90: si el disco llega ahí, se borran las más antiguas hasta bajar), `segundos_por_trozo`,
`segundos_entre_comprobaciones`, `streamlink` y `oauth_token` (opcional: la sesión de Twitch, para grabar sin cortes por
anuncios con una cuenta suscrita o con Turbo; la pone el usuario, nunca Claude).

## La dirección del servidor

Va dentro de la app y de la extensión (`docs/PLAN.md`), nunca en git:

- **Al publicar:** del secreto `RESWITCH_SERVIDOR` de GitHub (`https://dominio`, sin nada detrás). Lo crea el usuario
  en su ventana con `powershell -ExecutionPolicy Bypass -File tools\secreto-servidor.ps1`, que la lee de
  `privado/servidor.txt` y la deja en el portapapeles sin pasar por su historial (Win+V) ni por la nube, como
  `secretos-github.ps1` (los dos con `tools/portapapeles.ps1`), y lo vacía al acabar aunque se corte. Sin él, `publicar.yml` para sin publicar. Si cambia el dominio,
  se cambia en los dos sitios y se publica una versión.
- **En este PC:** `privado/servidor.txt`, una línea. Sin él, la app se compila sin servidor (suena Twitch).
- **Modo escondido de pruebas:** en la app, `audiovod://servidor?url=<dirección>` por adb (pregunta antes; sin `url`,
  vuelve a la de dentro); en la extensión, Alt+S en su ventana (vacía, vuelve a la de dentro). Cada aparato, el suyo.

## Traer novedades de Xtra

Desde la raíz del repositorio (no desde `tv/`). En un clon nuevo, primero el remoto, con la subida anulada para que
nunca se suba nada a Xtra:

```powershell
git remote add xtra https://github.com/crackededed/Xtra.git; git remote set-url --push xtra NO_SUBIR
```

```powershell
git fetch xtra; git subtree pull --prefix=tv xtra master --squash
```
 Los conflictos saldrán
en los archivos de Xtra tocados (`tv/AUDIOVOD.md`).

## Llevar AudioVOD a otro equipo

Clonar `https://github.com/Mvrex/Reswitch` y copiar o rehacer lo que no está en git:

| Qué | Qué hacer |
|---|---|
| `privado/` | Copiar: datos de la instalación, capturas personales y **la firma de Reswitch** (`privado/firma/`). Sin ella no se compila la versión final. |
| Clave SSH del servidor | Copiar (ruta en `privado/PRIVADO.md`). Sin ella no se entra al servidor. |
| `tv/local.properties` | Rehacer desde `tv/local.properties.ejemplo`. |
| Java 21, SDK de Android, Python, Node | Instalar según «Lo que hace falta en el PC». |
| `%USERPROFILE%\.android` | Copiar: los AVD `audiovod_tv` y `audiovod_movil` y la clave de adb (con la misma, la tele no vuelve a pedir permiso). |
| `herramientas/.venv`, `importar/` | Se rehacen (`requisitos.txt`); `importar/` son datos pesados que no hacen falta. |
| Memoria de Claude | `%USERPROFILE%\.claude\projects\…AudioVOD\memory` y `%USERPROFILE%\.claude\CLAUDE.md`. |
| Generados | `tv/app/build`, `tv/build`, `tv/.gradle`: se rehacen compilando. |

La dirección del servidor va dentro de la app y la extensión publicadas: no depende del PC. Para compilar aquí con
ella, `privado/servidor.txt` (se copia con `privado/`).
