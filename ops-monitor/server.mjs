import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, '..');
const WEB_DIR = path.join(__dirname, 'public');
const HOST = process.env.MONITOR_HOST || '127.0.0.1';
const PORT = Number(process.env.MONITOR_PORT || 9600);
const POLL_MS = Number(process.env.MONITOR_INTERVAL_MS || 5000);
const PSQL = process.env.PSQL_PATH || 'C:/Program Files/PostgreSQL/17/bin/psql.exe';

function loadEnvFile(file) {
  const map = {};
  try {
    for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
      const m = line.match(/^\s*([A-Za-z_][A-Za-z0-9_]*)=(.*)$/);
      if (m) map[m[1]] = m[2].trim();
    }
  } catch { /* optional cloud env file */ }
  return map;
}
const cloudEnv = loadEnvFile(path.join(ROOT, 'deploy', '.env.supabase'));
const cloud = {
  frontend: 'https://qrshare-ori-mu.vercel.app',
  backend: 'https://qrshare-production.up.railway.app',
  supabaseUrl: cloudEnv.SUPABASE_URL || 'https://ftyzlzxezkespnvmbhde.supabase.co',
  serviceKey: cloudEnv.SUPABASE_SERVICE_ROLE_KEY || '',
  bucket: cloudEnv.SUPABASE_STORAGE_BUCKET || 'qr-images',
  dbPassword: cloudEnv.SUPABASE_DB_PASSWORD || '',
  dbUser: cloudEnv.SUPABASE_DB_USERNAME || '',
  dbUrl: cloudEnv.SUPABASE_DB_URL || ''
};
function parseJdbc(jdbc) {
  const m = jdbc.match(/^jdbc:postgresql:\/\/([^:/?]+)(?::(\d+))?\/([^?]+)/);
  return m ? { host: m[1], port: Number(m[2] || 5432), database: m[3] } : {};
}
const cloudDbCfg = { ...parseJdbc(cloud.dbUrl), user: cloud.dbUser, password: cloud.dbPassword, ssl: true };
const localDbCfg = {
  host: process.env.LOCAL_DB_HOST || '127.0.0.1',
  port: Number(process.env.LOCAL_DB_PORT || 5432),
  user: process.env.LOCAL_DB_USER || 'postgres',
  password: process.env.LOCAL_DB_PASSWORD || 'qrshare_dev',
  database: process.env.LOCAL_DB_NAME || 'qrshare',
  ssl: false
};

