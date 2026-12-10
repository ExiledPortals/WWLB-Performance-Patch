<#
.SYNOPSIS
  Build the What We Left Behind 4.5.3 performance patch as a drop-in jar and release zip.
.DESCRIPTION
  Patches the official What We Left Behind 4.5.3 jar, runs the helper checks, loads every patched class
  against the given Starsector API to catch broken bytecode, and writes dist\WWLB-Performance-Patch-4.5.3.zip.
.PARAMETER MpcJar
  The official niko_morePlanetaryConditions.jar from What We Left Behind 4.5.3.
.PARAMETER StarsectorCore
  A starsector-core folder holding starfarer.api.jar, json.jar, log4j-1.2.9.jar, lwjgl.jar and lwjgl_util.jar.
.PARAMETER KotlinJar
  LazyLib-Kotlin.jar from LazyLib, needed to load the patched Kotlin classes during verification.
.PARAMETER JdkBin
  The bin folder of a JDK 17.
#>
param(
    [Parameter(Mandatory)] [string]$MpcJar,
    [Parameter(Mandatory)] [string]$StarsectorCore,
    [Parameter(Mandatory)] [string]$KotlinJar,
    [string]$JdkBin = 'C:\Program Files\Java\jdk-17\bin'
)
$ErrorActionPreference = 'Stop'

$mpcVersion = '4.5.3'
$expectedJarSha256 = 'CABED5F4BE7025F05A1ACE80451CD193E814E04FAAC3F54CC32B74D318AD4F3B'
$modFolder = 'What We Left Behind'
$jarName = 'niko_morePlanetaryConditions.jar'

$actualJarSha256 = (Get-FileHash -Algorithm SHA256 $MpcJar).Hash
if ($actualJarSha256 -ne $expectedJarSha256) {
    throw "$MpcJar is not the official What We Left Behind $mpcVersion jar (SHA-256 $actualJarSha256)"
}

$root = $PSScriptRoot
$build = Join-Path $root 'build'
$dist = Join-Path $root 'dist'
Remove-Item -Recurse -Force $build, $dist -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force "$build\helper", "$build\test", "$build\patcher", "$build\package\$modFolder\jars", $dist | Out-Null

$api = Join-Path $StarsectorCore 'starfarer.api.jar'
$coreLibs = @('log4j-1.2.9.jar', 'json.jar', 'lwjgl.jar', 'lwjgl_util.jar') | ForEach-Object { Join-Path $StarsectorCore $_ }
$compileCp = (@($api) + $coreLibs) -join ';'
$asmExports = @('asm', 'asm.tree') | ForEach-Object { '--add-exports'; "java.base/jdk.internal.org.objectweb.$_=ALL-UNNAMED" }

& "$JdkBin\javac.exe" --release 17 -nowarn -cp $compileCp -d "$build\helper" (Get-ChildItem "$root\src" -Recurse -Filter *.java).FullName
if ($LASTEXITCODE -ne 0) { throw 'helper compile failed' }
& "$JdkBin\javac.exe" --release 17 -nowarn -cp "$compileCp;$build\helper" -d "$build\test" (Get-ChildItem "$root\test" -Recurse -Filter *.java).FullName
if ($LASTEXITCODE -ne 0) { throw 'test compile failed' }
& "$JdkBin\java.exe" -cp "$compileCp;$build\helper;$build\test" mpcperfpatch.StormSimulationPauseTest
if ($LASTEXITCODE -ne 0) { throw 'helper tests failed' }

& "$JdkBin\javac.exe" @asmExports -nowarn -d "$build\patcher" (Get-ChildItem "$root\patcher" -Filter *.java).FullName
if ($LASTEXITCODE -ne 0) { throw 'patcher compile failed' }
$patchedJar = "$build\package\$modFolder\jars\$jarName"
& "$JdkBin\java.exe" @asmExports -cp "$build\patcher" MpcPatcher $MpcJar $patchedJar "$build\helper"
if ($LASTEXITCODE -ne 0) { throw 'patching failed' }

& "$JdkBin\java.exe" -cp "$build\patcher" VerifyPatchedClasses $patchedJar $api $KotlinJar @coreLibs
if ($LASTEXITCODE -ne 0) { throw 'patched classes failed verification' }

Copy-Item "$root\PERFORMANCE_PATCH.txt" "$build\package\$modFolder\PERFORMANCE_PATCH.txt"
$zip = Join-Path $dist "WWLB-Performance-Patch-$mpcVersion.zip"
& "$JdkBin\jar.exe" --create --no-manifest --file $zip -C "$build\package" $modFolder
if ($LASTEXITCODE -ne 0) { throw 'zip failed' }
Write-Host "Built $zip"
Write-Host "Patched jar SHA-256: $((Get-FileHash -Algorithm SHA256 $patchedJar).Hash)"
