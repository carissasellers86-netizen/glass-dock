<#
  把当前目录推到 GitHub。

  用法：
    powershell -ExecutionPolicy Bypass -File .\push.ps1 -RepoUrl https://github.com/你的用户名/glass-dock.git

  可选：
    -Branch  分支名，默认 main
    -Message 提交信息
#>
param(
    [Parameter(Mandatory = $true)][string]$RepoUrl,
    [string]$Branch = "main",
    [string]$Message = "Glass Dock v0.3.0"
)

$ErrorActionPreference = "Stop"

# 以脚本所在目录为仓库根目录
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location -Path $scriptDir

if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    Write-Host ""
    Write-Host "没有找到 git。" -ForegroundColor Yellow
    Write-Host "  安装 Git for Windows: https://git-scm.com/download/win" -ForegroundColor Yellow
    Write-Host "  或者直接走网页上传，见 PUSH-TO-GITHUB.md 方案 A" -ForegroundColor Yellow
    Write-Host ""
    exit 1
}

Write-Host "仓库目录: $scriptDir" -ForegroundColor Cyan

if (-not (Test-Path (Join-Path $scriptDir ".git"))) {
    Write-Host "初始化仓库..." -ForegroundColor Cyan
    git init -b $Branch | Out-Null
} else {
    Write-Host "已存在 .git，复用现有仓库" -ForegroundColor Cyan
}

git add -A

# 没有改动时 commit 会返回非 0，这里不当作错误
git commit -m $Message 2>$null
if ($LASTEXITCODE -ne 0) {
    Write-Host "没有新的改动需要提交" -ForegroundColor Yellow
}

$existing = git remote 2>$null
if ($existing -contains "origin") {
    git remote set-url origin $RepoUrl
} else {
    git remote add origin $RepoUrl
}

Write-Host "推送到 $RepoUrl ($Branch)..." -ForegroundColor Cyan
git push -u origin $Branch

if ($LASTEXITCODE -eq 0) {
    Write-Host ""
    Write-Host "推送完成。打开仓库的 Actions 页面即可看到 build-apk 在跑。" -ForegroundColor Green
} else {
    Write-Host "推送失败，检查仓库地址和登录状态。" -ForegroundColor Red
    exit 1
}
