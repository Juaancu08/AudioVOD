# Crea la firma de Reswitch: la clave con la que se firma la app desde la 0.3.0. Se hace UNA sola vez.
#
#   powershell -ExecutionPolicy Bypass -File tools\crear-firma.ps1
#
# Lo lanza el usuario en su propia ventana: la contraseña se escribe aquí, sin verse, y no pasa por ningún chat.
# Deja en privado\firma\ (fuera de git):
#   reswitch.jks              el almacén con la clave (lo que hay que guardar en la copia de seguridad)
#   firma.properties          dónde está el almacén y su contraseña, para compilar en este PC
#   huella-sha256.txt         la huella pública que pide Google (se puede enseñar)
#   reswitch-certificado.pem  el certificado público (se puede enseñar)
# Nunca sobrescribe una firma que ya exista: perderla impide actualizar la app para siempre.

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$carpeta = Join-Path $root 'privado\firma'
$almacen = Join-Path $carpeta 'reswitch.jks'
$propiedades = Join-Path $carpeta 'firma.properties'

if (-not $env:JAVA_HOME) { $env:JAVA_HOME = Join-Path $env:USERPROFILE '.jdks\ms-21' }
$keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
if (-not (Test-Path $keytool)) { throw "No encuentro keytool en $keytool (hace falta Java 21)." }

if ((Test-Path $almacen) -or (Test-Path $propiedades)) {
    Write-Host 'Ya hay una firma en privado\firma. No se toca: crear otra dejaría a los aparatos sin actualizaciones.' -ForegroundColor Red
    exit 1
}

function ConvertTo-Texto([Security.SecureString]$s) {
    $p = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($s)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($p) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($p) }
}

# En un archivo .properties de Java, «\» y lo que no es ASCII van escapados.
function ConvertTo-Propiedad([string]$s) {
    $b = New-Object Text.StringBuilder
    foreach ($c in $s.ToCharArray()) {
        if ($c -eq '\') { [void]$b.Append('\\') }
        elseif ([int]$c -lt 32 -or [int]$c -gt 126) { [void]$b.Append(('\u{0:x4}' -f [int]$c)) }
        else { [void]$b.Append($c) }
    }
    return $b.ToString()
}

Write-Host ''
Write-Host 'Firma de Reswitch' -ForegroundColor Cyan
Write-Host 'Elige una contraseña de al menos 12 caracteres, sin tildes ni eñes, y apúntala en tu gestor de contraseñas'
Write-Host 'o en papel.'
Write-Host 'No se ve al escribirla.'
Write-Host ''
while ($true) {
    $uno = ConvertTo-Texto (Read-Host 'Contraseña' -AsSecureString)
    $dos = ConvertTo-Texto (Read-Host 'Repítela' -AsSecureString)
    if ($uno -ne $dos) { Write-Host 'No coinciden. Otra vez.' -ForegroundColor Yellow; continue }
    if ($uno.Length -lt 12) { Write-Host 'Tiene que tener al menos 12 caracteres. Otra vez.' -ForegroundColor Yellow; continue }
    # keytool no acepta tildes ni eñes en la contraseña de este tipo de almacén
    if ($uno -notmatch '^[\x21-\x7E ]+$') { Write-Host 'Sin tildes ni eñes: solo letras normales, números y signos. Otra vez.' -ForegroundColor Yellow; continue }
    # Java quita los espacios del principio al leer firma.properties: la compilación no la abriría
    if ($uno -ne $uno.Trim()) { Write-Host 'Sin espacios al principio ni al final. Otra vez.' -ForegroundColor Yellow; continue }
    break
}

New-Item -ItemType Directory -Force $carpeta | Out-Null
$env:RESWITCH_CONTRASENA_TMP = $uno
try {
    # PKCS12: la clave y el almacén llevan la misma contraseña. Válida 100 años.
    & $keytool -genkeypair -keystore $almacen -storetype PKCS12 -alias reswitch -keyalg RSA -keysize 4096 `
        -validity 36500 -dname 'CN=Mvrex, O=Reswitch' -storepass:env RESWITCH_CONTRASENA_TMP | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'keytool no ha podido crear la clave.' }
    & $keytool -exportcert -rfc -keystore $almacen -alias reswitch -storepass:env RESWITCH_CONTRASENA_TMP `
        -file (Join-Path $carpeta 'reswitch-certificado.pem') | Out-Null
    $lista = & $keytool -list -v -keystore $almacen -alias reswitch -storepass:env RESWITCH_CONTRASENA_TMP
    $huella = [regex]::Match(($lista -join "`n"), 'SHA256:\s*([0-9A-F:]+)').Groups[1].Value
    if (-not $huella) { throw 'No se ha podido leer la huella de la clave.' }
    [IO.File]::WriteAllText((Join-Path $carpeta 'huella-sha256.txt'), "$huella`n")
    $texto = "# Firma de Reswitch (creada con tools/crear-firma.ps1). No va a git.`n" +
        "almacen=reswitch.jks`nalias=reswitch`ncontrasena=$(ConvertTo-Propiedad $uno)`n"
    [IO.File]::WriteAllText($propiedades, $texto, (New-Object Text.UTF8Encoding($false)))
} catch {
    # Nada a medias: si algo falla, se puede volver a lanzar desde cero
    Remove-Item -Force -ErrorAction SilentlyContinue $almacen, $propiedades, (Join-Path $carpeta 'reswitch-certificado.pem'),
        (Join-Path $carpeta 'huella-sha256.txt')
    throw
} finally {
    Remove-Item Env:RESWITCH_CONTRASENA_TMP -ErrorAction SilentlyContinue
}
$uno = $null; $dos = $null

Set-Clipboard -Value $huella
Write-Host ''
Write-Host 'Hecho. La firma está en privado\firma.' -ForegroundColor Green
Write-Host ''
Write-Host 'Huella SHA-256 (es pública; ya está copiada, para pegarla en la consola de Google):'
Write-Host "  $huella" -ForegroundColor Cyan
Write-Host ''
Write-Host 'Copia de seguridad, ahora:' -ForegroundColor Yellow
Write-Host "  1. Copia el archivo $almacen a un USB o a tu nube personal (no al repositorio)."
Write-Host '  2. La contraseña, en tu gestor de contraseñas o en papel.'
Write-Host '  Sin las dos cosas no se puede volver a actualizar la app nunca más.'
