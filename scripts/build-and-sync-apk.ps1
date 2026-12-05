<#
.SYNOPSIS
    IT 日语随身卡（it-jp-cards）一键编译 APK 并自动同步至 Google Drive 本地目录。

.DESCRIPTION
    本脚本封装项目标准的 APK 打包与云盘分发闭环：
      1. 自动检测 Gradle（优先 PATH 中的 gradle，其次本机 ~/.gradle/wrapper/dists 最新 9.x）；
      2. 自动注入临时环境变量 ANDROID_HOME（严禁创建或修改 local.properties）；
      3. 执行 :app:assembleDebug（或 :app:assembleRelease）编译 APK；
      4. 自动将生成的 APK 同步复制到 Google Drive 目录（默认 J:\我的云端硬盘\shareCode\it-jp-cards\apks），
         同时生成带时间戳与 Git 短哈希的归档包以及固定命名的 latest 包。

.PARAMETER BuildType
    构建变体：Debug（默认）或 Release。

.PARAMETER ApkSyncDir
    Google Drive 同步目标目录，默认 "J:\我的云端硬盘\shareCode\it-jp-cards\apks"。

.EXAMPLE
    powershell -NoProfile -File scripts/build-and-sync-apk.ps1
    powershell -NoProfile -File scripts/build-and-sync-apk.ps1 -BuildType Release
#>
[CmdletBinding()]
param(
    [ValidateSet("Debug", "Release")]
    [string]$BuildType = "Debug",

    [string]$ApkSyncDir = "J:\我的云端硬盘\shareCode\it-jp-cards\apks"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

# 解析仓库根目录（严禁依赖调用者当前工作目录）
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path.TrimEnd('\')
Set-Location $RepoRoot

# 1. 自动定位 Gradle 可执行文件（遵守项目规范，不使用 ./gradlew）
$GradleCmd = Get-Command gradle -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source -First 1
if (-not $GradleCmd) {
    $distRoot = Join-Path $env:USERPROFILE ".gradle\wrapper\dists"
    if (Test-Path $distRoot) {
        $GradleCmd = Get-ChildItem -Path $distRoot -Recurse -Filter "gradle.bat" -ErrorAction SilentlyContinue |
            Sort-Object FullName -Descending |
            Select-Object -ExpandProperty FullName -First 1
    }
}
if (-not $GradleCmd) {
    Write-Error "未找到可用的 gradle 命令，请先安装 Gradle 9.x 或将其加入 PATH。"
    exit 1
}

# 2. 自动补齐临时 ANDROID_HOME（遵守红线：绝不创建/编辑 local.properties）
if ([string]::IsNullOrWhiteSpace($env:ANDROID_HOME)) {
    $defaultSdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
    if (Test-Path $defaultSdk) {
        $env:ANDROID_HOME = $defaultSdk
    } else {
        Write-Error "未检测到 ANDROID_HOME 环境变量，且默认目录 $defaultSdk 不存在。"
        exit 1
    }
}

# 3. 清除 app\build 下可能残留的只读属性，避免 Windows 下资源合并被拒
$appBuildDir = Join-Path $RepoRoot "app\build"
if (Test-Path $appBuildDir) {
    & attrib -R "$appBuildDir\*" /S /D 2>$null | Out-Null
}

# 4. 执行 Gradle 打包任务
$taskName = if ($BuildType -eq "Release") { ":app:assembleRelease" } else { ":app:assembleDebug" }
Write-Host "[1/3] 使用 $GradleCmd 执行 $taskName ..." -ForegroundColor Cyan
& $GradleCmd $taskName
if ($LASTEXITCODE -ne 0) {
    Write-Error "Gradle 打包失败，退出码：$LASTEXITCODE"
    exit $LASTEXITCODE
}

# 5. 定位编译产出的 APK 文件
$variantDir = $BuildType.ToLowerInvariant()
$apkOutputDir = Join-Path $RepoRoot "app\build\outputs\apk\$variantDir"
$apkFile = Get-ChildItem -Path $apkOutputDir -Filter "*.apk" -File -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1

if (-not $apkFile) {
    Write-Error "未在 $apkOutputDir 找到生成的 APK 文件。"
    exit 1
}

# 6. 同步 APK 至 Google Drive 目标目录
Write-Host "[2/3] 正在同步 APK 至云盘目录：$ApkSyncDir" -ForegroundColor Cyan
if (-not (Test-Path $ApkSyncDir)) {
    New-Item -ItemType Directory -Path $ApkSyncDir -Force | Out-Null
}

$shortHash = (git rev-parse --short HEAD 2>$null)
if ([string]::IsNullOrWhiteSpace($shortHash)) { $shortHash = "nogit" }
$timestamp = Get-Date -Format "yyyyMMdd-HHmm"

$versionedName = "it-jp-cards-$variantDir-$timestamp-$shortHash.apk"
$latestName = "it-jp-cards-$variantDir-latest.apk"

$versionedDest = Join-Path $ApkSyncDir $versionedName
$latestDest = Join-Path $ApkSyncDir $latestName

Copy-Item -Path $apkFile.FullName -Destination $versionedDest -Force
Copy-Item -Path $apkFile.FullName -Destination $latestDest -Force

$sizeMb = [Math]::Round($apkFile.Length / 1MB, 2)
Write-Host "[3/3] 打包与云盘同步完成！" -ForegroundColor Green
Write-Host "  本地产物：$($apkFile.FullName) ($sizeMb MB)"
Write-Host "  云盘归档：$versionedDest"
Write-Host "  云盘最新：$latestDest"
