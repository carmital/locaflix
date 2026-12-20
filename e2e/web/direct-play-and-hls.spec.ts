import { expect, test } from '@playwright/test';
import { ensureLibraryScanned, loginThroughUi } from './helpers.js';

test.describe('Direct Play (HTTP 206), HLS (.m3u8), Subtitles & Storyboard Preview', () => {
  test.beforeAll(async ({ request }) => {
    await ensureLibraryScanned(request);
  });

  test('should stream MP4 via HTTP 206 Direct Play with streamToken, toggle WebVTT subtitles, preview storyboard, and request HLS .m3u8 for MKV', async ({
    page,
  }) => {
    await loginThroughUi(page);

    // 1. Direct Play MP4: capture HTTP 206 response & storyboard.vtt
    const directPlayResponsePromise = page.waitForResponse(
      (res) => res.url().includes('/stream?streamToken=') && res.status() === 206,
    );
    const storyboardVttPromise = page.waitForResponse(
      (res) => res.url().includes('/storyboard.vtt?streamToken=') && res.status() === 200,
    );

    await page.getByRole('button', { name: 'Play DirectPlay Demo' }).first().click();
    await expect(page.getByTestId('locaflix-video-element')).toBeVisible();

    const directPlayRes = await directPlayResponsePromise;
    expect(directPlayRes.status()).toBe(206);
    expect(directPlayRes.headers()['accept-ranges']).toBe('bytes');

    const vttRes = await storyboardVttPromise;
    expect(vttRes.headers()['content-type']).toContain('text/vtt');
    expect(await vttRes.text()).toContain('#xywh=');

    // 2. Toggle WebVTT subtitle track and verify server WebVTT conversion endpoint
    await page.getByRole('button', { name: /^subtitles$/i }).click();
    await page.getByRole('menuitemradio', { name: /EN \(SRT\)/i }).click();
    const trackSrc = await page.locator('video track').first().getAttribute('src');
    expect(trackSrc).toContain('/subtitles/');
    expect(trackSrc).toContain('streamToken=');
    if (trackSrc) {
      const subRes = await page.request.get(trackSrc);
      expect(subRes.status()).toBe(200);
      expect(subRes.headers()['content-type']).toContain('text/vtt');
      expect(await subRes.text()).toContain('Welcome to Locaflix E2E Cinema.');
    }

    // 3. Hover StoryboardScrubber to render floating thumbnail preview
    const scrubTrack = page.getByTestId('storyboard-scrub-track');
    const box = await scrubTrack.boundingBox();
    expect(box).not.toBeNull();
    if (box) {
      await page.mouse.move(box.x + box.width * 0.5, box.y + box.height / 2);
      await expect(page.getByTestId('storyboard-preview')).toBeVisible();
    }

    // Close Direct Play modal
    await page.getByRole('button', { name: /close player/i }).click();
    await expect(page.getByTestId('locaflix-video-element')).toBeHidden();

    // 4. HLS playback on HEVC MKV: verify master.m3u8 request with streamToken
    const hlsMasterPromise = page.waitForResponse(
      (res) => res.url().includes('/hls/master.m3u8') && res.url().includes('streamToken='),
    );
    await page.getByRole('button', { name: 'Play Remux HLS Demo' }).first().click();
    const hlsRes = await hlsMasterPromise;
    expect(hlsRes.status()).toBe(200);
    expect(hlsRes.headers()['content-type']).toContain('application/vnd.apple.mpegurl');
    expect(await hlsRes.text()).toContain('#EXTM3U');

    await page.getByRole('button', { name: /close player/i }).click();
  });
});
