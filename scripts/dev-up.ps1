#Requires -Version 5.1
<#
    视探 · 迭代 0 / 第 1 步
    启动本地基础设施（MySQL / Redis / MinIO）并等待就绪。

    用法：
        powershell -ExecutionPolicy Bypass -File scripts/dev-up.ps1
        powershell -ExecutionPolicy Bypass -File scripts/dev-up.ps1 -TimeoutSeconds 300
#>
[CmdletBinding()]
param(
    [int]$TimeoutSeconds = 180
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Get-EnvValue {
    param([string]$Name, [string]$Default)
    if (-not (Test-Path '.env')) { return $Default }
    foreach ($line in Get-Content '.env' -Encoding UTF8) {
        $text = $line.Trim()
        if ($text.Length -eq 0) { continue }
        if ($text.StartsWith('#')) { continue }
        $index = $text.IndexOf('=')
        if ($index -lt 1) { continue }
        if ($text.Substring(0, $index).Trim() -eq $Name) {
            return $text.Substring($index + 1).Trim()
        }
    }
    return $Default
}

function Wait-ContainerHealthy {
    param([string]$Container, [int]$Timeout)

    $watch = [System.Diagnostics.Stopwatch]::StartNew()
    $status = 'unknown'
    while ($watch.Elapsed.TotalSeconds -lt $Timeout) {
        $status = & docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' $Container 2>$null
        if ($LASTEXITCODE -eq 0 -and $status -eq 'healthy') {
            Write-Host ("  [ok] {0} healthy（{1:n0}s）" -f $Container, $watch.Elapsed.TotalSeconds) -ForegroundColor Green
            return $true
        }
        Start-Sleep -Seconds 2
    }
    Write-Host ("  [!!] {0} 在 {1}s 内未就绪，最后状态：{2}" -f $Container, $Timeout, $status) -ForegroundColor Red
    return $false
}

function Wait-HttpOk {
    param([string]$Url, [string]$Label, [int]$Timeout)

    $watch = [System.Diagnostics.Stopwatch]::StartNew()
    while ($watch.Elapsed.TotalSeconds -lt $Timeout) {
        try {
            $response = Invoke-WebRequest -Uri $Url -Method Get -UseBasicParsing -TimeoutSec 3
            if ($response.StatusCode -ge 200 -and $response.StatusCode -lt 400) {
                Write-Host ("  [ok] {0} ok（{1:n0}s）" -f $Label, $watch.Elapsed.TotalSeconds) -ForegroundColor Green
                return $true
            }
        } catch {
            # 容器尚未监听，继续等待
        }
        Start-Sleep -Seconds 2
    }
    Write-Host ("  [!!] {0} 在 {1}s 内未就绪：{2}" -f $Label, $Timeout, $Url) -ForegroundColor Red
    return $false
}

Write-Host ''
Write-Host '视探 · 本地基础设施启动' -ForegroundColor Cyan
Write-Host '----------------------------------------'

# 1. .env 检查
if (-not (Test-Path '.env')) {
    Copy-Item '.env.example' '.env'
    Write-Host '[!] 未找到 .env，已从 .env.example 复制生成。' -ForegroundColor Yellow
    Write-Host '    请先修改 .env 中的密码与 JWT_SECRET，然后重新运行本脚本。' -ForegroundColor Yellow
    exit 1
}

# 2. Docker 可用性
$null = & docker version --format '{{.Server.Version}}' 2>$null
if ($LASTEXITCODE -ne 0) {
    Write-Host '[x] Docker 未运行或不可用，请先启动 Docker Desktop。' -ForegroundColor Red
    exit 1
}
$null = & docker compose version 2>$null
if ($LASTEXITCODE -ne 0) {
    Write-Host '[x] 未检测到 docker compose（v2），请升级 Docker Desktop。' -ForegroundColor Red
    exit 1
}

# 3. 启动
# PowerShell 5.1 在 $ErrorActionPreference='Stop' 下会把 docker 写到 stderr 的进度输出
# 当成终止性错误（NativeCommandError），这里临时降级，保证 pull 日志能正常打印。
Write-Host '[*] docker compose up -d ...'
$previousPreference = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
& docker compose up -d 2>&1 | ForEach-Object { "$_" }
$composeExit = $LASTEXITCODE
$ErrorActionPreference = $previousPreference
if ($composeExit -ne 0) {
    Write-Host '[x] 容器启动失败，请查看上方日志。' -ForegroundColor Red
    exit $composeExit
}

# 4. 等待就绪
Write-Host '[*] 等待服务就绪 ...'
$mysqlOk = Wait-ContainerHealthy -Container 'vt-mysql' -Timeout $TimeoutSeconds
$redisOk = Wait-ContainerHealthy -Container 'vt-redis' -Timeout $TimeoutSeconds

$minioPort = Get-EnvValue -Name 'MINIO_PORT' -Default '9000'
$minioOk = Wait-HttpOk -Url ("http://localhost:{0}/minio/health/live" -f $minioPort) -Label 'MinIO' -Timeout $TimeoutSeconds

if (-not ($mysqlOk -and $redisOk -and $minioOk)) {
    Write-Host ''
    Write-Host '[x] 有服务未就绪，排查命令：docker compose ps / docker compose logs --tail=50' -ForegroundColor Red
    exit 1
}

# 5. 汇总
$mysqlPort = Get-EnvValue -Name 'MYSQL_PORT' -Default '3306'
$redisPort = Get-EnvValue -Name 'REDIS_PORT' -Default '6379'
$consolePort = Get-EnvValue -Name 'MINIO_CONSOLE_PORT' -Default '9001'
$database = Get-EnvValue -Name 'MYSQL_DATABASE' -Default 'vt'
$dbUser = Get-EnvValue -Name 'MYSQL_USER' -Default 'vt'
$bucket = Get-EnvValue -Name 'APP_STORAGE_BUCKET' -Default 'vt-media'

Write-Host ''
Write-Host '就绪' -ForegroundColor Green
Write-Host '----------------------------------------'
Write-Host ("  MySQL     127.0.0.1:{0}   db={1} user={2}" -f $mysqlPort, $database, $dbUser)
Write-Host ("  Redis     127.0.0.1:{0}   （无持久化，仅缓存）" -f $redisPort)
Write-Host ("  MinIO     http://localhost:{0}   bucket={1}" -f $minioPort, $bucket)
Write-Host ("  控制台    http://localhost:{0}" -f $consolePort)
Write-Host ''
Write-Host '下一步（迭代 1）：' -ForegroundColor Cyan
Write-Host '  cd services/vt-server ; ./mvnw verify'
Write-Host '  java -jar vt-web/target/vt-web-0.1.0-SNAPSHOT.jar   # 自动从仓库根 .env 读取密钥'
Write-Host ''
