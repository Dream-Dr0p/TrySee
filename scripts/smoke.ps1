# 迭代 3 冒烟：24 条检查，基础设施 → 登录/资料 → 上传/审核/播放 → 推荐流/互动/令牌
# 前置：scripts/dev-up.ps1 已跑过；后端已启动（8080）；宿主机 ffmpeg 可用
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

# MinIO POST policy 直传：字段在前、file 必须最后追加；返回 HTTP 状态码
function Send-MinioPost([object]$ticket, [string]$file, [string]$contentType) {
    $curlArgs = @('-s', '-o', 'NUL', '-w', '%{http_code}')
    foreach ($prop in $ticket.fields.PSObject.Properties) {
        $curlArgs += @('-F', ("{0}={1}" -f $prop.Name, $prop.Value))
    }
    $curlArgs += @('-F', ("file=@{0};type={1}" -f $file, $contentType))
    $curlArgs += $ticket.url
    return ("$(& curl.exe @curlArgs)").Trim()
}

# 建视频 → 直传 → complete → 轮询到 PENDING_REVIEW；失败返回空
function New-VideoForReview([hashtable]$headers, [string]$visibility, [string]$tagPublicId, [string]$title) {
    $createBody = @{
        title        = $title
        description  = '迭代 2 自动化冒烟'
        visibility   = $visibility
        tagPublicIds = @($tagPublicId)
    } | ConvertTo-Json
    $created = Get-StatusCode "$ApiBase/api/v1/user/videos" 'POST' $createBody $headers
    if ($created.Code -ne 200 -or $created.Body -notmatch '"code":0') {
        return $null
    }
    $id = ($created.Body | ConvertFrom-Json).data.publicId

    $ticketResp = Get-StatusCode "$ApiBase/api/v1/user/videos/$id/upload-url" 'POST' (@{
            kind = 'VIDEO'; size = $script:testVideoSize; contentType = 'video/mp4'
        } | ConvertTo-Json) $headers
    if ($ticketResp.Code -ne 200) {
        return $null
    }
    $ticket = ($ticketResp.Body | ConvertFrom-Json).data
    if ((Send-MinioPost $ticket $script:testVideoFile 'video/mp4') -notmatch '^2\d\d$') {
        return $null
    }
    $null = Get-StatusCode "$ApiBase/api/v1/user/videos/$id/complete" 'POST' $null $headers

    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Seconds 2
        $detail = Get-StatusCode "$ApiBase/api/v1/user/videos/$id" 'GET' $null $headers
        if ($detail.Code -ne 200) {
            continue
        }
        $status = ($detail.Body | ConvertFrom-Json).data.status
        if ($status -eq 'PENDING_REVIEW') {
            return $id
        }
        if ($status -eq 'TRANSCODE_FAILED' -or $status -eq 'FAILED_PERMANENT') {
            return $null
        }
    }
    return $null
}

Write-Host ''
Write-Host '视探 · 迭代 3 冒烟' -ForegroundColor Cyan
Write-Host '----------------------------------------'

# 1. 三容器状态
$ps = (& docker compose ps --format '{{.Name}}|{{.Status}}' 2>&1) -join "`n"
if ($ps -match 'vt-mysql\|.*healthy' -and $ps -match 'vt-redis\|.*healthy' -and $ps -match 'vt-minio\|Up') {
    Pass '1 容器健康' 'mysql/redis healthy, minio up'
} else {
    Fail '1 容器健康' '先跑 .\scripts\dev-up.ps1'
}

