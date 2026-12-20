import { expect, test } from '@playwright/test';
import {
  ensureLibraryScanned,
  getAdminAccessToken,
  loginThroughUi,
  SERVER_URL,
} from './helpers.js';

test.describe('Playback Progress & Continue Watching Resume', () => {
  test.beforeAll(async ({ request }) => {
    await ensureLibraryScanned(request);
  });

  test('should persist playback progress on seek/close and display Continue Watching resume card', async ({
    page,
    request,
  }) => {
    await loginThroughUi(page);

    // Open DirectPlay Demo in VideoPlayerModal
    await page.getByRole('button', { name: 'Play DirectPlay Demo' }).first().click();
    await expect(page.getByTestId('locaflix-video-element')).toBeVisible();

    // Check if the server probed real duration (> 0 via FFmpeg); if so, seek via player UI
    const accessToken = await getAdminAccessToken(request);
    const sectionsRes = await request.get(`${SERVER_URL}/api/v1/library/sections`, {
      headers: { Authorization: `Bearer ${accessToken}` },
    });
    const sections = (await sectionsRes.json()) as {
      rows: Array<{ items: Array<{ id: number; title: string; durationSeconds: number }> }>;
    };
    const directPlayItem = sections.rows
      .flatMap((row) => row.items)
      .find((item) => item.title === 'DirectPlay Demo');
    expect(directPlayItem).toBeDefined();

    if (directPlayItem && directPlayItem.durationSeconds > 0) {
      // Wait for real video metadata to load before seeking +10s
      await page.waitForFunction(() => {
        const video = document.querySelector<HTMLVideoElement>('[data-testid="locaflix-video-element"]');
        return video !== null && video.readyState >= 1;
      });
      const progressPromise = page.waitForResponse(
        (res) => res.url().includes('/api/v1/playback/progress') && res.status() === 200,
      );
      await page.getByRole('button', { name: /forward 10 seconds/i }).click();
      await progressPromise;
    } else if (directPlayItem) {
      // Synthetic fallback fixture (no local FFprobe): persist progress via live heartbeat API
      const hbRes = await request.post(`${SERVER_URL}/api/v1/playback/progress`, {
        headers: {
          Authorization: `Bearer ${accessToken}`,
          'X-Locaflix-Client-Platform': 'WEB',
        },
        data: {
          mediaId: directPlayItem.id,
          positionSeconds: 120,
          durationSeconds: 600,
        },
      });
      expect(hbRes.ok()).toBe(true);
    }

    await page.getByRole('button', { name: /close player/i }).click();

    // Reload and verify Continue Watching section shows the resumed item
    await page.reload();
    await expect(page.getByRole('heading', { name: 'Continue Watching' })).toBeVisible();
    if (directPlayItem) {
      await expect(page.getByTestId(`media-progress-${directPlayItem.id}`)).toBeVisible();
    }
  });
});
