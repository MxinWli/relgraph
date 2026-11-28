#requires -Version 5.1
<#
    在电脑上直接运行关系图谱：
      1. 如果当前只有无窗口模拟器，会重启为有窗口模式；
      2. 启动/复用 AVD（默认 relgraph）；
      3. 构建 debug APK、安装、启动 App；
      4. 把 APK 复制到 dist\relgraph-debug.apk，方便之后传到手机。

    用法：
      .\scripts\run-pc.ps1
      .\scripts\run-pc.ps1 -Headless -NoBuild
      .\scripts\run-pc.ps1 -Avd relgraph
      .\scripts\run-pc.ps1 -RestartEmulator   # 强制重启为有窗口模拟器
#>
[CmdletBinding()]
param(
    [string]$Avd = 'relgraph',
    [switch]$Headless,
    [switch]$NoBuild,
    [switch]$KeepEmulator,
    [switch]$RestartEmulator
)

$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
Set-Location $project

function Write-Step([string]$text) {
    Write-Host ""
    Write-Host "==> $text" -ForegroundColor Cyan
}

function Get-SdkPath {
    $local = Join-Path $project 'local.properties'
    if (Test-Path -LiteralPath $local) {
        $line = Get-Content -LiteralPath $local | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
        if ($line) {
            $value = $line.Substring(8).Replace('\\', '\').Replace('\:', ':').Trim()
            if (Test-Path -LiteralPath $value) { return $value }
        }
    }
    $fallback = 'D:\AndroidToolchain\android-sdk'
    if (Test-Path -LiteralPath $fallback) { return $fallback }
    throw "找不到 Android SDK。请在 local.properties 写 sdk.dir=...，或安装到 $fallback。"
}

function Get-DeviceSerials {
    $adb = $script:Adb
    $lines = & $adb devices 2>$null
    return @($lines | ForEach-Object {
        if ($_ -match '^(\S+)\s+device$') { $Matches[1] }
    })
}

function Test-EmulatorHeadless {
    $processes = Get-CimInstance Win32_Process -Filter "Name = 'emulator.exe'" -ErrorAction SilentlyContinue
    if (-not $processes) { return $false }
    $running = @($processes | Where-Object { $_.CommandLine -and $_.CommandLine -match $script:Avd })
    if ($running.Count -eq 0) { return $false }
    return @($running | Where-Object { $_.CommandLine -match '-no-window' }).Count -gt 0
}

function Start-Emulator {
    $emulator = $script:Emulator
    if (-not (Test-Path -LiteralPath $emulator)) {
        throw "找不到模拟器程序：$emulator"
    }
    $avds = & $emulator -list-avds 2>$null
    if ($avds -notcontains $script:Avd) {
        throw "找不到 AVD「$script:Avd」。请先在 Android Studio Device Manager 创建一个，或改 -Avd 参数。"
    }
    $emulatorArgs = @(
        '-avd', $script:Avd,
        '-no-snapshot',
        '-no-boot-anim',
        '-gpu', 'swiftshader_indirect',
        '-netdelay', 'none',
        '-netspeed', 'full'
    )
    if ($script:UseHeadless) { $emulatorArgs += '-no-window' }
    Write-Host "启动模拟器：$script:Avd $(if ($script:UseHeadless) { '（无窗口）' } else { '（有窗口）' })"
    Start-Process -FilePath $emulator -ArgumentList $emulatorArgs | Out-Null
}

function Wait-ForEmulator([int]$timeoutSeconds = 180) {
    $adb = $script:Adb
    $deadline = (Get-Date).AddSeconds($timeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        $serials = @(Get-DeviceSerials | Where-Object { $_ -like 'emulator-*' })
        if ($serials.Count -gt 0) {
            $serial = $serials[0]
            & $adb -s $serial wait-for-device 2>$null | Out-Null
            $boot = ''
            for ($i = 0; $i -lt 90; $i++) {
                $boot = (& $adb -s $serial shell getprop sys.boot_completed 2>$null | Out-String).Trim()
                if ($boot -eq '1') {
                    & $adb -s $serial shell input keyevent 82 2>$null | Out-Null
                    return $serial
                }
                Start-Sleep -Seconds 2
            }
        }
        Start-Sleep -Seconds 2
    }
    throw "模拟器在 $timeoutSeconds 秒内没有启动完成。"
}

$script:Avd = $Avd
$script:UseHeadless = [bool]$Headless
$sdk = Get-SdkPath
$script:Adb = Join-Path $sdk 'platform-tools\adb.exe'
$script:Emulator = Join-Path $sdk 'emulator\emulator.exe'
if (-not (Test-Path -LiteralPath $script:Adb)) {
    throw "找不到 adb：$script:Adb"
}
if (-not $env:JAVA_HOME -and (Test-Path -LiteralPath 'D:\JAVA')) {
    $env:JAVA_HOME = 'D:\JAVA'
}

Write-Step "检查设备"
$serial = $null
$devices = @(Get-DeviceSerials)
if ($devices.Count -gt 0) {
    $serial = $devices | Where-Object { $_ -like 'emulator-*' } | Select-Object -First 1
    if (-not $serial) { $serial = $devices[0] }
}

if ($serial -and $serial -like 'emulator-*') {
    $isHeadless = Test-EmulatorHeadless
    if (($isHeadless -or $RestartEmulator) -and -not $script:UseHeadless -and -not $KeepEmulator) {
        Write-Host "当前模拟器是无窗口模式，重启为有窗口模式……"
        & $script:Adb -s $serial emu kill 2>$null | Out-Null
        Start-Sleep -Seconds 4
        $serial = $null
    }
}

if (-not $serial) {
    Start-Emulator
    $serial = Wait-ForEmulator
} elseif ($serial -like 'emulator-*') {
    Write-Host "复用已启动的模拟器：$serial"
}

if (-not $serial) {
    throw "没有可用设备。"
}

Write-Step $(if ($NoBuild) { "检查 APK" } else { "构建 APK" })
$apk = Join-Path $project 'app\build\outputs\apk\debug\app-debug.apk'
if (-not $NoBuild) {
    & (Join-Path $PSScriptRoot 'build.ps1')
    if ($LASTEXITCODE -ne 0) { throw "构建失败。" }
}
if (-not (Test-Path -LiteralPath $apk)) {
    throw "找不到 APK：$apk（可去掉 -NoBuild 先构建）"
}

Write-Step "安装并启动"
& $script:Adb -s $serial install -r -t $apk
if ($LASTEXITCODE -ne 0) { throw "安装失败。" }
& $script:Adb -s $serial shell am force-stop com.diy.relgraph 2>$null | Out-Null
& $script:Adb -s $serial shell am start -n 'com.diy.relgraph/.MainActivity' | Out-Null

Write-Step "导出手机安装包"
$dist = Join-Path $project 'dist'
New-Item -ItemType Directory -Path $dist -Force | Out-Null
$distApk = Join-Path $dist 'relgraph-debug.apk'
Copy-Item -LiteralPath $apk -Destination $distApk -Force
$sizeMb = [math]::Round((Get-Item -LiteralPath $distApk).Length / 1MB, 1)

Write-Host ""
if ($script:UseHeadless) {
    Write-Host "已启动（无窗口模式）。"
} else {
    Write-Host "已启动。电脑上的模拟器窗口里可以直接操作。" -ForegroundColor Green
}
Write-Host "手机安装包：$distApk  ($sizeMb MB)" -ForegroundColor Green
Write-Host "传到手机后，允许「安装未知应用」即可安装。"