# 2. MySQL 可连且至少有 18 张表（17 业务表 + flyway_schema_history）
$tableCount = (& docker exec vt-mysql mysql -uvt -pchange_me_vt -N -e "select count(*) from information_schema.tables where table_schema='vt'" 2>$null) | Select-Object -Last 1
if ("$tableCount".Trim() -match '^\d+$' -and [int]"$tableCount".Trim() -ge 18) {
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

# ══════════ 迭代 2：上传 → 转码 → 审核 → 播放 ══════════
$ffmpeg = 'E:/ffmpeg/bin/ffmpeg.exe'
if (-not (Test-Path $ffmpeg)) { $ffmpeg = 'ffmpeg' }
$script:testVideoFile = Join-Path $env:TEMP ("vt-smoke-{0}.mp4" -f (Get-Date -Format 'HHmmssff'))
& $ffmpeg -y -f lavfi -i 'testsrc=size=320x240:rate=10' -t 2 -pix_fmt yuv420p $script:testVideoFile 1>$null 2>$null
$script:testVideoSize = 0
if (Test-Path $script:testVideoFile) { $script:testVideoSize = (Get-Item $script:testVideoFile).Length }

# 独立的视频作者账号，避免与登录/登出用例互相影响
$authorPhone = '137' + (Get-Date -Format 'HHmmssff')
$null = Get-StatusCode "$ApiBase/api/v1/auth/sms-code" 'POST' (@{ phone = $authorPhone; scene = 'LOGIN' } | ConvertTo-Json)
$authorLogin = Get-StatusCode "$ApiBase/api/v1/auth/login" 'POST' (@{ phone = $authorPhone; code = '123456' } | ConvertTo-Json)
$authorToken = if ($authorLogin.Code -eq 200 -and $authorLogin.Body -match '"code":0') {
    ($authorLogin.Body | ConvertFrom-Json).data.accessToken
} else { $null }
$authorHeaders = @{ Authorization = "Bearer $authorToken" }
$tagResp2 = Get-StatusCode "$ApiBase/api/v1/interest-tags" 'GET' $null $authorHeaders
$authorTags = @()
if ($tagResp2.Code -eq 200) { $authorTags = @(($tagResp2.Body | ConvertFrom-Json).data) }
$authorTagId = if ($authorTags.Count -gt 0) { $authorTags[0].publicId } else { $null }

# 14. 创建视频 + 申请上传凭证 + POST 直传 + complete
$videoA = $null
$uploadOk = $false
$statusAfterComplete = ''
$taskCount = 0
if ($authorToken -and $authorTagId -and $script:testVideoSize -gt 0) {
    $createA = Get-StatusCode "$ApiBase/api/v1/user/videos" 'POST' (@{
            title = '冒烟视频A'; description = '迭代 2 冒烟'; visibility = 'PUBLIC'; tagPublicIds = @($authorTagId)
        } | ConvertTo-Json) $authorHeaders
    if ($createA.Code -eq 200 -and $createA.Body -match '"code":0') {
        $videoA = ($createA.Body | ConvertFrom-Json).data.publicId
        $ticketA = Get-StatusCode "$ApiBase/api/v1/user/videos/$videoA/upload-url" 'POST' (@{
                kind = 'VIDEO'; size = $script:testVideoSize; contentType = 'video/mp4'
            } | ConvertTo-Json) $authorHeaders
        if ($ticketA.Code -eq 200) {
            $ticketData = ($ticketA.Body | ConvertFrom-Json).data
            $uploadStatus = Send-MinioPost $ticketData $script:testVideoFile 'video/mp4'
            $uploadOk = $uploadStatus -match '^2\d\d$'
            $completeA = Get-StatusCode "$ApiBase/api/v1/user/videos/$videoA/complete" 'POST' $null $authorHeaders
            if ($completeA.Code -eq 200) {
                $statusAfterComplete = ($completeA.Body | ConvertFrom-Json).data.status
            }
            $taskCount = (& docker exec vt-mysql mysql -uvt -pchange_me_vt -D vt -N -e "select count(*) from transcode_task t join video v on v.id = t.video_id where v.public_id = '$videoA'" 2>$null) | Select-Object -Last 1
        }
    }
}
if ($videoA -and $uploadOk -and $statusAfterComplete -eq 'TRANSCODING' -and "$taskCount".Trim() -match '^[1-9]\d*$') {
    Pass '14 视频上传链路' "publicId $videoA；complete 后 TRANSCODING，转码任务已入库"
} else {
    Fail '14 视频上传链路' "videoA=$videoA upload=$uploadOk status=$statusAfterComplete task=$taskCount"
}

# 15. 轮询转码（≤60s）：PENDING_REVIEW + 时长 2s 左右 + 抽帧封面
$transcoded = $false
$durationMs = 0
$coverUrlA = ''
if ($videoA) {
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Seconds 2
        $detailA = Get-StatusCode "$ApiBase/api/v1/user/videos/$videoA" 'GET' $null $authorHeaders
        if ($detailA.Code -ne 200) { continue }
        $dataA = $detailA.Body | ConvertFrom-Json
        if ($dataA.data.status -eq 'PENDING_REVIEW') {
            $transcoded = $true
            $durationMs = $dataA.data.durationMs
            $coverUrlA = $dataA.data.coverUrl
            break
        }
        if ($dataA.data.status -eq 'TRANSCODE_FAILED' -or $dataA.data.status -eq 'FAILED_PERMANENT') { break }
    }
}
if ($transcoded -and $durationMs -ge 1500 -and $durationMs -le 3000 -and $coverUrlA) {
    Pass '15 自动转码' ("PENDING_REVIEW；时长 {0}ms；抽帧封面已生成" -f $durationMs)
} else {
    Fail '15 自动转码' "transcoded=$transcoded durationMs=$durationMs cover=$coverUrlA"
}

