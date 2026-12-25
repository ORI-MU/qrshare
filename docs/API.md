# API 说明

- 基础路径：`/api`
- 请求/响应格式：`application/json; charset=UTF-8`；上传接口为 `multipart/form-data`
- 鉴权：除标注「公开」的接口外，请求头携带 `Authorization: Bearer <token>`
- 错误响应：`{ "message": "可读的错误说明" }`，同时使用语义化 HTTP 状态码

## 1. 认证

| 方法 | 路径 | 请求体 / 参数 | 说明 |
| --- | --- | --- | --- |
| POST | `/auth/register` | `{username, password, displayName, email?}` | 注册并直接返回 token；用户名唯一 |
| POST | `/auth/login` | `{username, password}` | 校验 BCrypt 后创建会话 |
| POST | `/auth/logout` | — | 吊销当前 Bearer 会话 |
| GET | `/auth/me` | — | 当前用户信息 |
| PUT | `/auth/me` | `{displayName, email?}` | 修改资料 |

登录/注册成功响应示例：

```json
{
  "token": "随机访问令牌（仅此处返回，服务端只存 SHA-256 摘要）",
  "user": { "id": 1, "username": "owner_110941", "displayName": "穆泓润", "email": "owner_110941@example.com", "role": "USER" }
}
```

## 2. 群组

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/groups` | 我加入的群组摘要列表 |
| POST | `/groups` | 创建群组；自动写 OWNER 成员并生成系统邀请二维码 |
| GET | `/groups/{id}` | 群组详情（含成员列表） |
| PUT | `/groups/{id}` | 修改群名/描述（仅群主） |
| DELETE | `/groups/{id}/members/{userId}` | 移除成员（仅群主，不能移除群主） |
| DELETE | `/groups/{id}` | 删除群组（仅群主）；级联删除成员关系、群内二维码及扫码记录，并删除该群图片二维码上传的图片文件/对象；成功返回 `{message:"群组已删除"}`，群不存在或非成员返回 404，非群主返回 403 |
| POST | `/groups/join` | `{inviteCode}` 或完整邀请链接 / 纯分享 token；已是成员时幂等返回 |

创建群组请求体：`{name, description?}`（name 非空且长度受限）。

## 3. 二维码

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/qrcodes` | 查询参数：`groupId`、`type`（INVITE/LINK/TEXT/IMAGE）、`keyword`、`sort`（recent/scans/created）、`page`（从 0 开始）、`size`（默认 12，最大 48） |
| GET | `/qrcodes/{id}` | 二维码详情 |
| POST | `/qrcodes` | 新建：`{groupId, type, title, description?, content, expiresAt?}` |
| PUT | `/qrcodes/{id}` | 编辑标题、描述、内容、状态、过期时间（创建者或群主） |
| DELETE | `/qrcodes/{id}` | 删除普通二维码（创建者或群主）；邀请二维码禁止删除 |
| GET | `/stats?groupId=` | 统计：活跃群组、二维码总数、今日扫码、累计扫码、存储用量、各类型数量 |

### 类型与校验规则

| 类型 | content 规则 | 备注 |
| --- | --- | --- |
| INVITE | 由系统自动生成，不通过新建接口创建 | 不可修改内容/停用/删除 |
| LINK | 必须以 `http://` 或 `https://` 开头，host 非空 | 分享页引导跳转，前端 `noopener noreferrer` |
| TEXT | 非空，长度 ≤5000 字符 | 分享页展示并复制 |
| IMAGE | `/uploads/...` 或 http(s) 图片地址 | 替换图片时服务端清理旧上传文件 |

公共字段：标题 ≤60 字符，描述 ≤200 字符；`expiresAt` 必须为未来时间；`status` 为 ACTIVE / DISABLED（邀请二维码除外）。

列表响应：`{ items: QrResponse[], page, size, total, totalPages }`。`QrResponse` 包含 id、groupId、groupName、creatorName、title、type、content、shareToken、shareUrl、status、expired、expiresAt、scanCount、imageUrl、createdAt、updatedAt。

