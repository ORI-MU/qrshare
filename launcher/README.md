# 群码分享 · 启动台（launcher）

一个仅在本机运行的图形化启动台：双击桌面快捷方式即可打开，统一启动、重启、停止本地后端 / 前端 / 运维监控台，并实时显示 4 个服务状态、运行日志、账号与云端入口。

## 使用方式

1. 双击桌面快捷方式 **「群码分享 · 启动台」**（黄色「群」字图标）。
2. 启动台以 Edge 应用窗口打开 `http://127.0.0.1:9700/`，不再弹出黑色命令行窗口。
3. 点 **一键启动**：启动后端（8080）、前端（5173）和监控台（9600）；PostgreSQL 17 是 Windows 系统服务，始终由系统托管，无需手动启动。
4. 就绪后主按钮变成 **打开主站**，可进入 `http://localhost:5173`；也可以顺手打开监控台或访问云端站点。
5. **重启全部** 会先停旧进程再启动；**停止全部** 只停三个应用服务并保留 PostgreSQL；**关闭启动台** 只关启动台自身，已启动的系统服务继续运行，下次双击快捷方式即可重新打开。

> 说明：本地启动台只管理本机开发栈。云端 Vercel + Railway + Supabase 独立运行，无需在本地启动；监控台页面可同时查看云端的健康状态。

## 界面模块

- **服务矩阵**：PostgreSQL 17（5432）、Spring Boot API（8080）、Vue 3 + Vite（5173）、运维监控台（9600）；显示端口、运行状态、HTTP 探测结果与直达链接。
- **状态仪表**：`n/4` 环形进度、整体状态（等待启动 / 部分服务运行中 / 本地环境已就绪 / 正在处理中）与四个摘要。
- **运行日志**：启动台 / 后端 / 前端 / 监控台四个页签，实时读取 `.run/logs` 下的日志尾部。
- **本地账号**：管理员 `ORI / 114514`（普通用户也可用它进 `/admin`）、演示群主 `owner_110941 / Passw0rd!`，可一键复制。
- **云端已部署**：`https://qrshare-ori-mu.vercel.app` 直达入口。
- **视觉**：延续主站终末地工业编辑风格；夜间深色墨绿网格 + 信号黄，日间米白纸张；标题 `LAUNCH` 使用与主站 `OVERVIEW` 一致的斜线填充幽灵字；主题写入 `localStorage.launcher_theme`；不含外部 CDN 或字体依赖。

## 实现结构

| 文件 | 作用 |
| --- | --- |
| `server.mjs` | Node 原生 HTTP 服务，仅监听 `127.0.0.1:9700`；提供状态、日志与动作接口，调用 `scripts/start-local.ps1 -NoBrowser` / `scripts/stop-local.ps1` |
| `start-ui.mjs` | 确保 `server.mjs` 已启动（否则后台拉起），再用 Edge `--app` 模式打开独立应用窗口 |
| `open-launcher.vbs` | 桌面快捷方式实际调用的隐藏启动脚本，用 `wscript` 无黑框运行 `start-ui.mjs` |
| `public/index.html` | 单文件启动台界面（内联 CSS / JS，无外部依赖） |
| `icons/qrshare.ico`、`icons/qrshare.png` | 黄色切角「群」字品牌图标，用于快捷方式图标 |
| `.run/logs/` | 运行日志：`launcher.out.log`、`backend.out.log`、`frontend.out.log`、`monitor.out.log` 等（运行时生成，不提交） |
| `.run/pids.json` | 由启动脚本维护的应用进程 PID，用于停止/重启（运行时生成，不提交） |

## 接口（仅本机）

| 方法与路径 | 作用 |
| --- | --- |
| `GET /health` | 启动台自身健康检查 |
| `GET /api/status` | 4 个服务状态、整体状态、忙碌标志、最近操作结果与日志摘要 |
| `GET /api/logs?service=launcher\|backend\|frontend\|monitor` | 返回对应日志末尾约 45 行 |
| `POST /api/action` | JSON `{ "action": "start" \| "stop" \| "restart" }`，同源且 `Content-Type: application/json` 才接受；耗时动作异步执行，重复提交返回 409 |
| `POST /api/shutdown` | 关闭启动台服务本身，不终止已启动的业务服务 |

## 排障

- **没有弹出窗口**：确认 `node -v` 可用、`F:/桌面/群码分享系统/launcher/server.mjs` 存在；也可手动运行 `node F:/桌面/群码分享系统/launcher/start-ui.mjs` 查看错误输出。本机 Edge 路径为 `C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe`。
- **VBS 找不到 node**：`open-launcher.vbs` 默认使用 `C:\Program Files\nodejs\node.exe`；若 Node 安装在其他位置，改这一行即可。
- **某个服务起不来**：切到「运行日志」对应页签查看错误，或检查 `.run/logs/backend.err.log`、`frontend.err.log`、`monitor.err.log`。常见原因：8080/5173/9600 被其他程序占用。
- **快捷方式丢了**：桌面快捷方式指向 `wscript.exe` + `open-launcher.vbs`，图标使用 `launcher/icons/qrshare.ico`；也可以直接双击 `launcher/open-launcher.vbs` 或运行 `node launcher/start-ui.mjs`。

## 验收

- 浏览器自动化 `_course_web_1231/launcher_ui_check.mjs`：**20 / 20 通过，控制台 0 error**。覆盖页面加载、初始待启动、双主题、启动忙碌态、60 秒内 4/4 在线、按钮状态、四个日志页签（后端启动日志、Vite 地址）、账号复制提示、重启、停止后仅数据库在线并隐藏重启/停止、再次启动、移动端无横向溢出。
- 截图位于 `_course_web_1231/shots/launcher-*.png`（桌面暗/亮、就绪、停止、移动端）。
- 已验证桌面快捷方式可实际打开启动台应用窗口，且重复双击复用已运行的启动台服务，不会重复起后端/前端。
