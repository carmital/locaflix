import { expect, test } from '@playwright/test';
import { ensureLibraryScanned, loginThroughUi, SERVER_URL } from './helpers.js';

test.describe('TV 10-Foot QR / 6-Digit PIN Device Pairing Approval', () => {
  test.beforeAll(async ({ request }) => {
    await ensureLibraryScanned(request);
  });

  test('should allow Web user to approve TV 6-digit PIN so TV poll receives JWT and rejects replay', async ({
    page,
    request,
  }) => {
    // 1. TV requests pairing code
    const codeRes = await request.post(`${SERVER_URL}/api/v1/auth/device-code`, {
      data: {
        platform: 'APPLE_TV',
        deviceName: 'Living Room Apple TV 4K',
      },
    });
    expect(codeRes.status()).toBe(200);
    const pairing = (await codeRes.json()) as {
      deviceCode: string;
      userCode: string;
      qrPayload: string;
    };
    expect(pairing.userCode).toMatch(/^\d{3}-\d{3}$/);

    // 2. TV polls before approval -> 202 PENDING
    const pendingPoll = await request.post(`${SERVER_URL}/api/v1/auth/device-poll`, {
      data: { deviceCode: pairing.deviceCode },
    });
    expect(pendingPoll.status()).toBe(202);

    // 3. Web user logs in, opens Pair TV modal, enters 6-digit PIN, and approves
    await loginThroughUi(page);
    await page.getByRole('button', { name: /pair tv/i }).click();
    await page.getByLabel(/6-digit tv code/i).fill(pairing.userCode);
    await page.getByRole('button', { name: /approve tv login/i }).click();
    await expect(page.getByRole('status')).toContainText('Living Room Apple TV 4K');

    // 4. TV polls -> 200 APPROVED with TV JWT + LAN/WAN URLs
    const approvedPoll = await request.post(`${SERVER_URL}/api/v1/auth/device-poll`, {
      data: { deviceCode: pairing.deviceCode },
    });
    expect(approvedPoll.status()).toBe(200);
    const approvedBody = (await approvedPoll.json()) as {
      status: string;
      accessToken: string;
      localServerUrl: string;
    };
    expect(approvedBody.status).toBe('APPROVED');
    expect(approvedBody.accessToken).toBeTruthy();
    expect(approvedBody.localServerUrl).toContain('18080');

    // 5. Replay attempt rejected (single-use consumption)
    const replayPoll = await request.post(`${SERVER_URL}/api/v1/auth/device-poll`, {
      data: { deviceCode: pairing.deviceCode },
    });
    expect(replayPoll.status()).toBe(404);
  });
});
