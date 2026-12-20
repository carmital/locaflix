import { expect, type APIRequestContext, type Page } from '@playwright/test';

export const SERVER_PORT = process.env.E2E_SERVER_PORT || '18080';
export const SERVER_URL = `http://127.0.0.1:${SERVER_PORT}`;
export const ADMIN_USERNAME = 'admin';
export const ADMIN_PASSWORD = 'e2e-admin-password';

export async function getAdminAccessToken(request: APIRequestContext): Promise<string> {
  const loginRes = await request.post(`${SERVER_URL}/api/v1/auth/login`, {
    data: { username: ADMIN_USERNAME, password: ADMIN_PASSWORD },
  });
  expect(loginRes.ok()).toBe(true);
  const body = (await loginRes.json()) as { accessToken: string };
  return body.accessToken;
}

export async function ensureLibraryScanned(request: APIRequestContext): Promise<void> {
  const accessToken = await getAdminAccessToken(request);
  const scanRes = await request.post(`${SERVER_URL}/api/v1/library/scan`, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  expect(scanRes.status()).toBe(202);
}

export async function loginThroughUi(page: Page): Promise<void> {
  await page.goto('/');
  await expect(page.getByLabel(/username/i)).toBeVisible();
  await page.getByLabel(/username/i).fill(ADMIN_USERNAME);
  await page.getByLabel(/password/i).fill(ADMIN_PASSWORD);
  await page.getByRole('button', { name: /sign in/i }).click();
  await expect(page.getByTestId('network-mode-badge')).toBeVisible();
}
