#requires -Version 5.1
<#
    运行 JVM 单元测试（domain 规则）。
    Windows 中文路径下 Gradle test worker 可能读不到测试类，这里自动用 ASCII 目录联接绕开。
#>
[CmdletBinding()]
param(
    [string]$Filter = ""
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
    Write-Host "检测到非 ASCII 项目路径，改用 ASCII 联接运行测试：$link"
    return $link
}

if (-not (Test-Path (Join-Path $project 'gradlew.bat'))) {
    throw "找不到 gradlew.bat，请在项目根目录运行本脚本。"
}
if (-not (Get-Command java -ErrorAction SilentlyContinue) -and -not $env:JAVA_HOME) {
    Write-Warning "未找到 java / JAVA_HOME，Gradle 可能无法启动（需要 JDK 17）。"
}

$buildPath = Get-AsciiBuildPath $project
$argsList = @('-p', $buildPath, ':app:testDebugUnitTest')
if ($Filter -ne '') { $argsList += @('--tests', $Filter) }

& (Join-Path $buildPath 'gradlew.bat') @argsList
if ($LASTEXITCODE -ne 0) {
    Write-Host "`n测试失败，报告：$project\app\build\reports\tests\testDebugUnitTest\index.html"
    exit $LASTEXITCODE
}
Write-Host "`n测试通过。报告：$project\app\build\reports\tests\testDebugUnitTest\index.html"
