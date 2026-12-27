# 群码中继 · 群组二维码分享系统

> 《Web应用技术》课程设计 · 选题：基于 Web 群组的二维码分享系统
> 一个面向小组、社团和团队的分享工具：把邀请、链接、文本和图片统一收进群组，生成可扫码、可统计的二维码。

## 1. 项目概览

群码分享是一个前后端分离的 Web 应用。用户注册后可以创建群组，系统会自动为新群组生成一个可加入的邀请二维码；成员通过扫码或邀请码加入，在群组内共享二维码。二维码支持四种类型：

| 类型 | 用途 | 扫码后 |
| --- | --- | --- |
| 群组邀请 `INVITE` | 自动生成的入群入口 | 打开群组邀请页，登录后可一键加入 |
| 链接 `LINK` | 分享网页、文档、报名表 | 展示目标链接，可跳转或复制 |
| 文本 `TEXT` | 分享地址、说明、会议号等 | 展示文本内容，可一键复制 |
| 图片 `IMAGE` | 分享海报、平面图、照片 | 展示图片，可查看/下载原图 |

所有二维码都归属于群组；成员可在群组内浏览、按类型筛选、搜索、排序，创建者和群主可以编辑或停用，扫码次数会实时累计。

## 2. 功能清单

- **认证**：注册、登录、会话令牌（数据库 SHA-256 存储）、退出登录、修改昵称/邮箱。
- **群组**：创建、切换当前群组、编辑群组信息、查看成员、邀请码复制、移除成员（群主）；群主可删除群组，系统会级联清理群成员、二维码、扫码记录，并删除该群组上传的图片文件（本地 uploads 或 Supabase Storage），操作前有二次确认。
- **入群**：通过邀请码、`/join?code=...` 邀请链接或扫描邀请二维码加入；已是成员时直接进入。
- **二维码库**：列表、分页、按类型筛选、关键词搜索、按更新时间/扫码次数/创建时间排序、新建、编辑、停用/启用、设置过期时间、删除（邀请码不可删除/停用）。
- **二维码生成**：ZXing 生成高容错率 PNG；编码内容为系统分享页地址 `/s/{token}`，下载图片后可印刷或转发。
- **图片上传**：PNG/JPEG/GIF/WebP，校验 MIME 与文件魔数，单文件上限 5MB，UUID 重命名。
- **公开分享页**：无需登录即可打开；记录扫码次数与时间；已停用/过期返回 410 并给出明确提示。
- **统计**：活跃群组数、二维码总数、今日扫码、累计扫码、各类二维码数量、存储用量。
- **管理后台**：管理员全局查看并维护用户、群组、二维码、扫码记录与登录会话（`/admin`；详见第 13 节）。
- **界面**：夜间/日间双主题（跟随本地偏好）、桌面与移动端响应式、工业编辑风格视觉体系。

## 3. 技术栈

| 层次 | 技术 |
| --- | --- |
| 前端 | Vue 3.5、Vite 8、Vue Router 5、Pinia 4、Element Plus 2.14、Axios 1.23 |
| 后端 | Java 25 (Temurin LTS)、Spring Boot 4.2.1、Spring Web MVC、Spring Security、Spring Data JPA、Flyway、ZXing 3.5 |
| 数据库 | PostgreSQL 17（本地）/ Supabase PostgreSQL（云端，只使用一种关系型数据库） |
| 构建部署 | Maven 3.9、npm、Docker 多阶段构建、Nginx、Docker Compose |
| 开发工具 | VS Code 1.132、Extension Pack for Java、Vue - Official、Git |

### 开发环境实测版本

- Node.js 24 及 npm（`node -v`）
- Temurin JDK 25.0.5（`java -version`）
- Maven 3.9（`mvn -v`）
- PostgreSQL 17（本地服务，端口 5432）

## 4. 系统架构

```mermaid
flowchart LR
    U[浏览器 / 手机扫码] -->|HTTPS| N[Nginx 静态资源与反向代理]
    N -->|/| V[Vue 3 SPA]
    N -->|/api /uploads| B[Spring Boot REST API]
    B --> S[Spring Security 无状态鉴权]
    B --> J[Spring Data JPA + Flyway]
    J --> P[(PostgreSQL / Supabase)]
    B --> F[本地卷 /app/uploads]
    P -.-> R[ScanRecord 扫码记录]
```

