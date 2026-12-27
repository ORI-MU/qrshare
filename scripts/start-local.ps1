param([switch]$NoBrowser)
$ErrorActionPreference = "Stop"
$project = Split-Path -Parent $PSScriptRoot
$runDir = Join-Path $project ".run"
$logDir = Join-Path $runDir "logs"
$pidFile = Join-Path $runDir "pids.json"
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$started = @{}
if (Test-Path $pidFile) {
  try {
    $old = Get-Content -Path $pidFile -Raw -Encoding UTF8 | ConvertFrom-Json
    foreach ($p in $old.PSObject.Properties) { $started[$p.Name] = [int]$p.Value }
  } catch { }
}
function Test-Port([int]$Port) {
  $client = New-Object System.Net.Sockets.TcpClient
  try {
    $iar = $client.BeginConnect("127.0.0.1", $Port, $null, $null)
    if ($iar.AsyncWaitHandle.WaitOne(500, $false)) { $client.EndConnect($iar); return $true }
    return $false
  } catch { return $false } finally { $client.Close() }
}
function Test-Health([string]$Url) {
  try { $r = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 2; return ($r.StatusCode -eq 200) } catch { return $false }
}
function Save-Pids {
  $obj = [ordered]@{}
  foreach ($k in $started.Keys) { $obj[$k] = [int]$started[$k] }
  ($obj | ConvertTo-Json) | Set-Content -Path $pidFile -Encoding UTF8
}
function Show-Failure([string]$Name, [string]$LogPath) {
  Write-Host ("[失败] " + $Name + " 没有在预期时间内启动，最后日志：") -ForegroundColor Red
  if (Test-Path $LogPath) { Get-Content -Path $LogPath -Tail 12 -Encoding UTF8 | ForEach-Object { Write-Host ("   " + $_) } }
}

Write-Host "=== 群码分享系统 - 本地一键启动 ===" -ForegroundColor Cyan

# 1) 数据库：本机 PostgreSQL 17 服务通常开机自启，这里只补一次启动。
if (-not (Test-Port 5432)) {
  Write-Host "[提示] 本机 PostgreSQL 5432 未监听，尝试启动服务 postgresql-x64-17 ..."
  try { Start-Service "postgresql-x64-17" -ErrorAction Stop; Start-Sleep -Seconds 2 } catch { Write-Host "[警告] 无法自动启动 PostgreSQL，请检查服务。" -ForegroundColor Yellow }
} else { Write-Host "[跳过] 本机 PostgreSQL 已在运行。" -ForegroundColor DarkGray }

# 2) 后端：使用本机 PostgreSQL + 本地 uploads。
if (Test-Port 8080) {
  Write-Host "[跳过] 后端 8080 已有进程在监听。" -ForegroundColor DarkGray
} else {
  $javaHome = "C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot"
  $javaExe = Join-Path $javaHome "bin\java.exe"
  $jar = Join-Path $project "backend\target\qrshare-backend-0.0.1-SNAPSHOT.jar"
  if (-not (Test-Path $javaExe)) { Write-Host "[错误] 找不到 JDK 25：$javaExe" -ForegroundColor Red; exit 1 }
  if (-not (Test-Path $jar)) { Write-Host "[错误] 找不到后端 jar：$jar，请先在 backend 目录执行 mvn -B -q -DskipTests package。" -ForegroundColor Red; exit 1 }
  $env:JAVA_HOME = $javaHome
  $env:DB_URL = "jdbc:postgresql://localhost:5432/qrshare"
  $env:DB_USERNAME = "postgres"
  $env:DB_PASSWORD = "qrshare_dev"
  $env:STORAGE_PROVIDER = "local"
  $env:APP_BASE_URL = "http://localhost:5173"
  $env:CORS_ORIGINS = "http://localhost:5173"
  $env:PORT = "8080"
  $env:UPLOAD_DIR = "./uploads"
  Write-Host "[启动] 后端 Spring Boot ..."
  $proc = Start-Process -FilePath $javaExe -ArgumentList @("-jar", $jar) -WorkingDirectory (Join-Path $project "backend") -WindowStyle Hidden -RedirectStandardOutput (Join-Path $logDir "backend.out.log") -RedirectStandardError (Join-Path $logDir "backend.err.log") -PassThru
  $started["backend"] = $proc.Id
  Save-Pids
}

