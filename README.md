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
- **群组**：创建、切换当前群组、编辑群组信息、查看成员、邀请码复制、移除成员（群主）。
- **入群**：通过邀请码、`/join?code=...` 邀请链接或扫描邀请二维码加入；已是成员时直接进入。
- **二维码库**：列表、分页、按类型筛选、关键词搜索、按更新时间/扫码次数/创建时间排序、新建、编辑、停用/启用、设置过期时间、删除（邀请码不可删除/停用）。
- **二维码生成**：ZXing 生成高容错率 PNG；编码内容为系统分享页地址 `/s/{token}`，下载图片后可印刷或转发。
- **图片上传**：PNG/JPEG/GIF/WebP，校验 MIME 与文件魔数，单文件上限 5MB，UUID 重命名。
- **公开分享页**：无需登录即可打开；记录扫码次数与时间；已停用/过期返回 410 并给出明确提示。
- **统计**：活跃群组数、二维码总数、今日扫码、累计扫码、各类二维码数量、存储用量。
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
├─ deploy/
│  ├─ docker-compose.yml       一键起本地全栈（含 PostgreSQL 容器）
│  ├─ docker-compose.supabase.yml  云部署（Supabase + 后端 + 前端）
│  ├─ .env.supabase.example    云部署环境变量模板
│  └─ README.md                部署速查
├─ docs/                       架构说明、API 说明、课程交付文档
├─ design/                     高保真设计稿与验收截图
└─ README.md
```

## 6. 本地开发与运行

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
| `UPLOAD_DIR` | `./uploads` | 图片存储目录；容器内为 `/app/uploads` |
| `TOKEN_TTL_HOURS` | `168` | 登录会话有效期（小时） |

### 6.5 前端环境变量

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `VITE_API_BASE` | `/api` | API 根路径；同源部署保持 `/api`。前后端分域部署时设为后端完整地址加 `/api`，如 `https://qrshare-api.onrender.com/api` |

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
|  | `POST /api/groups/join` | 通过邀请码或分享 token 加入 |
| 二维码 | `GET /api/qrcodes` | 列表（groupId/type/keyword/sort/page/size） |
|  | `POST /api/qrcodes` / `PUT /api/qrcodes/{id}` / `DELETE /api/qrcodes/{id}` | 新建 / 编辑 / 删除 |
|  | `GET /api/stats` | 统计概览 |
| 文件 | `POST /api/files/images` | 上传图片（multipart，字段名 file） |
| 公开 | `GET /api/public/share/{token}` | 分享内容（无需登录） |
|  | `POST /api/public/share/{token}/scan` | 记录扫码 |
|  | `GET /api/public/qr/{token}/image?size=720` | 二维码 PNG |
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

云端数据库使用 Supabase 的 PostgreSQL；登录注册仍由 Spring Boot 自行实现，不依赖 Supabase Auth。前后端既可以部署在有公网 IP 的云主机上（推荐，图片可持久化），也可以拆分为「Vercel 前端 + Render 后端 + Supabase 数据库」。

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

### 10.3 方案 B：Vercel 前端 + Render 后端 + Supabase

适合不想管理服务器的场景。注意：Render 默认文件系统是临时的，重新部署后 `/app/uploads` 中的上传图片会丢失；如需长期保存请挂载 Persistent Disk（付费）或后续改为 Supabase Storage。

**后端（Render Web Service，Docker）**

- Root Directory：`backend`；Builder：Dockerfile；Health Check Path：`/actuator/health`
- 环境变量：

| 变量 | 值 |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require` |
| `DB_USERNAME` | `postgres.<project-ref>` |
| `DB_PASSWORD` | Supabase 数据库密码 |
| `APP_BASE_URL` | 前端公网地址，例如 `https://qrshare.vercel.app` |
| `CORS_ORIGINS` | 前端公网地址，例如 `https://qrshare.vercel.app` |
| `UPLOAD_DIR` | `/app/uploads`（若挂载持久磁盘，路径与之对应） |

- Render 会自动注入 `PORT`，后端已通过 `${PORT:8080}` 适配。
- 免费实例会休眠，首次访问需要等待冷启动；演示时建议先唤醒。

**前端（Vercel，Vite）**

- Root Directory：`frontend`；Framework Preset：Vite；Build Command：`npm run build`；Output Directory：`dist`
- 环境变量：`VITE_API_BASE = https://<你的-render-服务>.onrender.com/api`
- 构建时会内联 API 根地址；`/api/public/qr/...` 与相对 `/uploads/...` 图片地址都会指向后端域名。
- Vercel 的 SPA 路由回退需要配置重写：所有未知路径重写到 `/index.html`（Vercel 对 Vite 预设通常会自动处理；若直接访问 `/s/xxx` 404，请在项目设置中确认 rewrites）。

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
- 当前版本不包含找回密码/邮箱验证、管理员后台、扫码访客来源分析等扩展功能；图片存储为单机卷，扩缩容多实例时需改用对象存储。
- 二维码分享页无需登录即可查看，这是产品设计的一部分；敏感内容请使用「停用」或「过期」控制。

## 12. 设计文档与课程资料

- 视觉风格说明：[docs/DESIGN.md](docs/DESIGN.md)
- 架构说明：[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- API 说明：[docs/API.md](docs/API.md)
- 部署速查：[deploy/README.md](deploy/README.md)
- 课程设计报告与作业文档：`docs/course/`（按学习通 02–09 要求整理）

## 13. 许可与致谢

本项目为《Web应用技术》课程设计独立完成，学生：穆泓润（网络1231，学号 2023122304）。

感谢开源社区：Spring Boot、Vue.js、Vite、Element Plus、Pinia、Flyway、ZXing、PostgreSQL、Nginx。
