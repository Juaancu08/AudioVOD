# AudioVOD — dónde nos quedamos

Quien retome el proyecto (persona o asistente) debe leer este archivo entero antes de tocar nada.
El idioma de trabajo es siempre el español.

Los datos concretos de la instalación (dirección del servidor, equipos, rutas de este PC) no están
aquí porque el repositorio es público: están en `privado/PRIVADO.md`, que no va a git y viaja con la
carpeta del proyecto.

## Qué es el proyecto

Twitch silencia en los VOD los tramos con música con derechos. AudioVOD guarda el audio del
directo en un servidor propio y lo vuelve a poner, sincronizado, al ver el VOD. Es para uso
personal: las grabaciones contienen música con derechos y no se comparten.

| Carpeta | Qué es |
|---|---|
| `servidor/` | Grabador en Python que vigila el canal y guarda el audio del directo |
| `extension/` | Extensión de Chrome que pone el audio grabado en la página del VOD |
| `tv/` | App de Android TV y móvil, hecha sobre Xtra |
| `herramientas/` | Descarga de VOD en 1440p y utilidades |
| `capturas/` | Capturas de la app |

La versión es la misma para la app y la extensión y está en el archivo `VERSION`.

## Publicar una versión nueva

1. Cambiar el número en `VERSION` y escribir los cambios en `NOVEDADES.md`.
2. Confirmar en git y subir: `git push`.
3. Crear la etiqueta y subirla: `git tag v1.3.1` y `git push origin v1.3.1`.

GitHub compila solo (`.github/workflows/publicar.yml`) y crea una «release» con `AudioVOD-tv.apk`,
`AudioVOD-extension.zip` e `instalar-extension.cmd`. Luego:

- **App de tele:** avisa en Ajustes y en la barra superior, y se actualiza sola desde ahí.
- **Interfaz de móvil (Xtra):** busca versiones nuevas en la misma release.
- **Extensión:** avisa en su ventana; se actualiza abriendo `instalar-extension.cmd` y pulsando
  recargar en `chrome://extensions`.

El APK se firma con `tv/app/debug-keystore.jks` (la clave de pruebas de Xtra, pública). Si
cambiara, Android no dejaría instalar encima de la versión anterior.

## Repositorio

Repositorio público: `https://github.com/Juaancu08/AudioVOD`, rama `main`. Para seguir en otro
equipo: clonarlo, copiar la carpeta `privado/` y crear `tv/local.properties` a partir de
`tv/local.properties.ejemplo`.

`tv/` es Xtra (`https://github.com/crackededed/Xtra`, AGPL-3.0) con nuestros cambios encima, metido
como subárbol de git. Para traer novedades de Xtra, desde la raíz:

```powershell
git remote add xtra https://github.com/crackededed/Xtra.git
git fetch xtra; git subtree pull --prefix=tv xtra master --squash
```

Nunca se sube nada a Xtra.

## El servidor

- Una máquina pequeña en Google Cloud con Ubuntu. La dirección y el acceso están en `privado/PRIVADO.md`.
- Código en `/opt/audio-vod/grabador.py`, servicio systemd `audio-vod`.
- Configuración en `/etc/audio-vod/config.json`; clave de acceso en `/etc/audio-vod/clave`.
- Datos en `/var/lib/audio-vod/datos`: `indice.json` y `<canal>/<fecha>/info.json` más trozos `.aac`.
- Se sirve en `https://<dominio>/<clave>/…`. Esa dirección con su clave da acceso a las grabaciones:
  no se escribe en el repositorio, en capturas ni en sitios públicos.
- `LEEME.md` todavía explica el montaje en Oracle Cloud, que no se usó. Está sin actualizar.

## Cómo funciona la sincronía (lo esencial)

- Las tramas AAC del directo y del VOD son las mismas, con la misma marca de tiempo interna.
  Tiempo del VOD = marca del trozo − ancla. El ancla (unos 62–64 s) se lee del primer trozo de
  audio del VOD y se guarda en `info.json` (`ancla`, `ancla_exacta`).
- Formato de `info.json`: `{v, canal, inicio, vod_id, ancla, ancla_exacta, dt, trozos:[[nombre, marca_en_segundos, n_tramas]], en_directo, actualizado}`.
  Cada trozo dura unos 32 s (1500 tramas de 1024/48000 s).
- Twitch marca los segmentos silenciados con `muted` en el nombre dentro de la lista del VOD.
  De ahí salen los «tramos silenciados» que se pintan en la barra.
- **Extensión**: reproduce un `<audio>` propio, silencia el del vídeo con Web Audio (ganancia 0)
  y lo mantiene igualado con el vídeo.
- **App de tele y móvil**: mete la grabación como pista de audio de la propia lista HLS de Twitch
  (`avod://lista/maestra.m3u8`) y antepone a cada trozo `.aac` una etiqueta ID3 con su marca original.
  Así comparte reloj con el vídeo. Medido en el emulador: menos de 0,5 ms respecto al audio de Twitch.

