// @vitest-environment jsdom
import { createElement, type ReactNode } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, renderHook, waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, describe, expect, it } from 'vitest';
import { useCatalogSections } from '../hooks/useCatalog.js';
import {
  useActivateDeviceCode,
  useDevicePairingPoll,
  useInitiateDeviceCode,
} from '../hooks/useDevicePairing.js';
import { usePlaybackHeartbeat } from '../hooks/usePlaybackHeartbeat.js';
import { LocaflixApiClient } from '../network/apiClient.js';
import type { MediaItem, PlaybackHeartbeatRequest } from '../types/api.js';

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

function createWrapper(queryClient: QueryClient): ({ children }: { children: ReactNode }) => ReactNode {
  return function Wrapper({ children }: { children: ReactNode }): ReactNode {
    return createElement(QueryClientProvider, { client: queryClient }, children);
  };
}

describe('core-sdk cross-device sync & TV pairing (MSW Integration)', () => {
  it('should sync playback heartbeat from APPLE_TV and invalidate Continue Watching for WEB', async () => {
    // Arrange
    let persistedPosition = 0;
    let persistedPlatform: 'APPLE_TV' | 'WEB' = 'APPLE_TV';
    const recordedRequests: PlaybackHeartbeatRequest[] = [];

    const buildMedia = (): MediaItem => ({
      id: 77,
      mediaType: 'MOVIE',
      title: 'Interstellar',
      overview: 'Space exploration',
      containerFormat: 'mp4',
      videoCodec: 'h264',
      hdrFormat: 'SDR',
      audioCodec: 'aac',
      audioChannels: 6,
      width: 1920,
      height: 1080,
      resolutionBadge: '1080p',
      durationSeconds: 3600,
      releaseYear: 2014,
      ageRating: 'PG-13',
      genres: ['Sci-Fi'],
      posterUrl: '/api/v1/media/77/artwork/poster',
      backdropUrl: '/api/v1/media/77/artwork/backdrop',
      streamingMode: 'DIRECT_PLAY',
      streamUrl: '/api/v1/media/77/stream',
      subtitles: [],
      resumePositionSeconds: persistedPosition > 0 ? persistedPosition : null,
      lastClientPlatform: persistedPosition > 0 ? persistedPlatform : null,
      seriesId: null,
      seasonNumber: null,
      episodeNumber: null,
    });

    server.use(
      http.get(`${BASE_URL}/api/v1/library/sections`, () =>
        HttpResponse.json({
          featuredHero: buildMedia(),
          continueWatching: persistedPosition > 0 ? [buildMedia()] : [],
          rows: [],
        }),
      ),
      http.post(`${BASE_URL}/api/v1/playback/progress`, async ({ request }) => {
        const body = (await request.json()) as PlaybackHeartbeatRequest;
        recordedRequests.push(body);
        persistedPosition = body.positionSeconds;
        const headerPlatform = request.headers.get('X-Locaflix-Client-Platform');
        persistedPlatform = headerPlatform === 'APPLE_TV' ? 'APPLE_TV' : 'WEB';
        return HttpResponse.json({
          mediaId: body.mediaId,
          positionSeconds: body.positionSeconds,
          durationSeconds: body.durationSeconds,
          progressPercent: (body.positionSeconds / body.durationSeconds) * 100,
          completed: false,
          lastClientPlatform: persistedPlatform,
          updatedAt: '2026-12-20T00:00:00Z',
          nextEpisodeMediaId: null,
        });
      }),
    );

    const queryClient = new QueryClient({
      defaultOptions: { queries: { retry: false } },
    });
    const wrapper = createWrapper(queryClient);

    const appleTvClient = new LocaflixApiClient({
      platform: 'APPLE_TV',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'jwt-tv',
      getRefreshToken: () => null,
    });

    const webClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'jwt-web',
      getRefreshToken: () => null,
    });

    // Act 1: Web loads catalog initially (empty Continue Watching)
    const { result: catalogResult } = renderHook(
      () => useCatalogSections(webClient),
      { wrapper },
    );
    await waitFor(() => {
      expect(catalogResult.current.isSuccess).toBe(true);
    });
    expect(catalogResult.current.data?.continueWatching).toHaveLength(0);

    // Act 2: Apple TV guards NaN/0 duration, then flushes valid position 1425s
    const { result: heartbeatResult } = renderHook(
      () =>
        usePlaybackHeartbeat(appleTvClient, {
          mediaId: 77,
          isPlaying: false,
          getPositionSeconds: () => 1425,
          getDurationSeconds: () => 3600,
        }),
      { wrapper },
    );

    await act(async () => {
      const skippedNaN = await heartbeatResult.current.flushHeartbeat(Number.NaN, 3600);
      const skippedZeroDuration = await heartbeatResult.current.flushHeartbeat(10, 0);
      expect(skippedNaN).toBeNull();
      expect(skippedZeroDuration).toBeNull();
      await heartbeatResult.current.flushHeartbeat(1425, 3600);
    });

    // Assert: Catalog cache invalidated and Web now sees Continue Watching at 1425s from APPLE_TV
    await waitFor(() => {
      expect(catalogResult.current.data?.continueWatching).toHaveLength(1);
    });
    expect(recordedRequests).toHaveLength(1);
    expect(catalogResult.current.data?.continueWatching[0]?.resumePositionSeconds).toBe(1425);
    expect(catalogResult.current.data?.continueWatching[0]?.lastClientPlatform).toBe('APPLE_TV');
  });

  it('should complete TV device pairing lifecycle across initiate, activate, and poll hooks', async () => {
    // Arrange
    let approved = false;

    server.use(
      http.post(`${BASE_URL}/api/v1/auth/device-code`, () =>
        HttpResponse.json({
          deviceCode: 'secret-device-code',
          userCode: '842-910',
          qrPayload: 'locaflix://pair?code=842910',
          expiresInSeconds: 300,
          pollIntervalSeconds: 1,
        }),
      ),
      http.post(`${BASE_URL}/api/v1/auth/device-activate`, () => {
        approved = true;
        return HttpResponse.json({
          pairedDeviceName: 'Living Room Apple TV',
          clientPlatform: 'APPLE_TV',
          approvedAt: '2026-12-20T00:01:00Z',
        });
      }),
      http.post(`${BASE_URL}/api/v1/auth/device-poll`, () => {
        if (!approved) {
          return HttpResponse.json(
            {
              status: 'PENDING',
              accessToken: null,
              refreshToken: null,
              expiresInSeconds: null,
              user: null,
              localServerUrl: null,
              remoteServerUrl: null,
            },
            { status: 202 },
          );
        }
        return HttpResponse.json({
          status: 'APPROVED',
          accessToken: 'tv-jwt-token',
          refreshToken: 'tv-refresh-token',
          expiresInSeconds: 2592000,
          user: { id: 1, username: 'admin', displayName: 'Admin', role: 'ADMIN' },
          localServerUrl: BASE_URL,
          remoteServerUrl: 'https://stream.locaflix.example',
        });
      }),
    );

    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const wrapper = createWrapper(queryClient);

    const tvClient = new LocaflixApiClient({
      platform: 'APPLE_TV',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => null,
      getRefreshToken: () => null,
    });
    const webClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'web-jwt',
      getRefreshToken: () => null,
    });

    const { result: initHook } = renderHook(() => useInitiateDeviceCode(tvClient), { wrapper });
    const { result: activateHook } = renderHook(() => useActivateDeviceCode(webClient), { wrapper });

    // Act 1: TV initiates pairing code
    let deviceCode = '';
    await act(async () => {
      const code = await initHook.current.mutateAsync({
        platform: 'APPLE_TV',
        deviceName: 'Living Room Apple TV',
      });
      deviceCode = code.deviceCode;
      expect(code.userCode).toBe('842-910');
    });

    // Act 2: TV polls -> initially PENDING
    const { result: pollHook } = renderHook(
      () => useDevicePairingPoll(tvClient, deviceCode, 50),
      { wrapper },
    );
    await waitFor(() => {
      expect(pollHook.current.data?.status).toBe('PENDING');
    });

    // Act 3: Web user approves 6-digit PIN
    await act(async () => {
      await activateHook.current.mutateAsync({ userCode: '842-910' });
    });

    // Assert: TV poll transitions to APPROVED with TV JWT
    await waitFor(() => {
      expect(pollHook.current.data?.status).toBe('APPROVED');
    });
    expect(pollHook.current.data?.accessToken).toBe('tv-jwt-token');
  });
});