# 16. 审核通过 → PUBLISHED；播放 200 且 Range 请求返回 206
$playOk = $false
$rangeCode = 0
$rangeSize = 0
$approvedStatus = ''
if ($videoA) {
    $approveA = Get-StatusCode "$ApiBase/api/v1/admin/videos/$videoA/approve" 'POST' $null @{ Authorization = "Bearer $token" }
    if ($approveA.Code -eq 200) { $approvedStatus = ($approveA.Body | ConvertFrom-Json).data.status }
    $playA = Get-StatusCode "$ApiBase/api/v1/user/videos/$videoA/play" 'GET' $null $authorHeaders
    $playUrlA = if ($playA.Code -eq 200) { ($playA.Body | ConvertFrom-Json).data.playUrl } else { '' }
    if ($playUrlA) {
        $rangeRaw = ("$(& curl.exe -s -o NUL -w '%{http_code}|%{size_download}' -H 'Range: bytes=0-1023' $playUrlA)").Trim()
        $rangeParts = $rangeRaw -split '\|'
        if ($rangeParts.Count -eq 2) {
            $rangeCode = [int]$rangeParts[0]
            $rangeSize = [int]$rangeParts[1]
        }
    }
    $playOk = $approvedStatus -eq 'PUBLISHED' -and $playA.Code -eq 200 -and $rangeCode -eq 206 -and $rangeSize -eq 1024
}
if ($playOk) {
    Pass '16 审核通过并播放' 'PUBLISHED；Range bytes=0-1023 → 206 / 1024B'
} else {
    Fail '16 审核通过并播放' "status=$approvedStatus play=$($playA.Code) range=$rangeCode/$rangeSize"
}

# 17. 私密他人 / 拒绝 / 下架 / 删除 → 播放与详情均 404
$otherPhone = '136' + (Get-Date -Format 'HHmmssff')
$null = Get-StatusCode "$ApiBase/api/v1/auth/sms-code" 'POST' (@{ phone = $otherPhone; scene = 'LOGIN' } | ConvertTo-Json)
$otherLogin = Get-StatusCode "$ApiBase/api/v1/auth/login" 'POST' (@{ phone = $otherPhone; code = '123456' } | ConvertTo-Json)
$otherToken = if ($otherLogin.Code -eq 200 -and $otherLogin.Body -match '"code":0') {
    ($otherLogin.Body | ConvertFrom-Json).data.accessToken
} else { $null }
$otherHeaders = @{ Authorization = "Bearer $otherToken" }

