# Build signed AAB for Play Console Internal testing.
# Requires: keystore.properties (API/Docker not needed for the build itself).

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot\..

if (-not (Test-Path "keystore.properties")) {
    throw "Missing keystore.properties - create upload keystore first"
}

# AGP needs JDK 11+. Prefer Android Studio JBR over system Java 8.
$jbr = "C:\Program Files\Android\Android Studio\jbr"
if (Test-Path "$jbr\bin\java.exe") {
    $env:JAVA_HOME = $jbr
    $env:PATH = "$jbr\bin;" + $env:PATH
}

.\gradlew.bat :app:bundleRelease
Write-Host ""
Write-Host "AAB: app\build\outputs\bundle\release\app-release.aab"
Write-Host "Next: Play Console -> Testing -> Internal testing -> Create release -> Upload AAB"
Write-Host "Data safety: fill from docs/PLAY_DATA_SAFETY.md"
