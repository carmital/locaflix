import { defineConfig, devices } from '@playwright/test';

const SERVER_PORT = process.env.E2E_SERVER_PORT || '18080';
const WEB_PORT = process.env.E2E_WEB_PORT || '4173';
const SERVER_URL = `http://127.0.0.1:${SERVER_PORT}`;
const WEB_URL = `http://127.0.0.1:${WEB_PORT}`;

export default defineConfig({
  testDir: './web',
  fullyParallel: false,
  workers: 1,
  retries: process.env.CI ? 1 : 0,
  timeout: 45_000,
  expect: {
    timeout: 12_000,
  },
  reporter: [['list'], ['html', { open: 'never', outputFolder: 'playwright-report' }]],
  use: {
    baseURL: WEB_URL,
    trace: 'on-first-retry',
    screenshot: 'only-on-failure',
    video: 'off',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'] },
    },
  ],
  webServer: [
    {
      command: 'node scripts/start-server.mjs',
      url: `${SERVER_URL}/api/v1/health`,
      reuseExistingServer: false,
      timeout: 90_000,
      stdout: 'pipe',
      stderr: 'pipe',
      env: {
        ...process.env,
        E2E_SERVER_PORT: SERVER_PORT,
      },
    },
    {
      command: `npm --workspace=@locaflix/web run dev -- --port ${WEB_PORT} --host 127.0.0.1`,
      url: WEB_URL,
      reuseExistingServer: false,
      timeout: 60_000,
      stdout: 'pipe',
      stderr: 'pipe',
      env: {
        ...process.env,
        VITE_LOCAL_SERVER_URL: SERVER_URL,
        VITE_REMOTE_SERVER_URL: SERVER_URL,
      },
    },
  ],
});
