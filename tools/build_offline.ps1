param([int]$TimeoutSeconds = 180, [int]$MaxAttempts = 2, [string]$InitScript = '')

$ErrorActionPreference = 'Stop'
$project = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$buildDirectory = Join-Path $project 'build'
New-Item -ItemType Directory -Force -Path $buildDirectory | Out-Null
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$env:JAVA_HOME = 'D:\java8'
$env:PATH = (Join-Path $env:JAVA_HOME 'bin') + ';' + $env:PATH
$buildCommand = '.\gradlew.bat build --offline'
if ($InitScript) {
    $initPath = (Resolve-Path -LiteralPath $InitScript).Path
    $buildCommand += ' -I "' + $initPath + '"'
}

for ($attempt = 1; $attempt -le $MaxAttempts; $attempt++) {
    $standardOutput = Join-Path $buildDirectory "offline-$stamp-attempt$attempt.stdout.log"
    $standardError = Join-Path $buildDirectory "offline-$stamp-attempt$attempt.stderr.log"
    $process = Start-Process -FilePath $env:ComSpec -ArgumentList @('/d', '/s', '/c', ('"' + $buildCommand + '"')) `
        -WorkingDirectory $project -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput $standardOutput -RedirectStandardError $standardError
    $deadline = [DateTime]::UtcNow.AddSeconds($TimeoutSeconds)
    Write-Output "Build attempt $attempt/$MaxAttempts started (PID $($process.Id)); timeout ${TimeoutSeconds}s."
    $timedOut = $false
    while (-not $process.HasExited) {
        if ([DateTime]::UtcNow -ge $deadline) {
            $timedOut = $true
            Write-Output "Build exceeded ${TimeoutSeconds}s; terminating its process tree."
            & taskkill.exe /PID $process.Id /T /F 2>&1 | ForEach-Object { Write-Output $_ }
            break
        }
        Start-Sleep -Milliseconds 500
        $process.Refresh()
    }
    if (Test-Path -LiteralPath $standardOutput) { Get-Content -LiteralPath $standardOutput -Tail 70 }
    if (Test-Path -LiteralPath $standardError) { Get-Content -LiteralPath $standardError -Tail 30 }
    if ($timedOut) {
        if ($attempt -lt $MaxAttempts) { continue }
        exit 124
    }
    $process.WaitForExit()
    exit $process.ExitCode
}
