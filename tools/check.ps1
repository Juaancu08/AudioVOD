# Comprobación de AudioVOD: compila todo y comprueba lo que se puede comprobar sin aparatos. Se lanza al cerrar un lote.
#
#   powershell -File tools/check.ps1            todo
#   powershell -File tools/check.ps1 -SinApp    sin compilar la app (lo rápido: servidor, extensión y repositorio)
#
# Termina con «CHECK: BIEN» o con «CHECK: MAL» y la parte que ha fallado.
# Las pruebas automáticas están en tools/pruebas (extensión) y tv/app/src/test (app); ver docs/HERRAMIENTAS.md.

param([switch]$SinApp)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
# Java 21 (el 17 no vale) y el SDK de Android, si no vienen ya puestos
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = Join-Path $env:USERPROFILE '.jdks\ms-21' }
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }

$fallos = @()
$inicio = Get-Date

function Invoke-Paso([string]$nombre, [string]$carpeta, [scriptblock]$orden) {
    Write-Host "== $nombre" -ForegroundColor Cyan
    $t = Get-Date
    Push-Location $carpeta
    try {
        $global:LASTEXITCODE = 0
        # La salida va a la consola: si no, se mezclaría con el resultado de la función
        & $orden | Out-Host
        $ok = ($LASTEXITCODE -eq 0)
    } catch {
        Write-Host $_ -ForegroundColor Red
        $ok = $false
    } finally {
        Pop-Location
    }
    $s = [int]((Get-Date) - $t).TotalSeconds
    if ($ok) { Write-Host "   bien ($s s)" -ForegroundColor Green } else { Write-Host "   MAL ($s s)" -ForegroundColor Red }
    return $ok
}

# --- Repositorio: es público, así que nada privado puede estar dentro
if (-not (Invoke-Paso 'Repositorio: nada privado en git' $root {
    $dentro = @(git ls-files -- privado tv/local.properties servidor/config.json)
    if ($dentro.Count -gt 0) {
        Write-Host ('   En git y no debería: ' + ($dentro -join ', ')) -ForegroundColor Red
        $global:LASTEXITCODE = 1
    }
})) { $fallos += 'Repositorio: datos privados en git' }

# --- Versión: la misma en VERSION y en la extensión (la app la lee de VERSION al compilar)
if (-not (Invoke-Paso 'Versión: VERSION y extensión iguales' $root {
    $version = (Get-Content -Raw VERSION).Trim()
    $manifiesto = (Get-Content -Raw -Encoding UTF8 extension\manifest.json | ConvertFrom-Json).version
    if ($version -notmatch '^\d+\.\d+\.\d+$') {
        Write-Host "   VERSION no es del tipo 1.2.3: «$version»" -ForegroundColor Red
        $global:LASTEXITCODE = 1
    } elseif ($manifiesto -ne $version) {
        Write-Host "   VERSION dice $version y extension/manifest.json dice $manifiesto" -ForegroundColor Red
        $global:LASTEXITCODE = 1
    } else {
        Write-Host "   $version"
    }
})) { $fallos += 'Versión' }

# --- Servidor y herramientas en Python: que se dejen leer (sin escribir __pycache__)
if (-not (Invoke-Paso 'Servidor: Python sin errores de sintaxis' $root {
    python -c "import ast, sys; [ast.parse(open(f, encoding='utf-8').read(), f) for f in sys.argv[1:]]" servidor/grabador.py herramientas/vod_1440.py tools/grabacion_con_hueco.py
})) { $fallos += 'Servidor: Python' }

$bash = Get-Command bash -ErrorAction SilentlyContinue
if ($bash) {
    if (-not (Invoke-Paso 'Servidor: instalador sin errores de sintaxis' $root { bash -n servidor/instalar.sh })) {
        $fallos += 'Servidor: instalar.sh'
    }
} else {
    Write-Host '== Servidor: instalar.sh sin comprobar (no hay bash en este equipo)' -ForegroundColor Yellow
}

# --- Extensión de Chrome y herramientas en JavaScript
if (-not (Invoke-Paso 'Extensión: JavaScript sin errores de sintaxis' $root {
    foreach ($f in 'extension/content.js', 'extension/popup.js', 'herramientas/servir_video.js') {
        node --check $f
        if ($LASTEXITCODE -ne 0) { break }
    }
})) { $fallos += 'Extensión: JavaScript' }

if (-not (Invoke-Paso 'Extensión: pruebas' $root { node --test 'tools/pruebas/*.test.js' })) { $fallos += 'Extensión: pruebas' }

# --- Iconos: los de la app y la extensión salen de tools/iconos/GenerarIconos.java, nunca a mano
if (-not (Invoke-Paso 'Iconos: iguales a los que genera GenerarIconos.java' $root {
    # Se generan en una carpeta aparte y se comparan con los del repositorio, sin tocarlos. Los de texto, sin contar los
    # saltos de línea (git los cambia al sacar los archivos).
    $java = Join-Path $env:JAVA_HOME 'bin\java.exe'
    $tmp = Join-Path ([IO.Path]::GetTempPath()) ('iconos-' + [guid]::NewGuid())
    try {
        & $java tools\iconos\GenerarIconos.java --salida $tmp | Out-Null
        if ($LASTEXITCODE -eq 0) {
            $distintos = @()
            foreach ($f in Get-ChildItem $tmp -Recurse -File) {
                $ruta = $f.FullName.Substring($tmp.Length + 1)
                $suyo = Join-Path $root $ruta
                if (-not (Test-Path $suyo)) { $distintos += $ruta; continue }
                if ($f.Extension -in '.xml', '.svg') {
                    $igual = ((Get-Content -Raw $f.FullName) -replace "`r", '') -eq ((Get-Content -Raw $suyo) -replace "`r", '')
                } else {
                    $igual = (Get-FileHash $f.FullName).Hash -eq (Get-FileHash $suyo).Hash
                }
                if (-not $igual) { $distintos += $ruta }
            }
            if ($distintos) {
                Write-Host ('   No son los que genera (cambia el dibujo en GenerarIconos.java y lánzalo): ' + ($distintos -join ', ')) -ForegroundColor Red
                $global:LASTEXITCODE = 1
            }
        }
    } finally {
        Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue
    }
})) { $fallos += 'Iconos' }

# --- App de tele y móvil: la versión final, con R8, que es la que rompe lo que en depuración funciona
if (-not $SinApp) {
    if (-not (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
        Write-Host "Falta Java 21 en $env:JAVA_HOME (o pon JAVA_HOME)." -ForegroundColor Red
        $fallos += 'App: falta Java 21'
    } else {
        if (-not (Invoke-Paso 'App: pruebas' (Join-Path $root 'tv') { .\gradlew.bat :app:testDebugUnitTest --console=plain -q })) {
            $fallos += 'App: pruebas'
        }
        if (-not (Invoke-Paso 'App: compilar la versión final' (Join-Path $root 'tv') { .\gradlew.bat :app:assembleRelease --console=plain -q })) {
            $fallos += 'App: compilar'
        }
    }
}

$total = [int]((Get-Date) - $inicio).TotalSeconds
if ($fallos.Count -eq 0) {
    Write-Host "CHECK: BIEN ($total s)" -ForegroundColor Green
    exit 0
}
Write-Host ("CHECK: MAL ({0} s) · {1}" -f $total, ($fallos -join ' · ')) -ForegroundColor Red
exit 1
