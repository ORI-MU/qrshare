import fs from 'node:fs';
import path from 'node:path';
import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(HERE, '..');
const LOG_DIR = path.join(ROOT, '.run', 'logs');
const PORT = Number(process.env.LAUNCHER_PORT || 9700);
const URL_BASE = 'http://127.0.0.1:' + PORT + '/';
const EDGE = 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe';
fs.mkdirSync(LOG_DIR, { recursive: true });

const sleep = (ms) => new Promise(r => setTimeout(r, ms));
async function alive() {
  try { const r = await fetch(URL_BASE + 'health', { signal: AbortSignal.timeout(600) }); return r.ok; } catch { return false; }
}

async function ensureServer() {
  if (await alive()) return true;
  const out = fs.openSync(path.join(LOG_DIR, 'launcher.out.log'), 'a');
  const child = spawn(process.execPath, [path.join(HERE, 'server.mjs')], {
    cwd: ROOT, detached: true, windowsHide: true, stdio: ['ignore', out, out], env: process.env
  });
  child.unref();
  for (let i = 0; i < 40; i++) { await sleep(200); if (await alive()) return true; }
  return await alive();
}

function openWindow() {
  const env = { ...process.env };
  delete env.ELECTRON_RUN_AS_NODE;
  delete env.ELECTRON_NO_ATTACH_CONSOLE;
  if (fs.existsSync(EDGE)) {
    const edge = spawn(EDGE, [
      '--app=' + URL_BASE,
      '--window-size=1480,980',
      '--user-data-dir=' + path.join(ROOT, '.run', 'launcher-edge-profile'),
      '--no-first-run', '--no-default-browser-check',
      '--disable-features=msEdgeFirstRunExperience',
      '--force-device-scale-factor=1'
    ], { detached: true, stdio: 'ignore', windowsHide: false, env });
    edge.unref();
    return;
  }
  const fallback = spawn('cmd.exe', ['/c', 'start', '', URL_BASE], { detached: true, stdio: 'ignore', windowsHide: true, env });
  fallback.unref();
}

const up = await ensureServer();
if (!up) {
  fs.appendFileSync(path.join(LOG_DIR, 'launcher-events.log'), new Date().toISOString() + ' [err] 启动台服务未能就绪\n');
  process.exit(1);
}
if (!process.argv.includes('--no-open')) openWindow();
process.exit(0);
