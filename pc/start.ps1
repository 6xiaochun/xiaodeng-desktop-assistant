param([switch]$AutoStart)
$ErrorActionPreference="Stop"
$exe=Join-Path $PSScriptRoot '..\.venv\Scripts\pythonw.exe'
if (!(Test-Path -LiteralPath $exe)) { throw 'Create .venv first.' }
$exe=(Resolve-Path -LiteralPath $exe).Path
if (!(Test-Path -LiteralPath "$env:LOCALAPPDATA\XiaoDengDesktop\pc.key")) { throw 'Run pair.ps1 first.' }
$file=(Resolve-Path "$PSScriptRoot\agent.py").Path
if($AutoStart){
    $shortcut=(New-Object -ComObject WScript.Shell).CreateShortcut([IO.Path]::Combine([Environment]::GetFolderPath('Startup'),'XiaoDeng Desktop LAN.lnk'))
    $shortcut.TargetPath=$exe
    $shortcut.Arguments='"'+$file+'"'
    $shortcut.WorkingDirectory=$PSScriptRoot
    $shortcut.Save()
}
Start-Process -FilePath $exe -ArgumentList ('"'+$file+'"') -WindowStyle Hidden -PassThru | Select-Object Id,ProcessName
