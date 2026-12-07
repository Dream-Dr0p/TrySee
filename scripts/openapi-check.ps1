﻿﻿﻿# 契约自检：spec 结构完整 → 生成客户端 → 客户端能编译
# 用法：pwsh -File scripts/openapi-check.ps1（或 .\scripts\openapi-check.ps1）
# 注意：不能用 $ErrorActionPreference = 'Stop'。PowerShell 5.1 会把 pnpm 写到
# stderr 的命令回显当成终止性错误，导致脚本在第一步就退出。统一用 $LASTEXITCODE 判定。
$ErrorActionPreference = 'Continue'

$repoRoot = Split-Path -Parent $PSScriptRoot
$spec = Join-Path $repoRoot 'docs/openapi/vt-api.yaml'
$generatedApiDir = Join-Path $repoRoot 'packages/api-client/src/generated/api'

Write-Host '[*] 校验 spec 文件' -ForegroundColor Cyan
if (-not (Test-Path $spec)) {
    Write-Host "[x] 找不到 $spec" -ForegroundColor Red
    exit 1
}

$specText = Get-Content $spec -Raw -Encoding UTF8
$operationCount = ([regex]::Matches($specText, '(?m)^\s+operationId:')).Count
$taggedCount = ([regex]::Matches($specText, '(?m)^\s+tags:\s*\[')).Count

if ($operationCount -lt 1) {
    Write-Host '[x] spec 中没有任何 operationId' -ForegroundColor Red
    exit 1
}
if ($taggedCount -lt $operationCount) {
    Write-Host "[x] 有 $($operationCount - $taggedCount) 个操作缺少 tags，生成器会把它们丢进 default 分组" -ForegroundColor Red
    exit 1
}
Write-Host ("  [ok] {0} 个操作，且都带 tag" -f $operationCount) -ForegroundColor Green

Write-Host '[*] 重新生成 JavaScript 客户端' -ForegroundColor Cyan
Push-Location $repoRoot
try {
    & pnpm gen:api
    if ($LASTEXITCODE -ne 0) {
        Write-Host '[x] pnpm gen:api 失败' -ForegroundColor Red
        exit $LASTEXITCODE
    }

    if (-not (Test-Path $generatedApiDir)) {
        Write-Host '[x] 未生成 api 目录' -ForegroundColor Red
        exit 1
    }
    $apiFiles = (Get-ChildItem $generatedApiDir -Filter '*Api.js').Count
    if ($apiFiles -lt 1) {
        Write-Host '[x] 生成目录里没有任何 Api 类' -ForegroundColor Red
        exit 1
    }
    Write-Host ("  [ok] 生成 {0} 个 Api 类" -f $apiFiles) -ForegroundColor Green

    Write-Host '[*] 校验客户端语法' -ForegroundColor Cyan
    & pnpm --filter @vt/api-client build
    if ($LASTEXITCODE -ne 0) {
        Write-Host '[x] api-client 语法检查失败' -ForegroundColor Red
        exit $LASTEXITCODE
    }
} finally {
    Pop-Location
}

Write-Host '契约自检通过' -ForegroundColor Green
