<#
 Build + publication d'une mise à jour de Nothing Island (côté PC).
 Usage :  .\tools\build-publish.ps1            # version lue dans gradle.properties
          .\tools\build-publish.ps1 -Version 2.0.7
 Prérequis (dans le kit PC) : JDK 17, Android SDK, GitHub CLI (gh) connecté, keystore.properties.
 Le code de l'app vient de GitHub (git pull) : rien d'autre à copier.
#>
param([string]$Version)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

# Outils du kit (adapte si ton kit est ailleurs)
$kit = Join-Path $root "..\build-kit"
if (Test-Path "$kit\jdk17")  { $env:JAVA_HOME = (Resolve-Path "$kit\jdk17").Path; $env:Path = "$env:JAVA_HOME\bin;$env:Path" }
if (Test-Path "$kit\android-sdk") { $env:ANDROID_HOME = (Resolve-Path "$kit\android-sdk").Path; $env:ANDROID_SDK_ROOT = $env:ANDROID_HOME }

git pull --ff-only

$props = Get-Content gradle.properties
if ($Version) {
  $props = $props -replace '^versionName=.*', "versionName=$Version"
  Set-Content gradle.properties $props
}
$ver  = ($props | Where-Object { $_ -match '^versionName=' }) -replace 'versionName=',''
$repo = ($props | Where-Object { $_ -match '^githubRepo=' })  -replace 'githubRepo=',''
Write-Host "Build Nothing Island v$ver  (releases : $repo)"

& .\gradlew.bat assembleRelease --no-daemon
$apk = Get-ChildItem "app\build\outputs\apk\release\*.apk" | Select-Object -First 1
if (-not $apk) { throw "APK introuvable" }

$out = "NothingIsland-$ver.apk"
Copy-Item $apk.FullName $out -Force
gh release create "v$ver" $out --repo $repo --title "v$ver" --generate-notes
Write-Host "Publié : v$ver"
