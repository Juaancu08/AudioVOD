# Pone al día la extensión de Reswitch en su carpeta: si en GitHub hay una versión más nueva que la de la carpeta, la
# baja y la deja en el mismo sitio (así Chrome la reconoce como la misma extensión y conserva sus ajustes).
#
# Solo con Chrome cerrado. Con Chrome abierto, una extensión descomprimida lee del disco lo que abre después (su ventana,
# comprobado el 2026-12-12 en un Chrome aparte): la ventana nueva hablaría con la parte interna y las pestañas viejas.
# Así que, con Chrome abierto, la versión nueva se deja al lado («extension-nueva») y en la carpeta solo se escribe
# pendiente.json con su número, para que la ventana diga «Versión X lista»; se pone en una pasada con Chrome cerrado.
#
# Lo lanza cada 10 minutos la tarea de Windows «Reswitch\Actualizar la extension». La tarea no ejecuta el actualizador que
# llega con cada versión, sino una copia fija al lado de la carpeta (actualizar.ps1), que deja el instalador y que no se
# cambia sola: quien pudiera publicar una versión en GitHub cambiaría la extensión, pero no lo que se ejecuta en Windows.
# Si lo lanza la tarea vieja (la que ejecutaba cada hora el de dentro de la carpeta), se pasa una vez a la
# copia fija.
# El instalador lo usa también para la primera copia, con -Desde (la carpeta que ya bajó y descomprimió) y -Instalar (la
# copia fija y la tarea). -Forzar baja la última aunque la carpeta esté al día.
# Chrome usa la versión nueva al abrirse (no se recarga sola: ver fondo.js).
# La última versión se mira como mucho una vez por hora, con la consulta de GitHub y, si falla (su cupo sin sesión, 60
# por hora, es de toda la conexión de casa), con la página releases/latest, que lleva a /releases/tag/vX.Y.Z (lo mismo
# que version.js).
# -Api, -Web, -Paquete, -Navegador y -SinTarea solo cambian en las pruebas (tools/pruebas/test_actualizar_extension.py).
param([switch]$Forzar, [string]$Desde, [switch]$Instalar, [string]$Destino = (Join-Path $env:LOCALAPPDATA 'AudioVOD\extension'),
    [string]$Api = 'https://api.github.com/repos/Mvrex/Reswitch/releases/latest',
    [string]$Web = 'https://github.com/Mvrex/Reswitch/releases/latest',
    [string]$Paquete = 'https://github.com/Mvrex/Reswitch/releases/latest/download/AudioVOD-extension.zip',
    [string]$Navegador = 'chrome', [switch]$SinTarea)
$ErrorActionPreference = 'Stop'

$Destino = [IO.Path]::GetFullPath($Destino).TrimEnd('\')
$Pendiente = $Destino + '-nueva'
$Fija = Join-Path (Split-Path $Destino) 'actualizar.ps1'
$Mirada = Join-Path (Split-Path $Destino) 'ultima-busqueda.txt'

function VersionDe([string]$carpeta) {
    $m = Join-Path $carpeta 'manifest.json'
    if (Test-Path $m) { return [string](Get-Content $m -Raw | ConvertFrom-Json).version }
    return '0.0.0'
}

function ChromeAbierto { return [bool](Get-Process -Name $Navegador -ErrorAction SilentlyContinue) }

# La copia fija del actualizador y la tarea que la lanza cada 10 minutos y al iniciar sesión, que suele ser antes de
# abrir Chrome (solo para este usuario; sin permisos de administrador). conhost --headless: sin ventana negra.
function PonerTarea([string]$desdeScript) {
    New-Item -ItemType Directory -Force (Split-Path $Fija) | Out-Null
    if ([IO.Path]::GetFullPath($desdeScript) -ne [IO.Path]::GetFullPath($Fija)) { Copy-Item $desdeScript $Fija -Force }
    if ($SinTarea) { return }
    $accion = New-ScheduledTaskAction -Execute 'conhost.exe' `
        -Argument "--headless powershell -NoProfile -ExecutionPolicy Bypass -File `"$Fija`""
    $cuando = @((New-ScheduledTaskTrigger -Once -At (Get-Date) -RepetitionInterval (New-TimeSpan -Minutes 10)),
        (New-ScheduledTaskTrigger -AtLogOn -User ([Security.Principal.WindowsIdentity]::GetCurrent().Name)))
    $ajustes = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable
    Register-ScheduledTask -TaskPath '\Reswitch\' -TaskName 'Actualizar la extension' -Action $accion -Trigger $cuando `
        -Settings $ajustes -Force | Out-Null
}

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
# cualquier subcarpeta, y solo dentro de $Destino; también pendiente.json) y, al final, el manifiesto. Solo con Chrome
# cerrado o en la primera copia (Colocar).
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
    Write-Host "  Versión $(VersionDe $raiz) guardada en $Destino"
}

