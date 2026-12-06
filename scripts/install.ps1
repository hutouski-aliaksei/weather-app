# Builds the debug APK, installs it on the connected phone and starts the app.
. "$PSScriptRoot\common.ps1"
Assert-Device
Invoke-Gradle installDebug
& $Adb shell am start -n "$AppId/dev.weatherapp.MainActivity"