const VSCODE = process.env.VSCODE_PATH || 'C:/Users/ori/AppData/Local/Programs/Microsoft VS Code/Code.exe';
const PGADMIN = process.env.PGADMIN_PATH || 'C:/Program Files/PostgreSQL/17/pgAdmin 4/runtime/pgAdmin4.exe';
const launchTargets = {
  'vscode-project': { exe: VSCODE, args: [ROOT], cwd: ROOT, label: 'VS Code（项目目录）' },
  'vscode-frontend': { exe: VSCODE, args: [path.join(ROOT, 'frontend')], cwd: ROOT, label: 'VS Code（前端）' },
  'vscode-backend': { exe: VSCODE, args: [path.join(ROOT, 'backend')], cwd: ROOT, label: 'VS Code（后端）' },
  pgadmin: { exe: PGADMIN, args: [], cwd: path.dirname(PGADMIN), label: 'pgAdmin 4' }
};
const railwayUrl = 'https://railway.com/project/971892f6-2e04-4f5b-87bc-2a1f68f917e3/service/c1848ac1-e768-4836-8b1d-c7bc06b97576';
const supabaseProjectUrl = 'https://supabase.com/dashboard/project/ftyzlzxezkespnvmbhde';
const supabaseEditorUrl = supabaseProjectUrl + '/editor';
const supabaseStorageUrl = supabaseProjectUrl + '/storage/buckets/' + encodeURIComponent(cloud.bucket);
const shortcuts = {
  localWeb: 'http://localhost:5173',
  cloudWeb: cloud.frontend,
  railway: railwayUrl,
  supabaseProject: supabaseProjectUrl,
  supabaseEditor: supabaseEditorUrl,
  supabaseStorage: supabaseStorageUrl
};
function credentials() {
  return {
    web: [
      { scope: 'local', title: '本地网页', subtitle: 'http://localhost:5173', href: shortcuts.localWeb, hrefLabel: '打开本地网页 ↗',
        accounts: [ { role: '管理员', username: 'ORI', password: '114514' }, { role: '演示群主', username: 'owner_110941', password: 'Passw0rd!' } ] },
      { scope: 'cloud', title: '云端网页', subtitle: cloud.frontend.replace(/^https?:\/\//, ''), href: shortcuts.cloudWeb, hrefLabel: '打开云端网页 ↗',
        accounts: [ { role: '管理员', username: 'ORI', password: '114514' }, { role: '演示群主', username: 'owner_115267', password: 'Passw0rd!' } ] }
    ],
    databases: [
      { scope: 'local', title: '本地数据库', subtitle: 'PostgreSQL 17 · pgAdmin 4 图形界面', action: 'pgadmin', actionLabel: '打开 pgAdmin 4',
        fields: [ { label: '主机', value: localDbCfg.host }, { label: '端口', value: String(localDbCfg.port) }, { label: '数据库', value: localDbCfg.database }, { label: '用户名', value: localDbCfg.user }, { label: '密码', value: localDbCfg.password } ] },
      { scope: 'cloud', title: '云端数据库', subtitle: 'Supabase PostgreSQL 17 · Session Pooler', href: shortcuts.supabaseEditor, hrefLabel: '打开 Supabase 数据表 ↗',
        fields: [ { label: '主机', value: cloudDbCfg.host || '—' }, { label: '端口', value: String(cloudDbCfg.port || 5432) }, { label: '数据库', value: cloudDbCfg.database || 'postgres' }, { label: '用户名', value: cloudDbCfg.user || '—' }, { label: '密码', value: cloudDbCfg.password || '—' } ] }
    ]
  };
}

function launchLocal(target) {
  const t = launchTargets[target];
  if (!t) return { ok: false, error: '未知的本地打开目标' };
  if (!fs.existsSync(t.exe)) return { ok: false, error: '未找到程序：' + t.exe };
  try {
    const env = { ...process.env };
    delete env.ELECTRON_RUN_AS_NODE;
    delete env.ELECTRON_NO_ATTACH_CONSOLE;
    const child = spawn(t.exe, t.args, { cwd: fs.existsSync(t.cwd) ? t.cwd : ROOT, env, detached: true, stdio: 'ignore', windowsHide: false });
    child.unref();
    return { ok: true, message: '已请求打开 ' + t.label, pid: child.pid || null };
  } catch (e) { return { ok: false, error: '启动失败：' + String(e.message || e) }; }
}

const COUNT_SQL = "SELECT json_build_object('groups',(SELECT count(*) FROM share_groups),'qrCodes',(SELECT count(*) FROM qr_codes),'users',(SELECT count(*) FROM app_users),'scans',(SELECT count(*) FROM scan_records),'members',(SELECT count(*) FROM group_members));";

function runPsql(cfg) {
  return new Promise(resolve => {
    const t0 = performance.now();
    if (!cfg.host || !cfg.user || !cfg.password) {
      resolve({ ok: false, latencyMs: 0, detail: '数据库只读检查未配置' });
      return;
    }
    const args = ['-h', cfg.host, '-p', String(cfg.port || 5432), '-U', cfg.user, '-d', cfg.database || 'postgres', '-tA', '-c', COUNT_SQL];
    const env = { ...process.env, PGPASSWORD: cfg.password };
    if (cfg.ssl) env.PGSSLMODE = 'require';
    let child; let done = false; let out = ''; let err = '';
    const finish = (result) => {
      if (done) return; done = true; clearTimeout(timer);
      resolve({ ...result, latencyMs: Math.round(performance.now() - t0) });
    };
    try { child = spawn(PSQL, args, { env, stdio: ['ignore', 'pipe', 'pipe'] }); }
    catch (e) { finish({ ok: false, detail: 'psql 客户端不可用' }); return; }
    const timer = setTimeout(() => { try { child.kill(); } catch {} finish({ ok: false, detail: '数据库检查超时' }); }, 9000);
    child.stdout.on('data', d => { out += d; });
    child.stderr.on('data', d => { err += d; });
    child.on('error', () => finish({ ok: false, detail: 'psql 客户端不可用' }));
    child.on('close', code => {
      if (code !== 0) {
        const poolLimited = /max clients|EMAXCONNSESSION|too many clients/i.test(err);
        finish({ ok: false, detail: poolLimited ? '连接池已满（Session 模式上限 15）' : '数据库连接失败' });
        return;
      }
      try {
        const line = out.trim().split(/\r?\n/).filter(Boolean).pop();
        const counts = JSON.parse(line);
        finish({ ok: true, detail: cfg === localDbCfg ? 'PostgreSQL 17 · 本机实例' : 'Supabase PostgreSQL 17 · 首尔', counts });
      } catch { finish({ ok: false, detail: '数据库返回无法解析' }); }
    });
  });
}

async function fetchProbe(url, options = {}) {
  const t0 = performance.now();
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), options.timeoutMs || 9000);
  try {
    const r = await fetch(url, { signal: ctrl.signal, headers: options.headers || {}, method: options.method || 'GET', body: options.body, cache: 'no-store' });
    const text = await r.text();
    return { status: r.status, okHttp: r.ok, text, latencyMs: Math.round(performance.now() - t0) };
  } catch (e) {
    return { status: 0, okHttp: false, text: '', latencyMs: Math.round(performance.now() - t0), error: String(e.message || e) };
  } finally { clearTimeout(timer); }
}

