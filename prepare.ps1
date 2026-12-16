#Requires -Version 7.2
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

function Get-VerifiedFile([string]$RelativePath, [string]$Url, [string]$Sha256) {
    $file = Join-Path $PSScriptRoot $RelativePath
    if (Test-Path -LiteralPath $file) {
        if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $Sha256) {
            throw "Unexpected hash for $RelativePath. Check and move the file before retrying."
        }
    } else {
        $null = New-Item -ItemType Directory -Path (Split-Path $file) -Force
        $tmp = "$file.$([guid]::NewGuid()).part"
        try {
            Invoke-WebRequest -Uri $Url -OutFile $tmp -TimeoutSec 300
            if ((Get-FileHash -LiteralPath $tmp -Algorithm SHA256).Hash -ne $Sha256) {
                throw "SHA-256 mismatch for $RelativePath"
            }
            [IO.File]::Move($tmp, $file)
        } finally {
            if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp }
        }
    }
    Write-Host "Verified $RelativePath"
}

Get-VerifiedFile 'app/libs/jna.aar' 'https://repo.maven.apache.org/maven2/net/java/dev/jna/jna/5.13.0/jna-5.13.0.aar' '3A03DAF5A7212201C3A9B44F734DFC9BABB3ADDCB5CBFA639F9F535E887925C0'
Get-VerifiedFile 'app/libs/vosk.aar' 'https://repo.maven.apache.org/maven2/com/alphacephei/vosk-android/0.3.47/vosk-android-0.3.47.aar' 'E3B82BB877753569F5E5F007807E4BC6165C34BA04E772D1DF93552AF0D27FFA'
Get-VerifiedFile 'app/src/main/assets/cn.zip' 'https://alphacephei.com/vosk/models/vosk-model-small-cn-0.22.zip' '3AF8B0E7E0F835AE9D414CE5DF580237A3CFB08D586C9FBBB0F7FF29AD5B14BA'