- **同源部署**：Nginx 托管 `frontend/dist`，并把 `/api`、`/uploads` 反向代理到后端，浏览器只看到一个域名；二维码与分享链接都指向 `APP_BASE_URL`。
- **无状态鉴权**：登录成功返回随机 Bearer Token，后端只存 SHA-256 摘要；前端通过 Axios 拦截器附带，401 时自动退出并回到登录页。
- **事务与并发**：扫码累加使用数据库悲观锁（`SELECT ... FOR UPDATE`）；写操作使用 `@Transactional` 保证一致性。
- **数据库迁移**：Flyway 在启动时执行 `db/migration/V1__init.sql`，JPA 使用 `ddl-auto: validate` 校验实体与表结构一致。

## 5. 目录结构

```text
F:/桌面/群码分享系统/
├─ backend/                     Spring Boot 后端（Maven 工程）
│  ├─ src/main/java/com/qrshare/
│  │  ├─ config/               安全、属性、静态资源映射
│  │  ├─ controller/           Auth / Group / QrCode / File / Public
│  │  ├─ dto/                 请求与响应模型
│  │  ├─ entity/               User / UserSession / ShareGroup / GroupMember / QrCode / ScanRecord
│  │  ├─ exception/           统一异常处理
│  │  ├─ repository/           Spring Data JPA 仓库
│  │  ├─ security/             Token 服务与认证过滤器
│  │  └─ service/              业务逻辑（认证/群组/二维码/文件/图片生成）
│  ├─ src/main/resources/
│  │  ├─ application.yml       配置（环境变量可覆盖）
│  │  └─ db/migration/         Flyway SQL
│  ├─ pom.xml
│  └─ Dockerfile               多阶段构建（Maven → JRE 25，非 root 运行）
├─ frontend/                    Vue 3 + Vite 前端
│  ├─ src/views/               登录/注册/工作台/群组/成员/二维码库/扫码加入/设置/公开分享
│  ├─ src/stores/              Pinia：auth、group、theme
│  ├─ src/api/                 Axios 封装与 API 定义
│  ├─ src/assets/theme.css     设计变量、明暗主题、响应式
│  ├─ nginx.conf               同源反向代理与 SPA 回退
│  ├─ Dockerfile
│  └─ package.json
├─ launcher/                    本机启动台（127.0.0.1:9700，Edge 应用窗口）
│  ├─ server.mjs               状态探测、日志读取、启动/重启/停止接口
│  ├─ start-ui.mjs             后台拉起启动台服务并打开 Edge 应用窗口
│  ├─ open-launcher.vbs        桌面快捷方式的隐藏启动入口
│  ├─ public/index.html        终末地风双主题界面（服务矩阵/日志/账号/云端入口）
│  ├─ icons/                   黄色切角「群」字 ICO/PNG 图标
│  └─ README.md                使用、接口、排障说明
├─ scripts/
│  ├─ start-local.ps1          底层一键启动脚本（后端/前端/监控台）
│  └─ stop-local.ps1           按 PID 文件安全停止三个应用服务
├─ deploy/
│  ├─ docker-compose.yml       一键起本地全栈（含 PostgreSQL 容器）
│  ├─ docker-compose.supabase.yml  云部署（Supabase + 后端 + 前端）
│  ├─ .env.supabase.example    云部署环境变量模板
│  └─ README.md                部署速查
├─ ops-monitor/                本机运维监控台（Node 原生 HTTP，127.0.0.1:9600）
│  ├─ server.mjs               8 项本地/云端只读探测与聚合接口
│  ├─ public/index.html        双主题实时监控面板
│  └─ README.md                启动、指标、接口与安全说明
├─ docs/                       架构说明、API 说明、课程交付文档
├─ design/                     高保真设计稿与验收截图
└─ README.md
```

## 6. 本地开发与运行

### 6.0 启动台（日常启动推荐）

双击桌面的 **「群码分享 · 启动台」** 快捷方式（黄色切角「群」字图标），打开本地启动台图形界面，点 **一键启动** 即可同时拉起后端、前端与运维监控台；无需记命令，也不会弹出黑框。PostgreSQL 17 是系统服务，常驻运行。

- 就绪后点 **打开主站** 进入 `http://localhost:5173`；**重启全部** / **停止全部** 管理三个应用服务；**打开监控台** 查看本地与云端 8 项状态。
- **关闭启动台** 只关窗口，不会停掉已启动的业务服务；下次双击快捷方式会直接复用已运行的启动台服务。
- 界面延续终末地工业编辑风格：夜间/日间双主题、`LAUNCH` 斜线填充幽灵字、四张服务矩阵卡、四个日志页签、本地账号复制与云端入口。
- 启动台源码位于 `launcher/`，底层脚本为 `scripts/start-local.ps1` / `scripts/stop-local.ps1`，详细说明见 [launcher/README.md](launcher/README.md)。若快捷方式不可用，也可手动执行 `node F:/桌面/群码分享系统/launcher/start-ui.mjs`。
- 启动台与主站共用设计系统：启动台服务端只读提供 `/shared/tokens.css` 与 `/shared/fonts/*`，真源即 `frontend/src/assets/tokens.css`；改主题色、字体或间距只需改这一份文件。布局为流式 `clamp()`，在 1480×980 / 1920×1080 / 2560×1350 下整页适配当前窗口，最大化不会缩成一小块。

