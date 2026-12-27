import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import net from 'node:net';
import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(HERE, '..');
const RUN_DIR = path.join(ROOT, '.run');
const LOG_DIR = path.join(RUN_DIR, 'logs');
const PUBLIC_DIR = path.join(HERE, 'public');
const MAIN_ASSETS = path.join(ROOT, 'frontend', 'src', 'assets');
const SHARED_TOKENS = path.join(MAIN_ASSETS, 'tokens.css');
const SHARED_FONTS = path.join(MAIN_ASSETS, 'fonts');
const HOST = '127.0.0.1';
const PORT = Number(process.env.LAUNCHER_PORT || 9700);
const START_SCRIPT = path.join(ROOT, 'scripts', 'start-local.ps1');
const STOP_SCRIPT = path.join(ROOT, 'scripts', 'stop-local.ps1');

fs.mkdirSync(LOG_DIR, { recursive: true });

let busy = false;
let currentAction = null;
let lastResult = null;
const events = [];

function addEvent(text, level = 'info') {
  const item = { t: new Date().toISOString(), level, text };
  events.push(item);
  if (events.length > 80) events.shift();
  try { fs.appendFileSync(path.join(LOG_DIR, 'launcher-events.log'), item.t + ' [' + level + '] ' + text + '\n'); } catch {}
  console.log('[launcher] ' + text);
}

function tcpProbe(port, host = '127.0.0.1', timeout = 700) {
  return new Promise((resolve) => {
    const s = net.createConnection({ port, host });
    let done = false;
    const finish = (v) => { if (done) return; done = true; s.destroy(); resolve(v); };
    s.setTimeout(timeout, () => finish(false));
    s.once('connect', () => finish(true));
    s.once('error', () => finish(false));
  });
}

async function httpProbe(url, timeout = 1600) {
  try {
    const res = await fetch(url, { signal: AbortSignal.timeout(timeout), cache: 'no-store' });
    const text = await res.text();
    return { ok: res.ok, status: res.status, text };
  } catch (e) {
    return { ok: false, status: 0, error: String(e && e.message || e) };
  }
}

async function getStatus() {
  const [dbOpen, backendOpen, frontendOpen, monitorOpen, backendHealth, monitorHealth] = await Promise.all([
    tcpProbe(5432),
    tcpProbe(8080),
    tcpProbe(5173),
    tcpProbe(9600),
    httpProbe('http://127.0.0.1:8080/actuator/health'),
    httpProbe('http://127.0.0.1:9600/health')
  ]);
  const backendUp = backendOpen || backendHealth.ok;
  const backendReady = backendHealth.ok && /"status"\s*:\s*"UP"/.test(backendHealth.text || '');
  const frontendReady = frontendOpen;
  const monitorReady = monitorOpen && monitorHealth.ok;
  const dbUp = dbOpen;
  const services = [
    { id: 'database', no: '01', label: 'DATABASE', name: 'PostgreSQL 17', port: 5432, up: dbUp, ready: dbUp, status: dbUp ? 'running' : (busy ? 'starting' : 'stopped'), detail: dbUp ? '系统服务运行中 · qrshare 库' : '本机数据库未监听 5432', managed: true },
    { id: 'backend', no: '02', label: 'BACKEND', name: 'Spring Boot API', port: 8080, up: backendUp, ready: backendReady, status: backendReady ? 'running' : (busy ? 'starting' : (backendUp ? 'starting' : 'stopped')), detail: backendReady ? '健康检查 UP · 本地库 + 本地存储' : (backendUp ? '端口已监听 · 等待健康检查通过' : 'REST API 尚未启动') },
    { id: 'frontend', no: '03', label: 'FRONTEND', name: 'Vue 3 + Vite', port: 5173, up: frontendReady, ready: frontendReady, status: frontendReady ? 'running' : (busy ? 'starting' : 'stopped'), detail: frontendReady ? 'Vite 开发服务器运行中' : '前端开发服务器尚未启动' },
    { id: 'monitor', no: '04', label: 'OPS MONITOR', name: '运维监控台', port: 9600, up: monitorReady, ready: monitorReady, status: monitorReady ? 'running' : (busy ? 'starting' : (monitorOpen ? 'starting' : 'stopped')), detail: monitorReady ? '本地与云端状态监视中' : '监控台尚未启动' }
  ];
  const coreReady = dbUp && backendReady && frontendReady;
  const allReady = coreReady && monitorReady;
  const upCount = services.filter(s => s.ready).length;
  const appUp = backendUp || frontendReady || monitorReady;
  let overall = 'stopped';
  if (busy) overall = 'working';
  else if (allReady) overall = 'ready';
  else if (coreReady) overall = 'core';
  else if (appUp) overall = 'partial';
  return {
    now: new Date().toISOString(),
    busy, action: currentAction, overall, coreReady, allReady, upCount, total: services.length, services,
    lastResult,
    urls: { site: 'http://localhost:5173', monitor: 'http://127.0.0.1:9600', cloud: 'https://qrshare-ori-mu.vercel.app', apiHealth: 'http://localhost:8080/actuator/health' }
  };
}

