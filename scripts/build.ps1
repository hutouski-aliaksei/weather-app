# Builds the debug APK: app\build\outputs\apk\debug\app-debug.apk
. "$PSScriptRoot\common.ps1"
Invoke-Gradle assembleDebug
Get-Item (Join-Path $ProjectRoot 'app\build\outputs\apk\debug\app-debug.apk') | Select-Object FullName, Length