### 6.1 准备数据库

1. 安装并启动 PostgreSQL 17，确保端口 `5432` 可用。
2. 创建数据库（默认库名 `qrshare`）：

```sql
CREATE DATABASE qrshare ENCODING 'UTF8';
```

3. 默认开发连接为 `postgres / qrshare_dev`；若不同，通过环境变量覆盖（见 6.4）。

### 6.2 启动后端

```bash
cd F:/桌面/群码分享系统/backend
# Windows Git Bash 需先设置 JAVA_HOME，例如：
# export JAVA_HOME='C:/Program Files/Eclipse Adoptium/jdk-25.0.5.10002-hotspot'
mvn -B -DskipTests package
java -jar target/qrshare-backend-0.0.1-SNAPSHOT.jar
```

启动后：

- API 基地址：`http://localhost:8080`
- 健康检查：`GET http://localhost:8080/actuator/health` 返回 `{"status":"UP"}`
- 首次启动会自动执行 Flyway 迁移并建表。

### 6.3 启动前端

```bash
cd F:/桌面/群码分享系统/frontend
npm install
npm run dev
```

打开 `http://localhost:5173`，Vite 已把 `/api`、`/uploads` 代理到 `http://localhost:8080`。生产构建使用 `npm run build`，产物在 `dist/`。

### 6.4 后端环境变量

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `PORT` | `8080` | HTTP 端口；云平台通常自动注入 |
| `DB_URL` | `jdbc:postgresql://localhost:5432/qrshare` | JDBC 连接串；Supabase 需 `sslmode=require` |
| `DB_USERNAME` | `postgres` | 数据库用户 |
| `DB_PASSWORD` | `qrshare_dev` | 数据库密码（生产必须覆盖） |
| `APP_BASE_URL` | `http://localhost:5173` | 生成分享链接与二维码内容的前端公网地址 |
| `CORS_ORIGINS` | `http://localhost:5173` | 允许的跨域来源，多个用逗号分隔 |
| `UPLOAD_DIR` | `./uploads` | 本地模式图片存储目录；容器内为 `/app/uploads` |
| `TOKEN_TTL_HOURS` | `168` | 登录会话有效期（小时） |
| `STORAGE_PROVIDER` | `local` | 图片存储模式：`local` 使用本地目录；`supabase` 使用 Supabase Storage 公开桶 |
| `SUPABASE_URL` | 空 | Supabase 项目 URL，如 `https://<project-ref>.supabase.co`（云端对象存储时必填） |
| `SUPABASE_SERVICE_ROLE_KEY` | 空 | Supabase 服务端密钥，**只放在云平台环境变量，不提交仓库** |
| `SUPABASE_STORAGE_BUCKET` | `qr-images` | Supabase Storage 公开桶名（需在控制台创建为 public，限制图片 MIME 与 5MB） |

### 6.5 前端环境变量

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `VITE_API_BASE` | `/api` | API 根路径；同源部署或 Vercel 反向代理时保持 `/api`。前后端分域直连时设为后端完整地址加 `/api`，如 `https://<你的后端域名>/api` |

> 说明：`VITE_API_BASE` 在构建时注入。修改后需要重新 `npm run build` 或重建前端镜像。

## 7. API 概览

所有业务接口返回 JSON；需要登录的接口携带 `Authorization: Bearer <token>`。

