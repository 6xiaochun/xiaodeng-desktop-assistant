#Requires -Version 7.2
param(
    [Parameter(Mandatory)][string]$InterfaceAlias,
    [string]$Apk = (Join-Path $PSScriptRoot 'app\build\outputs\apk\debug\app-debug.apk'),
    [string]$WifiInterface = 'wlan0',
    [switch]$DeepSeek
)
$ErrorActionPreference='Stop'
$base=Join-Path $env:LOCALAPPDATA 'XiaoDengDesktop'
$adb=(Get-Command adb.exe -CommandType Application).Source
$java=(Get-Command java.exe -CommandType Application).Source
if ($WifiInterface -notmatch '^[a-zA-Z0-9_]{1,32}$') { throw 'Invalid Wi-Fi interface' }
if ((& $adb -d get-state) -ne 'device') { throw 'Authorize one USB device' }
$installed=(& $adb -d shell pm path home.xiaodeng) -join ''
if ($installed -notmatch '^package:(/[A-Za-z0-9_./=~+-]+/base\.apk)$') { throw 'Install the local single APK first' }
$installed=$Matches[1]
$sha=((& $adb -d shell sha256sum $installed) -split ' ')[0]
if (!$sha -or $sha -ne (Get-FileHash -LiteralPath $Apk -Algorithm SHA256).Hash) { throw 'Installed APK differs from local APK' }
$r=(& $adb -d shell am broadcast --user 0 --receiver-foreground -a home.xiaodeng.PAIR -n home.xiaodeng/.Pair --es slot public) -join ' '
if($r -notmatch 'data="([A-Za-z0-9+/=]+)"'){throw 'Keystore unavailable'}
$pub=$Matches[1]
function Send-SealedSetting([string]$slot,[string]$value){
    if($value.Length -lt 16 -or $value.Length -gt 189){throw 'Check setting length'}
    $proc=[Diagnostics.ProcessStartInfo]::new($java)
    $proc.ArgumentList.Add("$PSScriptRoot\pc\Seal.java")
    $proc.ArgumentList.Add($pub)
    $proc.UseShellExecute=$false
    $proc.CreateNoWindow=$true
    $proc.RedirectStandardInput=$true
    $proc.RedirectStandardOutput=$true
    $proc.StandardInputEncoding=[Text.UTF8Encoding]::new($false)
    $job=[Diagnostics.Process]::Start($proc)
    $job.StandardInput.Write($value)
    $job.StandardInput.Close()
    $blob=$job.StandardOutput.ReadToEnd()
    $job.WaitForExit()
    if($job.ExitCode -ne 0 -or $blob.Length -lt 300){throw 'Encryption failed'}
    $reply=& $adb -d shell am broadcast --user 0 --receiver-foreground -a home.xiaodeng.PAIR -n home.xiaodeng/.Pair --es slot $slot --es blob $blob
    if(($reply -join ' ') -notmatch 'data="paired"'){throw 'Pairing failed'}
    Write-Output "$slot paired"
}
$adapter=@(Get-NetAdapter | Where-Object { $_.Name -eq $InterfaceAlias -and $_.Status -eq 'Up' })
if ($adapter.Count -ne 1) { throw 'Select one active Ethernet adapter' }
$local=@(Get-NetIPAddress -InterfaceIndex $adapter[0].ifIndex -AddressFamily IPv4 |
    Where-Object { $_.PrefixLength -eq 24 -and $_.IPAddress -like '192.168.*' })
if ($local.Count -ne 1) { throw 'Use a 192.168.x.x /24 network' }
$mac=$adapter[0].MacAddress.Replace('-','')
if ($mac -notmatch '^[0-9a-f]{12}$') { throw 'Invalid adapter MAC' }
$remote=(& $adb -d shell ip -4 addr show $WifiInterface) -join ' '
if ($remote -notmatch 'inet ([0-9.]+)/24\b') { throw 'Connect Android to Wi-Fi (/24)' }
$ip=$Matches[1]
$hostAddress=$local[0].IPAddress
if ($ip.Substring(0,$ip.LastIndexOf('.')) -ne $hostAddress.Substring(0,$hostAddress.LastIndexOf('.'))) {
    throw 'Use the same trusted /24 network'
}
$null=New-Item -ItemType Directory -Path $base -Force
$file=Join-Path $base 'pc.key'
if(!(Test-Path $file)){
    $k=[Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
    [IO.File]::WriteAllBytes($file,[Security.Cryptography.ProtectedData]::Protect($k,$null,'CurrentUser'))
}
$key=[Security.Cryptography.ProtectedData]::Unprotect([IO.File]::ReadAllBytes($file),$null,'CurrentUser')
Send-SealedSetting 'pc' "$hostAddress,$mac,$([Convert]::ToBase64String($key))"
Set-Content "$base\phone.txt" $ip -Encoding ascii
if ($DeepSeek) {
    $credential = Read-Host 'Optional DeepSeek API key (local input)' -AsSecureString
    try {
        Send-SealedSetting 'ai' ([Net.NetworkCredential]::new('', $credential).Password)
    } finally {
        $credential.Dispose()
    }
}
