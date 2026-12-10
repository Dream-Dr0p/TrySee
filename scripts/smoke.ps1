# 迭代 1 冒烟：13 条检查，从基础设施一路验到登录/资料/兴趣/头像/登出
# 前置：scripts/dev-up.ps1 已跑过；后端已启动（8080）；两端 dev server 可选
# 用法：.\scripts\smoke.ps1 [-ApiBase http://localhost:8080]

param(
    [string]$ApiBase = 'http://localhost:8080'
)

# 不用 Stop：PowerShell 5.1 会把原生命令的 stderr 当终止性错误（见 dev-up.ps1 同名注释）
$ErrorActionPreference = 'Continue'

$pass = 0
$fail = 0
$skip = 0

function Pass([string]$label, [string]$detail = '') {
    $script:pass++
    Write-Host ("  [ok]   {0}{1}" -f $label, $(if ($detail) { " · $detail" } else { '' })) -ForegroundColor Green
}

function Fail([string]$label, [string]$detail = '') {
    $script:fail++
    Write-Host ("  [FAIL] {0}{1}" -f $label, $(if ($detail) { " · $detail" } else { '' })) -ForegroundColor Red
}

function Skip([string]$label, [string]$detail = '') {
    $script:skip++
    Write-Host ("  [skip] {0}{1}" -f $label, $(if ($detail) { " · $detail" } else { '' })) -ForegroundColor Yellow
}

function Get-StatusCode([string]$url, [string]$method = 'GET', $body = $null, [hashtable]$headers = $null) {
    try {
        $params = @{ Uri = $url; Method = $method; UseBasicParsing = $true; TimeoutSec = 10 }
        if ($body) {
            # PowerShell 5.1 默认按 ISO-8859-1 发字符串，中文会变 ?；统一显式 UTF-8
            $params['ContentType'] = 'application/json; charset=utf-8'
            if ($body -is [byte[]]) {
                $params['Body'] = $body
            } else {
                $params['Body'] = [System.Text.Encoding]::UTF8.GetBytes([string]$body)
            }
        }
        if ($headers) { $params['Headers'] = $headers }
        $response = Invoke-WebRequest @params
        # actuator 返回 application/vnd.spring-boot.actuator+json，PS 5.1 会把它当二进制，Content 变成 byte[]
        $content = $response.Content
        if ($content -is [byte[]]) {
            $content = [System.Text.Encoding]::UTF8.GetString($content)
        } elseif ("$($response.Headers['Content-Type'])" -match 'application/json') {
            # PS 5.1 对无 charset 的 JSON 按 ISO-8859-1 解码，中文昵称会变乱码；这里按 UTF-8 还原
            $content = [System.Text.Encoding]::UTF8.GetString(
                [System.Text.Encoding]::GetEncoding(28591).GetBytes($content))
        }
        return [pscustomobject]@{ Code = [int]$response.StatusCode; Body = $content; Headers = $response.Headers }
    } catch {
        $resp = $_.Exception.Response
        # PS 5.1 里 4xx/5xx 的响应体会被参数化到 ErrorDetails；直接读 GetResponseStream() 拿不到内容
        $body = $_.ErrorDetails.Message
        if (-not $body -and $resp) {
            $reader = New-Object System.IO.StreamReader($resp.GetResponseStream())
            $body = $reader.ReadToEnd()
        }
        if ($resp) {
            return [pscustomobject]@{ Code = [int]$resp.StatusCode; Body = $body; Headers = $resp.Headers }
        }
        return [pscustomobject]@{ Code = 0; Body = $_.Exception.Message; Headers = $null }
    }
}

Write-Host ''
Write-Host '视探 · 迭代 1 冒烟' -ForegroundColor Cyan
Write-Host '----------------------------------------'

# 1. 三容器状态
$ps = (& docker compose ps --format '{{.Name}}|{{.Status}}' 2>&1) -join "`n"
if ($ps -match 'vt-mysql\|.*healthy' -and $ps -match 'vt-redis\|.*healthy' -and $ps -match 'vt-minio\|Up') {
    Pass '1 容器健康' 'mysql/redis healthy, minio up'
} else {
    Fail '1 容器健康' '先跑 .\scripts\dev-up.ps1'
}

# 2. MySQL 可连且有 10 张表（9 业务表 + flyway_schema_history）
$tableCount = (& docker exec vt-mysql mysql -uvt -pchange_me_vt -N -e "select count(*) from information_schema.tables where table_schema='vt'" 2>$null) | Select-Object -Last 1
if ("$tableCount".Trim() -match '^\d+$' -and [int]"$tableCount".Trim() -ge 10) {
    Pass '2 MySQL 迁移已应用' ("{0} 张表" -f "$tableCount".Trim())
} else {
    Fail '2 MySQL 迁移' "表数量异常：$tableCount"
}

# 3. Redis 存活
$pong = (& docker exec vt-redis redis-cli PING 2>$null) | Select-Object -First 1
if ("$pong".Trim() -eq 'PONG') { Pass '3 Redis 存活' } else { Fail '3 Redis 存活' "$pong" }