| 模块 | 方法与路径 | 说明 |
| --- | --- | --- |
| 认证 | `POST /api/auth/register` | 注册并返回 token |
|  | `POST /api/auth/login` | 登录 |
|  | `POST /api/auth/logout` | 注销当前会话 |
|  | `GET /api/auth/me` / `PUT /api/auth/me` | 当前用户 / 修改资料 |
| 群组 | `GET /api/groups` / `POST /api/groups` | 我的群组 / 创建群组 |
|  | `GET /api/groups/{id}` / `PUT /api/groups/{id}` | 群组详情 / 修改（群主） |
|  | `DELETE /api/groups/{id}/members/{userId}` | 移除成员（群主） |
|  | `DELETE /api/groups/{id}` | 删除群组（仅群主；级联清理成员、二维码、扫码记录与已上传图片对象） |
|  | `POST /api/groups/join` | 通过邀请码或分享 token 加入 |
| 二维码 | `GET /api/qrcodes` | 列表（groupId/type/keyword/sort/page/size） |
|  | `POST /api/qrcodes` / `PUT /api/qrcodes/{id}` / `DELETE /api/qrcodes/{id}` | 新建 / 编辑 / 删除 |
|  | `GET /api/stats` | 统计概览 |
| 文件 | `POST /api/files/images` | 上传图片（multipart，字段名 file） |
| 公开 | `GET /api/public/share/{token}` | 分享内容（无需登录） |
|  | `POST /api/public/share/{token}/scan` | 记录扫码 |
|  | `GET /api/public/qr/{token}/image?size=720` | 二维码 PNG |
| 管理后台 | `GET /api/admin/overview` | 全局概览（仅 ADMIN；普通用户 403，未登录 401） |
|  | `GET/POST /api/admin/users`、`PUT/DELETE /api/admin/users/{id}` | 用户列表/新建/编辑/删除（禁止删除自己或最后一个管理员） |
|  | `GET/POST /api/admin/groups`、`GET/PUT/DELETE /api/admin/groups/{id}` | 群组列表/详情/新建/编辑/删除（跨群组） |
|  | `GET/POST /api/admin/qrcodes`、`GET/PUT/DELETE /api/admin/qrcodes/{id}` | 二维码跨群组列表/详情/新建/编辑/删除（INVITE 受保护） |
|  | `GET /api/admin/scans`、`GET /api/admin/sessions`、`DELETE /api/admin/sessions/{id}` | 扫码记录、登录会话、强制下线 |
| 运维 | `GET /actuator/health` | 健康检查 |

完整参数与错误码见 [docs/API.md](docs/API.md)。

## 8. 测试与验收

本地验收脚本位于工作区 `_course_web_1231/`（不随部署包发布）：

| 脚本 | 结果 | 覆盖 |
| --- | --- | --- |
| `smoke_api.py` | 51 / 51 通过 | 注册登录、权限、群组、邀请码、四类二维码、扫码计数、二维码图片、统计、文件上传等 |
| `ui_smoke.mjs` | 17 / 17 通过，控制台 0 error | 真实浏览器登录、主题切换、新建/编辑/删除二维码弹窗流程 |
| `cdp_shots.mjs` / `cdp_shots_light.mjs` | 桌面 16 张截图，0 error | 夜间与日间两套主题逐页验收 |
| `mobile_shots.mjs` | 手机视口 8 张截图 | 390×844 响应式 |
| `e2e_public.py` | 15 / 15 通过 | 公网入口 Vercel `/api` → Railway 后端 → Supabase PostgreSQL + Storage 的登录、群组、二维码、扫码计数、PNG、图片上传与清理全链路 |
| `public_ui_check.mjs` | 7 / 7 通过，控制台 0 error | 公网真实浏览器登录、工作台、二维码库 12 张卡片、夜间/日间主题切换、公开邀请分享页 |
| `crud_audit.py` | 113 / 113 通过，0 失败 | 隔离审计库全量 CRUD、权限、输入校验、级联删除、公开分享与本地文件清理回归；结束后测试用户与文件残留为 0 |
| `group_delete_ui_check.mjs` | 8 / 8 通过，0 error | 本地与公网真实浏览器：群主卡片删除按钮、二次确认弹窗（取消/确认）、卡片消失、接口 404、运行无异常 |
| `public_group_delete_e2e.mjs` | 19 / 19 通过 | 公网全链路删除：TEXT/LINK/IMAGE/邀请二维码与扫码记录、公开分享失效、Supabase PostgreSQL 级联计数归零、Storage 中对应图片对象删除、群主账号保留 |
| `monitor_ui_check2.mjs` | 14 / 14 通过，控制台 0 error | 运维监控台真实浏览器：8 项服务、顶部左侧本地/右侧云端 8 个快捷入口（含 Vercel/Railway/Supabase）、卡片内无重复跳转、四张账号密码卡、service_role 未下发、复制按钮、sparkline、明暗主题、移动端无横向溢出 |
| `admin_crud_audit.py local` / `cloud` | 本地 50 / 50、云端 50 / 50 | 管理员鉴权 401/403、总览与五类列表一致、用户/群组/二维码/会话 CRUD、改密与降权撤销会话、禁止删自己、跨账号删除级联、图片上传清理、INVITE 保护、清理后数据集合与计数恢复 |
| `admin_ui_check.mjs`（本地 / 公网） | 本地 11 / 11、公网 11 / 11，控制台 0 error | 真实浏览器管理员登录直达 /admin、6 统计卡、五类列表、新建对话框、日/夜间主题、普通用户被路由守卫拦下、无运行时异常 |
| `launcher_ui_check.mjs` | 20 / 20 通过，控制台 0 error | 启动台真实浏览器：初始仅数据库常驻、双主题、一键启动 4/4 在线、四日志页签、账号复制、重启、停止、再次启动、移动端无横向溢出 |