$privateId = $null
$privateOtherPlay = 0
$privateOtherDetail = 0
$privateAuthorPlay = 0
if ($authorToken -and $authorTagId) {
    $privateId = New-VideoForReview $authorHeaders 'PRIVATE' $authorTagId '冒烟私密视频'
    if ($privateId) {
        $null = Get-StatusCode "$ApiBase/api/v1/admin/videos/$privateId/approve" 'POST' $null @{ Authorization = "Bearer $token" }
        if ($otherToken) {
            $privateOtherPlay = (Get-StatusCode "$ApiBase/api/v1/user/videos/$privateId/play" 'GET' $null $otherHeaders).Code
            $privateOtherDetail = (Get-StatusCode "$ApiBase/api/v1/user/videos/$privateId" 'GET' $null $otherHeaders).Code
        }
        $privateAuthorPlay = (Get-StatusCode "$ApiBase/api/v1/user/videos/$privateId/play" 'GET' $null $authorHeaders).Code
    }
}

$rejectId = $null
$rejectPlay = 0
$unauditedPlay = 0
$invalidRejectCode = 0
if ($authorToken -and $authorTagId) {
    $rejectId = New-VideoForReview $authorHeaders 'PUBLIC' $authorTagId '冒烟拒绝视频'
    if ($rejectId) {
        $unauditedPlay = (Get-StatusCode "$ApiBase/api/v1/user/videos/$rejectId/play" 'GET' $null $authorHeaders).Code
        $invalidReject = Get-StatusCode "$ApiBase/api/v1/admin/videos/$rejectId/reject" 'POST' (@{ reasonCode = 'WHATEVER' } | ConvertTo-Json) @{ Authorization = "Bearer $token" }
        if ($invalidReject.Body -match '"code":1001') { $invalidRejectCode = 1001 }
        $null = Get-StatusCode "$ApiBase/api/v1/admin/videos/$rejectId/reject" 'POST' (@{ reasonCode = 'CONTENT_VIOLATION'; reasonText = '冒烟拒绝' } | ConvertTo-Json) @{ Authorization = "Bearer $token" }
        $rejectPlay = (Get-StatusCode "$ApiBase/api/v1/user/videos/$rejectId/play" 'GET' $null $authorHeaders).Code
    }
}

$offlinePlay = 0
$deletedPlay = 0
$deletedDetail = 0
if ($videoA) {
    $null = Get-StatusCode "$ApiBase/api/v1/admin/videos/$videoA/offline" 'POST' (@{ reasonText = '冒烟下架' } | ConvertTo-Json) @{ Authorization = "Bearer $token" }
    $offlinePlay = (Get-StatusCode "$ApiBase/api/v1/user/videos/$videoA/play" 'GET' $null $authorHeaders).Code
    $null = Get-StatusCode "$ApiBase/api/v1/user/videos/$videoA" 'DELETE' $null $authorHeaders
    $deletedPlay = (Get-StatusCode "$ApiBase/api/v1/user/videos/$videoA/play" 'GET' $null $authorHeaders).Code
    $deletedDetail = (Get-StatusCode "$ApiBase/api/v1/user/videos/$videoA" 'GET' $null $authorHeaders).Code
}

if ($privateId -and $privateOtherPlay -eq 404 -and $privateOtherDetail -eq 404 -and $privateAuthorPlay -eq 200 `
        -and $rejectId -and $rejectPlay -eq 404 -and $offlinePlay -eq 404 -and $deletedPlay -eq 404 -and $deletedDetail -eq 404) {
    Pass '17 私密/拒绝/下架/删除' '私密他人 404、作者 200；拒绝/下架/删除后 404'
} else {
    Fail '17 私密/拒绝/下架/删除' ("private={0} otherPlay={1} otherDetail={2} authorPlay={3} rejectPlay={4} offline={5} deleted={6}/{7}" -f `
            $privateId, $privateOtherPlay, $privateOtherDetail, $privateAuthorPlay, $rejectPlay, $offlinePlay, $deletedPlay, $deletedDetail)
}

