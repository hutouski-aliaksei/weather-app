# Shared helpers for the dev scripts. Dot-source it: . "$PSScriptRoot\common.ps1"
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$Sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$Adb = Join-Path $Sdk 'platform-tools\adb.exe'
$AppId = 'dev.weatherapp.debug'

function Invoke-Gradle {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$GradleArgs)
    Push-Location $ProjectRoot
    try {
        & .\gradlew.bat @GradleArgs
        if ($LASTEXITCODE -ne 0) { throw "Gradle failed (exit $LASTEXITCODE)" }
    } finally { Pop-Location }
}

function Assert-Device {
    $devices = & $Adb devices | Select-Object -Skip 1 | Where-Object { $_ -match '\tdevice$' }
    if (-not $devices) {
        throw "No phone connected. Enable USB debugging, plug the phone in and allow this computer on the phone screen."
    }
}