## 9. Docker 一键运行（本地）

> 需要 Docker Desktop 或 Docker Engine（含 Compose v2）。本机开发环境当前未安装 Docker，因此容器配置未在本机实跑，已按官方镜像标签校验与配置静态检查。

```bash
cd F:/桌面/群码分享系统/deploy
docker compose up -d --build
# 浏览器打开 http://localhost:8088
docker compose logs -f backend
docker compose down          # 停止；数据卷保留
docker compose down -v       # 连同数据库与上传卷一起删除
```

该方案包含三个容器：`db`（PostgreSQL 17）、`backend`（Spring Boot）、`frontend`（Nginx + Vue 静态资源）。`backend` 首次启动由 Flyway 自动建表，上传图片保存在命名卷 `qrshare_uploads`。

## 10. 云端部署

云端数据库使用 Supabase 的 PostgreSQL；登录注册仍由 Spring Boot 自行实现，不依赖 Supabase Auth。前后端既可以部署在有公网 IP 的云主机上，也可以拆分为「Vercel 前端 + Railway 后端 + Supabase 数据库/对象存储」。本项目已按后者完成公网部署与端到端验收：

- 前端：<https://qrshare-ori-mu.vercel.app>
- 后端：<https://qrshare-production.up.railway.app>（健康检查 `/actuator/health`）
- 云数据库与对象存储：Supabase 项目 `qrshare`（PostgreSQL 17 + Storage 公开桶 `qr-images`）

> 说明：Railway 当前为免费 Trial（初始 $5 额度 / 30 天），适合课程演示与验收；长期运行可在平台续期或迁移到下方「方案 A」的云主机 + Docker Compose。Render 免费 Web Service 现在要求绑定银行卡（Stripe 验证），本项目未采用。

### 10.1 Supabase 准备

1. 在 Supabase 新建项目，等待数据库就绪。
2. 打开 **Project Settings → Database → Connection string → Session pooler**（JDBC 需要会话级连接池，推荐 IPv4 环境使用 Session pooler）。
3. 记录：
   - Host：`aws-0-<region>.pooler.supabase.com`
   - Port：`5432`（Session pooler；Transaction pooler 为 6543，不适合长事务/预备语句）
   - Database：`postgres`（Supabase 默认库）
   - Username：`postgres.<project-ref>`
   - Password：创建项目时设置的数据库密码
4. 拼出 JDBC URL：`jdbc:postgresql://aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require`。
5. 应用首次启动时 Flyway 会在 `postgres` 库中创建业务表（`app_users`、`share_groups`、`qr_codes` 等），无需手工建表。

### 10.2 方案 A：云主机 + Docker Compose（推荐）

适用于阿里云/腾讯云轻量应用服务器、AWS EC2、Azure VM 等任意有公网 IP 的 Linux 主机（建议 2C2G 起步，安装 Docker 与 Compose v2）。

```bash
# 将项目上传/克隆到服务器，例如 /opt/qrshare
cd /opt/qrshare/deploy
cp .env.supabase.example .env.supabase
# 编辑 .env.supabase：填写 SUPABASE_DB_URL、SUPABASE_DB_USERNAME、SUPABASE_DB_PASSWORD
# 将 APP_BASE_URL 与 CORS_ORIGINS 改为 https://你的域名
docker compose --env-file .env.supabase -f docker-compose.supabase.yml up -d --build
docker compose --env-file .env.supabase -f docker-compose.supabase.yml logs -f backend
```

- 前端映射到宿主机 `WEB_PORT`（默认 8088）。生产环境建议在前面加一层 HTTPS 反向代理（Caddy 自动签发证书，或云厂商负载均衡/已有 Nginx）转发到 `127.0.0.1:8088`。
- 必须把 `APP_BASE_URL` 设置为手机能访问到的 HTTPS 域名，否则二维码中写入的是内网/localhost 地址。
- 上传图片保存在 Docker 命名卷 `qrshare_uploads` 中，容器重建不丢。
- 登录云主机后可用 `curl https://你的域名/actuator/health`（若 Nginx 透传）检查后端。

### 10.3 方案 B：Vercel 前端 + Railway 后端 + Supabase（本项目实际采用）

**后端（Railway Service，Docker）**

