import { randomBytes } from 'node:crypto';
import { spawn } from 'node:child_process';
import { access, mkdir, readFile, rm } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const root = fileURLToPath(new URL('../', import.meta.url));
const mode = process.argv[2] ?? 'all';
if (!['maven', 'images', 'all'].includes(mode)) throw Error('Usage: node scripts/security-scan.mjs [maven|images|all]');
// Trivy v0.76.2, immutable multi-platform digest. No Docker socket is exposed to the scanner.
const scanner = 'aquasec/trivy@sha256:8f6bb947dbc528902e11f2f5be52f7b519f6a39d5d148f41166f2040499768fb';
const id = randomBytes(6).toString('hex');
const reports = path.join(root, 'security-reports', `${Date.now()}-${id}`);
const cache = 'finora-trivy-cache';
const imageNames = [];
const archives = [];
const failures = [];
let active;
let interrupted = false;
for (const signal of ['SIGINT', 'SIGTERM']) process.once(signal, () => { interrupted = true; active?.kill('SIGTERM'); });

function run(command, args) {
  return new Promise((resolve, reject) => {
    const child = spawn(command, args, { cwd: root, stdio: 'inherit', shell: false });
    active = child;
    child.once('error', reject);
    child.once('close', code => { active = undefined; resolve(code ?? 1); });
  });
}
async function checked(args) {
  if (interrupted || await run('docker', args) !== 0) throw Error('Docker build/export/scan command failed.');
}

async function scan(name, kind, target, extraMounts = []) {
  const args = ['run', '--rm', '--mount', `type=volume,source=${cache},target=/root/.cache/trivy`,
    '--mount', `type=bind,source=${reports},target=/reports`,
    '--mount', `type=bind,source=${path.join(root, 'security')},target=/policy,readonly`, ...extraMounts,
    scanner, kind, '--scanners', 'vuln', '--severity', 'HIGH,CRITICAL', '--exit-code', '1',
    '--timeout', '10m', '--no-progress', '--disable-telemetry', '--list-all-pkgs',
    '--ignorefile', '/policy/trivy-ignore.yaml', '--show-suppressed',
    '--format', 'json', '--output', `/reports/${name}.json`];
  if (kind !== 'image') args.push('--pkg-types', 'library', target);
  else args.push('--input', target);
  const code = await run('docker', args);
  if (interrupted) throw Error('Security validation interrupted.');
  // A missing/invalid report is a failure, never a clean scan or a reason to skip the gate.
  const report = JSON.parse(await readFile(path.join(reports, `${name}.json`), 'utf8'));
  const results = report.Results ?? [];
  const packages = results.reduce((total, item) => total + (item.Packages?.length ?? 0), 0);
  const vulnerabilities = results.flatMap(item => item.Vulnerabilities ?? []);
  const high = vulnerabilities.filter(item => item.Severity === 'HIGH' || item.Severity === 'CRITICAL');
  const suppressed = results.flatMap(item => item.ExperimentalModifiedFindings ?? []).length;
  if (!results.length || (name === 'maven' && !packages)) throw Error(`No dependency inventory found for ${name}.`);
  console.log(`${name}: ${packages} inventoried packages, ${high.length} blocking HIGH/CRITICAL findings, ${suppressed} suppressed findings retained. Report: ${path.relative(root, reports)}/${name}.json`);
  if (code !== 0 || high.length) failures.push(name);
}

await mkdir(reports, { recursive: true });
try {
  if (mode !== 'images') {
    await access(path.join(root, 'backend', 'target', 'finora.jar'));
    // rootfs enables archive/JAR analysis; filesystem mode can omit compiled Java archives.
    await scan('maven', 'rootfs', '/target', ['--mount', `type=bind,source=${path.join(root, 'backend', 'target')},target=/target,readonly`]);
  }
  if (mode !== 'maven') {
    for (const service of ['backend', 'frontend']) {
      const name = `finora-security-${id}-${service}`;
      imageNames.push(name);
      const args = ['build', '-t', name];
      if (service === 'backend') args.push('-f', 'backend/Dockerfile', '.');
      else args.push('frontend');
      await checked(args);
      const archive = path.join(reports, `${service}.tar`);
      archives.push(archive);
      await checked(['image', 'save', '--output', archive, name]);
      await scan(service, 'image', `/reports/${service}.tar`);
    }
  }
  if (failures.length) throw Error(`Security gate failed: ${failures.join(', ')}. Triage the reports; do not suppress findings without evidence.`);
} catch (error) {
  console.error(error.message);
  console.error('Security validation failed or is unavailable; no PASS is recorded.');
  if (mode !== 'images') console.error('Run Maven verify from backend/ before scanning Maven.');
  process.exitCode = 1;
} finally {
  for (const archive of archives) await rm(archive, { force: true });
  for (const name of imageNames) {
    try { if (await run('docker', ['image', 'rm', name]) !== 0) process.exitCode = 1; }
    catch { console.error(`Could not remove temporary image ${name}.`); process.exitCode = 1; }
  }
}