# 3) 前端：Vite 开发服务器（npm run dev）。
if (Test-Port 5173) {
  Write-Host "[跳过] 前端 5173 已有进程在监听。" -ForegroundColor DarkGray
} else {
  $npmCmd = (Get-Command "npm.cmd" -ErrorAction SilentlyContinue).Source
  if (-not $npmCmd) { Write-Host "[错误] 找不到 npm.cmd，请确认已安装 Node.js 且加入 PATH。" -ForegroundColor Red; exit 1 }
  Write-Host "[启动] 前端 Vite ..."
  $proc = Start-Process -FilePath $env:ComSpec -ArgumentList @("/c", "npm run dev") -WorkingDirectory (Join-Path $project "frontend") -WindowStyle Hidden -RedirectStandardOutput (Join-Path $logDir "frontend.out.log") -RedirectStandardError (Join-Path $logDir "frontend.err.log") -PassThru
  $started["frontend"] = $proc.Id
  Save-Pids
}

# 4) 运维监控台（可选但默认一起起）：Node 原生服务，127.0.0.1:9600。
if (Test-Port 9600) {
  Write-Host "[跳过] 监控台 9600 已有进程在监听。" -ForegroundColor DarkGray
} else {
  $nodeExe = (Get-Command "node.exe" -ErrorAction SilentlyContinue).Source
  if ($nodeExe) {
    Write-Host "[启动] 运维监控台 ..."
    $proc = Start-Process -FilePath $nodeExe -ArgumentList @("server.mjs") -WorkingDirectory (Join-Path $project "ops-monitor") -WindowStyle Hidden -RedirectStandardOutput (Join-Path $logDir "monitor.out.log") -RedirectStandardError (Join-Path $logDir "monitor.err.log") -PassThru
    $started["monitor"] = $proc.Id
    Save-Pids
  } else { Write-Host "[跳过] 找不到 node，未启动监控台。" -ForegroundColor Yellow }
}

# 5) 等就绪：后端首次可能要 10-30 秒。
Write-Host "正在等待服务就绪..."
$backendOk = $false
for ($i = 0; $i -lt 45; $i++) {
  if (Test-Health "http://127.0.0.1:8080/actuator/health") { $backendOk = $true; break }
  Start-Sleep -Milliseconds 1000
}
$frontendOk = $false
for ($i = 0; $i -lt 25; $i++) {
  if (Test-Port 5173) { $frontendOk = $true; break }
  Start-Sleep -Milliseconds 1000
}
$monitorOk = $false
for ($i = 0; $i -lt 10; $i++) {
  if (Test-Port 9600) { $monitorOk = $true; break }
  Start-Sleep -Milliseconds 500
}

Write-Host ""
if ($backendOk) { Write-Host "[正常] 后端   http://localhost:8080/actuator/health" -ForegroundColor Green } else { Show-Failure "后端" (Join-Path $logDir "backend.out.log") }
if ($frontendOk) { Write-Host "[正常] 本地网页 http://localhost:5173" -ForegroundColor Green } else { Show-Failure "前端" (Join-Path $logDir "frontend.out.log") }
if ($monitorOk) { Write-Host "[正常] 监控台  http://127.0.0.1:9600" -ForegroundColor Green } else { Write-Host "[提示] 监控台未启动，可稍后刷新重试（不影响主站）。" -ForegroundColor Yellow }

if ($backendOk -and $frontendOk) {
  if (-not $NoBrowser) { Start-Process "http://localhost:5173" }
  Write-Host ""
  Write-Host "本地站点已就绪：http://localhost:5173" -ForegroundColor Green
  Write-Host "管理员 ORI / 114514    演示群主 owner_110941 / Passw0rd!"
  Write-Host "日志目录：$logDir" -ForegroundColor DarkGray
  Write-Host "关闭服务：双击桌面的 停止群码分享系统.cmd" -ForegroundColor DarkGray
  exit 0
} else {
  Write-Host ""
  Write-Host "启动未全部成功，请查看上面的日志或 $logDir" -ForegroundColor Yellow
  exit 1
}