# 4. MinIO 健康端点
$minio = Get-StatusCode 'http://localhost:9000/minio/health/live'
if ($minio.Code -eq 200) { Pass '4 MinIO 健康端点' } else { Fail '4 MinIO 健康端点' "HTTP $($minio.Code)" }

# 5. 后端健康
$health = Get-StatusCode "$ApiBase/actuator/health"
$healthStatus = ''
if ($health.Code -eq 200) { $healthStatus = ($health.Body | ConvertFrom-Json).status }
if ($healthStatus -eq 'UP') {
    Pass '5 后端健康' 'db + redis 均 UP'
} else {
    Fail '5 后端健康' "HTTP $($health.Code)；后端没起？cd services/vt-server; java -jar vt-web/target/vt-web-0.1.0-SNAPSHOT.jar"
}

# 6. 管理端登录
$login = Get-StatusCode "$ApiBase/api/v1/admin/auth/login" 'POST' '{"username":"superadmin","password":"admin123"}'
$token = $null
if ($login.Code -eq 200 -and $login.Body -match '"code":0') {
    $token = ($login.Body | ConvertFrom-Json).data.accessToken
    Pass '6 管理端登录' ("accessToken {0} 字符，X-Debug-Token 前缀 {1}" -f $token.Length, $token.Substring(0, 12))
} else {
    Fail '6 管理端登录' "HTTP $($login.Code) body=$($login.Body)"
}

# 7. 未实现接口必须是 404（而不是 401）——证明鉴权链走通、路由才 404
if ($token) {
    $unmapped = Get-StatusCode "$ApiBase/api/v1/admin/not-implemented" 'GET' $null @{ Authorization = "Bearer $token" }
    if ($unmapped.Code -eq 404) {
        Pass '7 未实现接口返回 404' '鉴权通过、资源不存在'
    } else {
        Fail '7 未实现接口返回 404' "实际 HTTP $($unmapped.Code)（401 说明鉴权链断了）"
    }
} else {
    Skip '7 未实现接口返回 404' '缺少 token'
}

# 8. 跨端隔离：admin token 打用户端接口必须 403
if ($token) {
    $cross = Get-StatusCode "$ApiBase/api/v1/user/profile" 'GET' $null @{ Authorization = "Bearer $token" }
    if ($cross.Code -eq 403 -and $cross.Body -match '3001') {
        Pass '8 跨端隔离' '403 + code=3001 CLIENT_TYPE_MISMATCH'
    } else {
        Fail '8 跨端隔离' "实际 HTTP $($cross.Code) body=$($cross.Body)"
    }
} else {
    Skip '8 跨端隔离' '缺少 token'
}

# 9. 两端 dev server（未启动则跳过，不判失败）
$userWeb = Get-StatusCode 'http://localhost:5173/'
$adminWeb = Get-StatusCode 'http://localhost:5174/admin/'
if ($userWeb.Code -eq 200 -and $adminWeb.Code -eq 200) {
    Pass '9 两端 dev server' '5173 / 5174'
} elseif ($userWeb.Code -eq 0 -and $adminWeb.Code -eq 0) {
    Skip '9 两端 dev server' '未启动：pnpm dev:user / pnpm dev:admin'
} else {
    Fail '9 两端 dev server' ("user={0} admin={1}" -f $userWeb.Code, $adminWeb.Code)
}

# 10. 用户端登录即注册：发码 → 登录
$phone = '139' + (Get-Date -Format 'HHmmssff')
$sms = Get-StatusCode "$ApiBase/api/v1/auth/sms-code" 'POST' (@{ phone = $phone; scene = 'LOGIN' } | ConvertTo-Json)
$userLogin = Get-StatusCode "$ApiBase/api/v1/auth/login" 'POST' (@{ phone = $phone; code = '123456' } | ConvertTo-Json)
$userToken = $null
$userProfileCompleted = $null
if ($sms.Code -eq 200 -and $userLogin.Code -eq 200 -and $userLogin.Body -match '"code":0') {
    $loginBody = $userLogin.Body | ConvertFrom-Json
    $userToken = $loginBody.data.accessToken
    $userProfileCompleted = $loginBody.data.profileCompleted
    if ($userProfileCompleted -eq $false) {
        Pass '10 用户端登录即注册' "手机号 $phone，profileCompleted=false"
    } else {
        Fail '10 用户端登录即注册' "profileCompleted=$userProfileCompleted"
    }
} else {
    Fail '10 用户端登录即注册' "sms HTTP $($sms.Code)；login HTTP $($userLogin.Code) body=$($userLogin.Body)"
}