function cleanText(s) {
  return String(s || '').replace(/\u001b\[[0-9;?]*[ -/]*[@-~]/g, '').replace(/\r/g, '').trim();
}

function runPowerShell(script, args = [], timeoutMs = 110000) {
  return new Promise((resolve) => {
    const ps = spawn('powershell.exe', ['-NoLogo', '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', script, ...args], {
      cwd: ROOT, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe']
    });
    const out = []; const err = [];
    let settled = false;
    const timer = setTimeout(() => { try { ps.kill(); } catch {} }, timeoutMs);
    ps.stdout.on('data', d => out.push(d));
    ps.stderr.on('data', d => err.push(d));
    const finish = (code) => {
      if (settled) return; settled = true; clearTimeout(timer);
      try { ps.stdout && ps.stdout.destroy(); } catch {}
      try { ps.stderr && ps.stderr.destroy(); } catch {}
      let text = '';
      try { text = new TextDecoder('gbk').decode(Buffer.concat(err.length ? err : out)); } catch { text = Buffer.concat(err.length ? err : out).toString('utf8'); }
      resolve({ code, text: cleanText(text).slice(-1200) });
    };
    ps.on('exit', (code) => { setTimeout(() => finish(code), 250); });
    ps.on('close', finish);
    ps.on('error', (e) => { err.push(Buffer.from(String(e))); finish(-1); });
  });
}

async function runAction(action) {
  if (busy) return;
  busy = true; currentAction = action;
  const label = { start: '启动', stop: '停止', restart: '重启' }[action] || action;
  addEvent('开始' + label + '本地服务', 'info');
  let ok = false; let note = '';
  try {
    if (action === 'start') {
      const r = await runPowerShell(START_SCRIPT, ['-NoBrowser'], 110000);
      ok = r.code === 0; if (!ok) note = r.text.split('\n').slice(-3).join(' ').slice(0, 260);
    } else if (action === 'stop') {
      const r = await runPowerShell(STOP_SCRIPT, [], 40000);
      ok = r.code === 0; if (!ok) note = r.text.split('\n').slice(-3).join(' ').slice(0, 260);
    } else if (action === 'restart') {
      const r1 = await runPowerShell(STOP_SCRIPT, [], 40000);
      if (r1.code === 0) {
        addEvent('旧进程已停止，等待端口释放', 'info');
        await new Promise(r => setTimeout(r, 1500));
        const r2 = await runPowerShell(START_SCRIPT, ['-NoBrowser'], 110000);
        ok = r2.code === 0; if (!ok) note = r2.text.split('\n').slice(-3).join(' ').slice(0, 260);
      } else { note = r1.text.split('\n').slice(-3).join(' ').slice(0, 260); }
    }
  } catch (e) { note = String(e && e.message || e); }
  const finishedAt = new Date().toISOString();
  lastResult = { action, ok, at: finishedAt, note };
  addEvent((ok ? '已完成：' : '失败：') + label + '本地服务' + (ok ? '' : (note ? '（' + note + '）' : '')), ok ? 'ok' : 'err');
  busy = false; currentAction = null;
}

function tailLog(service) {
  if (service === 'launcher') return events.slice(-60).map(e => e.t.slice(11, 19) + '  ' + (e.level === 'err' ? 'ERR ' : e.level === 'ok' ? 'OK  ' : '>>  ') + e.text);
  const map = {
    backend: ['backend.out.log', 'backend.err.log'],
    frontend: ['frontend.out.log', 'frontend.err.log'],
    monitor: ['monitor.out.log', 'monitor.err.log']
  };
  if (!map[service]) return [];
  let lines = [];
  for (const name of map[service]) {
    const p = path.join(LOG_DIR, name);
    try {
      const st = fs.statSync(p);
      if (st.size === 0) continue;
      const fd = fs.openSync(p, 'r');
      const len = Math.min(st.size, 24000);
      const buf = Buffer.alloc(len);
      fs.readSync(fd, buf, 0, len, st.size - len);
      fs.closeSync(fd);
      const text = cleanText(buf.toString('utf8'));
      const part = text.split('\n').slice(-45);
      lines = lines.concat(part);
    } catch {}
  }
  return lines.slice(-70);
}

function sendJson(res, status, obj) {
  const body = Buffer.from(JSON.stringify(obj), 'utf8');
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store', 'Content-Length': body.length });
  res.end(body);
}

function sameOrigin(req) {
  const origin = req.headers.origin;
  if (!origin) return true;
  return origin === 'http://127.0.0.1:' + PORT || origin === 'http://localhost:' + PORT;
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    let size = 0; const chunks = [];
    req.on('data', c => { size += c.length; if (size > 10000) { reject(new Error('body too large')); req.destroy(); } else chunks.push(c); });
    req.on('end', () => resolve(Buffer.concat(chunks).toString('utf8')));
    req.on('error', reject);
  });
}

