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

# A 20 MiB recording can expand into hundreds of MiB of JSON objects. Stream the
# binary events through the JDK API instead of exhausting PowerShell's memory.
$java = Join-Path (Split-Path -Parent $JfrTool) 'java.exe'
& $java '-Xmx256m' (Join-Path $project 'tools\StartupProfileReport.java') $Recording
if ($LASTEXITCODE -ne 0) { throw 'Streaming JFR analysis failed.' }
