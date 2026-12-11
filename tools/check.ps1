# Comprobación de AudioVOD: compila todo y comprueba lo que se puede comprobar sin aparatos. Se lanza al cerrar un lote.
#
#   powershell -File tools/check.ps1            todo
#   powershell -File tools/check.ps1 -SinApp    sin compilar la app (lo rápido: servidor, extensión y repositorio)
#   powershell -File tools/check.ps1 -SinPrivado    en un equipo sin privado/: lo privado se busca solo por patrones
#                                                   (sin -SinPrivado, que falte privado/ es MAL)
#
# Termina con «CHECK: BIEN» o con «CHECK: MAL» y la parte que ha fallado.
# Las pruebas automáticas están en tools/pruebas (extensión) y tv/app/src/test (app); ver docs/HERRAMIENTAS.md.

param([switch]$SinApp, [switch]$SinPrivado)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
# Java 21 (el 17 no vale) y el SDK de Android, si no vienen ya puestos
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = Join-Path $env:USERPROFILE '.jdks\ms-21' }
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }

# bash (el de Git para Windows, si no está ya en el PATH): lo usan las pruebas de los scripts del servidor
if (-not (Get-Command bash -ErrorAction SilentlyContinue)) {
    $git = Get-Command git -ErrorAction SilentlyContinue
    if ($git) {
        $gitBin = Join-Path (Split-Path -Parent (Split-Path -Parent $git.Source)) 'usr\bin'
        if (Test-Path (Join-Path $gitBin 'bash.exe')) { $env:PATH = "$gitBin;$env:PATH" }
    }
}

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
if (-not (Invoke-Paso 'Repositorio: ningún archivo privado en git' $root {
    # capturas/: las capturas viejas llevaban caras, nombres y un mensaje privado de otras personas (R19); no vuelven.
    $dentro = @(git ls-files -- privado tv/local.properties servidor/config.json capturas)
    # Ninguna clave de firma (la de Reswitch vive solo en privado/firma); la única permitida es la de pruebas de Xtra,
    # que es pública y firma las compilaciones de depuración.
    # Se miran también los archivos nuevos sin ignorar, que entrarían con el próximo commit (.gitignore ya las ignora).
    $claves = '*.jks', '*.keystore', '*.p12', '*.pfx', '*firma.properties'
    $dentro += @(git ls-files -- $claves) + @(git ls-files --others --exclude-standard -- $claves) |
        Where-Object { $_ -and $_ -ne 'tv/app/debug-keystore.jks' }
    if ($dentro.Count -gt 0) {
        Write-Host ('   En git y no debería: ' + ($dentro -join ', ')) -ForegroundColor Red
        $global:LASTEXITCODE = 1
    }
})) { $fallos += 'Repositorio: datos privados en git' }

# --- Nada privado en lo que va a git: la dirección del servidor, su IP y su dominio, el usuario SSH (leídos de privado/),
# claves, tokens, rutas de un PC, correos y el nombre de este equipo. Se mira el disco y lo ya preparado con «git add»,
# sin enseñar el dato (tools/vigilar_privado.py; sus pruebas, en tools/pruebas/test_vigilar_privado.py).
if (-not (Invoke-Paso 'Repositorio: nada privado en lo que va a git' $root {
    if ($SinPrivado) { python tools/vigilar_privado.py --sin-privado } else { python tools/vigilar_privado.py }
    $vigilado = $LASTEXITCODE
    # La dirección va dentro de la app y la extensión solo al publicar (secreto RESWITCH_SERVIDOR): la extensión de git
    # la trae vacía y la pone publicar.yml
    if ((Get-Content -Raw extension\direccion.js) -notmatch "(?m)^var RESWITCH_DIRECCION = '';\s*$") {
        Write-Host '   extension/direccion.js tiene que ir vacía en git (la dirección la pone publicar.yml)' -ForegroundColor Red
        $vigilado = 1
    }
    $global:LASTEXITCODE = $vigilado
})) { $fallos += 'Repositorio: datos privados en lo que va a git' }

