param(
    [string]$JavaHome = 'D:\java8',
    [string]$ModDirectory = 'D:\new\.minecraft\versions\Mystic Star_Arcane\mods'
)

$ErrorActionPreference = 'Stop'
$projectDirectory = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..')).Path
$outputDirectory = Join-Path $projectDirectory 'build\optional-integrations-smoke'
$stubDirectory = Join-Path $outputDirectory 'stubs'
New-Item -ItemType Directory -Force -Path $outputDirectory,$stubDirectory | Out-Null
$cachedModules = Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1'
function Cached-Jar([string]$relative,[string]$name) {
    $file = Get-ChildItem -LiteralPath (Join-Path $cachedModules $relative) -Filter $name -File -Recurse |
        Select-Object -First 1 -ExpandProperty FullName
    if (-not $file) { throw "Missing cached test dependency: $relative/$name" }
    return $file
}
$forgeDirectory = Join-Path $env:USERPROFILE '.gradle\caches\forge_gradle\minecraft_user_repo\net\minecraftforge\forge\1.12.2-14.23.5.2859_mapped_snapshot_20171003-1.12'
$forgeJar = Join-Path $forgeDirectory 'forge-1.12.2-14.23.5.2859_mapped_snapshot_20171003-1.12.jar'
$compiled = Join-Path $projectDirectory 'build\classes\java\main'
$resources = Join-Path $projectDirectory 'src\main\resources'
$classpath = @(
    $outputDirectory, $compiled, $resources, $forgeJar,
    (Join-Path $projectDirectory 'libs\jei_1.12.2-4.16.1.1013.jar'),
    (Cached-Jar 'org.ow2.asm\asm\9.8' 'asm-9.8.jar'),
    (Cached-Jar 'org.ow2.asm\asm-tree\9.8' 'asm-tree-9.8.jar'),
    (Cached-Jar 'zone.rong\mixinbooter\11.13' 'mixinbooter-11.13.jar'),
    (Cached-Jar 'com.google.code.gson\gson\2.8.9' 'gson-2.8.9.jar'),
    (Cached-Jar 'com.google.guava\guava\21.0' 'guava-21.0.jar'),
    (Cached-Jar 'org.apache.logging.log4j\log4j-api\2.17.1' 'log4j-api-2.17.1.jar'),
    (Cached-Jar 'org.apache.logging.log4j\log4j-core\2.17.1' 'log4j-core-2.17.1.jar')
) -join ';'
$javac = Join-Path $JavaHome 'bin\javac.exe'
$java = Join-Path $JavaHome 'bin\java.exe'
$stubSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'stubs') -Filter '*.java' -Recurse | ForEach-Object FullName)
& $javac -proc:none -encoding UTF-8 -cp $classpath -d $stubDirectory $stubSources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $javac -proc:none -encoding UTF-8 -cp $classpath -d $outputDirectory `
    (Join-Path $PSScriptRoot 'OptionalIntegrationSmoke.java') (Join-Path $PSScriptRoot 'ModLoadOrderSmoke.java')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $java -cp $classpath OptionalIntegrationSmoke $compiled $resources $stubDirectory
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $java -cp "$stubDirectory;$classpath" ModLoadOrderSmoke $compiled $ModDirectory
exit $LASTEXITCODE