const server = http.createServer(async (req, res) => {
  try {
    const u = new URL(req.url, 'http://127.0.0.1:' + PORT);
    const pathname = u.pathname;
    if (req.method === 'GET' && (pathname === '/' || pathname === '/index.html')) {
      const body = fs.readFileSync(path.join(PUBLIC_DIR, 'index.html'));
      res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' });
      res.end(body); return;
    }
    if (req.method === 'GET' && pathname === '/shared/tokens.css') {
      const css = fs.readFileSync(SHARED_TOKENS);
      res.writeHead(200, { 'Content-Type': 'text/css; charset=utf-8', 'Cache-Control': 'no-store' });
      res.end(css); return;
    }
    if (req.method === 'GET' && pathname.startsWith('/shared/fonts/')) {
      const name = decodeURIComponent(pathname.slice('/shared/fonts/'.length));
      if (!/^[a-z0-9_]+\.woff2$/.test(name)) { sendJson(res, 404, { ok: false, message: 'not found' }); return; }
      const fontPath = path.join(SHARED_FONTS, name);
      if (!fs.existsSync(fontPath)) { sendJson(res, 404, { ok: false, message: 'not found' }); return; }
      const font = fs.readFileSync(fontPath);
      res.writeHead(200, { 'Content-Type': 'font/woff2', 'Cache-Control': 'public, max-age=3600' });
      res.end(font); return;
    }
    if (req.method === 'GET' && pathname === '/favicon.ico') { res.writeHead(204); res.end(); return; }
    if (req.method === 'GET' && pathname === '/health') { sendJson(res, 200, { ok: true, service: 'qrshare-launcher', port: PORT }); return; }
    if (req.method === 'GET' && pathname === '/api/status') { sendJson(res, 200, await getStatus()); return; }
    if (req.method === 'GET' && pathname === '/api/logs') {
      const svc = u.searchParams.get('service') || 'launcher';
      sendJson(res, 200, { service: svc, lines: tailLog(svc), busy, action: currentAction }); return;
    }
    if (req.method === 'POST' && pathname === '/api/action') {
      if (!sameOrigin(req)) { sendJson(res, 403, { ok: false, message: '仅允许本机启动台发起操作' }); return; }
      if (!String(req.headers['content-type'] || '').includes('application/json')) { sendJson(res, 415, { ok: false, message: '需要 JSON 请求' }); return; }
      const raw = await readBody(req);
      let body; try { body = JSON.parse(raw); } catch { sendJson(res, 400, { ok: false, message: 'JSON 格式错误' }); return; }
      const action = body && body.action;
      if (!['start', 'stop', 'restart'].includes(action)) { sendJson(res, 400, { ok: false, message: '不支持的操作' }); return; }
      if (busy) { sendJson(res, 409, { ok: false, busy: true, message: '正在处理中，请稍候' }); return; }
      runAction(action);
      sendJson(res, 202, { ok: true, accepted: true, action }); return;
    }
    if (req.method === 'POST' && pathname === '/api/shutdown') {
      if (!sameOrigin(req)) { sendJson(res, 403, { ok: false, message: '禁止跨站请求' }); return; }
      addEvent('启动台界面已关闭（本地服务保持原状态）', 'info');
      sendJson(res, 200, { ok: true });
      setTimeout(() => { try { server.close(); } catch {} process.exit(0); }, 180); return;
    }
    sendJson(res, 404, { ok: false, message: 'not found' });
  } catch (e) {
    try { sendJson(res, 500, { ok: false, message: String(e && e.message || e) }); } catch {}
  }
});

server.listen(PORT, HOST, () => {
  console.log('[launcher] listening on http://' + HOST + ':' + PORT);
  addEvent('启动台已就绪', 'ok');
});
process.on('SIGTERM', () => { try { server.close(); } catch {} process.exit(0); });
process.on('SIGINT', () => { try { server.close(); } catch {} process.exit(0); });