# --- Direcciones: el repositorio es Mvrex/Reswitch. La cuenta vieja solo vale en la historia (GitHub redirige mientras
# nadie coja ese nombre; si alguien lo coge, lo que apunte allí deja de ver actualizaciones).
if (-not (Invoke-Paso 'Direcciones: el repositorio de siempre, sin la cuenta vieja' $root {
    $vieja = 'Juaancu' + '08'
    $restos = @(git grep -l -i $vieja -- . ':!docs/HISTORIAL.md')
    # git grep sale con 1 si no encuentra nada (lo bueno) y con más si falla: un fallo no es «nada encontrado»
    if ($LASTEXITCODE -gt 1) { throw 'git grep falló' }
    $restos += @(git ls-files --others --exclude-standard | Where-Object { (Get-Content -Raw $_ -ErrorAction SilentlyContinue) -match $vieja })
    $mal = $restos.Count -gt 0
    if ($mal) {
        Write-Host ('   Siguen apuntando a la cuenta vieja: ' + ($restos -join ', ')) -ForegroundColor Red
    }
    # Y todas las que buscan versiones apuntan al mismo repositorio que Actualizador.REPOSITORIO
    $repo = [regex]::Match((Get-Content -Raw tv\app\src\main\java\com\github\andreyasadchy\xtra\tv\Actualizador.kt),
        'const val REPOSITORIO = "([^"]+)"').Groups[1].Value
    # (tv/README.md es el de Xtra, con sus propias versiones)
    $otras = @(git grep -h -o -E 'github\.com/(repos/)?[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/releases' -- . ':!docs/HISTORIAL.md' ':!tv/README.md')
    if ($LASTEXITCODE -gt 1) { throw 'git grep falló' }
    $otras = $otras | ForEach-Object { $_ -replace '^github\.com/(repos/)?', '' -replace '/releases$', '' }
    $otras += [regex]::Match((Get-Content -Raw extension\version.js), "const REPOSITORIO = '([^']+)'").Groups[1].Value
    $otras = $otras | Where-Object { $_ -ne $repo } | Sort-Object -Unique
    if (-not $repo -or $otras) {
        Write-Host ("   Direcciones de versiones que no son $($repo): " + ($otras -join ', ')) -ForegroundColor Red
        $mal = $true
    }
    $global:LASTEXITCODE = [int]$mal
})) { $fallos += 'Direcciones: repositorio' }

# --- Publicación: la release lleva el APK con el nombre que buscan la app y la interfaz de móvil
if (-not (Invoke-Paso 'Publicación: el APK de la release es el que busca la app' $root {
    $buscado = [regex]::Match((Get-Content -Raw tv\app\src\main\java\com\github\andreyasadchy\xtra\tv\Actualizador.kt),
        'const val ARCHIVO_APK = "([^"]+)"').Groups[1].Value
    $flujo = Get-Content -Raw .github\workflows\publicar.yml
    if (-not $buscado -or $flujo -notmatch [regex]::Escape("app-release.apk salida/$buscado")) {
        Write-Host "   publicar.yml no deja en la release el «$buscado» que busca Actualizador.ARCHIVO_APK" -ForegroundColor Red
        $global:LASTEXITCODE = 1
    } else {
        Write-Host "   $buscado"
    }
})) { $fallos += 'Publicación: nombre del APK' }

