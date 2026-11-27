import { randomBytes } from 'node:crypto';
import { spawn } from 'node:child_process';
import { createServer } from 'node:net';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const root = fileURLToPath(new URL('../', import.meta.url));
const project = `finora-e2e-${randomBytes(6).toString('hex')}`;
let active;
let interrupted = false;
for (const signal of ['SIGINT', 'SIGTERM']) {
  process.once(signal, () => { interrupted = true; active?.kill('SIGTERM'); });
}

async function freePort() {
  const server = createServer();
  await new Promise((resolve, reject) => { server.once('error', reject); server.listen(0, '127.0.0.1', resolve); });
  const port = server.address().port;
  await new Promise((resolve, reject) => server.close(error => error ? reject(error) : resolve()));
  return String(port);
}

// Never read the user's .env or reuse its database, project name, ports or credentials.
const ports = new Set();
while (ports.size < 3) ports.add(await freePort());
const [frontendPort, backendPort, postgresPort] = [...ports];
const env = { ...process.env, COMPOSE_DISABLE_ENV_FILE: '1',
  POSTGRES_DB: 'finora', POSTGRES_USER: 'finora', POSTGRES_PASSWORD: randomBytes(24).toString('hex'),
  JWT_SECRET: randomBytes(32).toString('base64'),
  PROXY_SHARED_SECRET: randomBytes(32).toString('base64'),
  E2E_BACKEND_URL: `http://127.0.0.1:${backendPort}`,
  FRONTEND_PORT: frontendPort, BACKEND_PORT: backendPort, POSTGRES_PORT: postgresPort,
  E2E_BASE_URL: `http://127.0.0.1:${frontendPort}`,
};
if (process.argv.includes('--evidence')) env.E2E_EVIDENCE_DIR = path.join(root, 'docs', 'evidencias');
else delete env.E2E_EVIDENCE_DIR;

function run(command, args, cwd = root) {
  return new Promise((resolve, reject) => {
    const child = spawn(command, args, { cwd, env, stdio: 'inherit', shell: false });
    active = child;
    child.once('error', reject);
    child.once('close', code => { active = undefined; resolve(code ?? 1); });
  });
}
const compose = ['compose', '-f', path.join(root, 'docker-compose.yml'), '-p', project];
let started = false;
try {
  if (await run('docker', ['info', '--format', '{{.ServerVersion}}']) !== 0) throw Error('Docker Engine is required.');
  started = true;
  console.log(`Starting isolated environment: ${project}`);
  if (await run('docker', [...compose, 'up', '--build', '-d', '--wait', '--wait-timeout', '180']) !== 0) {
    throw Error('The isolated environment did not become healthy.');
  }
  if (interrupted) throw Error('Validation interrupted.');
  const cli = path.join(root, 'frontend', 'node_modules', '@playwright', 'test', 'cli.js');
  const result = await run(process.execPath, [cli, 'test'], path.join(root, 'frontend'));
  if (result !== 0 || interrupted) throw Error('E2E validation failed. Review frontend/test-results.');
} catch (error) {
  console.error(error.message);
  process.exitCode = 1;
} finally {
  // Only the random project created above can be removed. Do not print Compose config or container env.
  if (started) {
    try {
      const result = await run('docker', [...compose, 'down', '--volumes', '--remove-orphans', '--rmi', 'local']);
      if (result !== 0) { console.error(`Cleanup failed for ${project}.`); process.exitCode = 1; }
    } catch { console.error(`Cleanup failed for ${project}.`); process.exitCode = 1; }
  }
}