async function listStorage() {
  if (!cloud.serviceKey) return { ok: false, latencyMs: 0, detail: '未配置服务端密钥' };
  const t0 = performance.now();
  const r = await fetchProbe(cloud.supabaseUrl + '/storage/v1/object/list/' + encodeURIComponent(cloud.bucket), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + cloud.serviceKey, apikey: cloud.serviceKey },
    body: JSON.stringify({ prefix: '', limit: 1000, offset: 0 })
  });
  if (r.error) return { ok: false, latencyMs: r.latencyMs, detail: '存储接口连接失败或超时' };
  if (!r.okHttp) return { ok: false, latencyMs: r.latencyMs, detail: '存储接口返回 HTTP ' + r.status };
  try {
    const objects = JSON.parse(r.text);
    const list = Array.isArray(objects) ? objects : [];
    const bytes = list.reduce((a, o) => a + Number(o.metadata?.size || 0), 0);
    return { ok: true, latencyMs: r.latencyMs, detail: cloud.bucket + ' · ' + list.length + ' 个对象 · ' + formatBytes(bytes), storage: { objects: list.length, bytes } };
  } catch { return { ok: false, latencyMs: r.latencyMs, detail: '存储列表返回无法解析' }; }
}

function formatBytes(n) {
  if (!Number.isFinite(n)) return '—';
  if (n < 1024) return n + ' B';
  if (n < 1048576) return (n / 1024).toFixed(1) + ' KB';
  if (n < 1073741824) return (n / 1048576).toFixed(2) + ' MB';
  return (n / 1073741824).toFixed(2) + ' GB';
}
function dirStats(dir) {
  try {
    let files = 0, bytes = 0;
    for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
      if (e.isFile()) { files++; bytes += fs.statSync(path.join(dir, e.name)).size; }
    }
    return { files, bytes };
  } catch { return { files: 0, bytes: 0 }; }
}