# 18. 状态负数：未审核播放 404；重复 complete 6001；非法 reject 原因 1001
$dupCompleteCode = 0
if ($privateId) {
    $dupComplete = Get-StatusCode "$ApiBase/api/v1/user/videos/$privateId/complete" 'POST' $null $authorHeaders
    if ($dupComplete.Body -match '"code":6001') { $dupCompleteCode = 6001 }
}
if ($unauditedPlay -eq 404 -and $dupCompleteCode -eq 6001 -and $invalidRejectCode -eq 1001) {
    Pass '18 状态负数' '未审核播放 404；重复 complete 6001；非法拒绝原因 1001'
} else {
    Fail '18 状态负数' "unauditedPlay=$unauditedPlay dupComplete=$dupCompleteCode invalidReject=$invalidRejectCode"
}

# ══════════ 迭代 3：推荐流 → 互动 → 推荐令牌 ══════════

function New-PublishedVideo([hashtable]$headers, [string]$tagPublicId, [string]$title) {
    $id = New-VideoForReview $headers 'PUBLIC' $tagPublicId $title
    if (-not $id) { return $null }
    $approve = Get-StatusCode "$ApiBase/api/v1/admin/videos/$id/approve" 'POST' $null @{ Authorization = "Bearer $token" }
    if ($approve.Code -eq 200 -and $approve.Body -match '"status":"PUBLISHED"') { return $id }
    return $null
}

# 推荐流需要「他人已发布」的公开视频，至少 2 条才能覆盖翻页与曝光去重
$videoB = $null
$videoC = $null
if ($authorToken -and $authorTagId) {
    $videoB = New-PublishedVideo $authorHeaders $authorTagId '冒烟推荐视频B'
    $videoC = New-PublishedVideo $authorHeaders $authorTagId '冒烟推荐视频C'
}

# 观看者与作者必须是不同账号，否则推荐流会因「排除自己」为空
$viewerPhone = '135' + (Get-Date -Format 'HHmmssff')
$null = Get-StatusCode "$ApiBase/api/v1/auth/sms-code" 'POST' (@{ phone = $viewerPhone; scene = 'LOGIN' } | ConvertTo-Json)
$viewerLogin = Get-StatusCode "$ApiBase/api/v1/auth/login" 'POST' (@{ phone = $viewerPhone; code = '123456' } | ConvertTo-Json)
$viewerToken = if ($viewerLogin.Code -eq 200 -and $viewerLogin.Body -match '"code":0') {
    ($viewerLogin.Body | ConvertFrom-Json).data.accessToken
} else { $null }
$viewerHeaders = @{ Authorization = "Bearer $viewerToken" }
$viewerPublicId = ''
if ($viewerToken) {
    $viewerProfile = Get-StatusCode "$ApiBase/api/v1/user/profile" 'GET' $null $viewerHeaders
    if ($viewerProfile.Code -eq 200) { $viewerPublicId = ($viewerProfile.Body | ConvertFrom-Json).data.publicId }
}

# 19. 推荐流契约：字段齐全、令牌不透明、未登录 401
$feedBody = $null
$card = $null
$feedOk = $false
if ($videoB -and $videoC -and $viewerToken) {
    $feedResp = Get-StatusCode "$ApiBase/api/v1/user/feed?limit=1" 'GET' $null $viewerHeaders
    if ($feedResp.Code -eq 200 -and $feedResp.Body -match '"code":0') {
        $feedBody = $feedResp.Body | ConvertFrom-Json
        $card = @($feedBody.data.items)[0]
    }
    $anonFeed = Get-StatusCode "$ApiBase/api/v1/user/feed"
    $tokenOpaque = $card -and $card.recommendToken `
        -and $card.recommendToken -notmatch [regex]::Escape($card.author.publicId) `
        -and ($viewerPublicId -eq '' -or $card.recommendToken -notmatch [regex]::Escape($viewerPublicId))
    $feedOk = $card -and $card.videoPublicId -and $card.playUrl -and $card.coverUrl -and $card.reasonKey `
        -and (@('NONE', 'LOW', 'MEDIUM', 'HIGH') -contains $card.likeLevel) `
        -and ($null -ne $card.commentCount) -and $tokenOpaque -and $anonFeed.Code -eq 401
}
if ($feedOk) {
    Pass '19 推荐流契约' ("首条 {0}；reason={1}；令牌不含明文标识；匿名 401" -f $card.videoPublicId, $card.reasonKey)
} else {
    Fail '19 推荐流契约' ("card={0} anon={1}；需要已发布视频 B/C（$videoB / $videoC）" -f $card.videoPublicId, $anonFeed.Code)
}

