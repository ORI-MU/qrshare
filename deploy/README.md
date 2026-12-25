# 部署速查

本目录提供两套 Docker Compose 方案；详细说明与 Supabase 配置见项目根目录 [README.md](../README.md) 第 9–10 节。

## 文件

| 文件 | 场景 | 数据库 |
| --- | --- | --- |
| `docker-compose.yml` | 本机/单机演示全栈 | 自带 PostgreSQL 17 容器 |
| `docker-compose.supabase.yml` + `.env.supabase.example` | 云主机/云部署 | Supabase PostgreSQL（Session Pooler） |

## 本机一键运行

```bash
docker compose up -d --build
# 浏览器打开 http://localhost:8088
docker compose ps
docker compose logs -f backend
docker compose down
```

## 云主机 + Supabase

```bash
cp .env.supabase.example .env.supabase
# 编辑 .env.supabase 填入 Supabase 连接信息与公网域名
docker compose --env-file .env.supabase -f docker-compose.supabase.yml up -d --build
```

首次启动 Spring Boot 时，Flyway 会自动在 Supabase 的 `postgres` 数据库中创建全部业务表。本地开发库与云端库相互独立：云端演示数据位于 Supabase 项目 `qrshare`，本地旧账号不适用于云端；云端也可以直接注册新账号。

## 已上线方案：Vercel 前端 + Railway 后端 + Supabase 云数据库/对象存储

- 前端（Vercel Hobby）：<https://qrshare-ori-mu.vercel.app>
- 后端（Railway Trial 免费额度）：<https://qrshare-production.up.railway.app>
- 健康检查：<https://qrshare-production.up.railway.app/actuator/health>
- Supabase：PostgreSQL 17（Session Pooler）+ Storage 公开桶 `qr-images`

**Railway 后端**：GitHub 仓库 `ORI-MU/qrshare` → 服务 `qrshare`；Root Directory 设 `backend`；目标端口 `8080`；环境变量共 9 项：`DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`APP_BASE_URL`、`CORS_ORIGINS`、`STORAGE_PROVIDER=supabase`、`SUPABASE_URL`、`SUPABASE_STORAGE_BUCKET=qr-images`、`SUPABASE_SERVICE_ROLE_KEY`（只保存在云平台 Variables 与本地被忽略的 `.env.supabase`）。

**Vercel 前端**：Root Directory `frontend`，Vite 预设；`frontend/vercel.json` 将 `/api/*`、`/uploads/*` 代理到 Railway，并把其它路径回退到 `/index.html`（支持直接访问 `/login`、`/qrcodes`、`/s/<token>` 等 SPA 路由）。Vercel 项目 Settings → Deployment Protection 已关闭 Require Log In，公网可免登录访问。

**验收**：`e2e_public.py` 15/15 通过（经 Vercel `/api` 访问 Railway 后端及 Supabase DB/Storage）；`public_ui_check.mjs` 7/7 通过、浏览器控制台 0 error（登录、工作台、二维码库 12 张卡片、夜间/日间主题切换、公开邀请分享页）。

## 注意

- `APP_BASE_URL` 必须填写手机能访问到的公网地址；否则二维码里写入的是 localhost/内网地址。
- `SUPABASE_DB_URL` 必须带 `?sslmode=require`；使用 Session Pooler（端口 5432）的 JDBC 连接串，用户名形如 `postgres.<project-ref>`。
- 本地 Compose 模式上传文件保存在命名卷 `qrshare_uploads`（容器内 `/app/uploads`）；已上线的云端方案通过 `STORAGE_PROVIDER=supabase` 使用 Supabase Storage 公开桶 `qr-images`，不再依赖容器本地磁盘。
- 生产环境请在 `frontend` 前面加 HTTPS 反向代理（Caddy/Nginx/云负载均衡）。

## Supabase 建库后清理策略（可选）

本项目只使用关系表，不依赖 Supabase Auth / Realtime / RLS。表默认由应用账号访问；如需开启 RLS，请只允许服务端数据库角色访问，前端永远不应直接连接数据库。