## 4. 文件

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/files/images` | multipart 字段名 `file`；PNG/JPEG/GIF/WebP，≤5MB，校验 MIME + 魔数；返回 `{url: "/uploads/uuid.ext", ...}` |
| GET | `/uploads/{filename}` | 读取上传文件（由 WebConfig 静态映射到上传目录） |

## 5. 公开分享（无需登录）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/public/share/{token}` | 返回分享内容、群名、成员数、创建者、累计扫码、有效期等；登录用户可选带 token 以判断 `alreadyMember`。不存在 404；已停用/过期 410 |
| POST | `/public/share/{token}/scan` | 记录一次扫码，悲观锁递增计数并写入 scan_records；返回最新计数 |
| GET | `/public/qr/{token}/image?size=720` | 返回 `image/png` 二维码；校验可用性；Cache-Control 10 分钟 |

## 6. 管理后台（仅 ADMIN）

- 统一前缀 `/api/admin`，需要 `Authorization: Bearer <token>` 且当前用户 `role=ADMIN`；未登录返回 401，普通用户返回 403。
- 默认管理员由服务启动时的 `AdminInitializer` 确保存在：用户名 `ori`、初始密码 `114514`（可用 `ADMIN_USERNAME` / `ADMIN_PASSWORD` 覆盖，生产请改为强密码）。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/overview` | 全局计数：users、admins、groups、qrCodes、scans、sessions、activeSessions、storageUsedBytes、storageQuotaBytes、storageProvider、baseUrl、typeCounts、statusCounts |
| GET / POST | `/users` | 用户列表（含拥有群组数/加入群组数/创建二维码数/会话数）；新建用户（username、password、displayName、email、role=USER/ADMIN） |
| PUT / DELETE | `/users/{id}` | 编辑昵称/邮箱/角色/重置密码；删除用户。禁止删除自己、取消自己管理员或降级最后一个管理员；改角色或密码会撤销该用户全部会话；删除用户会先级联删除其拥有群组、其创建二维码与相关图片，再删用户与会话 |
| GET / POST | `/groups` | 跨群组列表；新建群组（name、description、ownerId；自动生成邀请码与 INVITE 二维码，指定群主自动成为 OWNER） |
| GET / PUT / DELETE | `/groups/{id}` | 群组详情（含成员）；编辑名称/描述/更换群主（新群主自动成为 OWNER，旧群主降为 MEMBER）；删除群组（级联成员/二维码/扫码记录并清理上传图片） |
| GET / POST | `/qrcodes` | 跨群组二维码列表（QrResponse 结构）；新建 LINK/TEXT/IMAGE 二维码（INVITE 不能手工新建，返回 400） |
| GET / PUT / DELETE | `/qrcodes/{id}` | 二维码详情；编辑标题/描述/内容/状态/有效期；删除二维码并清理对应图片。INVITE 仅可修改标题/描述，修改内容/状态或删除均返回 400 |
| GET | `/scans` | 跨群组扫码记录（qrCodeId、qrTitle、qrType、groupId、groupName、scannedAt、ipAddress、userAgent） |
| GET | `/sessions` | 全部登录会话（userId、username、displayName、createdAt、expiresAt、active） |
| DELETE | `/sessions/{id}` | 强制下线指定会话（删除会话记录，之后该 token 再调用返回 401） |

## 7. 运维

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/actuator/health` | 健康检查，返回 `{"status":"UP"}` |

## 8. 状态码约定

| 状态码 | 含义 |
| --- | --- |
| 200 / 201 | 成功 / 创建成功 |
| 400 | 参数校验失败、业务规则不满足 |
| 401 | 未登录或凭证无效 |
| 403 | 无权限（非群成员、普通成员尝试编辑等） |
| 404 | 资源不存在 |
| 409 | 资源冲突（如用户名已存在） |
| 410 | 分享已停用或已过期 |
| 413 | 上传文件超过大小限制 |
| 500 | 服务端内部错误（响应不暴露堆栈） |