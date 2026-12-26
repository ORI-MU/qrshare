# ops-monitor · 本地运维监控台

> 一个独立的、无第三方依赖的本机 Node 监控面板，用来同时观察**本机开发栈**和**公网云端链路**。
> 只监听 `127.0.0.1:9600`，默认仅本机可访问；不修改任何业务数据，不把 Supabase 服务端密钥（service_role）下发到浏览器。页面按用户要求展示本项目登录账号与数据库连接凭据，仅用于本机验收。

## 启动

```bash
cd F:/桌面/群码分享系统
node ops-monitor/server.mjs
# 浏览器打开 http://127.0.0.1:9600
```

环境要求：Node.js 18+（本机实测 Node 24.19）；PostgreSQL 17 的 `psql` 位于 `C:/Program Files/PostgreSQL/17/bin/psql.exe`（可用 `PSQL_PATH` 覆盖）。

要同时看到 **本地 3 项 + 云端 5 项** 全部正常，需要：

1. 本地前端 Vite 运行在 `http://localhost:5173`；
2. 本地后端以 **local 模式** 运行在 `http://localhost:8080`，连接本机 PostgreSQL `qrshare` 并使用本地上传目录；
   ```bash
   cd backend
   export JAVA_HOME='C:/Program Files/Eclipse Adoptium/jdk-25.0.5.10002-hotspot'
   export PATH="$JAVA_HOME/bin:$PATH"
   DB_URL='jdbc:postgresql://localhost:5432/qrshare' DB_USERNAME=postgres DB_PASSWORD=qrshare_dev \
   STORAGE_PROVIDER=local APP_BASE_URL='http://localhost:5173' CORS_ORIGINS='http://localhost:5173' PORT=8080 \
   java -jar target/qrshare-backend-0.0.1-SNAPSHOT.jar
   ```
   本机 PostgreSQL 服务需处于运行状态（`postgresql-x64-17`）。
3. 云端 Vercel + Railway + Supabase 保持在线；
4. 项目根目录的 `deploy/.env.supabase` 存在且包含云端只读探测所需的 `SUPABASE_URL`、`SUPABASE_SERVICE_ROLE_KEY`、`SUPABASE_DB_PASSWORD`、`SUPABASE_DB_USERNAME`、`SUPABASE_DB_URL`、`SUPABASE_STORAGE_BUCKET`。该文件已被 `.gitignore` 忽略，不会入库。

## 监控内容

| 范围 | 服务 | 探测方式 | 正常判定 |
| --- | --- | --- | --- |
| 本地 | 本地前端 | `GET http://127.0.0.1:5173/` | HTTP 200 且返回 HTML |
| 本地 | 本地后端 | `GET http://127.0.0.1:8080/actuator/health` | HTTP 200 且 JSON `status=UP` |
| 本地 | 本地数据库 | `psql` 查询 `qrshare` 业务表计数 | `psql` 退出码 0 且 JSON 可解析 |
| 云端 | 云端前端 | `GET https://qrshare-ori-mu.vercel.app/` | HTTP 200 且返回 HTML |
| 云端 | 云端后端 | `GET https://qrshare-production.up.railway.app/actuator/health` | HTTP 200 且 JSON `status=UP` |
| 云端 | 公网 API 链路 | `GET https://qrshare-ori-mu.vercel.app/api/public/share/__monitor_probe__` | 返回 404（Vercel 重写转发到 Railway 后，不存在 token 的预期业务响应；若 502/504/5xx 则判离线） |
| 云端 | 云端数据库 | `psql` 经 Session Pooler 查询云端业务表计数 | `psql` 退出码 0 且 JSON 可解析 |
| 云端 | 云端对象存储 | Supabase Storage REST `POST /storage/v1/object/list/qr-images` | HTTP 200 且返回对象数组 |

每个服务卡片展示：状态点、正常/离线、HTTP 状态与延迟（数据库/存储展示耗时）、最近 48 次延迟折线、近 48 次可用率、说明与快捷入口。云端卡片直接打开已部署的云端网页、Railway 部署页、Supabase 数据表/存储桶；本地卡片可直接打开本地网页，或唤起 **VS Code**（项目/前端/后端）与 **pgAdmin 4**（本地数据库图形界面）。

## 快捷入口与账号面板（2026-12-26 新增）

- **快捷入口**：本地与云端网页链接并排放在页面顶部「快捷入口」区域。本地组包含本地网页 `http://localhost:5173`、VS Code 项目、pgAdmin 4；云端组包含云端网页 `https://qrshare-ori-mu.vercel.app`、Railway 部署页、Supabase 数据表、对象存储桶 `qr-images`。
- **本地唤起**：VS Code 通过 `Code.exe <目录>` 打开；pgAdmin 4 通过 `pgAdmin 4/runtime/pgAdmin4.exe` 打开。默认路径可用 `VSCODE_PATH`、`PGADMIN_PATH` 覆盖；启动时会清掉从宿主继承的 `ELECTRON_RUN_AS_NODE`，否则 Electron 应用会把自己当 Node 运行并立即退出。
- **账号与密码**：页面下方展示四张卡片——本地网页（管理员 `ORI / 114514`、演示群主 `owner_110941 / Passw0rd!`）、云端网页（管理员 `ORI / 114514`、演示群主 `owner_115267 / Passw0rd!`）、本地数据库（`127.0.0.1:5432 / qrshare / postgres / qrshare_dev`）、云端数据库（Session Pooler 主机、端口、库名、用户名、密码，来自本机 `deploy/.env.supabase`）。每行支持一键复制。

资源概览：本地群组/二维码/成员关系/账号/扫码记录/上传文件数与总大小；云端群组/二维码/成员关系/账号/扫码记录/Storage 对象数与总大小。

