import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import {
  LocaflixApiClient,
  useAuthStore,
  useConnectionStore,
  usePlayerStore,
  type MediaItem,
} from '@locaflix/core-sdk';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  emitMockTvRemoteEvent,
  resetMockTvEventHandlers,
} from './mocks/reactNativeTvMock.js';
import {
  mockTvVideoRecorder,
  resetMockTvVideoRecorder,
} from './mocks/reactNativeVideoMock.js';
import { TvPlayerScreen } from '../screens/TvPlayerScreen.js';

const BASE_URL = 'http://192.168.1.50:8080';
const server = setupServer();

const REMUX_4K_ITEM: MediaItem = {
  id: 42,
  title: 'Blade Runner 2049',
  mediaType: 'MOVIE',
  releaseYear: 2017,
  overview: 'A young blade runner unearths a long-buried secret.',
  ageRating: 'R',
  genres: ['Sci-Fi'],
  posterUrl: '/api/v1/media/42/poster',
  backdropUrl: '/api/v1/media/42/backdrop',
  containerFormat: 'mkv',
  durationSeconds: 9840,
  width: 3840,
  height: 2160,
  videoCodec: 'hevc',
  hdrFormat: 'HDR10',
  audioCodec: 'eac3',
  audioChannels: 6,
  resolutionBadge: '4K HDR',
  streamingMode: 'DIRECT_STREAM_REMUX',
  streamUrl: '/api/v1/media/42/hls/master.m3u8',
  subtitles: [
    { id: 1, streamIndex: 0, languageCode: 'en', label: 'English', embedded: false },
    { id: 2, streamIndex: 1, languageCode: 'es', label: 'Spanish', embedded: false },
  ],
  resumePositionSeconds: 1500,
  lastClientPlatform: 'APPLE_TV',
  seasonNumber: null,
  episodeNumber: null,
  seriesId: null,
};

beforeAll(() => {
  server.listen({ onUnhandledRequest: 'error' });
});

afterEach(() => {
  server.resetHandlers();
  resetMockTvEventHandlers();
  resetMockTvVideoRecorder();
});

afterAll(() => {
  server.close();
});

describe('TvPlayerScreen', () => {
  beforeEach(async () => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    usePlayerStore.getState().closePlayer();
    await useConnectionStore.getState().setEndpoints({
      localAddress: BASE_URL,
      remoteAddress: BASE_URL,
    });
    await useAuthStore.getState().setSession({
      accessToken: 'tv-jwt',
      refreshToken: 'tv-refresh',
      expiresInSeconds: 3600,
      user: { id: 1, username: 'livingroom', displayName: 'Living Room', role: 'MEMBER' },
    });
  });

  it('should mount HLS remux URL with scoped streamToken, handle remote keys, switch subtitles, and flush heartbeat on Menu exit', async () => {
    // Arrange
    const heartbeats: Array<{ mediaId: number; positionSeconds: number; durationSeconds: number }> = [];

    server.use(
      http.post(`${BASE_URL}/api/v1/auth/stream-token`, () =>
        HttpResponse.json({
          streamToken: 'scoped-tv-stream-tok',
          expiresAt: '2026-12-21T06:00:00Z',
        }),
      ),
      http.post(`${BASE_URL}/api/v1/playback/progress`, async ({ request }) => {
        const body = (await request.json()) as {
          mediaId: number;
          positionSeconds: number;
          durationSeconds: number;
        };
        heartbeats.push(body);
        return HttpResponse.json({
          mediaId: body.mediaId,
          positionSeconds: body.positionSeconds,
          durationSeconds: body.durationSeconds,
          progressPercent: (body.positionSeconds / body.durationSeconds) * 100,
          completed: false,
          lastClientPlatform: 'APPLE_TV',
          updatedAt: '2026-12-21T00:00:00Z',
          nextEpisodeMediaId: null,
        });
      }),
    );

    const apiClient = new LocaflixApiClient({
      platform: 'APPLE_TV',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'tv-jwt',
      getRefreshToken: () => 'tv-refresh',
    });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const onClose = vi.fn();

    const { unmount } = render(
      <QueryClientProvider client={queryClient}>
        <TvPlayerScreen
          item={REMUX_4K_ITEM}
          apiClient={apiClient}
          onClose={onClose}
        />
      </QueryClientProvider>,
    );

    // Assert: Video mounts with fMP4 HLS master playlist + scoped streamToken (never JWT!)
    const videoEl = await screen.findByTestId('tv-video-engine');
    expect(videoEl).toHaveAttribute(
      'data-source-uri',
      `${BASE_URL}/api/v1/media/42/hls/master.m3u8?streamToken=scoped-tv-stream-tok`,
    );
    expect(videoEl).toHaveAttribute('data-source-type', 'm3u8');

    // Act: Hardware remote fastForward (+30s from 1500s -> 1530s)
    act(() => {
      emitMockTvRemoteEvent('fastForward');
    });
    expect(mockTvVideoRecorder.lastSeekTime).toBe(1530);

    // Act: Hardware remote playPause -> pauses playback & flushes heartbeat
    act(() => {
      emitMockTvRemoteEvent('playPause');
    });
    expect(screen.getByTestId('tv-player-state')).toHaveTextContent('Paused');

    // Act: Hardware remote 'up' -> opens subtitle sheet, select Spanish track
    act(() => {
      emitMockTvRemoteEvent('up');
    });
    expect(screen.getByTestId('tv-player-subtitle-overlay')).toBeInTheDocument();
    fireEvent.click(screen.getByTestId('tv-player-sub-1'));
    expect(screen.getByTestId('tv-video-engine')).toHaveAttribute(
      'data-selected-text-track',
      'index:1',
    );

    // Act: Hardware remote 'menu' -> exits player & flushes heartbeat
    act(() => {
      emitMockTvRemoteEvent('menu');
    });

    await waitFor(() => {
      expect(onClose).toHaveBeenCalledTimes(1);
      expect(heartbeats.length).toBeGreaterThanOrEqual(2);
      expect(heartbeats[heartbeats.length - 1]?.positionSeconds).toBe(1530);
    });

    unmount();
  });
});