# Pone [$nueva] en la carpeta si se puede ya (la primera vez o con Chrome cerrado); si no, la deja al lado para la
# próxima pasada con Chrome cerrado y lo apunta en pendiente.json, que lee la ventana.
function Colocar([string]$nueva) {
    if (-not (Test-Path (Join-Path $nueva 'manifest.json'))) { throw 'el paquete no trae manifest.json' }
    if (-not (Test-Path (Join-Path $Destino 'manifest.json')) -or -not (ChromeAbierto)) {
        Poner $nueva
        if (Test-Path $Pendiente) { Remove-Item $Pendiente -Recurse -Force }
        return
    }
    $v = VersionDe $nueva
    if (Test-Path $Pendiente) { Remove-Item $Pendiente -Recurse -Force }
    Copy-Item $nueva $Pendiente -Recurse -Force
    [IO.File]::WriteAllText((Join-Path $Destino 'pendiente.json'), (@{ version = $v } | ConvertTo-Json -Compress))
    Write-Host "  Versión $v lista: se pone con Chrome cerrado"
}

# El número de la última versión publicada: con la consulta de GitHub o, si falla, con adónde lleva la página de la
# última. Si tampoco, se para diciendo por qué.
function Ultima {
    try {
        $u = Invoke-RestMethod -UseBasicParsing -Uri $Api -Headers @{ 'User-Agent' = 'Reswitch' }
        return ([string]$u.tag_name).TrimStart('v')
    } catch {
        Write-Host "  La consulta de GitHub ha fallado ($($_.Exception.Message)): se mira la página de la última versión"
    }
    $p = [Net.HttpWebRequest]::Create($Web)
    $p.Method = 'HEAD'
    $p.AllowAutoRedirect = $false
    $p.UserAgent = 'Reswitch'
    try {
        $r = $p.GetResponse()
    } catch [Net.WebException] {
        if (-not $_.Exception.Response) { throw 'No se pudo llegar a GitHub: mira la conexión' }
        $r = $_.Exception.Response
    }
    try {
        $enlace = [string]$r.Headers['Location']
        if ([int]$r.StatusCode -lt 300 -or [int]$r.StatusCode -ge 400) { throw 'GitHub no deja mirar ahora: prueba en un rato' }
        if ($enlace -match '/releases/tag/v(\d+(\.\d+)*)/?$') { return $Matches[1] }
        throw 'No hay ninguna versión publicada'
    } finally { $r.Close() }
}

# La tarea vieja ejecutaba el actualizador de dentro de la carpeta: pasa a la copia fija (una vez).
$dentro = $PSCommandPath -and [IO.Path]::GetFullPath($PSCommandPath).StartsWith($Destino + '\', [StringComparison]::OrdinalIgnoreCase)
# Si no se puede, se sigue con la actualización: se volverá a probar en la próxima pasada.
if ($dentro -and -not $Desde) {
    try { PonerTarea $PSCommandPath; Write-Host '  La tarea ya lanza la copia fija' }
    catch { Write-Host "  No se pudo pasar la tarea a la copia fija: $($_.Exception.Message)" }
}

# Lo que se dejó al lado con Chrome abierto, en cuanto está cerrado.
if ((Test-Path (Join-Path $Pendiente 'manifest.json')) -and -not (ChromeAbierto)) {
    Poner $Pendiente
    Remove-Item $Pendiente -Recurse -Force
}

if ($Desde) {
    Colocar $Desde
    if ($Instalar) {
        try {
            PonerTarea (Join-Path $Desde 'actualizar.ps1')
            Write-Host '  Se pondrá al día sola: cada hora mira si hay una versión nueva y la pone con Chrome cerrado.'
        } catch {
            Write-Host '  Aviso: no se pudo crear la tarea que la pone al día sola. Vuelve a abrir el instalador con cada versión nueva.'
        }
    }
    exit 0
}

# GitHub, como mucho una vez por hora (la tarea pasa cada 10 minutos).
if (-not $Forzar -and (Test-Path $Mirada) -and ((Get-Date) - (Get-Item $Mirada).LastWriteTime).TotalMinutes -lt 55) { exit 0 }
New-Item -ItemType Directory -Force (Split-Path $Mirada) | Out-Null
Set-Content -Path $Mirada -Value (Get-Date -Format o)

$actual = VersionDe $Destino
if (Test-Path $Pendiente) { $p = VersionDe $Pendiente; if ((Comparar $p $actual) -gt 0) { $actual = $p } }
$numero = Ultima
if (-not $Forzar -and (Comparar $numero $actual) -le 0) { Write-Host "  Al día: versión $actual"; exit 0 }

$trabajo = Join-Path $env:TEMP ('reswitch-' + [guid]::NewGuid())
New-Item -ItemType Directory -Force $trabajo | Out-Null
try {
    $zip = Join-Path $trabajo 'extension.zip'
    Invoke-WebRequest -UseBasicParsing -Uri $Paquete -OutFile $zip
    $nueva = Join-Path $trabajo 'nueva'
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::ExtractToDirectory($zip, $nueva)
    Colocar $nueva
} finally {
    Remove-Item $trabajo -Recurse -Force -ErrorAction SilentlyContinue
}
