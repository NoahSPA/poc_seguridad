import { spawn } from 'node:child_process';
import { existsSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const frontend = join(dirname(fileURLToPath(import.meta.url)), '..');
const vendored = join(frontend, '..', '.tools', 'node-v24.24.0-win-x64', 'node.exe');
const node = existsSync(vendored) ? vendored : process.execPath;
const child = spawn(node, [join(frontend, 'node_modules', '@angular', 'cli', 'bin', 'ng.js'), 'serve', ...process.argv.slice(2)], {
  cwd: frontend,
  stdio: 'inherit',
});

for (const signal of ['SIGINT', 'SIGTERM']) {
  process.on(signal, () => child.kill(signal));
}

child.on('exit', (code, signal) => {
  if (signal) process.kill(process.pid, signal);
  process.exit(code ?? 1);
});
