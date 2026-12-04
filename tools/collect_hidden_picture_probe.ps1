param(
    [Parameter(Mandatory=$true)][string]$Adb,
    [Parameter(Mandatory=$true)][string]$Serial,
    [switch]$IncludePrivateJournal,
    [string]$OutputDirectory = (Join-Path $PWD ('deblocking-report-' + (Get-Date -Format 'yyyyMMdd-HHmmss')))
)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $Adb -PathType Leaf)) { throw 'ADB executable not found' }
New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
# Read-only. No connection, install, adb root, log clearing, settings writes or probe launch.
# IncludePrivateJournal uses an already available su only for cat/dmesg; never grants it.
& $Adb -s $Serial get-state 2>&1 | Out-File (Join-Path $OutputDirectory 'device-state.txt') -Encoding utf8
if ($LASTEXITCODE -ne 0) { throw 'Requested ADB device is unavailable' }
& $Adb -s $Serial shell dumpsys package com.android.tv.settings 2>&1 |
    Out-File (Join-Path $OutputDirectory 'settings-package.txt') -Encoding utf8
& $Adb -s $Serial shell getprop ro.rjpj.machine.id 2>&1 |
    Out-File (Join-Path $OutputDirectory 'machine.txt') -Encoding utf8
& $Adb -s $Serial shell getprop init.svc.tv-mtkdmservice-hal-1-0 2>&1 |
    Out-File (Join-Path $OutputDirectory 'rpc-service.txt') -Encoding utf8
& $Adb -s $Serial logcat -b all -d -t 3000 -v threadtime 2>&1 |
    Where-Object { $_ -match 'TvSettingsPlusMOD|TV_|TvService|MtkTvConfig|\bVd\b|\bPQ\b|CFD|MI_|hidden_picture_probe|AndroidRuntime' } |
    Out-File (Join-Path $OutputDirectory 'deblocking-logcat.txt') -Encoding utf8
if ($IncludePrivateJournal) {
    # Settings is DEFAULT_TO_DEVICE_PROTECTED_STORAGE on exact8054. CE is a fallback,
    # not proof that a missing CE file means the probe never ran.
    & $Adb -s $Serial shell su 0 cat /data/user_de/0/com.android.tv.settings/files/deblocking-apk-v1.json 2>&1 |
        Out-File (Join-Path $OutputDirectory 'deblocking-journal-de.json.txt') -Encoding utf8
    & $Adb -s $Serial shell su 0 cat /data/user/0/com.android.tv.settings/files/deblocking-apk-v1.json 2>&1 |
        Out-File (Join-Path $OutputDirectory 'deblocking-journal-ce.json.txt') -Encoding utf8
    & $Adb -s $Serial shell su 0 dmesg 2>&1 |
        Where-Object { $_ -match '\[MI_CFD\]|\[KDrv\]|deblock' } |
        Out-File (Join-Path $OutputDirectory 'deblocking-dmesg.txt') -Encoding utf8
}
Write-Output ('Report saved: ' + (Resolve-Path -LiteralPath $OutputDirectory).Path)
