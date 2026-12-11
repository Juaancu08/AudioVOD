# Prepara el secreto de GitHub con la dirección del servidor, que la app y la extensión llevan dentro al publicarse
# (.github/workflows/publicar.yml). Se hace una vez, o cuando cambie el dominio.
#
#   powershell -ExecutionPolicy Bypass -File tools\secreto-servidor.ps1
#
# Lo lanza el usuario en su propia ventana. Lee la dirección de privado\servidor.txt (la misma con la que se compila
# en este PC), la deja en el portapapeles y explica dónde pegarla. La dirección nunca va a git: el repositorio es público.

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$archivo = Join-Path $root 'privado\servidor.txt'
if (-not (Test-Path $archivo)) { throw 'Falta privado\servidor.txt con la dirección (https://tudominio), una sola línea.' }
$direccion = (Get-Content -Raw $archivo).Trim().TrimEnd('/')
if ($direccion -notmatch '^https://[A-Za-z0-9.-]+(:[0-9]+)?$') {
    throw "privado\servidor.txt tiene que ser https://tudominio, sin nada detrás."
}

$web = 'https://github.com/Mvrex/Reswitch/settings/secrets/actions/new'
Write-Host ''
Write-Host 'Secreto de GitHub con la dirección del servidor' -ForegroundColor Cyan
Write-Host "Abre en el navegador, con tu sesión de GitHub: $web"
Write-Host '(es Settings -> Secrets and variables -> Actions -> New repository secret)'
Write-Host ''
# Al portapapeles sin pasar por su historial (Win+V) ni por el portapapeles en la nube
. (Join-Path $PSScriptRoot 'portapapeles.ps1')
try {
    Set-SecretoPortapapeles $direccion
    Write-Host 'La dirección ya está copiada:' -ForegroundColor Yellow
    Write-Host '  Name:   RESWITCH_SERVIDOR'
    Write-Host '  Secret: pega (Ctrl+V) y pulsa «Add secret».'
    Read-Host 'Pulsa Intro cuando lo hayas guardado'
} finally {
    Clear-SecretoPortapapeles
}
Write-Host ''
Write-Host 'Listo. En Settings -> Secrets and variables -> Actions tiene que verse RESWITCH_SERVIDOR.' -ForegroundColor Green
