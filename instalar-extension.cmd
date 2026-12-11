@echo off
rem Instala la extension de Chrome de Reswitch y la deja al dia sola.
rem - Baja la ultima version publicada en GitHub a una carpeta fija (asi Chrome la reconoce como la misma extension y
rem   conserva su configuracion).
rem - Deja una copia fija de actualizar.ps1 junto a la carpeta y crea la tarea de Windows
rem   "Reswitch\Actualizar la extension", que la lanza cada 10 minutos: mira en GitHub una vez por hora y, si hay version
rem   nueva, la pone en la misma carpeta con Chrome cerrado (con Chrome abierto, la deja lista al lado). Lo hace
rem   actualizar.ps1 -Instalar.
rem - Siempre guia la carga en Chrome (la extension no esta en la Chrome Web Store: se carga en modo desarrollador).
setlocal
set "DESTINO=%LOCALAPPDATA%\AudioVOD\extension"
set "URL=https://github.com/Mvrex/Reswitch/releases/latest/download/AudioVOD-extension.zip"
set "PRIMERA=1"
if exist "%DESTINO%\manifest.json" set "PRIMERA=0"

echo.
echo  Reswitch - instalar la extension de Chrome
echo  ------------------------------------------
echo  Descargando la ultima version...

rem Se baja y se descomprime aparte; los archivos, la copia fija y la tarea los pone actualizar.ps1, siempre igual.
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop';" ^
  "$t = Join-Path $env:TEMP ('reswitch-instalar-' + [guid]::NewGuid()); New-Item -ItemType Directory $t | Out-Null;" ^
  "try {" ^
  "  $zip = Join-Path $t 'extension.zip'; Invoke-WebRequest -UseBasicParsing -Uri $env:URL -OutFile $zip;" ^
  "  Add-Type -AssemblyName System.IO.Compression.FileSystem; [IO.Compression.ZipFile]::ExtractToDirectory($zip, (Join-Path $t 'nueva'));" ^
  "  & (Join-Path $t 'nueva\actualizar.ps1') -Desde (Join-Path $t 'nueva') -Destino $env:DESTINO -Instalar;" ^
  "} finally { Remove-Item $t -Recurse -Force -ErrorAction SilentlyContinue };" ^
  "Set-Clipboard -Value $env:DESTINO"
if errorlevel 1 (
  echo.
  echo  No se ha podido descargar. Comprueba la conexion a internet y vuelve a intentarlo.
  pause
  exit /b 1
)


echo.
rem No se da por hecho que esta en Chrome porque exista la carpeta: se pudo quitar de Chrome y dejar la carpeta.
if "%PRIMERA%"=="0" echo  Ya estaba descargada en este equipo, pero puede que no este cargada en Chrome.
echo  En Chrome se abre ahora la pagina de extensiones. Mira si sale la tarjeta
echo  "Reswitch - audio recuperado para Twitch" con su interruptor activado:
echo.
echo   - Si sale, ya esta. Si Chrome estaba abierto, la version nueva se pone sola con Chrome
echo     cerrado: al encender el PC o si lo dejas cerrado unos 10 minutos.
echo   - Si no sale, cargala una sola vez:
echo      1. Arriba a la derecha, activa "Modo de desarrollador".
echo      2. Arriba a la izquierda, pulsa "Cargar descomprimida".
echo      3. En la ventana que se abre, pega la ruta (ya esta copiada: Ctrl+V) en la barra de arriba,
echo         pulsa Intro y despues "Seleccionar carpeta".
echo      4. Aparece la tarjeta de Reswitch. Pulsa el icono de la pieza de puzle de la barra de Chrome
echo         y fija Reswitch con la chincheta.
echo      5. Pulsa el icono de Reswitch: te da la bienvenida: entra con tu cuenta de Twitch.
echo.
echo  La ruta es: %DESTINO%
echo.
start "" chrome "chrome://extensions"
pause