# --- Publicación: las acciones de otros, fijadas por su SHA (una etiqueta la puede mover su dueño y llevarse la firma o
# cambiar el APK que se instala solo en todos los aparatos; R20), y ningún checkout que deje la credencial en .git
if (-not (Invoke-Paso 'Publicación: acciones de GitHub fijadas y sin credencial guardada' $root {
    $mal = @()
    $yml = @(git ls-files --cached --others --exclude-standard -- '.github/*.yml' '.github/*.yaml')
    if ($LASTEXITCODE -ne 0) { throw 'git ls-files falló' }
    foreach ($f in $yml) {
        $texto = Get-Content -Raw $f
        foreach ($m in [regex]::Matches($texto, '(?m)^\s*(?:-\s*)?uses:\s*([^\s#]+)')) {
            $accion = $m.Groups[1].Value
            if ($accion -notmatch '^\./' -and $accion -notmatch '^[\w.-]+/[\w./-]+@[0-9a-f]{40}$') { $mal += "$($f): $accion" }
        }
        # Cada checkout lleva «persist-credentials: false» en su propio bloque (las líneas más metidas que su «uses:»)
        $lineas = $texto -split "`r?`n"
        for ($i = 0; $i -lt $lineas.Count; $i++) {
            $m = [regex]::Match($lineas[$i], '^(\s*)(?:-\s*)?uses:\s*actions/checkout@')
            if (-not $m.Success) { continue }
            $sangria = $m.Groups[1].Value.Length
            $bien = $false
            for ($j = $i + 1; $j -lt $lineas.Count; $j++) {
                if ($lineas[$j] -match '^\s*$') { continue }
                if (($lineas[$j] -replace '^(\s*).*', '$1').Length -le $sangria) { break }
                if ($lineas[$j] -match '^\s*persist-credentials:\s*false\s*(#.*)?$') { $bien = $true }
            }
            if (-not $bien) { $mal += "$($f):$($i + 1): checkout sin «persist-credentials: false»" }
        }
    }
    if ($mal) {
        Write-Host ('   ' + ($mal -join "`n   ")) -ForegroundColor Red
        $global:LASTEXITCODE = 1
    }
})) { $fallos += 'Publicación: acciones de GitHub' }

# --- Versión: la misma en VERSION y en la extensión (la app la lee de VERSION al compilar)
if (-not (Invoke-Paso 'Versión: VERSION y extensión iguales' $root {
    $version = (Get-Content -Raw VERSION).Trim()
    $manifiesto = (Get-Content -Raw -Encoding UTF8 extension\manifest.json | ConvertFrom-Json).version
    if ($version -notmatch '^\d{1,2}\.\d{1,2}\.\d{1,2}$') {
        # El versionCode de la app junta las tres partes de dos en dos cifras (tv/app/build.gradle.kts): con una de 100
        # o más, dos versiones darían el mismo número y Android no vería la nueva
        Write-Host "   VERSION no es del tipo 1.2.3, con cada parte por debajo de 100: «$version»" -ForegroundColor Red
        $global:LASTEXITCODE = 1
    } elseif ($manifiesto -ne $version) {
        Write-Host "   VERSION dice $version y extension/manifest.json dice $manifiesto" -ForegroundColor Red
        $global:LASTEXITCODE = 1
    } else {
        Write-Host "   $version"
    }
})) { $fallos += 'Versión' }

# --- Servidor y herramientas en Python: que se dejen leer (sin escribir __pycache__). Todos los que van a git, salvo los
# de Xtra.
if (-not (Invoke-Paso 'Servidor y herramientas: Python sin errores de sintaxis' $root {
    $py = @(git ls-files --cached --others --exclude-standard -- '*.py' ':!tv/')
    if ($LASTEXITCODE -ne 0) { throw 'git ls-files falló' }
    python -c "import ast, sys; [ast.parse(open(f, encoding='utf-8').read(), f) for f in sys.argv[1:]]" @py
})) { $fallos += 'Servidor: Python' }

# Las herramientas se importan de verdad (vod_1440 estuvo rota sin que la sintaxis lo viera) y el vigilante de lo
# privado tiene una prueba por cada cosa que busca
if (-not (Invoke-Paso 'Herramientas: pruebas' $root {
    $env:PYTHONDONTWRITEBYTECODE = '1'
    python -m unittest discover -s tools/pruebas -p 'test_*.py'
})) { $fallos += 'Herramientas: pruebas' }

