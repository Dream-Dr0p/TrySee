#Requires -Version 5.1
<#
    视探 · 停止本地基础设施。
    默认保留数据卷；加 -Volumes 同时清空 MySQL 与 MinIO 数据。

    用法：
        powershell -ExecutionPolicy Bypass -File scripts/dev-down.ps1
        powershell -ExecutionPolicy Bypass -File scripts/dev-down.ps1 -Volumes
#>
[CmdletBinding()]
param(
    [switch]$Volumes
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$composeArgs = @('compose', 'down', '--remove-orphans')
if ($Volumes) {
    $composeArgs += '-v'
    Write-Host '[*] 将同时删除数据卷（mysql-data / minio-data）' -ForegroundColor Yellow
}

& docker @composeArgs
if ($LASTEXITCODE -ne 0) {
    Write-Host '[x] 停止失败。' -ForegroundColor Red
    exit $LASTEXITCODE
}

Write-Host '[ok] 已停止。' -ForegroundColor Green