- 工作流：GitHub 仓库 `ORI-MU/qrshare` → Railway 项目 `adventurous-encouragement` → 服务 `qrshare`。用 GitHub 登录 Railway 后新建项目并选择仓库，自动创建服务并触发首次构建。
- Settings → Source → Root Directory：`backend`。Railway 从该目录的 `Dockerfile` 多阶段构建 Spring Boot fat jar；若不指定 root，monorepo 根部没有 Dockerfile，会报 Railpack failed to prepare the build。
- Settings → Networking → Public networking → Generate Domain，Target port 填 `8080`（应用监听 `${PORT:8080}`）。
- Variables（可切换到 Raw Editor 一次粘贴）：

| 变量 | 值 / 说明 |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://aws-0-ap-northeast-2.pooler.supabase.com:5432/postgres?sslmode=require`（项目实际 region 为 `ap-northeast-2`） |
| `DB_USERNAME` | `postgres.<project-ref>` |
| `DB_PASSWORD` | Supabase 数据库密码（不写入仓库） |
| `APP_BASE_URL` | `https://qrshare-ori-mu.vercel.app`（前端公网地址，用于生成分享链接与二维码内容） |
| `CORS_ORIGINS` | `https://qrshare-ori-mu.vercel.app` |
| `STORAGE_PROVIDER` | `supabase`（图片转存 Supabase Storage；不设则默认 `local`） |
| `SUPABASE_URL` | `https://<project-ref>.supabase.co` |
| `SUPABASE_STORAGE_BUCKET` | `qr-images` |
| `SUPABASE_SERVICE_ROLE_KEY` | Supabase 服务端密钥，只放 Railway Variables，**不提交仓库** |

- 真实环境变量保存在本地被忽略的 `deploy/.env.supabase` 与 Railway Variables 中；仓库只保留 `deploy/.env.supabase.example` 模板。
- 上传图片经后端上传到 Supabase Storage 公开桶，容器重启、重新部署不丢图；本地模式仍写 `backend/uploads`。
- Railway 新账号可试用免费 Trial（初始 $5 额度 / 30 天，无卡）；到期后可在平台续期，或按 10.2 迁移到自有云主机。

**前端（Vercel，Vite）**

- 导入同一 GitHub 仓库；Root Directory：`frontend`；Framework Preset：Vite；Build Command：`npm run build`；Output Directory：`dist`；保持 `VITE_API_BASE=/api`（同源代理，不需要把后端域名写进构建产物）。
- `frontend/vercel.json` 统一处理反向代理与 SPA 回退：
  - `/api/:path*` → `https://qrshare-production.up.railway.app/api/:path*`（后端域名变化时修改此条）
  - `/uploads/:path*` → `https://qrshare-production.up.railway.app/uploads/:path*`
  - `/(.*)` → `/index.html`：保证直接访问 `/login`、`/qrcodes`、`/s/<token>` 等前端路由不 404。
- Vercel 新项目默认开启 Deployment Protection（Vercel Authentication），需在 Settings → Deployment Protection 关闭 Require Log In，公网才能免登录访问前端。
- 修改 `vercel.json` 后提交并 push 到 `main`，Vercel 自动重新部署；云库与 Storage 数据不受影响。

**本地 / 云端双模式兼容**

- 本地不加载云端环境变量：`DB_URL` 回落本机 PostgreSQL，`STORAGE_PROVIDER` 默认 `local`，图片存 `backend/uploads`，分享链接为 `http://localhost:5173/s/...`。
- 云端由 Vercel 托管 Vue 静态资源并通过同源 rewrite 代理 `/api`；Railway 运行同一 Spring Boot 代码并连 Supabase PostgreSQL + Storage；`FileStorageService` 按 `STORAGE_PROVIDER` 切换本地目录或 Supabase 对象存储，业务代码一致。
- 切换部署环境只需改环境变量和 `vercel.json` 目标后端地址，无需改业务源码。

### 10.4 部署后自检

1. 打开前端域名，注册账号并登录。
2. 创建群组，确认自动生成「新成员邀请」二维码。
3. 新建链接/文本/图片二维码，打开公开分享页，确认扫码次数增加。
4. 用手机扫描二维码，确认打开的分享 URL 是公网域名而不是 localhost。
5. 检查 `GET https://<后端或网关>/actuator/health` 返回 UP。

## 11. 安全设计与注意事项