const history = new Map();
const defs = [
  { id: 'local-web', scope: 'local', name: '本地前端', desc: 'Vite Dev Server · localhost:5173', links: [ { label: '本地网页 ↗', href: shortcuts.localWeb }, { label: 'VS Code 前端源码', action: 'vscode-frontend' } ], run: async () => {
    const r = await fetchProbe('http://127.0.0.1:5173/');
    if (r.error) return { ok: false, latencyMs: r.latencyMs, httpStatus: 0, detail: '连接被拒绝或超时' };
    const ok = r.status === 200 && /<html/i.test(r.text);
    return { ok, latencyMs: r.latencyMs, httpStatus: r.status, detail: ok ? 'HTTP 200 · 页面可访问' : 'HTTP ' + r.status + ' · 页面异常' };
  } },
  { id: 'local-api', scope: 'local', name: '本地后端', desc: 'Spring Boot · 本地 PostgreSQL · 本地存储', links: [ { label: '在 VS Code 打开后端', action: 'vscode-backend' } ], run: async () => {
    const r = await fetchProbe('http://127.0.0.1:8080/actuator/health');
    if (r.error) return { ok: false, latencyMs: r.latencyMs, httpStatus: 0, detail: '连接被拒绝或超时' };
    let up = false; try { up = JSON.parse(r.text).status === 'UP'; } catch {}
    return { ok: r.status === 200 && up, latencyMs: r.latencyMs, httpStatus: r.status, detail: r.status === 200 && up ? 'Spring Boot UP' : 'HTTP ' + r.status + ' · 服务异常' };
  } },
  { id: 'local-db', scope: 'local', name: '本地数据库', desc: 'PostgreSQL 17 · qrshare', links: [ { label: '打开 pgAdmin 4', action: 'pgadmin' } ], run: async () => {
    const r = await runPsql(localDbCfg);
    return { ok: r.ok, latencyMs: r.latencyMs, httpStatus: null, detail: r.ok ? r.detail : r.detail, counts: r.counts || null, unit: 'psql' };
  } },
  { id: 'cloud-web', scope: 'cloud', name: '云端前端', desc: 'Vercel Hobby · qrshare-ori-mu.vercel.app', links: [ { label: '云端网页 ↗', href: cloud.frontend }, { label: 'Vercel 控制台 ↗', href: 'https://vercel.com/ori-mu/qrshare' } ], run: async () => {
    const r = await fetchProbe(cloud.frontend + '/');
    if (r.error) return { ok: false, latencyMs: r.latencyMs, httpStatus: 0, detail: '公网连接失败或超时' };
    const ok = r.status === 200 && /<html/i.test(r.text);
    return { ok, latencyMs: r.latencyMs, httpStatus: r.status, detail: ok ? 'HTTP 200 · Vercel 边缘可达' : 'HTTP ' + r.status + ' · 页面异常' };
  } },
  { id: 'cloud-api', scope: 'cloud', name: '云端后端', desc: 'Railway Trial · US East · Docker', links: [ { label: '云端网页 ↗', href: cloud.frontend }, { label: 'Railway 部署页 ↗', href: railwayUrl } ], run: async () => {
    const r = await fetchProbe(cloud.backend + '/actuator/health');
    if (r.error) return { ok: false, latencyMs: r.latencyMs, httpStatus: 0, detail: '公网连接失败或超时' };
    let up = false; try { up = JSON.parse(r.text).status === 'UP'; } catch {}
    return { ok: r.status === 200 && up, latencyMs: r.latencyMs, httpStatus: r.status, detail: r.status === 200 && up ? 'Spring Boot UP · Railway' : 'HTTP ' + r.status + ' · 服务异常' };
  } },
  { id: 'cloud-proxy', scope: 'cloud', name: '公网 API 链路', desc: 'Vercel 同源重写 → Railway /api', links: [ { label: '云端网页 ↗', href: cloud.frontend }, { label: 'Railway 部署页 ↗', href: railwayUrl } ], run: async () => {
    const url = cloud.frontend + '/api/public/share/__monitor_probe__';
    const r = await fetchProbe(url, { timeoutMs: 12000 });
    if (r.error) return { ok: false, latencyMs: r.latencyMs, httpStatus: 0, detail: 'Vercel 代理连接失败或超时' };
    const ok = r.status === 404;
    return { ok, latencyMs: r.latencyMs, httpStatus: r.status, detail: ok ? '代理可达 · 404 为不存在 token 的预期响应' : 'HTTP ' + r.status + ' · 代理或后端异常' };
  } },
  { id: 'cloud-db', scope: 'cloud', name: '云端数据库', desc: 'Supabase PostgreSQL 17 · 首尔 ap-northeast-2', links: [ { label: 'Supabase 数据表 ↗', href: supabaseEditorUrl }, { label: '云端网页 ↗', href: cloud.frontend } ], run: async () => {
    const r = await runPsql(cloudDbCfg);
    return { ok: r.ok, latencyMs: r.latencyMs, httpStatus: null, detail: r.detail, counts: r.counts || null, unit: 'psql' };
  } },
  { id: 'cloud-storage', scope: 'cloud', name: '云端对象存储', desc: 'Supabase Storage · 公开桶 ' + cloud.bucket, links: [ { label: 'Supabase 存储桶 ↗', href: supabaseStorageUrl }, { label: '云端网页 ↗', href: cloud.frontend } ], run: async () => {
    const r = await listStorage();
    return { ok: r.ok, latencyMs: r.latencyMs, httpStatus: null, detail: r.detail, storage: r.storage || null, unit: 'REST' };
  } }
];
for (const d of defs) history.set(d.id, []);

let current = null;
let polling = false;
let lastLocalCounts = null;
let lastCloudCounts = null;
let lastStorage = null;
let lastPollFinished = 0;

