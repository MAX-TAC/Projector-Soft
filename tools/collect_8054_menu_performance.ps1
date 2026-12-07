<#
Read-only snapshots, for a separately authorized manual comparison.
Does not connect ADB, launch Activities, reset counters, change settings or install APKs.
Use the SAME scene/clip/input and the same manual navigation sequence on both builds.
#>
param(
    [Parameter(Mandatory=$true)][string]$Serial,
    [Parameter(Mandatory=$true)][string]$OutputDirectory,
    [string]$Adb = 'adb'
)
$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null
function Read-Adb([string]$Name,[string[]]$Arguments) {
    $result = & $Adb -s $Serial @Arguments 2>&1
    $exit = $LASTEXITCODE
    @("Captured: $([DateTime]::UtcNow.ToString('o'))", "Exit: $exit", $result) |
        Set-Content -LiteralPath (Join-Path $OutputDirectory $Name) -Encoding utf8
    if ($exit -ne 0) { Write-Warning "Read failed: $Name (see saved report)" }
}
Read-Adb 'package.txt' @('shell','dumpsys','package','com.android.tv.settings')
Read-Adb 'gfxinfo-framestats.txt' @('shell','dumpsys','gfxinfo','com.android.tv.settings','framestats')
Read-Adb 'memory.txt' @('shell','dumpsys','meminfo','com.android.tv.settings')
Read-Adb 'composition-layers.txt' @('shell','dumpsys','SurfaceFlinger','--list')
$cpu = & $Adb -s $Serial shell dumpsys cpuinfo 2>&1
$cpu | Select-String 'com.android.tv.settings|Load:|CPU usage from|TOTAL' |
    Set-Content -LiteralPath (Join-Path $OutputDirectory 'cpu.txt') -Encoding utf8
Write-Output "Read-only snapshots saved to $OutputDirectory"