## 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/health` | 监控服务自身的健康检查，`{"status":"ok","monitor":"ops-monitor"}` |
| GET | `/api/status` | 读取最近一次探测快照（不会阻塞；首次请求前会先完成一轮探测） |
| POST | `/api/refresh` | 立即触发一轮探测并返回最新快照（若已有探测在执行则复用/跳过并返回当前快照） |
| POST | `/api/open` | 本机唤起本地应用，JSON `{"target":"vscode-project"|"vscode-frontend"|"vscode-backend"|"pgadmin"}`；仅接受同源 JSON 请求，跨站 Origin 返回 403 |
| GET | `/` | 监控面板（内联 CSS/JS，无外部 CDN 依赖） |

快照结构示例（字段）：

```json
{
  "checkedAt": "2026-12-25T12:18:10.862Z",
  "durationMs": 1761,
  "summary": {"overall":"ok","up":8,"total":8,"localUp":3,"localTotal":3,"cloudUp":5,"cloudTotal":5},
  "services": [{"id":"local-web","scope":"local","name":"本地前端","ok":true,"latencyMs":126,"httpStatus":200,"detail":"HTTP 200 · 页面可访问","history":[{"t":1766665090862,"ms":126,"ok":true}]}],
  "metrics": {"local":{"groups":5,"qrCodes":60,"users":15,"scans":25,"members":6,"uploadFiles":6,"uploadBytes":8220},"cloud":{"groups":2,"qrCodes":13,"users":4,"scans":8,"members":2,"storageObjects":1,"storageBytes":799169}}
}
```

> 上述数字为 2026-12-25 20:18 实测快照，会随本地/云端业务数据变化。`metrics` 只包含聚合计数和文件大小；`services[].links` 为快捷入口；`credentials` 包含网页登录账号与数据库连接凭据（本机接口返回）；`shortcuts` 为公网/本机访问入口。响应中不包含 Supabase service_role 密钥或完整 JDBC URL。

## 配置（环境变量）

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `MONITOR_HOST` | `127.0.0.1` | 监听地址；保持本机地址即可，不建议对公网暴露 |
| `MONITOR_PORT` | `9600` | 服务端口 |
| `MONITOR_INTERVAL_MS` | `5000` | 服务端轮询间隔（毫秒）；前端每 3 秒读取 `/api/status` |
| `PSQL_PATH` | `C:/Program Files/PostgreSQL/17/bin/psql.exe` | `psql` 客户端路径 |
| `VSCODE_PATH` | `C:/Users/ori/AppData/Local/Programs/Microsoft VS Code/Code.exe` | VS Code 可执行文件路径 |
| `PGADMIN_PATH` | `C:/Program Files/PostgreSQL/17/pgAdmin 4/runtime/pgAdmin4.exe` | pgAdmin 4 可执行文件路径 |
| `LOCAL_DB_HOST/PORT/USER/PASSWORD/NAME` | `127.0.0.1/5432/postgres/qrshare_dev/qrshare` | 本地只读数据库计数连接 |
| `CLOUD_` 等 | 读取 `deploy/.env.supabase` | 云库/Storage 探测配置，不在代码中硬编码 |

## 安全说明

- 监听地址仅 `127.0.0.1`；监控台是**本机工具**，没有公网部署，也不带账号体系，请不要将它暴露到公网。
- Supabase 服务端密钥（service_role）只在 `server.mjs` 进程内读取并用于 Storage 探测，**不会下发到浏览器**；完整 JDBC URL 同样不返回。
- 按用户 2026-12-26 的要求，`/api/status` 与页面现在会显示本项目网页登录账号、本地/云端数据库连接凭据（用户名与密码），用于本机验收时直接登录或复制到 pgAdmin/Supabase；这些凭据只在 `127.0.0.1` 可访问的本机监控台显示，请勿把监控台暴露到公网或截图外传。
- `POST /api/open` 仅允许同源 JSON 请求（校验 Origin 为 127.0.0.1/localhost 且 Content-Type 为 application/json，否则 403/415），只接受固定白名单目标，不执行任意命令或路径。
- 所有探测均为只读；`/api/refresh` 只触发本机探测，不向业务系统写入数据。
- 云数据库探测使用非池化的短连接 `psql`；若 Session Pooler 并发上限被其他客户端占满，卡片会显示“连接池已满（Session 模式上限 15）”，可关闭多余的本地云库连接后重试。

## 本次自测结果

- `curl http://127.0.0.1:9600/health` → `{"status":"ok","monitor":"ops-monitor",...}`
- `curl http://127.0.0.1:9600/api/status` → 8 / 8 正常（本地 3/3、云端 5/5），本轮耗时约 1.1–1.8 秒
- `_course_web_1231/monitor_ui_check2.mjs`（Edge headless，1560×1280 与 390×900 移动视口）：**14 / 14 通过，控制台 0 error**；截图 `monitor2-dark.png`、`monitor2-light.png`、`monitor2-mobile-light.png` 位于 `_course_web_1231/shots/`。
- 检查：8 张服务卡加载、7 个快捷入口（本地网页/VS Code/pgAdmin 与云端网页/Railway/Supabase/对象存储）、本地与云端网页并排、云端后端跳云端网页 + Railway 部署页、本地后端/数据库按钮唤起 VS Code/pgAdmin、四张凭据卡含本地/云端网页账号和数据库账号密码、service_role 未下发、8 条 sparkline、复制按钮提示、明暗主题、移动端无横向溢出。
- 实测本地唤起：`POST /api/open {"target":"vscode-project"}` 返回 200 并打开 VS Code 项目窗口；`{"target":"pgadmin"}` 返回 200 并打开 pgAdmin 4 窗口；跨站 Origin 返回 403，GET 返回 405。
