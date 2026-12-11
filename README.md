# 视探 TrySee

视频社交产品的迭代 0 脚手架：后端是可运行的 Spring Boot 单体，前端是用户端 + 管理端两个独立应用，基础设施用 Docker Compose 一键起。

当前状态：**迭代 3 已完成**，**迭代 4 已出施工单待开工**。账号/画像、视频上传与审核、推荐流（四路召回 + 五因子打分 + Redis 快照 + 推荐令牌）与互动（点赞/评论/不感兴趣）已闭环。

## 技术栈

| 层 | 选型 |
| --- | --- |
| 后端 | Java 17 · Spring Boot 3.5.16 · MyBatis-Plus · Flyway · jjwt 0.12 |
| 数据库 | MySQL 8.0（utf8mb4，`DATETIME(3)`，软删除） |
| 中间件 | Redis 7（验证码 / 推荐快照）· MinIO（预签名直传） |
| 前端 | Vue 3 · Vite · JavaScript（无 TS）；用户端 Tailwind，管理端 Element Plus |
| 契约 | OpenAPI 3.1 单一真源 → 生成 Java 接口 + JavaScript 客户端（superagent） |
| 质量门 | ArchUnit 分层断言 · Testcontainers 迁移用例 · CI 三 job |

## 目录结构

```
docs/            架构规划、需求、迭代清单、openapi/vt-api.yaml
deploy/nginx/    生产入口配置
scripts/         dev-up / dev-down / smoke / openapi-check
services/vt-server/
  vt-domain         领域层（零框架依赖）
  vt-application    应用服务（编排）
  vt-infrastructure 持久化、安全、外部服务适配
  vt-web            REST 入口、安全链、契约生成
apps/
  user-web     用户端（:5173）
  admin-web    管理端（:5174，生产挂 /admin/）
packages/
  api-client      生成的 TS 客户端 + 统一错误类型
  design-tokens   两端共用 CSS 变量
```

## 快速开始

```powershell
# 0. 准备环境变量（首次）
Copy-Item .env.example .env      # 改密码，并生成 JWT_SECRET

# 1. 起 MySQL / Redis / MinIO
.\scripts\dev-up.ps1

# 2. 起后端（另开一个终端）
cd services\vt-server
.\mvnw.cmd -DskipTests package
java -jar vt-web\target\vt-web-0.1.0-SNAPSHOT.jar

# 3. 起前端（再开两个终端）
pnpm install
pnpm dev:user      # http://localhost:5173
pnpm dev:admin     # http://localhost:5174/admin/login
```

种子账号：`superadmin / admin123`、`reviewer / review123`。开发环境短信验证码固定 `123456`。

## 验证

```powershell
.\scripts\smoke.ps1            # 24 条冒烟：容器 → 迁移 → 鉴权 → 上传/审核/播放 → 推荐流/互动/令牌
.\scripts\openapi-check.ps1    # 契约结构 → 重新生成 → 客户端可编译
cd services\vt-server; .\mvnw.cmd verify   # 单测 + ArchUnit + Flyway 迁移
```

冒烟第 7、8 条是真正的架构验收：**未实现接口返回 404 而不是 401**（证明鉴权链通）、**admin token 打用户端接口必须 403**（证明两端隔离）。

第 14–18 条覆盖迭代 2：MinIO POST policy 直传、ffmpeg 自动转码、管理端审核、Range 播放、私密/拒绝/下架/删除的 404 语义与状态负数。第 14 条起需要宿主机 `ffmpeg/ffprobe`（路径见 `.env` 的 `MEDIA_FFMPEG_PATH` / `MEDIA_FFPROBE_PATH`）。

第 19–24 条覆盖迭代 3：推荐流契约与令牌不透明、HMAC 游标翻页、快照被删后 `410 + 4100`、24 小时曝光去重、点赞幂等、评论软删闭环、不感兴趣即时过滤。推荐令牌密钥见 `.env` 的 `RECOMMEND_TOKEN_SECRET`（留空则回落 `JWT_SECRET`，仅供本地）。

## 契约优先流程

```powershell
# 1. 只改 docs/openapi/vt-api.yaml
# 2. 重新生成
pnpm gen:api
# 3. 后端实现生成的 XxxApi 接口，前端直接用生成的 Api 类
```

生成物不入库（`packages/api-client/src/generated`），CI 用 `openapi-check.ps1` 保证 spec 与代码始终同步。对外只暴露 `publicId`，任何 DTO 出现 `Long id` 会被 ArchUnit 拦下。

## 生产部署

```powershell
pnpm -r build
docker compose -f docker-compose.yml -f docker-compose.full.yml up -d --build
# 入口 http://localhost:8088  →  /  用户端，/admin/ 管理端，/api/ 后端
```

## 已知环境坑

| 现象 | 原因与处理 |
| --- | --- |
| `docker pull` 超时 | Docker Hub 不可直连，改用 `docker.m.daocloud.io` / `docker.1panel.live` 拉取后 `docker tag` 回原名 |
| `.ps1` 报莫名其妙的语法错误 | 文件必须是 **UTF-8 with BOM**，否则 PS 5.1 按 ANSI 解析中文 |
| 脚本跑一步就退出 | 别写 `$ErrorActionPreference='Stop'`，docker/pnpm 写 stderr 会被当成终止性错误 |
| `pnpm install` 拒跑构建脚本 | 在 `pnpm-workspace.yaml` 的 `allowBuilds` 放行（esbuild、openapi-generator-cli） |
| `vue-tsc`/构建报找不到模块 | pnpm 严格依赖，用到 `vue-router` 的那一端必须自己声明 |
| 生成模型出现 `Duplicate argument name` | `javascript` 生成器在有 `required` 的模型上会重复渲染形参，`post-gen.mjs` 已自动去重 |

## 下一步

迭代 4：聊天请求（1–3 条附言）、会话、WebSocket、拉黑与举报提交，施工单见 [迭代4落地清单](docs/迭代4落地清单.md)。
之后是迭代 5：管理端封禁、举报处置、日志查询、看板与双人复核，详见 [架构规划](docs/架构规划.md)。
