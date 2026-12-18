import fs from 'node:fs';
import path from 'node:path';

const root = path.resolve(import.meta.dirname, '..');
const source = path.join(root, 'frontend', 'src');
const files = [];
function walk(dir) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const file = path.join(dir, entry.name);
    if (entry.isDirectory()) walk(file);
    else if (file.endsWith('.ts') || file.endsWith('.html')) files.push(file);
  }
}
walk(source);
const text = files.filter((file) => !file.endsWith('main.ts')).map((file) => fs.readFileSync(file, 'utf8')).join('\n');
const checks = [
  ['No innerHTML', !/\.innerHTML\s*=|\[innerHTML\]/.test(text)],
  ['No browser credential storage', !/(localStorage|sessionStorage)\.(setItem|set)\s*\([^)]*(password|token|secret|clave|credencial)/i.test(text)],
  ['No console logging in application code', !/console\.(log|debug|info|warn|error)\s*\(/.test(text.replace(/main\.ts[\s\S]*/, ''))],
  ['CSRF wrapper exists', /csrfPost\s*<[^>]+>\(/.test(text)],
  ['HttpOnly session is server-owned', /http-only:\s*true/.test(fs.readFileSync(path.join(root, 'backend', 'src', 'main', 'resources', 'application.yaml'), 'utf8'))],
];
const failed = checks.filter(([, ok]) => !ok);
console.log(JSON.stringify({ files: files.length, checks: checks.map(([name, ok]) => ({ name, ok })), status: failed.length ? 'FAIL' : 'PASS' }, null, 2));
if (failed.length) process.exit(1);
