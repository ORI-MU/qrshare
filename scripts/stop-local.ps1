$ErrorActionPreference = "SilentlyContinue"
$project = Split-Path -Parent $PSScriptRoot
$pidFile = Join-Path $project ".run\pids.json"
if (-not (Test-Path $pidFile)) {
  Write-Host "没有找到一键启动的进程记录。本地服务可能没有通过脚本启动，或已经停止。"
  exit 0
}
$pids = Get-Content -Path $pidFile -Raw -Encoding UTF8 | ConvertFrom-Json
$expected = @{ backend = "java"; frontend = "cmd"; monitor = "node" }
foreach ($name in @("backend", "frontend", "monitor")) {
  $p = $pids.$name
  if ($p) {
    $proc = Get-Process -Id ([int]$p) -ErrorAction SilentlyContinue
    if ($proc) {
      $want = $expected[$name]
      if ($proc.ProcessName -like ($want + "*")) {
        Write-Host ("停止 " + $name + " (PID " + $p + ") ...")
        & taskkill.exe /PID ([int]$p) /T /F 2>&1 | Out-Null
      } else {
        Write-Host ("[跳过] PID " + $p + " 当前是 " + $proc.ProcessName + "，不是预期的 " + $want + "。")
      }
    } else { Write-Host ("[已停止] " + $name) }
  }
}
Remove-Item -Path $pidFile -Force
Write-Host "本地服务已停止，PostgreSQL 服务保持运行。" -ForegroundColor Green