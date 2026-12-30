# DEPRECATED（1.7.0 起）：局域网源接口已废弃，发包与更新只认 Git（raw + gh-proxy）。本脚本仅留档，不再执行。
# 把最新一版推到局域网端口（通道二），在 NAS 上跑
# 用法：
#   .\publish-lan.ps1 -Version 1.6.0
#   .\publish-lan.ps1 -Version 1.6.0 -ApkPath C:\path\to\HIMI-Browser-1.6.0.apk   # 手工给包，不下载
# 做的事：取 Git 上那份 release/latest.json → 下 APK → apkUrl 换成本机端口 → 落盘 → 实测 200
param(
    [Parameter(Mandatory = $true)][string]$Version,
    [string]$ApkPath = "",
    [string]$Www = "C:\himi-update\www\browser",
    [string]$Host_ = "192.168.1.213",
    [int]$Port = 8099,
    [string]$Repo = "CFM-tx/CFM-tx-browser"
)

$ErrorActionPreference = "Stop"
$raw = "https://raw.githubusercontent.com/$Repo/main/release"
$mirror = "https://cdn.jsdelivr.net/gh/$Repo@main/release"
function Get-Feed($name) {
    foreach ($b in @($raw, $mirror)) {
        try {
            return Invoke-RestMethod -Uri "$b/$name" -Headers @{ "Cache-Control" = "no-cache" } -TimeoutSec 30
        } catch { Write-Host "   $b 取不到，换下一个" }
    }
    throw "两条通道都取不到 $name"
}
function Save-Feed($name, $dest) {
    foreach ($b in @($raw, $mirror)) {
        try {
            Invoke-WebRequest -Uri "$b/$name" -OutFile $dest -TimeoutSec 600
            return
        } catch { Write-Host "   $b 下载失败，换下一个" }
    }
    throw "两条通道都下不到 $name"
}
$null = New-Item -ItemType Directory -Force -Path $Www

Write-Host "1/4 取 Git 侧清单"
$meta = Get-Feed "latest.json"
if ($meta.versionName -ne $Version) {
    Write-Host "   注意：Git 上是 $($meta.versionName)，本次按 $Version 发布"
}

$file = "HIMI-Browser-$Version.apk"
$target = Join-Path $Www $file

Write-Host "2/4 准备 APK"
if ($ApkPath -ne "") {
    Copy-Item $ApkPath $target -Force
} elseif (Test-Path $target) {
    Write-Host "   已有 $file，跳过下载"
} else {
    Save-Feed $file $target
}
$size = (Get-Item $target).Length
$sha = (Get-FileHash $target -Algorithm SHA256).Hash.ToLower()
if ($meta.sha256 -and $sha -ne $meta.sha256.ToLower()) {
    throw "sha256 不一致：本地 $sha / 清单 $($meta.sha256)"
}

Write-Host "3/4 写 latest.json（apkUrl 指向本机端口）"
$lan = @{
    versionName = $meta.versionName
    versionCode = $meta.versionCode
    apkUrl      = "http://${Host_}:${Port}/browser/$file"
    size        = $size
    sha256      = $sha
    notes       = $meta.notes
    changelog   = $meta.changelog
    history     = $meta.history
}
$json = $lan | ConvertTo-Json -Depth 8
[System.IO.File]::WriteAllText((Join-Path $Www "latest.json"), $json, (New-Object System.Text.UTF8Encoding($false)))

Write-Host "4/4 实测"
Start-Sleep -Milliseconds 300
$check = Invoke-RestMethod -Uri "http://${Host_}:${Port}/browser/latest.json" -Headers @{ "Cache-Control" = "no-cache" } -TimeoutSec 15
$head = Invoke-WebRequest -Uri "http://${Host_}:${Port}/browser/$file" -Method Head -TimeoutSec 15
Write-Host "   latest.json -> $($check.versionName) ($($check.versionCode))"
Write-Host "   apk HEAD    -> $($head.StatusCode) $($head.Headers['Content-Length']) bytes"
