import { expect, test } from '@playwright/test';
import { ensureLibraryScanned, loginThroughUi } from './helpers.js';

test.describe('User Management, Shareable Invite Links & Content RBAC', () => {
  test.beforeAll(async ({ request }) => {
    await ensureLibraryScanned(request);
  });

  test('should create a Movies-only invite link, onboard a guest user, enforce content scopes, and allow admin updates', async ({
    page,
  }) => {
    await loginThroughUi(page);

    // 1. Admin opens Server Admin Portal -> Users & Invite Links tab
    await page.getByRole('button', { name: /server admin portal/i }).click();
    await page.getByTestId('admin-tab-users-invites').click();
    await expect(page.getByTestId('admin-users-invites-panel')).toBeVisible();

    // 2. Uncheck TV Shows so invite is Movies-only, then generate shareable invite link
    const tvScopeCheckbox = page.getByTestId('invite-scope-tv_shows');
    if (await tvScopeCheckbox.isChecked()) {
      await tvScopeCheckbox.uncheck();
    }
    await page.getByTestId('create-invite-btn').click();
    const generatedUrlEl = page.getByTestId('generated-invite-url');
    await expect(generatedUrlEl).toBeVisible();
    const rawShareUrl = (await generatedUrlEl.textContent()) ?? '';
    expect(rawShareUrl).toContain('?invite=');
    const inviteToken = rawShareUrl.split('?invite=')[1]?.trim() ?? '';
    expect(inviteToken.length).toBeGreaterThan(10);

    // 3. Sign out as Admin and open the invite signup link
    await page.getByRole('button', { name: /close settings/i }).click();
    await page.getByRole('button', { name: /sign out/i }).click();
    await expect(page.getByRole('button', { name: /^sign in$/i })).toBeVisible();

    const uniqueGuest = `guest_${Date.now().toString().slice(-6)}`;
    await page.goto(`/?invite=${encodeURIComponent(inviteToken)}`);
    await expect(page.getByTestId('invite-summary-banner')).toContainText('Access: MOVIES');

    await page.getByLabel('Username').fill(uniqueGuest);
    await page.getByLabel('Display Name').fill('Guest Movies User');
    await page.getByLabel(/Password/i).fill('guestpass1234');
    await page.getByTestId('invite-signup-submit').click();

    // 4. Verify guest sees Home & Movies, does NOT see TV Shows or Server Admin Portal
    await expect(page.getByRole('button', { name: 'Movies', exact: true })).toBeVisible();
    await expect(page.getByRole('button', { name: 'TV Shows', exact: true })).toHaveCount(0);
    await expect(page.getByRole('button', { name: /server admin portal/i })).toHaveCount(0);

    // 5. Sign out guest, log back in as Admin, grant TV Shows to guest, then clean up guest user
    await page.getByRole('button', { name: /sign out/i }).click();
    await loginThroughUi(page);

    await page.getByRole('button', { name: /server admin portal/i }).click();
    await page.getByTestId('admin-tab-users-invites').click();
    await expect(page.getByTestId(`admin-user-row-${uniqueGuest}`)).toBeVisible();

    await page.getByTestId(`user-scope-${uniqueGuest}-tv_shows`).check();
    await page.getByTestId(`save-user-access-${uniqueGuest}`).click();
    await expect(page.getByRole('status')).toContainText(`Updated access permissions for ${uniqueGuest}`);

    // Clean up test user
    await page.getByTestId(`delete-user-${uniqueGuest}`).click();
    await expect(page.getByTestId(`admin-user-row-${uniqueGuest}`)).toHaveCount(0);
  });
});
