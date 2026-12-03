import { spawn } from 'node:child_process';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const rootDir = path.resolve(__dirname, '..');
const isWin = process.platform === 'win32';
const npmCmd = isWin ? 'npm.cmd' : 'npm';

const serverProc = spawn(npmCmd, ['run', 'dev', '--prefix', 'server'], {
  cwd: rootDir,
  stdio: 'inherit',
  env: { ...process.env, PHOTOCLEAN_NO_OPEN: '1' },
});

const webProc = spawn(npmCmd, ['run', 'dev', '--prefix', 'web'], {
  cwd: rootDir,
  stdio: 'inherit',
});

function shutdown() {
  serverProc.kill();
  webProc.kill();
  process.exit(0);
}

process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
