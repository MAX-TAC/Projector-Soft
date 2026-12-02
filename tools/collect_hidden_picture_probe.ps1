param(
    [Parameter(Mandatory=$true)][string]$Adb,
    [Parameter(Mandatory=$true)][string]$Serial,
    [string]$OutputDirectory = (Join-Path $PWD ('deblocking-report-' + (Get-Date -Format 'yyyyMMdd-HHmmss')))
)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $Adb -PathType Leaf)) { throw 'ADB executable not found' }
New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
# No connection, install, root, log clearing, setting changes or probe launch.
& $Adb -s $Serial get-state 2>&1 | Out-File (Join-Path $OutputDirectory 'device-state.txt') -Encoding utf8
if ($LASTEXITCODE -ne 0) { throw 'Requested ADB device is unavailable' }
& $Adb -s $Serial shell dumpsys package com.android.tv.settings 2>&1 |
    Out-File (Join-Path $OutputDirectory 'settings-package.txt') -Encoding utf8
& $Adb -s $Serial shell getprop ro.rjpj.machine.id 2>&1 |
    Out-File (Join-Path $OutputDirectory 'machine.txt') -Encoding utf8
& $Adb -s $Serial shell getprop init.svc.tv-mtkdmservice-hal-1-0 2>&1 |
    Out-File (Join-Path $OutputDirectory 'rpc-service.txt') -Encoding utf8
& $Adb -s $Serial logcat -d -t 2000 -v threadtime 'TvSettingsPlusMOD:V' 'TV_MtkTvConfig:V' 'TVNative:V' 'MTKAPI:V' 'dm_hidl_server:V' 'AndroidRuntime:E' '*:S' 2>&1 |
    Out-File (Join-Path $OutputDirectory 'deblocking-logcat.txt') -Encoding utf8
Write-Output ('Report saved: ' + (Resolve-Path -LiteralPath $OutputDirectory).Path)
