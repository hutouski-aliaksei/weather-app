# Saves a screenshot of the connected phone to screenshots\<name>.png
param([string]$Name = (Get-Date -Format 'yyyyMMdd-HHmmss'))
. "$PSScriptRoot\common.ps1"
Assert-Device
$dir = Join-Path $ProjectRoot 'screenshots'
New-Item -ItemType Directory -Force $dir | Out-Null
$remote = '/sdcard/weatherapp-screen.png'
& $Adb shell screencap -p $remote
$file = Join-Path $dir "$Name.png"
& $Adb pull $remote $file | Out-Null
& $Adb shell rm $remote
$file
