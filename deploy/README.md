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

首次启动 Spring Boot 时，Flyway 会自动在 Supabase 的 `postgres` 数据库中创建全部业务表。已有数据的库不会重复写入演示数据；演示账号只存在于本地开发库，云端需要注册新账号使用。

## 注意

- `APP_BASE_URL` 必须填写手机能访问到的公网地址；否则二维码里写入的是 localhost/内网地址。
- `SUPABASE_DB_URL` 必须带 `?sslmode=require`；使用 Session Pooler（端口 5432）的 JDBC 连接串，用户名形如 `postgres.<project-ref>`。
- 上传文件保存在命名卷 `qrshare_uploads`（容器内 `/app/uploads`）；多实例或 Serverless 场景需改用对象存储。
- 生产环境请在 `frontend` 前面加 HTTPS 反向代理（Caddy/Nginx/云负载均衡）。

## Supabase 建库后清理策略（可选）

本项目只使用关系表，不依赖 Supabase Auth / Realtime / RLS。表默认由应用账号访问；如需开启 RLS，请只允许服务端数据库角色访问，前端永远不应直接连接数据库。
