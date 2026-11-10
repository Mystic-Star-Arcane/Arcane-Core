param(
    [Parameter(Mandatory = $true)][string]$FfdJar,
    [Parameter(Mandatory = $true)][string]$ForgeSrgJar,
    [string]$JavaHome = $env:JAVA_HOME
)

$ErrorActionPreference = 'Stop'
$project = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..')).Path
$output = Join-Path $project 'build\ffd-osv-parser-smoke'
$testConfig = Join-Path $output 'config'
$cache = Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1'
$javac = Join-Path $JavaHome 'bin\javac.exe'
$java = Join-Path $JavaHome 'bin\java.exe'
New-Item -ItemType Directory -Force -Path $output | Out-Null

foreach ($name in @('custom_deepslate_ores', 'custom_raw_ores')) {
    $destination = Join-Path $testConfig ('farmers_future_delight\' + $name)
    New-Item -ItemType Directory -Force -Path $destination | Out-Null
    Copy-Item -Path (Join-Path $project ('config\ffd-osv-migration\' + $name + '\*.json')) `
        -Destination $destination -Force
}

& $javac -encoding UTF-8 -d $output `
    (Join-Path $project 'src\main\java\com\arcanecore\compat\ffd\OsvDeepslateNames.java') `
    (Join-Path $PSScriptRoot 'OsvDeepslateNamesSmoke.java') `
    (Join-Path $PSScriptRoot 'FfdConfigSmoke.java')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $java -cp $output OsvDeepslateNamesSmoke
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$classpath = @($output, $FfdJar, $ForgeSrgJar)
$packages = @(
    'com.google.code.gson\gson\2.8.9',
    'org.apache.logging.log4j\log4j-api\2.19.0',
    'org.apache.logging.log4j\log4j-core\2.19.0',
    'com.google.guava\guava\21.0',
    'org.apache.commons\commons-lang3\3.5',
    'commons-io\commons-io\2.5',
    'net.minecraft\launchwrapper\1.12',
    'org.ow2.asm\asm\6.2',
    'it.unimi.dsi\fastutil\7.1.0',
    'com.mojang\authlib\1.5.25',
    'net.sf.jopt-simple\jopt-simple\5.0.4',
    'io.netty\netty-all\4.1.9.Final'
)
foreach ($package in $packages) {
    $jar = Get-ChildItem -LiteralPath (Join-Path $cache $package) -Recurse -File -Filter '*.jar' |
        Where-Object { $_.Name -notmatch 'sources|javadoc' } | Select-Object -First 1
    if ($null -eq $jar) { throw "Missing cached dependency: $package" }
    $classpath += $jar.FullName
}

# This uses FFD's real parsers in a standalone JVM, not a Minecraft client.
# Bootstrap can log missing vanilla assets because no game directory is loaded.
& $java -cp ($classpath -join ';') FfdConfigSmoke $testConfig
exit $LASTEXITCODE
