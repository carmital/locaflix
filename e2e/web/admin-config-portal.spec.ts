import { expect, test } from '@playwright/test';
import { ensureLibraryScanned, loginThroughUi } from './helpers.js';

test.describe('Settings Center, About Page & Admin-Only Server Configuration Portal', () => {
  test.beforeAll(async ({ request }) => {
    await ensureLibraryScanned(request);
  });

  test('should open Settings & About, verify live versions/credits, and persist admin server configuration overrides', async ({
    page,
  }) => {
    await loginThroughUi(page);

    // 1. Open Settings & About via gear button and inspect About tab
    await page.getByRole('button', { name: /settings and about/i }).click();
    await expect(page.getByRole('dialog', { name: /settings and about/i })).toBeVisible();

    await page.getByRole('tab', { name: /about locaflix/i }).click();
    await expect(page.getByTestId('about-app-version')).toContainText('v0.1.0');
    await expect(page.getByTestId('about-server-version')).toContainText('v0.1.0');
    await expect(page.getByText(/© 2026 Locaflix/i)).toBeVisible();

    // 2. Switch to Admin-only Server Configuration Portal tab
    await page.getByRole('tab', { name: /server admin/i }).click();
    const serverNameInput = page.getByLabel(/server name/i);
    await expect(serverNameInput).toBeVisible();
    await expect(page.getByTestId('admin-jwt-secret-masked')).toContainText('********');

    // 3. Save a server configuration override & verify persistence across full page reload
    await serverNameInput.fill('E2E Cinema Vault');
    await page.getByRole('button', { name: /save server configuration/i }).click();
    await expect(page.getByTestId('admin-overrides-badge')).toBeVisible();

    await page.reload();
    await page.getByRole('button', { name: /server admin portal/i }).click();
    await expect(page.getByLabel(/server name/i)).toHaveValue('E2E Cinema Vault');

    // 4. Reset back to startup defaults cleanly
    await page.getByRole('button', { name: /reset to startup defaults/i }).click();
    await expect(page.getByRole('status')).toContainText(/reset to startup defaults/i);
  });
});
