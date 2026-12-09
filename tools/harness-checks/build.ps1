param(
    [Parameter(Mandatory = $true)][string]$GameDir,
    [string]$AgcJar,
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
