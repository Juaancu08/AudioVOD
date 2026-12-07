@echo off
rem Instala o actualiza la extension de Chrome de AudioVOD.
rem Descarga la ultima version publicada en GitHub y la deja siempre en la misma carpeta,
rem para que Chrome la reconozca como la misma extension y conserve su configuracion.
setlocal
set "DESTINO=%LOCALAPPDATA%\AudioVOD\extension"
set "URL=https://github.com/Juaancu08/AudioVOD/releases/latest/download/AudioVOD-extension.zip"

echo.
echo  Reswitch - instalar o actualizar la extension de Chrome
echo  -------------------------------------------------------
echo  Descargando la ultima version...

powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop';" ^
  "$zip = Join-Path $env:TEMP 'AudioVOD-extension.zip';" ^
  "Invoke-WebRequest -UseBasicParsing -Uri $env:URL -OutFile $zip;" ^
  "if (Test-Path $env:DESTINO) { Get-ChildItem $env:DESTINO -Force | Remove-Item -Recurse -Force } else { New-Item -ItemType Directory -Force $env:DESTINO | Out-Null };" ^
  "Add-Type -AssemblyName System.IO.Compression.FileSystem;" ^
  "[IO.Compression.ZipFile]::ExtractToDirectory($zip, $env:DESTINO);" ^
  "Remove-Item $zip;" ^
  "$v = (Get-Content (Join-Path $env:DESTINO 'manifest.json') -Raw | ConvertFrom-Json).version;" ^
  "Set-Clipboard -Value $env:DESTINO;" ^
  "Write-Host ('  Version ' + $v + ' guardada en ' + $env:DESTINO)"
if errorlevel 1 (
  echo.
  echo  No se ha podido descargar. Comprueba la conexion a internet y vuelve a intentarlo.
  pause
  exit /b 1
)

echo.
echo  Que hacer ahora en Chrome (se abre solo):
echo.
echo   - Si es la PRIMERA vez en este equipo:
echo       1. Activa "Modo de desarrollador" (arriba a la derecha).
echo       2. Pulsa "Cargar descomprimida".
echo       3. Pega la ruta (ya esta copiada) y acepta.
echo       4. Abre la extension y pon la direccion de tu servidor.
echo.
echo   - Si ya la tenias: pulsa el boton de recargar de la tarjeta de Reswitch (antes, Audio VOD).
echo.
start "" chrome "chrome://extensions"
pause
