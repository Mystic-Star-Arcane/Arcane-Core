param(
    [string]$Recording,
    [string]$JfrTool = 'D:\java25\bin\jfr.exe'
)

$ErrorActionPreference = 'Stop'
$project = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
if (-not $Recording) {
    $newest = Get-ChildItem -LiteralPath (Join-Path $project 'build\startup-profiles') -Filter '*.jfr' -File |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $newest) { throw 'No startup recording exists. Start Minecraft normally first.' }
    $Recording = $newest.FullName
}
$Recording = (Resolve-Path -LiteralPath $Recording).Path
& $JfrTool summary $Recording
if ($LASTEXITCODE -ne 0) { throw 'JFR summary failed; the recording may still be open.' }

$eventTypes = 'jdk.ExecutionSample,jdk.NativeMethodSample,jdk.ThreadPark,jdk.JavaMonitorEnter,jdk.ThreadSleep,jdk.FileRead,jdk.SocketRead,jdk.GCPhasePause'
$eventJson = & $JfrTool print --json --stack-depth 32 --events $eventTypes $Recording
if ($LASTEXITCODE -ne 0) { throw 'JFR event decoding failed.' }
$recordedEvents = (($eventJson -join "`n") | ConvertFrom-Json).recording.events
$samples = @{}
$waits = @{}
foreach ($event in $recordedEvents) {
    $values = $event.values
    if ($event.type -eq 'jdk.ExecutionSample' -or $event.type -eq 'jdk.NativeMethodSample') {
        $thread = $values.sampledThread.javaName
        if ($thread -notin @('Client thread', 'main')) { continue }
        $frames = @($values.stackTrace.frames)
        if ($frames.Count -eq 0 -or $null -eq $frames[0]) { continue }
        # Keep library leaf methods: Gson, collection lookups and class transforms
        # can be the actual hot work. The recording retains all caller frames.
        $method = $frames[0].method
        $symbol = $method.type.name.Replace('/', '.') + '.' + $method.name
        $key = $thread + '|' + $symbol
        if (-not $samples.ContainsKey($key)) {
            $samples[$key] = [pscustomobject]@{ Thread = $thread; Samples = 0; Method = $symbol }
        }
        $samples[$key].Samples++
    } else {
        $thread = $values.eventThread.javaName
        if ($event.type -ne 'jdk.GCPhasePause' -and $thread -notin @('Client thread', 'main')) { continue }
        $duration = [Xml.XmlConvert]::ToTimeSpan([string]$values.duration).TotalMilliseconds
        $key = $thread + '|' + $event.type
        if (-not $waits.ContainsKey($key)) {
            $waits[$key] = [pscustomobject]@{ Thread = $thread; Event = $event.type; Count = 0; Milliseconds = 0.0 }
        }
        $waits[$key].Count++
        $waits[$key].Milliseconds += $duration
    }
}

Write-Output "`nMain/client leaf-method samples (counts, not exact elapsed times):"
$samples.Values | Sort-Object Samples -Descending | Select-Object -First 25 | Format-Table -AutoSize
Write-Output "`nMain/client recorded waits and GC pauses (event thresholds apply):"
$waits.Values | Sort-Object Milliseconds -Descending | Format-Table -AutoSize
Write-Output "`nThe recording includes the complete stacks for attributing these costs to their callers."
