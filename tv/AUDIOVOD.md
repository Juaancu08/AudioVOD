# AudioVOD sobre Xtra

Esta carpeta es [Xtra](https://github.com/crackededed/Xtra) (AGPL-3.0) con dos añadidos:

1. Una interfaz para Android TV, pensada para el mando.
2. El audio del servidor de AudioVOD en los VOD de Twitch que Twitch ha silenciado, tanto en la
   interfaz de tele como en el reproductor normal de Xtra (móvil).

Vive dentro del repositorio de AudioVOD como subárbol de git. Nunca se sube nada a Xtra.

El método de trabajo está en `../CLAUDE.md`; lo pendiente, en `../docs/TAREAS.md`; cómo instalar en la tele, en
`../docs/HERRAMIENTAS.md`.

## Dónde está cada cosa

Todo lo propio vive en `app/src/main/java/com/github/andreyasadchy/xtra/tv/`:

| Archivo | Contenido |
|---|---|
| `TvActivity.kt` | Actividad de tele, modelo de datos en memoria y navegación entre pantallas |
| `Pantallas.kt` | Inicio, Siguiendo, Explorar, Buscar, Ajustes, página de canal y de categoría, inicio de sesión |
| `PantallaReproductor.kt` | Interfaz del reproductor: controles, barra con tramos y miniaturas, chat, opciones |
| `Reproductor.kt` | Lógica del reproductor: modos de carga, calidades, saltos, posición |
| `Datos.kt` | Servidor de AudioVOD (índice, lista HLS) y consultas a Twitch a través de Xtra |
| `FuenteAvod.kt` | Fuente de datos que sirve las listas `avod://` y antepone la etiqueta ID3 a cada trozo |
| `AvodMovil.kt` | Enganche del audio del servidor en el reproductor original de Xtra |
| `Componentes.kt`, `Iconos.kt`, `Tema.kt` | Botones, tarjetas, iconos, colores, tipografías y formatos |
| `Depuracion.kt` | Medición de sincronía, desactivada salvo que se pida por adb |
| `Actualizador.kt` | Busca versiones nuevas en las releases de GitHub y las instala |
| `PantallaServidor.kt`, `GuardarServidorActivity.kt` | Poner la dirección del servidor en el dispositivo |

Archivos de Xtra tocados, a propósito pocos:

- `app/build.gradle.kts` y `gradle/libs.versions.toml`: Compose, identificador `com.audiovod.tv` y
  versión leída del archivo `VERSION` de la raíz.
- `app/src/main/AndroidManifest.xml`: `TvActivity` como entrada desde el inicio de Android TV, el nombre de la app
  («AudioVOD», el que enseña Android al instalar y en el inicio del móvil) y las actividades y receptores propios.
- `ui/player/ExoPlayerService.kt`: carga del VOD con la pista de audio del servidor.
- `ui/chat/ChatFragment.kt`: el chat de un VOD puede pedir la posición a la actividad de tele.
- `ui/main/MainActivity.kt`, `ui/settings/SettingsActivity.kt` y `res/xml/update_preferences.xml`:
  el actualizador de Xtra busca en las releases de AudioVOD, viene activado y mira cada día (Xtra, cada siete).

## Compilar

Hace falta Java 21, el SDK de Android con la plataforma `android-37.0` y un `local.properties`
hecho a partir de `local.properties.ejemplo` (solo la ruta del SDK). Las versiones que se publican las
compila GitHub al subir una etiqueta: ver `../docs/HERRAMIENTAS.md`.

```powershell
$env:JAVA_HOME = "<carpeta de Java 21>"; .\gradlew.bat :app:assembleRelease
```

El APK queda en `app/build/outputs/apk/release/app-release.apk`. No lleva ningún dato privado:
la dirección del servidor la pide la app y la guarda en cada dispositivo.

## Traer novedades de Xtra

Desde la raíz del repositorio de AudioVOD (no desde esta carpeta):

```powershell
git fetch xtra; git subtree pull --prefix=tv xtra master --squash
```

Los conflictos, si los hay, estarán en los archivos de Xtra listados arriba.