# 20. HMAC 游标翻页不重复、同会话；快照被删后返回 410 + 4100
$cursor = if ($feedBody) { $feedBody.data.nextCursor } else { $null }
$sessionId = if ($feedBody) { $feedBody.data.sessionId } else { $null }
$page1Ids = if ($feedBody) { @($feedBody.data.items | ForEach-Object { $_.videoPublicId }) } else { @() }
$page2Ids = @()
$sameSession = $false
$expiredCode = 0
$expiredHttp = 0
if ($cursor) {
    $page2 = Get-StatusCode ("$ApiBase/api/v1/user/feed?limit=1&cursor=" + [uri]::EscapeDataString($cursor)) 'GET' $null $viewerHeaders
    if ($page2.Code -eq 200) {
        $page2Body = $page2.Body | ConvertFrom-Json
        $page2Ids = @($page2Body.data.items | ForEach-Object { $_.videoPublicId })
        $sameSession = $page2Body.data.sessionId -eq $sessionId
    }
    # 模拟 Redis 重启/过期：删掉全部快照，再用旧游标必须拿到 410 + 4100（不能是 1001/401）
    $feedKeys = ((& docker exec vt-redis redis-cli --scan --pattern 'feed:*' 2>$null) -join ' ').Trim()
    if ($feedKeys) { $null = & docker exec vt-redis redis-cli del ($feedKeys -split '\s+') 1>$null }
    $expired = Get-StatusCode ("$ApiBase/api/v1/user/feed?limit=1&cursor=" + [uri]::EscapeDataString($cursor)) 'GET' $null $viewerHeaders
    $expiredHttp = $expired.Code
    if ($expired.Body -match '"code":4100') { $expiredCode = 4100 }
}
$overlapPage = @($page1Ids | Where-Object { $page2Ids -contains $_ })
if ($cursor -and $page2Ids.Count -gt 0 -and $overlapPage.Count -eq 0 -and $sameSession `
        -and $expiredHttp -eq 410 -and $expiredCode -eq 4100) {
    Pass '20 游标翻页与快照过期' '两页无重复、同 sessionId；删快照后 410 + 4100'
} else {
    Fail '20 游标翻页与快照过期' "cursor=$([bool]$cursor) page2=$($page2Ids.Count) overlap=$($overlapPage.Count) sameSession=$sameSession expired=$expiredHttp/$expiredCode"
}

# 21. 曝光去重：同一天新建会话不再返回 24 小时内已曝光视频
$againIds = @()
if ($viewerToken) {
    $again = Get-StatusCode "$ApiBase/api/v1/user/feed?limit=10" 'GET' $null $viewerHeaders
    if ($again.Code -eq 200) {
        $againIds = @(($again.Body | ConvertFrom-Json).data.items | ForEach-Object { $_.videoPublicId })
    }
}
$exposedIds = @($page1Ids) + @($page2Ids)
$overlapExposed = @($exposedIds | Where-Object { $againIds -contains $_ })
if ($overlapExposed.Count -eq 0) {
    Pass '21 曝光去重' ("新会话返回 {0} 条，与已曝光 {1} 条无交集" -f $againIds.Count, $exposedIds.Count)
} else {
    Fail '21 曝光去重' ("重复曝光：{0}" -f ($overlapExposed -join ','))
}

# 22. 点赞幂等：连续两次 like 只落一条，取消后计数归零
$like1 = $null
$like2 = $null
$unlike = $null
$likeRowsAfterTwo = -1
$likeRowsAfterUnlike = -1
if ($card -and $viewerToken) {
    $like1 = Get-StatusCode "$ApiBase/api/v1/user/videos/$($card.videoPublicId)/like" 'POST' $null $viewerHeaders
    $like2 = Get-StatusCode "$ApiBase/api/v1/user/videos/$($card.videoPublicId)/like" 'POST' $null $viewerHeaders
    $likeRowsAfterTwo = ((& docker exec vt-mysql mysql -uvt -pchange_me_vt -D vt -N -e "select count(*) from video_like l join video v on v.id = l.video_id where v.public_id = '$($card.videoPublicId)'" 2>$null) | Select-Object -Last 1)
    $unlike = Get-StatusCode "$ApiBase/api/v1/user/videos/$($card.videoPublicId)/like" 'DELETE' $null $viewerHeaders
    $likeRowsAfterUnlike = ((& docker exec vt-mysql mysql -uvt -pchange_me_vt -D vt -N -e "select count(*) from video_like l join video v on v.id = l.video_id where v.public_id = '$($card.videoPublicId)'" 2>$null) | Select-Object -Last 1)
}
$like1Liked = if ($like1) { ($like1.Body | ConvertFrom-Json).data.liked } else { $null }
$like2Liked = if ($like2) { ($like2.Body | ConvertFrom-Json).data.liked } else { $null }
$unlikeLiked = if ($unlike) { ($unlike.Body | ConvertFrom-Json).data.liked } else { $null }
if ($like1Liked -eq $true -and $like2Liked -eq $true -and "$likeRowsAfterTwo".Trim() -eq '1' `
        -and $unlikeLiked -eq $false -and "$likeRowsAfterUnlike".Trim() -eq '0') {
    Pass '22 点赞幂等' '两次 like 仅 1 行；取消后归零'
} else {
    Fail '22 点赞幂等' "liked=$like1Liked/$like2Liked rows=$likeRowsAfterTwo → liked=$unlikeLiked rows=$likeRowsAfterUnlike"
}

