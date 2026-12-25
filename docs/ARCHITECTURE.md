# 系统架构说明

## 1. 架构风格

系统采用前后端分离 + 同源反向代理的 `B/S` 架构：

- **表现层**：Vue 3 单页应用（SPA），Pinia 管理登录态/当前群组/主题，Axios 调用 REST API。
- **应用层**：Spring Boot 4.2.1 REST 服务，Controller → Service → Repository 三层；Spring Security 无状态过滤器校验 Bearer Token。
- **数据层**：PostgreSQL 17（本地）/ Supabase PostgreSQL（云端），Flyway 管理表结构版本。
- **文件层**：双模式对象存储——`STORAGE_PROVIDER=local` 时保存到可配置目录（默认 `./uploads`，容器为 `/app/uploads`）并通过 `/uploads/**` 读取；`STORAGE_PROVIDER=supabase` 时由后端调用 Supabase Storage REST 上传到公开桶 `qr-images`，浏览器通过公开对象 URL 读取。

```mermaid
flowchart TB
    subgraph Client["浏览器（桌面 / 手机）"]
        UI[Vue 3 + Element Plus + Pinia]
    end
    subgraph Edge["Nginx 同源入口 :80/:443"]
        ST[静态资源 dist/]
        PR["/api、/uploads 反向代理"]
    end
    subgraph Backend["Spring Boot :8080"]
        SEC[Security Filter + TokenAuthFilter]
        CTL[Controller 层]
        SVC[Service 层]
        REP[Repository / JPA]
        FLY[Flyway 迁移]
        FS[FileStorageService]
        ZX[QrImageService ZXing]
    end
    UI --> ST
    UI --> PR --> SEC --> CTL --> SVC --> REP --> DB[(PostgreSQL 17 / Supabase)]
    SVC --> FS --> VOL[(uploads 卷)]
    SVC --> ZX
    FLY --> DB
```

## 2. 主要模块与职责

| 层 | 模块 | 职责 |
| --- | --- | --- |
| Controller | `AuthController` | 注册、登录、注销、当前用户与资料更新 |
|  | `GroupController` | 群组列表/创建/详情/更新、成员移除、群组删除、加入 |
|  | `QrCodeController` | 二维码列表/详情/新建/编辑/删除、统计 |
|  | `FileController` | 图片上传 |
|  | `PublicController` | 公开分享内容、扫码计数、二维码 PNG |
|  | `AdminController` | `/api/admin/**` 全局管理接口：概览、用户/群组/二维码 CRUD、扫码记录、登录会话与强制下线；仅 `ADMIN` 角色可访问 |
| Service | `AuthService` | 账号唯一性校验、BCrypt 校验、资料更新 |
|  | `GroupService` | 创建群组同时写 OWNER 成员并自动生成 INVITE 二维码；处理邀请码/链接入群；群主删除群组时收集图片 URL、原生 SQL 删除群组（外键级联清理）并调用 FileStorageService 清理图片对象 |
|  | `QrCodeService` | 类型校验、排序分页过滤、权限判断、扫码并发计数、统计聚合 |
|  | `FileStorageService` | MIME + 魔数校验、UUID 命名、用量统计与旧图清理 |
|  | `QrImageService` | ZXing 生成高容错二维码 PNG |
|  | `TokenService` | 随机令牌生成、SHA-256 摘要入库、解析与吊销 |
|  | `AdminService` | 管理员全局查询与维护：用户、群组、二维码、扫码记录、会话；删除前级联清理群组/二维码/图片并保护自己与最后一名管理员 |
| 初始化 | `AdminInitializer` | 启动时确保管理员账号 `ori`（显示名 ORI、role=ADMIN、初始密码由 `ADMIN_PASSWORD` 配置，默认演示值 114514）存在并同步密码 |
| 数据 | `User ` `UserSession` `ShareGroup` `GroupMember` `QrCode` `ScanRecord` | JPA 实体，映射 6 张业务表 |
| 配置 | `SecurityConfig` `WebConfig` `AppProperties` | 路由放行、CORS、静态资源映射、外部化配置 |

## 3. 关键流程

### 3.1 注册 / 登录

```mermaid
sequenceDiagram
    participant U as 用户
    participant F as Vue 前端
    participant A as AuthController/Service
    participant DB as PostgreSQL
    U->>F: 输入账号密码
    F->>A: POST /api/auth/register 或 /login
    A->>DB: 校验用户名唯一 / 读取 BCrypt 密码哈希
    A->>A: 生成随机 Token，SHA-256 后存 user_sessions
    A-->>F: {token, user}
    F->>F: Pinia + localStorage 保存，Axios 自动附带 Authorization
```

### 3.2 创建群组与自动邀请二维码

`GroupService.create` 在一个事务内完成：写入 `share_groups`（生成 8 位去混淆邀请码）→ 写入 `group_members`（OWNER）→ 调用 `createInviteQr` 写入 `qr_codes`（type=INVITE，content=邀请码）。邀请码二维码受保护：不能编辑内容、停用或删除；群解散时随外键级联清理。

群组删除 `DELETE /api/groups/{id}` 由 `GroupService.delete` 处理：先校验当前用户为群主，收集群内 IMAGE 二维码的图片 URL 并去重；随后用原生 SQL 删除 `share_groups` 行，由数据库外键 `ON DELETE CASCADE` 清理 `group_members`、`qr_codes` 与 `scan_records`；最后按存储模式删除对应图片文件（local 删除 uploads 文件，supabase 删除公开桶对象）。若图片清理失败只记录告警，不回滚已经完成的数据库删除。

