param(
    [string]$JavaHome = 'D:\java8',
    [string]$StellarCoreJar = 'D:\new\.minecraft\versions\Mystic Star_Arcane\mods\StellarCore-1.6.8.jar',
    [string]$CTMJar = 'D:\new\.minecraft\versions\Mystic Star_Arcane\mods\CTM-MC1.12.2-1.0.2.31.jar',
    [string]$FFDJar = 'D:\new\.minecraft\versions\Mystic Star_Arcane\mods\farmers-future-delight-1.6.1.jar',
    [string]$HammerLibJar = 'D:\new\.minecraft\versions\Mystic Star_Arcane\mods\HammerLib-1.12.2-12.2.66.jar',
    [string]$KonkreteJar = 'D:\new\.minecraft\versions\Mystic Star_Arcane\mods\konkrete_forge_1.6.1_MC_1.12-1.12.2.jar',
    [string]$FancyMenuJar = 'D:\new\.minecraft\versions\Mystic Star_Arcane\mods\fancymenu_forge_2.14.9_MC_1.12-1.12.2.jar',
    [string]$MoreTConJar = 'D:\new\.minecraft\versions\Mystic Star_Arcane\mods\moretcon-V14hf2.jar'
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
$mixin = Find-CachedJar 'zone.rong\mixinbooter\11.13' 'mixinbooter-11.13.jar'
$compiledMain = Join-Path $project 'build\classes\java\main'
$classpath = @($output, $compiledMain, $StellarCoreJar, $fastutil, $loggingApi, $loggingCore, $asm, $asmTree, $mixin) -join ';'
$sources = @(
    (Join-Path $PSScriptRoot 'stubs\net\minecraft\util\ResourceLocation.java'),
    (Join-Path $PSScriptRoot 'stubs\net\minecraft\block\Block.java'),
    (Join-Path $PSScriptRoot 'stubs\net\minecraft\client\renderer\block\model\ModelResourceLocation.java'),
    (Join-Path $project 'src\main\java\com\arcanecore\compat\startup\StellarModelCacheWrites.java'),
    (Join-Path $PSScriptRoot 'StellarModelCacheWritesSmoke.java'),
    (Join-Path $PSScriptRoot 'StartupMixinTargetsSmoke.java'),
    (Join-Path $PSScriptRoot 'StartupFileCopiesSmoke.java'),
    (Join-Path $PSScriptRoot 'HammerLibCalendarSplashesSmoke.java'),
    (Join-Path $PSScriptRoot 'RegistrationSnapshotCacheSmoke.java'),
    (Join-Path $PSScriptRoot 'ModelHotspotSmoke.java')
)
& (Join-Path $JavaHome 'bin\javac.exe') -proc:none -encoding UTF-8 -cp $classpath -d $output $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JavaHome 'bin\java.exe') -cp $classpath StellarModelCacheWritesSmoke $output
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$mixinClass = Join-Path $project 'build\classes\java\main\com\arcanecore\mixin\StellarCoreModelDiskCacheMixin.class'
& (Join-Path $JavaHome 'bin\java.exe') -cp $classpath StartupMixinTargetsSmoke $StellarCoreJar $mixinClass $CTMJar $FFDJar $compiledMain $HammerLibJar $KonkreteJar $MoreTConJar
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JavaHome 'bin\java.exe') -cp $classpath ModelHotspotSmoke
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JavaHome 'bin\java.exe') -cp $classpath StartupFileCopiesSmoke $output $FancyMenuJar
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JavaHome 'bin\java.exe') -cp $classpath HammerLibCalendarSplashesSmoke $HammerLibJar $compiledMain
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $JavaHome 'bin\java.exe') -cp $classpath RegistrationSnapshotCacheSmoke
exit $LASTEXITCODE
