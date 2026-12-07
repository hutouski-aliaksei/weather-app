# Publishes a new version: tests, signed release APK, git tag, GitHub release with the APK.
# Before running: raise versionCode and versionName in app\build.gradle.kts and commit everything.
#   .\scripts\release.ps1 -Notes "Что нового: ..."
# -DryRun builds and checks everything but publishes nothing.
param(
    [Parameter(Mandatory = $true)][string]$Notes,
    [switch]$DryRun
)
. "$PSScriptRoot\common.ps1"

# Windows PowerShell turns any stderr line of a native program into an error under 'Stop'
# (git push and gh write progress there): run them with 'Continue' and judge by the exit code.
function Invoke-Native([scriptblock]$Command, [switch]$AllowFail) {
    $prev = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
    try { & $Command 2>&1 | ForEach-Object { "$_" } } finally { $ErrorActionPreference = $prev }
    if (-not $AllowFail -and $LASTEXITCODE -ne 0) { throw "Failed (exit $LASTEXITCODE): $Command" }
}

# The release key's certificate. A different one means the wrong key: phones would refuse the update.
$ExpectedCert = '8c6b67ecd0775c388b31b89db68a5bf7248369f376d5f3bd87537bd102246526'

Push-Location $ProjectRoot
try {
    if (git status --porcelain) { throw "Uncommitted changes: commit them first." }
    if ((git branch --show-current) -ne 'main') { throw "Release from the main branch." }
    if (-not (Test-Path 'keystore.properties')) { throw "keystore.properties is missing: the release key is not set up on this computer (see README)." }

    $gradle = Get-Content 'app\build.gradle.kts' -Raw
    $version = [regex]::Match($gradle, 'versionName = "([^"]+)"').Groups[1].Value
    $code = [regex]::Match($gradle, 'versionCode = (\d+)').Groups[1].Value
    $repo = [regex]::Match($gradle, 'UPDATE_REPO", "\\"([^"\\]+)\\""').Groups[1].Value
    if (-not $version -or -not $code -or -not $repo) { throw "Could not read versionName / versionCode / UPDATE_REPO from app\build.gradle.kts." }
    $tag = "v$version"
    Write-Host "Version $version (code $code) -> $repo, tag $tag"

    if (git tag --list $tag) { throw "Tag $tag already exists: raise versionName and versionCode." }
    if (-not $DryRun) {
        Invoke-Native { gh release view $tag --repo $repo } -AllowFail | Out-Null
        if ($LASTEXITCODE -eq 0) { throw "Release $tag already exists on GitHub." }
    }

    Invoke-Gradle testDebugUnitTest assembleRelease
    $apk = 'app\build\outputs\apk\release\app-release.apk'
    $apksigner = Join-Path $Sdk 'build-tools\36.0.0\apksigner.bat'
    $cert = (& $apksigner verify --print-certs $apk | Select-String 'Signer #1 certificate SHA-256 digest: (\w+)').Matches.Groups[1].Value
    if ($cert -ne $ExpectedCert) { throw "The APK is not signed with the release key (got '$cert')." }

    New-Item -ItemType Directory -Force 'dist' | Out-Null
    $out = "dist\weather-$version.apk"
    Copy-Item $apk $out -Force
    Get-Item $out | Select-Object FullName, Length

    if ($DryRun) { Write-Host "Dry run: nothing published."; return }
    Invoke-Native { git tag -a $tag -m "Weather $version" }
    Invoke-Native { git push origin main }
    Invoke-Native { git push origin $tag }
    Invoke-Native { gh release create $tag $out --repo $repo --title "Погода $version" --notes $Notes }
    Write-Host "Published: https://github.com/$repo/releases/tag/$tag"
} finally { Pop-Location }