if (-not (Invoke-Paso 'Servidor: pruebas del grabador y sus scripts' $root {
    $env:PYTHONDONTWRITEBYTECODE = '1'
    python -m unittest discover -s servidor/pruebas
})) { $fallos += 'Servidor: pruebas' }

$bash = Get-Command bash -ErrorAction SilentlyContinue
if ($bash) {
    if (-not (Invoke-Paso 'Servidor: instalador y actualizador sin errores de sintaxis' $root {
        foreach ($f in 'servidor/instalar.sh', 'servidor/actualizar.sh', 'servidor/comun.sh') {
            bash -n $f
            if ($LASTEXITCODE -ne 0) { break }
        }
    })) {
        $fallos += 'Servidor: scripts'
    }
} else {
    Write-Host '== Servidor: instalar.sh sin comprobar (no hay bash en este equipo)' -ForegroundColor Yellow
}

# --- PowerShell: los .ps1 sin errores de sintaxis (extension/actualizar.ps1 corre cada hora en los PC de los dos)
if (-not (Invoke-Paso 'PowerShell: sin errores de sintaxis' $root {
    $ps = @(git ls-files --cached --others --exclude-standard -- '*.ps1')
    if ($LASTEXITCODE -ne 0) { throw 'git ls-files falló' }
    $mal = 0
    foreach ($f in $ps) {
        $errores = $null
        [System.Management.Automation.Language.Parser]::ParseFile((Join-Path $root $f), [ref]$null, [ref]$errores) | Out-Null
        foreach ($e in $errores) {
            Write-Host "   $($f):$($e.Extent.StartLineNumber): $($e.Message)" -ForegroundColor Red
            $mal++
        }
    }
    Write-Host "   $($ps.Count) archivos"
    $global:LASTEXITCODE = [int]($mal -gt 0)
})) { $fallos += 'PowerShell: sintaxis' }

# --- Extensión de Chrome y herramientas en JavaScript
if (-not (Invoke-Paso 'Extensión: JavaScript sin errores de sintaxis' $root {
    foreach ($f in (Get-ChildItem extension -Filter *.js | ForEach-Object { "extension/$($_.Name)" }) + 'herramientas/servir_video.js') {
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
        } elseif (-not (Invoke-Paso 'App: firmada con la firma registrada en Google, y su paquete' $root {
            # La misma comprobación que hace GitHub antes de publicar (.github/actions/compilar)
            $bt = Get-ChildItem (Join-Path $env:ANDROID_HOME 'build-tools') -Directory | Sort-Object { [version]($_.Name -replace '[^0-9.]', '') } | Select-Object -Last 1
            # Con la entrada vacía: apksigner.bat se queda esperando si hereda la de la consola
            $salida = $null | & (Join-Path $bt.FullName 'apksigner.bat') verify --print-certs tv\app\build\outputs\apk\release\app-release.apk
            $real = ([regex]::Match(($salida -join "`n"), 'certificate SHA-256 digest: ([0-9a-f]+)')).Groups[1].Value
            $esperada = ((Get-Content -Raw tools\huella-firma.txt) -replace '[:\s]', '').ToLower()
            $insignia = $null | & (Join-Path $bt.FullName 'aapt2.exe') dump badging tv\app\build\outputs\apk\release\app-release.apk
            $paquete = ([regex]::Match(($insignia -join "`n"), "package: name='([^']+)'")).Groups[1].Value
            if (-not $real -or $real -ne $esperada) {
                Write-Host '   El APK no lleva la firma de tools/huella-firma.txt: privado/firma no es la firma registrada.' -ForegroundColor Red
                $global:LASTEXITCODE = 1
            } elseif ($paquete -ne 'com.mvrex.reswitch') {
                Write-Host "   El APK es del paquete «$paquete», no com.mvrex.reswitch." -ForegroundColor Red
                $global:LASTEXITCODE = 1
            } else {
                Write-Host '   la de tools/huella-firma.txt, paquete com.mvrex.reswitch'
            }
        })) {
            $fallos += 'App: firma'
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