## La app (`tv/`)

- Todo el código propio está en `tv/app/src/main/java/com/github/andreyasadchy/xtra/tv/`.
  Más detalle en `tv/AUDIOVOD.md`.
- La dirección del servidor **no** va dentro del APK. La app la pide (Ajustes → Servidor de
  grabaciones) y la guarda en el dispositivo. En el móvil se puede copiar y compartir con
  «AudioVOD: servidor». Por adb:
  `adb shell am start -a android.intent.action.VIEW -d "audiovod://servidor?url=<dirección>"`.
- La sesión de Twitch se inicia con un código en twitch.tv/activate. Para ver en 1440p hace falta
  sesión iniciada y el ajuste «Vídeo en 1440p (HEVC y AV1)» activado.

### Compilar en local

1. Java 21 (el 17 no vale) y el SDK de Android con la plataforma `android-37.0` y build-tools 36 y 37.
2. Crear `tv/local.properties` a partir de `tv/local.properties.ejemplo` (solo la ruta del SDK).
3. Con `JAVA_HOME` apuntando al Java 21: `./gradlew.bat :app:assembleRelease` dentro de `tv/`.

Notas que ahorran tiempo:

- Compose: BOM `2026.09.00`. Las más nuevas exigen compileSdk 37.1 y Xtra usa 37.
- Emulador de tele: un AVD de Android TV 14 (x86), arrancado con `-no-window -gpu swiftshader_indirect`.
- Medir sincronía: `adb shell setprop log.tag.AudioVODsync DEBUG` y leer el logcat (`tv/…/tv/Depuracion.kt`).
- Las consultas de Xtra de directos populares necesitan `StreamSort.VIEWER_COUNT`; con orden nulo vuelven vacías.

## Qué está hecho

- Servidor grabando solo desde el segundo 0, sin huecos en las grabaciones revisadas.
- Extensión: eco al minimizar Chrome corregido (1.2.1) y aviso de versiones nuevas (1.3.0).
- App de tele con la interfaz «A · Cartelera»: pestañas Inicio, Siguiendo, Explorar, Buscar y Ajustes;
  página de canal con directos anteriores y clips; categorías; directos en vivo con el chat de Xtra;
  reproductor con controles flotantes, tramos silenciados en la barra, miniaturas de vista previa,
  saltos que aceleran al mantener pulsado, chat sincronizado en los VOD, panel de calidad, audio y velocidad.
- El mismo APK en un móvil abre la interfaz normal de Xtra y usa el audio del servidor si hay grabación.
- 1.3.0: la dirección del servidor sale del APK, actualizaciones desde las releases de GitHub.

## Sin comprobar (lo primero que conviene mirar)

- **Eco de la extensión**: el arreglo sale de leer el código; no se pudo reproducir.
- **En la tele real**: el chat de los VOD, las miniaturas de la barra, la vuelta del foco a la
  tarjeta y mantener pulsada una tecla para saltar.
- **Móvil**: el audio del servidor se probó solo en el emulador, no en un teléfono.
- **Grabaciones con huecos** y **caída del servidor a mitad de vídeo**: hay código para ello, sin probar.
- **Crédito de Google Cloud**: sin revisar cuánto queda.

## Qué toca después (por orden sugerido)

1. Confirmar en la tele y en Chrome lo del apartado anterior, y arreglar lo que falle.
2. Funciones de Xtra que faltan en la interfaz de tele (hoy solo están en «Xtra clásico»):
   escribir en el chat, descargas, marcadores y guardados, seguir o dejar de seguir canales,
   filtros y orden de las listas, lista de espectadores y temporizador de apagado.
3. Detalles de interfaz: chat de los directos más pequeño o translúcido, una fila «Seguir viendo»
   con varios vídeos, icono del inicio de la tele con el nombre, y que la fila «Con audio completo»
   no quede desplazada al llegar grabaciones nuevas.
4. Actualizar `LEEME.md` al montaje real en Google Cloud.

Decisiones que siguen en pie:

- La clave de sesión de Twitch no pasa por el asistente: la escribe el usuario en su ventana.
- `herramientas/vod_1440.py` pide esa clave con `getpass`; no se cambia a portapapeles.
- No se confirma ni se sube nada a git sin que el usuario lo pida.

## Lo que no está en git

- `privado/`: datos de la instalación y capturas personales.
- `tv/local.properties`: ruta del SDK de este equipo.
- La clave SSH del servidor y la identidad de adb (rutas en `privado/PRIVADO.md`).
- La dirección del servidor guardada en cada dispositivo y en la configuración de la extensión.
- `importar/` y `herramientas/.venv`: datos pesados y entorno de Python (se rehace con
  `herramientas/requisitos.txt`). `tv/app/build`, `tv/build`, `tv/.gradle`: se regeneran.