# 11. 资料 + 兴趣 + 头像（头像字节入库、返回同源相对路径）
if ($userToken) {
    $userHeaders = @{ Authorization = "Bearer $userToken" }
    $tagResp = Get-StatusCode "$ApiBase/api/v1/interest-tags" 'GET' $null $userHeaders
    $tags = @()
    if ($tagResp.Code -eq 200) { $tags = @(($tagResp.Body | ConvertFrom-Json).data) }
    if ($tags.Count -lt 3) {
        Fail '11 资料/兴趣/头像' "可选兴趣词不足：$($tags.Count)"
    } else {
        $ids = @($tags[0].publicId, $tags[1].publicId, $tags[2].publicId)
        $profileBody = @{ nickname = '冒烟用户'; bio = '自动化测试' } | ConvertTo-Json
        $profile = Get-StatusCode "$ApiBase/api/v1/user/profile" 'PUT' $profileBody $userHeaders
        $interestsBody = @{ tagPublicIds = $ids } | ConvertTo-Json
        $interests = Get-StatusCode "$ApiBase/api/v1/user/interests" 'PUT' $interestsBody $userHeaders

        $png = [Convert]::FromBase64String('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==')
        $avatarFile = Join-Path $env:TEMP ("vt-smoke-{0}.png" -f (Get-Date -Format 'HHmmssff'))
        [IO.File]::WriteAllBytes($avatarFile, $png)
        # PowerShell 5.1 的 Invoke-RestMethod 不支持 -Form，multipart 交给 curl.exe
        $uploadRaw = & curl.exe -s -X PUT -H "Authorization: Bearer $userToken" -F "file=@$avatarFile;type=image/png" "$ApiBase/api/v1/user/avatar"
        Remove-Item $avatarFile -Force -ErrorAction SilentlyContinue
        $upload = $null
        try { $upload = $uploadRaw | ConvertFrom-Json } catch { }

        $profileAfter = Get-StatusCode "$ApiBase/api/v1/user/profile" 'GET' $null $userHeaders
        $after = if ($profileAfter.Code -eq 200) { $profileAfter.Body | ConvertFrom-Json } else { $null }
        $avatarUrl = if ($after) { $after.data.avatarUrl } else { $null }
        $avatarGet = if ($avatarUrl) { Get-StatusCode "$ApiBase$avatarUrl" 'GET' } else { $null }

        $ok = $profile.Code -eq 200 -and $interests.Code -eq 200 -and $upload -and $upload.code -eq 0 `
            -and $after -and $after.data.profileCompleted -eq $true `
            -and $after.data.nickname -eq '冒烟用户' `
            -and $avatarUrl -like '/api/v1/user/avatar/*' `
            -and $avatarGet -and $avatarGet.Code -eq 200 `
            -and "$($avatarGet.Headers['Content-Type'])" -match 'image/jpeg'
        if ($ok) {
            Pass '11 资料/兴趣/头像' '昵称+3 兴趣+头像入库，avatarUrl 为同源相对路径'
        } else {
            Fail '11 资料/兴趣/头像' "profile=$($profile.Code) interests=$($interests.Code) avatar=$($avatarGet.Code)；见服务端日志"
        }
    }
} else {
    Skip '11 资料/兴趣/头像' '缺少 user token'
}

# 12. 负数：11 个兴趣 → 1002；user token 打管理端 → 403
if ($userToken) {
    $userHeaders = @{ Authorization = "Bearer $userToken" }
    $tagResp = Get-StatusCode "$ApiBase/api/v1/interest-tags" 'GET' $null $userHeaders
    $tags = @()
    if ($tagResp.Code -eq 200) { $tags = @(($tagResp.Body | ConvertFrom-Json).data) }
    $elevenIds = @($tags | Select-Object -First 11 | ForEach-Object { $_.publicId })
    $eleven = Get-StatusCode "$ApiBase/api/v1/user/interests" 'PUT' (@{ tagPublicIds = $elevenIds } | ConvertTo-Json) $userHeaders
    $crossUser = Get-StatusCode "$ApiBase/api/v1/admin/interests" 'GET' $null $userHeaders
    if ($eleven.Body -match '"code":1002' -and $crossUser.Code -eq 403) {
        Pass '12 负数用例' '11 个兴趣 1002；user token 打 /admin 403'
    } else {
        Fail '12 负数用例' "eleven=$($eleven.Code)/$($eleven.Body)；cross=$($crossUser.Code)"
    }
} else {
    Skip '12 负数用例' '缺少 user token'
}

# 13. 退出登录后旧 access token 立即失效
if ($userToken) {
    $logout = Get-StatusCode "$ApiBase/api/v1/auth/logout" 'POST' $null @{ Authorization = "Bearer $userToken" }
    $afterLogout = Get-StatusCode "$ApiBase/api/v1/user/profile" 'GET' $null @{ Authorization = "Bearer $userToken" }
    if ($logout.Code -eq 200 -and $logout.Body -match '"code":0' -and $afterLogout.Code -eq 401) {
        Pass '13 退出登录即时失效' 'logout 200；旧 token 再请求 401'
    } else {
        Fail '13 退出登录即时失效' "logout=$($logout.Code) after=$($afterLogout.Code) body=$($afterLogout.Body)"
    }
} else {
    Skip '13 退出登录即时失效' '缺少 user token'
}

Write-Host '----------------------------------------'
Write-Host ("通过 {0} · 失败 {1} · 跳过 {2}" -f $pass, $fail, $skip) -ForegroundColor $(if ($fail -eq 0) { 'Green' } else { 'Red' })

if ($fail -gt 0) { exit 1 }
exit 0
