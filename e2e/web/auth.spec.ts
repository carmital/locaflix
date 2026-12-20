import { expect, test } from '@playwright/test';
import {
  ADMIN_PASSWORD,
  ADMIN_USERNAME,
  ensureLibraryScanned,
  SERVER_URL,
} from './helpers.js';

test.describe('Authentication & Protected Routes', () => {
  test.beforeAll(async ({ request }) => {
    await ensureLibraryScanned(request);
  });

  test('should reject unauthenticated API calls, show error on invalid login, persist JWT across reload, and sign out cleanly', async ({
    page,
    request,
  }) => {
    // 1. Protected backend API returns 401 without JWT
    const unauthRes = await request.get(`${SERVER_URL}/api/v1/library/sections`);
    expect(unauthRes.status()).toBe(401);

    // 2. Invalid credentials show RFC 9457 error alert
    await page.goto('/');
    await page.getByLabel(/username/i).fill(ADMIN_USERNAME);
    await page.getByLabel(/password/i).fill('wrong-password');
    await page.getByRole('button', { name: /sign in/i }).click();
    await expect(page.getByRole('alert')).toBeVisible();

    // 3. Valid login enters catalog and persists JWT across full page reload
    await page.getByLabel(/password/i).fill(ADMIN_PASSWORD);
    await page.getByRole('button', { name: /sign in/i }).click();
    await expect(page.getByTestId('network-mode-badge')).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Movies' })).toBeVisible();

    await page.reload();
    await expect(page.getByRole('heading', { name: 'Movies' })).toBeVisible();

    // 4. Logout clears session and returns to LoginView
    await page.getByRole('button', { name: /sign out/i }).click();
    await expect(page.getByRole('button', { name: /sign in/i })).toBeVisible();
  });
});
