param(
    [string]$JavaHome = 'D:\java8',
    [string]$StellarCoreJar = 'D:\new\.minecraft\versions\Mystic Star_Arcane\mods\StellarCore-1.6.8.jar'
)

$ErrorActionPreference = 'Stop'
$project = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..')).Path
$output = Join-Path $project 'build\startup-smoke'
New-Item -ItemType Directory -Force -Path $output | Out-Null
$dependencyRoot = Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1'
function Find-CachedJar([string]$relative, [string]$filename) {
    $jar = Get-ChildItem -LiteralPath (Join-Path $dependencyRoot $relative) -Filter $filename -File -Recurse |
        Select-Object -First 1 -ExpandProperty FullName
    if (-not $jar) { throw "Missing cached dependency: $relative/$filename" }
    return $jar
}
$fastutil = Find-CachedJar 'it.unimi.dsi\fastutil\8.2.1' 'fastutil-8.2.1.jar'
$loggingApi = Find-CachedJar 'org.apache.logging.log4j\log4j-api\2.17.1' 'log4j-api-2.17.1.jar'
$loggingCore = Find-CachedJar 'org.apache.logging.log4j\log4j-core\2.17.1' 'log4j-core-2.17.1.jar'
$asm = Find-CachedJar 'org.ow2.asm\asm\9.8' 'asm-9.8.jar'
$asmTree = Find-CachedJar 'org.ow2.asm\asm-tree\9.8' 'asm-tree-9.8.jar'
$classpath = @($output, $StellarCoreJar, $fastutil, $loggingApi, $loggingCore, $asm, $asmTree) -join ';'
$sources = @(
    (Join-Path $PSScriptRoot 'stubs\net\minecraft\util\ResourceLocation.java'),
    (Join-Path $project 'src\main\java\com\arcanecore\compat\startup\StellarModelCacheWrites.java'),
    (Join-Path $PSScriptRoot 'StellarModelCacheWritesSmoke.java'),
    (Join-Path $PSScriptRoot 'StartupMixinTargetsSmoke.java')
)
& (Join-Path $JavaHome 'bin\javac.exe') -proc:none -encoding UTF-8 -cp $classpath -d $output $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JavaHome 'bin\java.exe') -cp $classpath StellarModelCacheWritesSmoke $output
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$mixinClass = Join-Path $project 'build\classes\java\main\com\arcanecore\mixin\StellarCoreModelDiskCacheMixin.class'
& (Join-Path $JavaHome 'bin\java.exe') -cp $classpath StartupMixinTargetsSmoke $StellarCoreJar $mixinClass
exit $LASTEXITCODE
