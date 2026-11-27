#requires -Version 5.1
<#
    打包 debug APK。
    项目路径含中文时，自动在 %LOCALAPPDATA%\relgraph-build 建 ASCII 目录联接后再构建，
    避免 AGP / Android 工具链在非 ASCII 路径上的兼容问题。
#>
[CmdletBinding()]
param(
    [switch]$Release
)

$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot

function Test-NonAsciiPath([string]$path) {
    return ($path.ToCharArray() | Where-Object { [int]$_ -gt 127 }).Count -gt 0
}

function Get-AsciiBuildPath([string]$projectPath) {
    if (-not (Test-NonAsciiPath $projectPath)) { return $projectPath }

    $link = Join-Path $env:LOCALAPPDATA 'relgraph-build'
    if (Test-Path -LiteralPath $link) {
        $item = Get-Item -LiteralPath $link -Force
        $isJunction = (([int]$item.Attributes) -band ([int][System.IO.FileAttributes]::ReparsePoint)) -ne 0
        if (-not $isJunction) {
            throw "构建辅助路径 $link 已存在且不是目录联接，请先手动删除或改名。"
        }
        cmd /c rmdir "$link" | Out-Null
    }
    cmd /c mklink /J "$link" "$projectPath" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "创建目录联接失败：$link" }
    Write-Host "检测到非 ASCII 项目路径，改用 ASCII 联接构建：$link"
    return $link
}

if (-not (Test-Path (Join-Path $project 'gradlew.bat'))) {
    throw "找不到 gradlew.bat，请在项目根目录运行本脚本。"
}
if (-not (Get-Command java -ErrorAction SilentlyContinue) -and -not $env:JAVA_HOME) {
    Write-Warning "未找到 java / JAVA_HOME，Gradle 可能无法启动（需要 JDK 17）。"
}
if (-not (Test-Path (Join-Path $project 'local.properties'))) {
    Write-Warning "缺少 local.properties；命令行构建需要 sdk.dir，Android Studio 会自动生成。"
}

$buildPath = Get-AsciiBuildPath $project
$task = if ($Release) { ':app:assembleRelease' } else { ':app:assembleDebug' }

Write-Host "执行：gradlew $task"
& (Join-Path $buildPath 'gradlew.bat') -p $buildPath $task
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$apk = Get-ChildItem -Path (Join-Path $project 'app\build\outputs\apk') -Recurse -Filter '*.apk' -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1
if ($apk) {
    Write-Host ("`nAPK: {0}  ({1:N1} MB)" -f $apk.FullName, ($apk.Length / 1MB))
}
