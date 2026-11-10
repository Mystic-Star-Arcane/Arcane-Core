$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..')).Path
$jar = Join-Path $root 'build\libs\arcane_core-1.0.0.jar'
if (-not (Test-Path -LiteralPath $jar)) {
    throw 'Build the mod before running the height compatibility smoke tests.'
}

$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java.exe' }
$javac = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\javac.exe' } else { 'javac.exe' }
$output = Join-Path $root 'build\height-smoke'
$base = Join-Path $output 'base'
$cave = Join-Path $output 'cave'
$ffd = Join-Path $output 'ffd'
New-Item -ItemType Directory -Force -Path $base, $cave, $ffd | Out-Null

function Run-Native([string] $command, [string[]] $arguments) {
    & $command @arguments
    if ($LASTEXITCODE -ne 0) {
        throw "$command failed with exit code $LASTEXITCODE"
    }
}

$baseSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'base') -Recurse -Filter '*.java' | ForEach-Object FullName)
Run-Native $javac (@('-classpath', $jar, '-d', $base) + $baseSources)
Run-Native $javac @('-classpath', $base, '-d', $cave, (Join-Path $PSScriptRoot 'cave\net\celestiald\cavebiomes\api\WorldHeightAPI.java'))
Run-Native $javac @('-classpath', $base, '-d', $ffd, (Join-Path $PSScriptRoot 'ffd\xy177\farmersfuturedelight\core\FFDHeightHooks.java'))

$testClass = 'com.arcanecore.compat.height.WorldHeightSmokeTest'
Run-Native $java @('-cp', "$base;$jar", $testClass, '0', '256', '0', '256')
Run-Native $java @('-cp', "$base;$jar;$cave", $testClass, '-96', '384', '-96', '384')
Run-Native $java @('-cp', "$base;$jar;$ffd", $testClass, '-64', '320', '0', '256')
Run-Native $java @('-cp', "$base;$jar;$cave;$ffd", $testClass, '-96', '384', '-96', '384')

$testClasses = Join-Path $root 'build\classes\java\test'
Run-Native $java @('-cp', "$testClasses;$jar", 'com.arcanecore.compat.height.HeightBackendSmokeTest', $cave, $ffd)
