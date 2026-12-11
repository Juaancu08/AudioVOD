# Copiar un secreto al portapapeles sin que entre en su historial (Win+V) ni en el portapapeles en la nube, como un
# gestor de contraseñas. Lo usan tools\secretos-github.ps1 y tools\secreto-servidor.ps1 (con «. $PSScriptRoot\portapapeles.ps1»).
# Quien lo usa vacía el portapapeles en un «finally», para que el secreto no se quede allí si se corta a medias.

Add-Type -AssemblyName System.Windows.Forms

function Set-SecretoPortapapeles([string]$Texto) {
    $datos = New-Object System.Windows.Forms.DataObject
    $datos.SetData([System.Windows.Forms.DataFormats]::UnicodeText, $Texto)
    $datos.SetData('CanIncludeInClipboardHistory', (New-Object IO.MemoryStream (, [byte[]](0, 0, 0, 0))))
    $datos.SetData('CanUploadToCloudClipboard', (New-Object IO.MemoryStream (, [byte[]](0, 0, 0, 0))))
    [System.Windows.Forms.Clipboard]::SetDataObject($datos, $true)
}

function Clear-SecretoPortapapeles {
    [System.Windows.Forms.Clipboard]::Clear()
}
