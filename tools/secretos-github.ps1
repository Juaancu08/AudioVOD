# Prepara la firma de Reswitch para que GitHub firme las releases. Se hace una vez, después de tools\crear-firma.ps1.
#
#   powershell -ExecutionPolicy Bypass -File tools\secretos-github.ps1
#
# Lo lanza el usuario en su propia ventana. Deja en el portapapeles el almacén de la clave (en texto) para pegarlo en
# la web del repositorio como secreto; la contraseña la escribe él allí. Nada de esto pasa por ningún chat. GitHub
# guarda los secretos cifrados y no deja volver a leerlos a nadie.

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$almacen = Join-Path $root 'privado\firma\reswitch.jks'
if (-not (Test-Path $almacen)) { throw 'No hay firma en privado\firma: primero, tools\crear-firma.ps1.' }

$web = 'https://github.com/Mvrex/Reswitch/settings/secrets/actions/new'
Write-Host ''
Write-Host 'Secretos de GitHub para firmar Reswitch' -ForegroundColor Cyan
Write-Host "Abre en el navegador, con tu sesión de GitHub: $web"
Write-Host '(es Settings -> Secrets and variables -> Actions -> New repository secret)'
Write-Host ''

# Al portapapeles sin pasar por su historial (Win+V) ni por el portapapeles en la nube
. (Join-Path $PSScriptRoot 'portapapeles.ps1')
try {
    Set-SecretoPortapapeles ([Convert]::ToBase64String([IO.File]::ReadAllBytes($almacen)))
    Write-Host 'Secreto 1 de 2 (el almacén ya está copiado):' -ForegroundColor Yellow
    Write-Host '  Name:   RESWITCH_ALMACEN'
    Write-Host '  Secret: pega (Ctrl+V) y pulsa «Add secret».'
    Read-Host 'Pulsa Intro cuando lo hayas guardado'
} finally {
    Clear-SecretoPortapapeles
}

Write-Host ''
Write-Host 'Secreto 2 de 2: vuelve a abrir la misma dirección.' -ForegroundColor Yellow
Write-Host '  Name:   RESWITCH_CONTRASENA'
Write-Host '  Secret: escribe tú la contraseña de la firma y pulsa «Add secret».'
Read-Host 'Pulsa Intro cuando lo hayas guardado'

Write-Host ''
Write-Host 'Listo. En Settings -> Secrets and variables -> Actions tienen que verse RESWITCH_ALMACEN y RESWITCH_CONTRASENA.' -ForegroundColor Green