# 23. 评论：发表 → 列表 → 回复 → 他人删 404 → 作者软删 → 空内容 7002
$commentId = $null
$replyId = $null
$listHasComment = $false
$replyOk = $false
$otherDeleteCode = 0
$selfDeleteCode = 0
$commentStatusAfterDelete = ''
$blankCommentCode = 0
if ($card -and $viewerToken) {
    $created = Get-StatusCode "$ApiBase/api/v1/user/videos/$($card.videoPublicId)/comments" 'POST' (@{
            content = '冒烟评论，写得不错'
        } | ConvertTo-Json) $viewerHeaders
    if ($created.Code -eq 200 -and $created.Body -match '"code":0') {
        $commentId = ($created.Body | ConvertFrom-Json).data.publicId
    }
    $list = Get-StatusCode "$ApiBase/api/v1/user/videos/$($card.videoPublicId)/comments?limit=20" 'GET' $null $viewerHeaders
    if ($list.Code -eq 200) {
        $listHasComment = @(($list.Body | ConvertFrom-Json).data.items | Where-Object { $_.publicId -eq $commentId }).Count -eq 1
    }
    $reply = Get-StatusCode "$ApiBase/api/v1/user/videos/$($card.videoPublicId)/comments" 'POST' (@{
            content = '冒烟回复'; parentCommentPublicId = $commentId
        } | ConvertTo-Json) $viewerHeaders
    if ($reply.Code -eq 200 -and $reply.Body -match '"code":0') {
        $replyId = ($reply.Body | ConvertFrom-Json).data.publicId
        $replyOk = ($reply.Body | ConvertFrom-Json).data.parentPublicId -eq $commentId
    }
    $otherDelete = Get-StatusCode "$ApiBase/api/v1/user/comments/$commentId" 'DELETE' $null $authorHeaders
    $otherDeleteCode = $otherDelete.Code
    $blank = Get-StatusCode "$ApiBase/api/v1/user/videos/$($card.videoPublicId)/comments" 'POST' (@{
            content = '   '
        } | ConvertTo-Json) $viewerHeaders
    if ($blank.Body -match '"code":7002') { $blankCommentCode = 7002 }
    $selfDelete = Get-StatusCode "$ApiBase/api/v1/user/comments/$commentId" 'DELETE' $null $viewerHeaders
    $selfDeleteCode = $selfDelete.Code
    $commentStatusAfterDelete = ((& docker exec vt-mysql mysql -uvt -pchange_me_vt -D vt -N -e "select status from video_comment where public_id = '$commentId'" 2>$null) | Select-Object -Last 1)
}
if ($commentId -and $listHasComment -and $replyOk -and $otherDeleteCode -eq 404 -and $blankCommentCode -eq 7002 `
        -and $selfDeleteCode -eq 200 -and "$commentStatusAfterDelete".Trim() -eq 'DELETED') {
    Pass '23 评论闭环' '发表/列表/回复；他人删 404；作者软删 DELETED；空内容 7002'
} else {
    Fail '23 评论闭环' "id=$commentId list=$listHasComment reply=$replyOk other=$otherDeleteCode blank=$blankCommentCode self=$selfDeleteCode status=$commentStatusAfterDelete"
}

# 24. 不感兴趣即时过滤 + 推荐令牌合法/被篡改
$profileOk = $false
$tamperedHttp = 0
$tamperedCode = 0
$notInterestedOk = $false
$feedAfterIds = @()
$behaviorRows = 0
if ($card -and $viewerToken) {
    $profile = Get-StatusCode "$ApiBase/api/v1/user/recommend-profiles/$($card.recommendToken)" 'GET' $null $viewerHeaders
    if ($profile.Code -eq 200) {
        $profileData = ($profile.Body | ConvertFrom-Json).data
        $profileOk = $profileData.publicId -eq $card.author.publicId
    }

    # 篡改 MAC 段首字符：末位 base64 有冗余位，改末位可能解码出同一串
    $parts = ([string]$card.recommendToken) -split '\.'
    $macText = $parts[1]
    $firstChar = $macText.Substring(0, 1)
    $replacement = if ($firstChar -eq 'A') { 'B' } else { 'A' }
    $tamperedToken = $parts[0] + '.' + $replacement + $macText.Substring(1)
    $tampered = Get-StatusCode "$ApiBase/api/v1/user/recommend-profiles/$tamperedToken" 'GET' $null $viewerHeaders
    $tamperedHttp = $tampered.Code
    if ($tampered.Body -match '"code":7001') { $tamperedCode = 7001 }

    $mark = Get-StatusCode "$ApiBase/api/v1/user/feed/not-interested" 'POST' (@{
            videoPublicId = $card.videoPublicId; reasonCode = 'SMOKE'
        } | ConvertTo-Json) $viewerHeaders
    $feedAfter = Get-StatusCode "$ApiBase/api/v1/user/feed?limit=10" 'GET' $null $viewerHeaders
    if ($feedAfter.Code -eq 200) {
        $feedAfterIds = @(($feedAfter.Body | ConvertFrom-Json).data.items | ForEach-Object { $_.videoPublicId })
    }
    $behaviorRows = ((& docker exec vt-mysql mysql -uvt -pchange_me_vt -D vt -N -e "select count(*) from user_behavior_event b join video v on v.id = b.video_id where v.public_id = '$($card.videoPublicId)' and b.action = 'NOT_INTERESTED'" 2>$null) | Select-Object -Last 1)
    $notInterestedOk = $mark.Code -eq 200 -and ($feedAfterIds -notcontains $card.videoPublicId) -and "$behaviorRows".Trim() -match '^[1-9]\d*$'
}
if ($profileOk -and $tamperedHttp -eq 403 -and $tamperedCode -eq 7001 -and $notInterestedOk) {
    Pass '24 不感兴趣与令牌' '令牌换资料 OK；篡改 403+7001；标记后立即消失且行为落库'
} else {
    Fail '24 不感兴趣与令牌' "profile=$profileOk tampered=$tamperedHttp/$tamperedCode marked=$notInterestedOk rows=$behaviorRows after=$($feedAfterIds.Count)"
}

Remove-Item $script:testVideoFile -Force -ErrorAction SilentlyContinue

Write-Host '----------------------------------------'
Write-Host ("通过 {0} · 失败 {1} · 跳过 {2}" -f $pass, $fail, $skip) -ForegroundColor $(if ($fail -eq 0) { 'Green' } else { 'Red' })

if ($fail -gt 0) { exit 1 }
exit 0