async function pollOnce() {
  if (polling) return;
  polling = true;
  const started = performance.now();
  try {
    const results = await Promise.all(defs.map(async d => {
      let r;
      try { r = await d.run(); }
      catch (e) { r = { ok: false, latencyMs: 0, httpStatus: null, detail: '检查异常' }; }
      if (d.id === 'local-db' && r.counts) lastLocalCounts = r.counts;
      if (d.id === 'cloud-db' && r.counts) lastCloudCounts = r.counts;
      if (d.id === 'cloud-storage' && r.storage) lastStorage = r.storage;
      const h = history.get(d.id);
      h.push({ t: Date.now(), ms: r.latencyMs, ok: r.ok });
      if (h.length > 48) h.shift();
      return {
        id: d.id, scope: d.scope, name: d.name, desc: d.desc,
        links: d.links || [],
        ok: r.ok, latencyMs: r.latencyMs, httpStatus: r.httpStatus ?? null,
        unit: r.unit || (r.httpStatus ? 'HTTP' : ''), detail: r.detail || '',
        history: h.slice()
      };
    }));
    const local = results.filter(s => s.scope === 'local');
    const cloudList = results.filter(s => s.scope === 'cloud');
    const localUp = local.filter(s => s.ok).length;
    const cloudUp = cloudList.filter(s => s.ok).length;
    const up = localUp + cloudUp;
    const overall = up === results.length ? 'ok' : (up > 0 ? 'degraded' : 'down');
    const uploads = dirStats(path.join(ROOT, 'backend', 'uploads'));
    lastPollFinished = Date.now();
    current = {
      checkedAt: new Date().toISOString(),
      durationMs: Math.round(performance.now() - started),
      summary: { overall, up, total: results.length, localUp, localTotal: local.length, cloudUp, cloudTotal: cloudList.length },
      services: results,
      shortcuts,
      credentials: credentials(),
      metrics: {
        local: { ...(lastLocalCounts || {}), uploadFiles: uploads.files, uploadBytes: uploads.bytes },
        cloud: { ...(lastCloudCounts || {}), storageObjects: lastStorage?.objects ?? null, storageBytes: lastStorage?.bytes ?? null }
      }
    };
  } finally {
    polling = false;
  }
}

const MIME = { '.html': 'text/html; charset=utf-8', '.css': 'text/css; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png', '.ico': 'image/x-icon' };
const server = http.createServer(async (req, res) => {
  try {
    const url = new URL(req.url, 'http://' + (req.headers.host || 'localhost'));
    if (url.pathname === '/api/open') {
      if (req.method !== 'POST') { res.writeHead(405, { 'Content-Type': 'application/json; charset=utf-8' }); res.end(JSON.stringify({ ok: false, error: 'Method Not Allowed' })); return; }
      const origin = req.headers.origin || '';
      if (origin && !/^http:\/\/(127\.0\.0\.1|localhost)(:\d+)?$/i.test(origin)) { res.writeHead(403, { 'Content-Type': 'application/json; charset=utf-8' }); res.end(JSON.stringify({ ok: false, error: '仅允许本机监控台调用' })); return; }
      if (!/^application\/json/i.test(req.headers['content-type'] || '')) { res.writeHead(415, { 'Content-Type': 'application/json; charset=utf-8' }); res.end(JSON.stringify({ ok: false, error: '需要 application/json' })); return; }
      let raw = ''; let tooBig = false;
      for await (const chunk of req) {
        raw += chunk;
        if (raw.length > 4096) { tooBig = true; break; }
      }
      let body = {};
      if (!tooBig) { try { body = JSON.parse(raw || '{}'); } catch { body = {}; } }
      const result = tooBig ? { ok: false, error: '请求过大' } : launchLocal(body.target);
      res.writeHead(result.ok ? 200 : 400, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
      res.end(JSON.stringify(result));
      return;
    }
    if (url.pathname === '/health') {
      res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
      res.end(JSON.stringify({ status: 'ok', monitor: 'ops-monitor', checkedAt: current?.checkedAt || null }));
      return;
    }
    if (url.pathname === '/api/status' || url.pathname === '/api/refresh') {
      if (url.pathname === '/api/refresh' && req.method === 'POST') await pollOnce();
      if (!current) await pollOnce();
      res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
      res.end(JSON.stringify(current));
      return;
    }
    if (req.method !== 'GET' && req.method !== 'HEAD') { res.writeHead(405); res.end('Method Not Allowed'); return; }
    const rel = url.pathname === '/' ? 'index.html' : url.pathname.slice(1);
    if (rel.includes('..')) { res.writeHead(400); res.end('Bad Request'); return; }
    const file = path.join(WEB_DIR, rel);
    if (!file.startsWith(WEB_DIR) || !fs.existsSync(file) || !fs.statSync(file).isFile()) { res.writeHead(404); res.end('Not Found'); return; }
    res.writeHead(200, { 'Content-Type': MIME[path.extname(file).toLowerCase()] || 'application/octet-stream', 'Cache-Control': 'no-store' });
    if (req.method === 'HEAD') res.end(); else fs.createReadStream(file).pipe(res);
  } catch (e) {
    res.writeHead(500, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ error: 'monitor internal error' }));
  }
});

await pollOnce();
server.listen(PORT, HOST, () => {
  console.log('ops-monitor listening on http://' + HOST + ':' + PORT + ' | services=' + defs.length + ' | poll=' + POLL_MS + 'ms');
});
const timer = setInterval(pollOnce, POLL_MS);
if (timer.unref) timer.unref();