- 密码使用 BCrypt 加密存储；会话令牌仅存 SHA-256 摘要，退出登录即吊销。
- 后端无状态鉴权 + 群组成员关系校验；非群成员无法读写群内二维码；仅创建者/群主可编辑或停用，仅创建者/群主可删除（邀请二维码受保护不可删）。
- 文件上传校验 MIME 与文件魔数（PNG/JPEG/GIF/WebP），随机文件名，大小上限 5MB；静态资源映射到上传目录。
- 生产部署必须修改数据库密码、使用 HTTPS、把真实环境变量放在 `.env.supabase` 等未入库文件中；`.gitignore` 已排除 `.env*`（模板除外）。
- 当前版本包含面向 `ADMIN` 角色的业务管理后台（`/admin` 与 `/api/admin/**`）；仍不包含找回密码/邮箱验证、扫码访客来源分析等功能。默认管理员为课程演示用初始账号 `ORI / 114514`，可通过 `ADMIN_USERNAME` / `ADMIN_PASSWORD` 覆盖；公网长期使用前请务必改成强密码。本地模式图片存储为单机卷，云端模式为 Supabase Storage 对象存储，可支持多实例与重新部署。仓库内的 `ops-monitor` 是独立的本机只读运维监控台，不是业务管理后台。
- 二维码分享页无需登录即可查看，这是产品设计的一部分；敏感内容请使用「停用」或「过期」控制。

## 12. 设计文档与课程资料

