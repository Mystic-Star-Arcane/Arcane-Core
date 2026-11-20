param(
    [string]$JavaHome = 'D:\java8',
    [string]$BotaniaJar = 'D:\new\.minecraft\versions\Mystic Star_Arcane\mods\botania-r1.10-377.jar'
)

$ErrorActionPreference = 'Stop'
$projectDirectory = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..')).Path
$output = Join-Path $projectDirectory 'build\botania-mushroom-smoke'
$base = Join-Path $output 'base'
$ffd = Join-Path $output 'ffd'
$cave = Join-Path $output 'cave'
New-Item -ItemType Directory -Force -Path $base,$ffd,$cave | Out-Null
$compiled = Join-Path $projectDirectory 'build\classes\java\main'
$cache = Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1'
function Cached-Jar([string]$relative, [string]$name) {
    $found = Get-ChildItem -LiteralPath (Join-Path $cache $relative) -Recurse -File -Filter $name |
        Select-Object -First 1 -ExpandProperty FullName
    if (-not $found) { throw "Missing cached dependency: $relative/$name" }
    return $found
}
$classpath = @(
    $base, $compiled,
    (Cached-Jar 'org.ow2.asm\asm\9.8' 'asm-9.8.jar'),
    (Cached-Jar 'org.ow2.asm\asm-tree\9.8' 'asm-tree-9.8.jar'),
    (Cached-Jar 'zone.rong\mixinbooter\11.13' 'mixinbooter-11.13.jar')
) -join ';'
$java = Join-Path $JavaHome 'bin\java.exe'
$javac = Join-Path $JavaHome 'bin\javac.exe'
function Run-Native([string]$command, [string[]]$arguments) {
    & $command @arguments
    if ($LASTEXITCODE -ne 0) { throw "$command failed with exit code $LASTEXITCODE" }
}
$heightFixtures = Join-Path $PSScriptRoot '..\height'
$sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'stubs') -Filter '*.java' -Recurse | ForEach-Object FullName)
$sources += @(
    (Join-Path $heightFixtures 'base\net\minecraft\world\World.java'),
    (Join-Path $heightFixtures 'base\net\minecraft\launchwrapper\Launch.java'),
    (Join-Path $heightFixtures 'base\net\minecraft\launchwrapper\LaunchClassLoader.java'),
    (Join-Path $PSScriptRoot 'BotaniaMushroomSmoke.java')
)
Run-Native $javac (@('-proc:none', '-encoding', 'UTF-8', '-cp', $classpath, '-d', $base) + $sources)
Run-Native $javac @('-proc:none', '-cp', $base, '-d', $ffd, (Join-Path $PSScriptRoot 'ffd\xy177\farmersfuturedelight\core\FFDHeightHooks.java'))
Run-Native $javac @('-proc:none', '-cp', $base, '-d', $cave, (Join-Path $heightFixtures 'cave\net\celestiald\cavebiomes\api\WorldHeightAPI.java'))
Run-Native $java @('-cp', $classpath, 'BotaniaMushroomSmoke', $BotaniaJar, '0', '256', '0', '256', 'vanilla')
Run-Native $java @('-cp', "$classpath;$ffd", 'BotaniaMushroomSmoke', $BotaniaJar, '-64', '320', '0', '256', 'ffd')
Run-Native $java @('-cp', "$classpath;$cave", 'BotaniaMushroomSmoke', $BotaniaJar, '-96', '384', '-96', '384', 'cave')
Run-Native $java @('-cp', "$classpath;$cave;$ffd", 'BotaniaMushroomSmoke', $BotaniaJar, '-96', '384', '-96', '384', 'both')
