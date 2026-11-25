param(
    [string]$JavaHome = 'D:\java8',
    [string]$CraftTweakerJar = 'D:\new\.minecraft\versions\Mystic Star_Arcane\mods\CraftTweaker2-1.12-4.1.20.718.jar',
    [string]$ScriptPath = 'D:\new\.minecraft\versions\Mystic Star_Arcane\scripts\Misc\Auto\rawOre.zs',
    [string]$CampfireScriptPath = 'D:\new\.minecraft\versions\Mystic Star_Arcane\scripts\Misc\Auto\ffd_campfire_bituminous.zs'
)
$ErrorActionPreference = 'Stop'
$projectDirectory = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..')).Path
$outputDirectory = Join-Path $projectDirectory 'build\crafttweaker-script-smoke'
New-Item -ItemType Directory -Force -Path $outputDirectory | Out-Null
$moduleCache = Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1'
function Cached-Jar([string]$relative, [string]$name) {
    $result = Get-ChildItem -LiteralPath (Join-Path $moduleCache $relative) -Filter $name -File -Recurse |
        Select-Object -First 1 -ExpandProperty FullName
    if (-not $result) { throw "Missing cached dependency: $relative/$name" }
    return $result
}
$classpath = @(
    $outputDirectory, $CraftTweakerJar,
    (Cached-Jar 'org.ow2.asm\asm\9.8' 'asm-9.8.jar'),
    (Cached-Jar 'org.ow2.asm\asm-commons\9.8' 'asm-commons-9.8.jar'),
    (Cached-Jar 'org.ow2.asm\asm-tree\9.8' 'asm-tree-9.8.jar'),
    (Cached-Jar 'com.google.guava\guava\21.0' 'guava-21.0.jar'),
    (Cached-Jar 'com.google.code.gson\gson\2.8.9' 'gson-2.8.9.jar')
) -join ';'
& (Join-Path $JavaHome 'bin\javac.exe') -proc:none -encoding UTF-8 -cp $classpath -d $outputDirectory (Join-Path $PSScriptRoot 'RawOreCraftingScriptSmoke.java')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Push-Location -LiteralPath $outputDirectory
try {
    & (Join-Path $JavaHome 'bin\java.exe') -cp $classpath RawOreCraftingScriptSmoke $ScriptPath $CampfireScriptPath
    $resultCode = $LASTEXITCODE
} finally { Pop-Location }
exit $resultCode