- 视觉风格说明：[docs/DESIGN.md](docs/DESIGN.md)
- 架构说明：[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- API 说明：[docs/API.md](docs/API.md)
- 部署速查：[deploy/README.md](deploy/README.md)
- 课程设计报告与作业文档：`docs/course/`（按学习通 02–09 要求整理）

## 13. 管理后台与演示样例

**管理员入口与初始账号**

- 管理员账号：`ORI` / `114514`。服务启动时 `AdminInitializer` 会自动创建或修复该账号：用户名固定为 `ori`（大小写不敏感登录）、`role=ADMIN`、显示名 `ORI`，并将密码同步为配置值；可用环境变量 `ADMIN_USERNAME` / `ADMIN_PASSWORD` / `ADMIN_DISPLAY_NAME` 覆盖（生产部署请设置更强密码）。
- 登录后管理员会自动跳转 `/admin`，左侧导航出现「管理后台」；后台只对 `ADMIN` 开放：未登录调用 `/api/admin/**` 返回 401，普通用户返回 403，前端路由守卫也会将普通用户拦截回工作台。
- 云端原先已注册的 `ori`（USER）已由初始化器升级为 ADMIN 并同步密码，原邮箱保留为 `ori20041014@qq.com`；本地初始化器在本地库新建了管理员账号。

**后台能力（全部经过接口与真实浏览器验证）**

- **总览**：用户数、管理员数、群组数、二维码数（启用/停用）、累计扫码、有效/全部会话、存储用量、存储提供方（local/supabase）。
- **用户管理**：查看全部用户；按用户名、昵称、邮箱、角色筛选；新建用户（可指定角色/密码/邮箱）；编辑昵称/邮箱/角色/重置密码；删除用户。禁止删除自己、取消自己的管理员或降级最后一个管理员；改角色或密码会撤销该用户的既有会话。
- **群组管理**：跨群组查看群组、邀请码、群主、成员数、二维码数、扫码总数；查看群组成员详情；新建群组（自动生成邀请二维码）；编辑名称/描述/更换群主；删除群组（级联成员关系、二维码、扫码记录，并清理本地或云端图片对象）。
- **二维码管理**：跨群组查看与筛选所有类型二维码；新建 LINK/TEXT/IMAGE；编辑标题/描述/内容/状态/有效期；删除非邀请二维码并清理对应图片；INVITE 邀请二维码受保护：管理员可改标题/描述，但不能修改内容/停用/删除，也不能手工新建 INVITE。
- **扫码记录**：跨群组查看扫码时间、二维码、所属群组、类型、IP 与 User-Agent。
- **登录会话**：查看全部会话（有效/过期、用户、创建/过期时间）；强制下线指定会话。
- **删除用户时的级联清理**：先删除该用户拥有的群组、其创建的所有二维码与相关图片，最后删除用户记录与会话；本地与云端均已实测。

**本地与云端演示样例（2026-12-25 已写入，保留供验收）**

| 环境 | 管理员 | 演示群主 | 数据变化 | 新增样例群组（邀请码 / 二维码数） |
| --- | --- | --- | --- | --- |
| 本地 `http://localhost:5173` | `ORI / 114514` | `owner_110941 / Passw0rd!` | 5 群组/60 码/25 扫码 → 7 群组/72 码/27 扫码（16 用户） | `样例-校园活动组`（`MM8GZKWP`, 6 个）；`样例-技术分享组`（`5AK4SV2F`, 6 个） |
| 云端 `https://qrshare-ori-mu.vercel.app` | `ORI / 114514` | `owner_115267 / Passw0rd!` | 2 群组/13 码/9 扫码 → 4 群组/25 码/11 扫码（4 用户） | `样例-校园活动组`（`TJX2HMTR`, 6 个）；`样例-技术分享组`（`AJTUTPX5`, 6 个） |

每个样例群组均包含 6 个二维码：1 个自动生成的「新成员邀请」、2 个 LINK、2 个 TEXT（技术分享组其中 1 条为「已停用演示」状态）、1 张上传的样例 PNG 海报（校园活动组为「样例-校园活动海报」，技术分享组为「样例-分享会海报」）；校园活动组额外含「样例-课程设计主页」「样例-项目源码仓库」「样例-集合通知」「样例-加入指南」，技术分享组含 Spring Boot 文档、Vue 3 文档、本周分享主题、往期回顾等。两个样例群组归各自环境的演示群主所有，管理员均可跨账号查看与维护。样例海报文件在工作区 `_course_web_1231/sample_assets/`，云端已上传到 Supabase Storage `qr-images` 桶；本地写在 `backend/uploads/`。要清理样例，可在管理后台按群组删除（邀请二维码、成员关系、二维码、扫码记录与图片对象会一并清理）。

## 14. 本地运维监控台（ops-monitor）

为了同时观察本机开发栈和公网云端链路，仓库自带一个独立的、无第三方依赖的 Node 监控台，只需本机 Node 18+：

```bash
cd F:/桌面/群码分享系统
node ops-monitor/server.mjs
# 打开 http://127.0.0.1:9600
```

- **只监听本机** `127.0.0.1:9600`，不建议暴露到公网；无外部 CDN 依赖，支持夜间/日间主题与移动端。
- **本地 3 项**：本地前端 `localhost:5173`、本地后端 `localhost:8080/actuator/health`、本地 PostgreSQL `qrshare` 库（需 `psql`）。本地后端以 local 模式运行时才与云端数据隔离。
- **云端 5 项**：Vercel 前端、Railway 后端 `/actuator/health`、Vercel `/api` 到 Railway 的公网代理链路、Supabase PostgreSQL（Session Pooler）、Supabase Storage 桶 `qr-images`。
- **页面内容**：总状态、每项服务正常/离线、HTTP 状态与延迟、最近 48 次延迟 sparkline 与可用率、本地/云端资源聚合计数（群组、二维码、成员关系、账号、扫码记录、上传/对象数与大小）；每 3 秒自动刷新，可手动“立即刷新”。
- **快捷入口**：页面顶部左侧是本地入口（本地网页、VS Code 项目、pgAdmin 4），右侧集中放云端与 Supabase 等控制台入口（云端网页、Vercel 控制台、Railway 部署、Supabase 数据表、Supabase 存储桶），共 8 个；服务卡片与凭据卡片内不再重复放跳转链接。
- **账号与密码（2026-12-26 新增）**：页面下方展示本地/云端网页登录账号（管理员 `ORI / 114514`，本地演示群主 `owner_110941 / Passw0rd!`，云端演示群主 `owner_115267 / Passw0rd!`）以及本地 PostgreSQL、云端 Supabase 数据库连接账号与密码，每行可一键复制；仅供 `127.0.0.1` 本机监控台使用。
- **接口**：`GET /health`、`GET /api/status`、`POST /api/refresh`、`POST /api/open`（本机唤起 VS Code/pgAdmin，仅允许同源 JSON 与固定白名单目标）。
- **安全**：云库/Storage 探测配置从 `deploy/.env.supabase` 读取（该文件未入库）；Supabase service_role 密钥仍只在服务端使用、不下发浏览器，`/api/status` 返回状态、延迟、聚合计数以及按用户要求显示的登录账号与数据库连接凭据；所有探测只读，不写业务数据。详细说明见 [ops-monitor/README.md](ops-monitor/README.md)。
- 实测（2026-12-27 更新）：真实浏览器自测 `monitor_ui_check2.mjs` 14/14、0 error（含服务卡片跳转数为 0 的断言）；`POST /api/open` 分别成功唤起 VS Code 项目窗口与 pgAdmin 4 窗口，跨站 Origin 返回 403、GET 返回 405；截图在 `_course_web_1231/shots/monitor2-dark.png`、`monitor2-light.png`、`monitor2-mobile-light.png`。

## 15. 许可与致谢

本项目为《Web应用技术》课程设计独立完成，学生：穆泓润（网络1231，学号 2023122304）。

感谢开源社区：Spring Boot、Vue.js、Vite、Element Plus、Pinia、Flyway、ZXing、PostgreSQL、Nginx。