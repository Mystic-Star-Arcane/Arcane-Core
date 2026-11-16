param([string]$JavaHome = 'D:\java8')

$ErrorActionPreference = 'Stop'
$project = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..')).Path
$output = Join-Path $project 'build\raw-ore-recipe-smoke'
New-Item -ItemType Directory -Force -Path $output | Out-Null
$sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'stubs') -Filter '*.java' -File -Recurse | ForEach-Object { $_.FullName })
$sources += Join-Path $project 'src\main\java\com\arcanecore\compat\ffd\RawOreRecipeCompat.java'
$sources += Join-Path $project 'src\main\java\com\arcanecore\compat\ffd\RawCoalDropCompat.java'
$sources += Join-Path $PSScriptRoot 'RawOreRecipeCompatSmoke.java'
$sources += Join-Path $PSScriptRoot 'RawCoalDropSmoke.java'
& (Join-Path $JavaHome 'bin\javac.exe') -encoding UTF-8 -d $output $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JavaHome 'bin\java.exe') -cp $output RawOreRecipeCompatSmoke
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JavaHome 'bin\java.exe') -cp $output RawCoalDropSmoke
exit $LASTEXITCODE
