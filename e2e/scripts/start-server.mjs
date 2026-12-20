import { spawn } from 'node:child_process';
import { existsSync, readdirSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  E2E_DB_PATH,
  E2E_MOVIES_DIR,
  E2E_SCRATCH_DIR,
  prepareE2eFixtures,
} from './prepare-fixtures.mjs';

const __dirname = dirname(fileURLToPath(import.meta.url));
const repoRoot = resolve(__dirname, '..', '..');
const serverTargetDir = resolve(repoRoot, 'server', 'target');
const serverPort = process.env.E2E_SERVER_PORT || '18080';

prepareE2eFixtures();

if (!existsSync(serverTargetDir)) {
  console.error(`[e2e] Server target directory missing: ${serverTargetDir}. Run 'mvn package -DskipTests' first.`);
  process.exit(1);
}

const jarFile = readdirSync(serverTargetDir).find(
  (name) => name.startsWith('locaflix-server-') && name.endsWith('.jar') && !name.endsWith('.original'),
);

if (!jarFile) {
  console.error(`[e2e] Executable Spring Boot JAR not found in ${serverTargetDir}`);
  process.exit(1);
}

const jarPath = resolve(serverTargetDir, jarFile);
const javaBin = process.env.JAVA_HOME
  ? resolve(process.env.JAVA_HOME, 'bin', process.platform === 'win32' ? 'java.exe' : 'java')
  : 'java';

const args = [
  '--enable-preview',
  '--enable-native-access=ALL-UNNAMED',
  '-jar',
  jarPath,
  `--server.port=${serverPort}`,
  `--spring.datasource.url=jdbc:sqlite:${E2E_DB_PATH}?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON`,
  `--locaflix.media.library-paths[0]=${E2E_MOVIES_DIR}`,
  `--locaflix.media.scratch-dir=${E2E_SCRATCH_DIR}`,
  '--locaflix.media.watch-enabled=false',
  '--locaflix.network.mdns-enabled=false',
  '--locaflix.security.bootstrap-admin-username=admin',
  '--locaflix.security.bootstrap-admin-password=e2e-admin-password',
  '--locaflix.security.login-rate-limit-max-attempts=100',
  `--locaflix.security.local-server-url=http://127.0.0.1:${serverPort}`,
  `--locaflix.security.remote-server-url=http://127.0.0.1:${serverPort}`,
];

console.log(`[e2e] Starting Locaflix Server on port ${serverPort} using ${jarFile}...`);
const child = spawn(javaBin, args, {
  cwd: repoRoot,
  stdio: 'inherit',
});

const shutdown = () => {
  if (!child.killed) {
    child.kill('SIGTERM');
  }
};

process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);

child.on('exit', (code) => {
  process.exit(code ?? 0);
});
