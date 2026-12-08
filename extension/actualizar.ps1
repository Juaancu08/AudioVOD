# Pone al día la extensión de Reswitch en su carpeta: si en GitHub hay una versión más nueva que la de la carpeta, la
# baja y la deja en el mismo sitio (así Chrome la reconoce como la misma extensión y conserva sus ajustes). El
# manifiesto se copia el último: hasta entonces, Chrome y la extensión ven la versión vieja entera.
# Lo lanza cada hora la tarea de Windows «Reswitch\Actualizar la extension» que crea instalar-extension.cmd. El
# instalador lo usa también para la primera copia, con -Desde (la carpeta que ya bajó y descomprimió): es la única forma
# de poner los archivos en la carpeta. -Forzar baja la última aunque la carpeta esté al día.
# Chrome usa la versión nueva al reiniciarse (no se recarga sola: ver fondo.js).
param([switch]$Forzar, [string]$Desde, [string]$Destino = (Join-Path $env:LOCALAPPDATA 'AudioVOD\extension'))
$ErrorActionPreference = 'Stop'
$repo = 'Mvrex/Reswitch'

function Comparar([string]$a, [string]$b) {
    $x = $a.TrimStart('v').Split('.') | ForEach-Object { [int]$_ }
    $y = $b.TrimStart('v').Split('.') | ForEach-Object { [int]$_ }
    for ($i = 0; $i -lt [Math]::Max($x.Count, $y.Count); $i++) {
        $p = if ($i -lt $x.Count) { $x[$i] } else { 0 }
        $q = if ($i -lt $y.Count) { $y[$i] } else { 0 }
        if ($p -ne $q) { return [Math]::Sign($p - $q) }
    }
    return 0
}

# Copia [$nueva] en [$Destino]: primero todo menos el manifiesto, luego quita lo que ya no está en la versión nueva (en
# cualquier subcarpeta, y solo dentro de $Destino) y, al final, el manifiesto.
function Poner([string]$nueva) {
    if (-not (Test-Path (Join-Path $nueva 'manifest.json'))) { throw 'el paquete no trae manifest.json' }
    New-Item -ItemType Directory -Force $Destino | Out-Null
    $raizNueva = (Resolve-Path $nueva).Path.TrimEnd('\') + '\'
    $raiz = (Resolve-Path $Destino).Path.TrimEnd('\') + '\'
    $relativos = Get-ChildItem $nueva -Recurse -File -Force | ForEach-Object { $_.FullName.Substring($raizNueva.Length) }
    foreach ($r in $relativos | Where-Object { $_ -ne 'manifest.json' }) {
        $a = Join-Path $raiz $r
        New-Item -ItemType Directory -Force (Split-Path $a) | Out-Null
        Copy-Item (Join-Path $raizNueva $r) $a -Force
    }
    Get-ChildItem $raiz -Recurse -File -Force | Where-Object { $relativos -notcontains $_.FullName.Substring($raiz.Length) } |
        Remove-Item -Force
    Get-ChildItem $raiz -Recurse -Directory -Force | Sort-Object { $_.FullName.Length } -Descending |
        Where-Object { -not (Get-ChildItem $_.FullName -Force) } | Remove-Item -Force
    Copy-Item (Join-Path $raizNueva 'manifest.json') (Join-Path $raiz 'manifest.json') -Force
    $v = (Get-Content (Join-Path $raiz 'manifest.json') -Raw | ConvertFrom-Json).version
    Write-Host "  Versión $v guardada en $Destino"
}

if ($Desde) { Poner $Desde; exit 0 }

$manifiesto = Join-Path $Destino 'manifest.json'
$actual = if (Test-Path $manifiesto) { (Get-Content $manifiesto -Raw | ConvertFrom-Json).version } else { '0.0.0' }
$ultima = Invoke-RestMethod -UseBasicParsing -Uri "https://api.github.com/repos/$repo/releases/latest" -Headers @{ 'User-Agent' = 'Reswitch' }
$numero = ([string]$ultima.tag_name).TrimStart('v')
if (-not $Forzar -and (Comparar $numero $actual) -le 0) { Write-Host "  Al día: versión $actual"; exit 0 }

$trabajo = Join-Path $env:TEMP ('reswitch-' + [guid]::NewGuid())
New-Item -ItemType Directory -Force $trabajo | Out-Null
try {
    $zip = Join-Path $trabajo 'extension.zip'
    Invoke-WebRequest -UseBasicParsing -Uri "https://github.com/$repo/releases/latest/download/AudioVOD-extension.zip" -OutFile $zip
    $nueva = Join-Path $trabajo 'nueva'
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::ExtractToDirectory($zip, $nueva)
    Poner $nueva
} finally {
    Remove-Item $trabajo -Recurse -Force -ErrorAction SilentlyContinue
}
