<#
.SYNOPSIS
  Builds the AGC Harness Checks test mod and installs it into a Starsector install's mods folder.

.DESCRIPTION
  Compiles src/ against the game, LazyLib and the AGC jar, packs jars/agc-harness-checks.jar and copies mod/ plus the
  jar to <GameDir>\mods\AGCHarnessChecks. The mod still has to be enabled in enabled_mods.json, and AGC itself has to
  be installed in the same mods folder.

.EXAMPLE
  .\tools\harness-checks\build.ps1 -GameDir E:\Dev\Starsector-0.98.5a-RC9
#>
param(
    [Parameter(Mandatory = $true)][string]$GameDir,
    # The AGC jar to compile against. Defaults to the newest jar under jars/agc in this repo.
    [string]$AgcJar,
    # Where LazyLib is installed. Defaults to <GameDir>\mods\LazyLib.
    [string]$LazyLibDir,
    [string]$JavaHome = 'C:\Program Files\Java\jdk-17'
)

$ErrorActionPreference = 'Stop'
$here = $PSScriptRoot
$repo = Resolve-Path (Join-Path $here '..\..')

if (-not $AgcJar) {
    $AgcJar = Get-ChildItem (Join-Path $repo 'jars\agc') -Recurse -Filter 'AdvancedGunneryControl-*.jar' |
        Where-Object { $_.Name -notmatch 'sources' } | Sort-Object LastWriteTime -Descending | Select-Object -First 1 -ExpandProperty FullName
}
if (-not $AgcJar -or -not (Test-Path $AgcJar)) { throw "No AGC jar found. Build it with gradlew jar or pass -AgcJar." }
if (-not $LazyLibDir) { $LazyLibDir = Join-Path $GameDir 'mods\LazyLib' }

$core = Join-Path $GameDir 'starsector-core'
$classpath = @(
    (Get-ChildItem $core -Filter '*.jar').FullName
    (Get-ChildItem (Join-Path $LazyLibDir 'jars') -Recurse -Filter '*.jar').FullName
    $AgcJar
) -join ';'

$build = Join-Path $here 'build'
$classes = Join-Path $build 'classes'
if (Test-Path $build) { Remove-Item $build -Recurse -Force }
New-Item -ItemType Directory -Force $classes | Out-Null

$sources = (Get-ChildItem (Join-Path $here 'src') -Recurse -Filter '*.java').FullName
& (Join-Path $JavaHome 'bin\javac.exe') --release 17 -nowarn -encoding UTF-8 -cp $classpath -d $classes @sources
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

$modDir = Join-Path $build 'AGCHarnessChecks'
Copy-Item (Join-Path $here 'mod') $modDir -Recurse
New-Item -ItemType Directory -Force (Join-Path $modDir 'jars') | Out-Null
& (Join-Path $JavaHome 'bin\jar.exe') --create --file (Join-Path $modDir 'jars\agc-harness-checks.jar') -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar failed" }

$target = Join-Path $GameDir 'mods\AGCHarnessChecks'
if (Test-Path $target) { Remove-Item $target -Recurse -Force }
Copy-Item $modDir $target -Recurse
"Installed to $target (compiled against $AgcJar)"