### 3.3 扫码与计数

1. 前端路由 `/s/:token` 调用 `GET /api/public/share/{token}`，服务端读取二维码并校验状态与过期时间（失效返回 410）。
2. 前端随后调用 `POST /api/public/share/{token}/scan`；服务端用 `@Lock(PESSIMISTIC_WRITE)` 按 share_token 行锁读取，`scanCount + 1` 并插入 `scan_records`（IP 取 X-Forwarded-For 首段，UA 截断到 255 字符）。
3. 二维码图片接口 `GET /api/public/qr/{token}/image?size=720` 同样校验可用性后实时生成 PNG，并设置 10 分钟缓存。

### 3.3.1 管理员后台流程

管理后台前端入口为 `/admin`，仅当当前用户 `role=ADMIN` 时进入；后端 `/api/admin/**` 由 Spring Security 的 `hasRole('ADMIN')` 保护。`AdminService` 复用现有实体与 `FileStorageService`：新建群组自动生成邀请码与 INVITE 二维码并指定 OWNER；新建二维码归属群组所有者；删除二维码/群组/用户前先收集需清理的 IMAGE 对象 URL，数据库删除后调用 `deleteByUrl` 清理本地 uploads 或 Supabase Storage 对象（清理失败仅告警）。修改用户角色/密码或删除用户时同步撤销该用户会话。

### 3.4 权限模型

| 操作 | 普通成员 | 创建者 | 群主 | 非成员/游客 |
| --- | --- | --- | --- | --- |
| 查看群内二维码 | ✓ | ✓ | ✓ | — |
| 新建二维码 | ✓ | ✓ | ✓ | — |
| 编辑/停用/删除普通二维码 | — | ✓ | ✓ | — |
| 编辑群资料、移除成员 | — | — | ✓ | — |
| 公开分享页/扫码/二维码图片 | ✓ | ✓ | ✓ | ✓（仅有效二维码） |
| 邀请二维码 | 不可停用/删除/改内容 | 同左 | 同左 | — |
| 管理后台 | 仅 role=ADMIN；普通用户访问 `/api/admin/**` 返回 403、未登录 401；管理员可跨群组维护，但不能删除自己/最后一个管理员，INVITE 不能改内容/停用/删除 |

## 4. 数据模型

```mermaid
erDiagram
    APP_USERS ||--o{ USER_SESSIONS : owns
    APP_USERS ||--o{ GROUP_MEMBERS : joins
    SHARE_GROUPS ||--o{ GROUP_MEMBERS : contains
    APP_USERS ||--o{ SHARE_GROUPS : owns
    SHARE_GROUPS ||--o{ QR_CODES : contains
    APP_USERS ||--o{ QR_CODES : creates
    QR_CODES ||--o{ SCAN_RECORDS : records
    APP_USERS { bigint id PK string username string password_hash string display_name string email string role }
    SHARE_GROUPS { bigint id PK string name string description string invite_code bigint owner_id FK }
    GROUP_MEMBERS { bigint id PK bigint group_id FK bigint user_id FK string role }
    QR_CODES { bigint id PK bigint group_id FK bigint creator_id FK string title string type text content string share_token string status bigint scan_count timestamptz expires_at }
    SCAN_RECORDS { bigint id PK bigint qr_code_id FK timestamptz scanned_at string ip_address string user_agent }
    USER_SESSIONS { bigint id PK string token_hash bigint user_id FK timestamptz expires_at }
```

## 5. 部署拓扑

- **本地开发**：Vite dev server :5173 代理 `/api`、`/uploads` 到 Spring Boot :8080；PostgreSQL 17 本机服务。
- **本地容器**：Compose 启动 db、backend、frontend；Nginx 暴露 8088，同源反向代理。
- **云端（已上线）**：前端部署到 Vercel Hobby（`https://qrshare-ori-mu.vercel.app`，Vue 3 静态构建产物），`frontend/vercel.json` 将 `/api/*`、`/uploads/*` 同源代理到 Railway，并将其余路径回退到 `/index.html`；后端部署到 Railway（`https://qrshare-production.up.railway.app`，项目 `adventurous-encouragement` 的服务 `qrshare`，从 GitHub `ORI-MU/qrshare/backend` 的 Dockerfile 构建，监听 8080）；数据层使用 Supabase PostgreSQL 17（Session Pooler + SSL）与公开 Storage 桶 `qr-images`。后端通过 `STORAGE_PROVIDER=supabase` 将上传图片写入对象存储，通过环境变量注入连接信息、公网基址、CORS 与密钥，源码保持一致。

## 6. 非功能性设计

- **安全**：BCrypt、随机会话令牌只存摘要、上传双重校验、越权检查、统一异常消息（不暴露堆栈）、生产支持 HTTPS 与受限 CORS。
- **性能**：列表筛选在服务端完成并分页（每页最多 48，默认 12）；`idx_qr_codes_group(group_id, updated_at DESC)` 支持按群组倒序；二维码生成与列表分离；Nginx 静态资源长缓存。
- **可靠性**：Flyway 版本化建表；JPA `validate` 防止结构漂移；扫码行锁保证并发计数正确；上传目录卷持久化；健康检查 `/actuator/health`。
- **可维护性**：DTO 与实体分离、统一异常处理、配置外部化、前后端独立构建、容器多阶段构建与非 root 运行。