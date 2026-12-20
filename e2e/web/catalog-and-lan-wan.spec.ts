import { expect, test } from '@playwright/test';
import {
  ADMIN_PASSWORD,
  ADMIN_USERNAME,
  ensureLibraryScanned,
  loginThroughUi,
  SERVER_URL,
} from './helpers.js';

test.describe('Catalog Browsing, Search & LAN/WAN Badge', () => {
  test.beforeAll(async ({ request }) => {
    await ensureLibraryScanned(request);
  });

  test('should display LAN Direct badge, filter catalog via search, and show stream diagnostics in MediaDetailModal', async ({
    page,
  }) => {
    await loginThroughUi(page);

    // Verify LAN Direct badge from live /api/v1/health probe
    await expect(page.getByTestId('network-mode-badge')).toContainText('LAN Direct');

    // Search filters catalog rows to DirectPlay Demo
    const searchBox = page.getByRole('searchbox', { name: /search library/i });
    await searchBox.fill('DirectPlay');
    await expect(page.getByRole('heading', { name: 'DirectPlay Demo' }).first()).toBeVisible();

    // Open MediaDetailModal and inspect diagnostics
    await page.getByText('DirectPlay Demo').first().click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await expect(page.getByText(/stream diagnostics/i)).toBeVisible();
    await expect(page.getByText(/mp4/i).first()).toBeVisible();

    await page.getByRole('button', { name: /close details/i }).click();
    await expect(page.getByRole('dialog')).toBeHidden();
  });

  test('should fall back to WAN Tunnel badge when LAN endpoint is unreachable', async ({ page }) => {
    await page.goto('/');
    await page.getByRole('button', { name: /server endpoints/i }).click();
    await page.getByLabel(/lan local url/i).fill('http://127.0.0.1:19999');
    await page.getByLabel(/wan tunnel url/i).fill(SERVER_URL);
    await page.getByLabel(/username/i).fill(ADMIN_USERNAME);
    await page.getByLabel(/password/i).fill(ADMIN_PASSWORD);
    await page.getByRole('button', { name: /sign in/i }).click();

    await expect(page.getByTestId('network-mode-badge')).toContainText('WAN Tunnel');
  });
});
