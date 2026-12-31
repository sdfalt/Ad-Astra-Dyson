# ============================================================================
#  Campus Deco - build script
#
#  Compiles src/main/java against the cached NeoForge 21.1.252 (mojmap)
#  development jar in libs/ and packs the result, together with
#  src/main/resources, into build/libs/campusdeco-1.0.0.jar
#
#  Usage:
#    powershell -ExecutionPolicy Bypass -File build.ps1
#    powershell -ExecutionPolicy Bypass -File build.ps1 -Clean
# ============================================================================
param(
    [switch]$Clean
)

$ErrorActionPreference = 'Stop'

$root      = $PSScriptRoot
$srcJava   = Join-Path $root 'src\main\java'
$srcRes    = Join-Path $root 'src\main\resources'
$libs      = Join-Path $root 'libs'
$buildDir  = Join-Path $root 'build'
$classes   = Join-Path $buildDir 'classes'
$libOut    = Join-Path $buildDir 'libs'
$jarName   = 'campusdeco-1.0.0.jar'

$javaHome  = 'D:\java1'
$javac     = Join-Path $javaHome 'bin\javac.exe'
$jarTool   = Join-Path $javaHome 'bin\jar.exe'

if (-not (Test-Path $javac)) { throw "javac not found at $javac (set `$javaHome)" }

if ($Clean) {
    foreach ($d in @($classes, $libOut)) {
        if (Test-Path $d) { Remove-Item $d -Recurse -Force }
    }
}

New-Item -ItemType Directory -Force -Path $classes, $libOut | Out-Null

# ---------------------------------------------------------------- classpath
$cpJars = Get-ChildItem $libs -Filter *.jar | Sort-Object Name
if ($cpJars.Count -eq 0) { throw "no jars in $libs" }
$classpath = ($cpJars | ForEach-Object { $_.FullName }) -join ';'
Write-Host ("classpath: {0} jars" -f $cpJars.Count)

# ------------------------------------------------------------------ compile
$sources = Get-ChildItem $srcJava -Recurse -Filter *.java
if ($sources.Count -eq 0) { throw "no .java files in $srcJava" }

$sourceList = Join-Path $buildDir 'sources.txt'
($sources | ForEach-Object { $_.FullName }) | Set-Content -Path $sourceList -Encoding ASCII

Write-Host ("compiling {0} java files ..." -f $sources.Count)
& $javac -encoding UTF-8 --release 21 -proc:none -Xlint:-options -cp $classpath -d $classes "@$sourceList"
if ($LASTEXITCODE -ne 0) { throw "javac failed with exit code $LASTEXITCODE" }

# ---------------------------------------------------------------- resources
Write-Host "copying resources ..."
Copy-Item (Join-Path $srcRes '*') $classes -Recurse -Force

# ------------------------------------------------------------------- package
$jarPath = Join-Path $libOut $jarName
if (Test-Path $jarPath) { Remove-Item $jarPath -Force }
& $jarTool --create --file $jarPath -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar failed with exit code $LASTEXITCODE" }

$size = [math]::Round((Get-Item $jarPath).Length / 1KB, 1)
Write-Host ""
Write-Host "BUILD OK -> $jarPath ($size KB)"
Write-Host "install: copy this jar into the server's mods/ and the client's mods/ folder"
