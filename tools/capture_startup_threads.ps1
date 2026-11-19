param(
    [int]$GameProcessId = 0,
    [string]$GameDirectory = 'D:/new/.minecraft/versions/Mystic Star_Arcane'
)

$ErrorActionPreference = 'Stop'

if ($GameProcessId -gt 0) {
    $taskGame = Get-CimInstance Win32_Process -Filter "ProcessId=$GameProcessId"
    if (-not $taskGame -or $taskGame.Name -notmatch '^javaw?\.exe$' -or
        $taskGame.CommandLine -match 'GradleDaemon|GradleWrapperMain') {
        throw 'The selected process is not a Minecraft Java process.'
    }
} else {
    $taskCandidates = @(Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" |
        Where-Object {
            $_.CommandLine -match 'top\.outlands\.foundation|net\.minecraft\.launchwrapper\.Launch|RelaunchMainWrapper|net\.minecraft\.client\.main\.Main' -and
            $_.CommandLine -notmatch 'GradleDaemon|GradleWrapperMain'
        })
    if ($taskCandidates.Count -ne 1) {
        throw 'Keep Minecraft running while it is stuck. If several game processes exist, pass -GameProcessId explicitly.'
    }
    $taskGame = $taskCandidates[0]
}

$taskJcmd = Join-Path (Split-Path -Parent $taskGame.ExecutablePath) 'jcmd.exe'
if (-not (Test-Path -LiteralPath $taskJcmd)) {
    $taskJcmd = 'D:/java25/bin/jcmd.exe'
}
if (-not (Test-Path -LiteralPath $taskJcmd)) {
    throw 'jcmd.exe is unavailable; install or select the JDK used by Minecraft.'
}

$taskLogDirectory = Join-Path ([IO.Path]::GetFullPath($GameDirectory)) 'logs'
if (-not (Test-Path -LiteralPath $taskLogDirectory -PathType Container)) {
    throw 'The specified Minecraft logs directory does not exist.'
}
$taskStamp = Get-Date -Format 'yyyyMMdd-HHmmss-fff'

for ($taskSample = 1; $taskSample -le 2; $taskSample++) {
    if (-not (Get-Process -Id $taskGame.ProcessId -ErrorAction SilentlyContinue)) {
        throw 'Minecraft exited before thread collection finished.'
    }
    $taskPrefix = 'startup-threads-' + $taskStamp + '-' + $taskGame.ProcessId + '-' + $taskSample
    $taskOutput = Join-Path $taskLogDirectory ($taskPrefix + '.txt')
    $taskErrors = Join-Path $taskLogDirectory ($taskPrefix + '.stderr.txt')
    $taskCapture = Start-Process -FilePath $taskJcmd -ArgumentList @(
        [string]$taskGame.ProcessId, 'Thread.print', '-l'
    ) -WindowStyle Hidden -PassThru -RedirectStandardOutput $taskOutput -RedirectStandardError $taskErrors
    if (-not $taskCapture.WaitForExit(30000)) {
        Stop-Process -Id $taskCapture.Id -ErrorAction SilentlyContinue
        throw 'Thread collection exceeded 30 seconds. Minecraft was left running.'
    }
    $taskCapture.WaitForExit()
    if ($taskCapture.ExitCode -ne 0) {
        throw ('Thread collection failed; see ' + $taskErrors)
    }
    Write-Output $taskOutput
    if ($taskSample -eq 1) {
        Start-Sleep -Seconds 5
    }
}
