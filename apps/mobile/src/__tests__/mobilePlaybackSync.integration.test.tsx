import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import {
  HEADER_CLIENT_PLATFORM,
  LocaflixApiClient,
  useAuthStore,
  useConnectionStore,
  usePlayerStore,
  type MediaItem,
} from '@locaflix/core-sdk';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { MobilePlayerScreen } from '../screens/MobilePlayerScreen.js';
import { mockVideoRecorder, resetMockVideoRecorder } from './mocks/reactNativeVideoMock.js';

const BASE_URL = 'http://192.168.1.50:8080';
const server = setupServer();

beforeAll(() => {
  server.listen({ onUnhandledRequest: 'error' });
});

afterEach(() => {
  server.resetHandlers();
});

afterAll(() => {
  server.close();
});

const MOBILE_MEDIA: MediaItem = {
  id: 42,
  mediaType: 'MOVIE',
  title: 'Blade Runner 2049',
  overview: 'Officer K uncovers a secret.',
  containerFormat: 'mp4',
  videoCodec: 'h264',
  hdrFormat: 'SDR',
  audioCodec: 'aac',
  audioChannels: 6,
  width: 1920,
  height: 1080,
  resolutionBadge: '1080p',
  durationSeconds: 600,
  releaseYear: 2017,
  ageRating: 'R',
  genres: ['Sci-Fi'],
  posterUrl: null,
  backdropUrl: null,
  streamingMode: 'DIRECT_PLAY',
  streamUrl: '/api/v1/media/42/stream',
  subtitles: [],
  resumePositionSeconds: null,
  lastClientPlatform: null,
  seriesId: null,
  seasonNumber: null,
  episodeNumber: null,
};

describe('Mobile Playback Sync (MSW Integration)', () => {
  beforeEach(async () => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    usePlayerStore.getState().reset();
    resetMockVideoRecorder();
    await useConnectionStore.getState().setEndpoints({
      localAddress: BASE_URL,
      remoteAddress: BASE_URL,
    });
    await useAuthStore.getState().setSession({
      accessToken: 'ios-jwt-42',
      refreshToken: 'ios-refresh-42',
      expiresInSeconds: 3600,
      user: { id: 1, username: 'admin', displayName: 'Admin', role: 'ADMIN' },
    });
  });

  it('should issue streamToken with IOS header and flush playback progress to server on pause/close', async () => {
    // Arrange
    let capturedPlatform: string | null = null;
    const recordedPositions: number[] = [];

    server.use(
      http.post(`${BASE_URL}/api/v1/auth/stream-token`, ({ request }) => {
        capturedPlatform = request.headers.get(HEADER_CLIENT_PLATFORM);
        return HttpResponse.json({
          streamToken: 'msw-tok-42',
          expiresAt: '2026-12-20T06:00:00Z',
        });
      }),
      http.post(`${BASE_URL}/api/v1/playback/progress`, async ({ request }) => {
        const body = (await request.json()) as {
          mediaId: number;
          positionSeconds: number;
          durationSeconds: number;
        };
        recordedPositions.push(body.positionSeconds);
        return HttpResponse.json({
          mediaId: body.mediaId,
          positionSeconds: body.positionSeconds,
          durationSeconds: body.durationSeconds,
          progressPercent: (body.positionSeconds / body.durationSeconds) * 100,
          completed: false,
          lastClientPlatform: 'IOS',
          updatedAt: '2026-12-20T00:00:00Z',
          nextEpisodeMediaId: null,
        });
      }),
    );

    const apiClient = new LocaflixApiClient({
      platform: 'IOS',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => useAuthStore.getState().accessToken,
      getRefreshToken: () => useAuthStore.getState().refreshToken,
    });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const onClose = vi.fn();

    const { unmount } = render(
      <QueryClientProvider client={queryClient}>
        <MobilePlayerScreen item={MOBILE_MEDIA} apiClient={apiClient} onClose={onClose} />
      </QueryClientProvider>,
    );

    // Wait for stream token & video mount
    const videoEl = await screen.findByTestId('mobile-rn-video');
    expect(videoEl).toHaveAttribute(
      'data-source-uri',
      `${BASE_URL}/api/v1/media/42/stream?streamToken=msw-tok-42`,
    );
    expect(capturedPlatform).toBe('IOS');

    // Simulate playback progress to 245s, then pause & close
    act(() => {
      mockVideoRecorder.lastProps?.onLoad?.({ duration: 600, currentTime: 0 });
      mockVideoRecorder.lastProps?.onProgress?.({
        currentTime: 245,
        playableDuration: 300,
        seekableDuration: 600,
      });
    });

    fireEvent.click(screen.getByTestId('mobile-player-close'));
    unmount();

    // Assert server received exact 245s progress update
    await waitFor(() => {
      expect(recordedPositions).toContain(245);
    });
    expect(onClose).toHaveBeenCalledTimes(1);
  });
});
