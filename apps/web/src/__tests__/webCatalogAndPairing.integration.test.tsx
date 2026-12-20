import { QueryClient } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { LocaflixApiClient, useAuthStore, useConnectionStore } from '@locaflix/core-sdk';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it } from 'vitest';
import { App } from '../App.js';

const BASE_URL = 'http://localhost:8080';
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

describe('Web Catalog & TV Pairing (MSW Integration)', () => {
  beforeEach(async () => {
    window.localStorage.clear();
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    await useConnectionStore.getState().setEndpoints({
      localAddress: BASE_URL,
      remoteAddress: BASE_URL,
    });
    await useAuthStore.getState().setSession({
      accessToken: 'web-jwt',
      refreshToken: 'web-refresh',
      expiresInSeconds: 3600,
      user: { id: 1, username: 'admin', displayName: 'Locaflix Admin', role: 'ADMIN' },
    });
  });

  it('should browse catalog, inspect media diagnostics modal, and approve TV 6-digit pairing PIN', async () => {
    // Arrange
    const user = userEvent.setup();
    let activatedCode: string | null = null;

    server.use(
      http.get(`${BASE_URL}/api/v1/health`, () =>
        HttpResponse.json({
          status: 'UP',
          serverName: 'Test Home Server',
          version: '0.1.0',
          serverTime: '2026-12-20T00:00:00Z',
          virtualThreadsActive: true,
        }),
      ),
      http.get(`${BASE_URL}/api/v1/library/sections`, () =>
        HttpResponse.json({
          featuredHero: {
            id: 1,
            mediaType: 'MOVIE',
            title: 'Blade Runner 2049',
            overview: 'A young blade runner discovers a long-buried secret.',
            containerFormat: 'mp4',
            videoCodec: 'h264',
            hdrFormat: 'SDR',
            audioCodec: 'aac',
            audioChannels: 6,
            width: 1920,
            height: 1080,
            resolutionBadge: '1080p',
            durationSeconds: 9840,
            releaseYear: 2017,
            ageRating: 'R',
            genres: ['Sci-Fi'],
            posterUrl: null,
            backdropUrl: null,
            streamingMode: 'DIRECT_PLAY',
            streamUrl: '/api/v1/media/1/stream',
            subtitles: [],
            resumePositionSeconds: null,
            lastClientPlatform: null,
            seriesId: null,
            seasonNumber: null,
            episodeNumber: null,
          },
          continueWatching: [],
          rows: [
            {
              id: 'movies',
              title: 'Movies',
              items: [
                {
                  id: 1,
                  mediaType: 'MOVIE',
                  title: 'Blade Runner 2049',
                  overview: 'A young blade runner discovers a long-buried secret.',
                  containerFormat: 'mp4',
                  videoCodec: 'h264',
                  hdrFormat: 'SDR',
                  audioCodec: 'aac',
                  audioChannels: 6,
                  width: 1920,
                  height: 1080,
                  resolutionBadge: '1080p',
                  durationSeconds: 9840,
                  releaseYear: 2017,
                  ageRating: 'R',
                  genres: ['Sci-Fi'],
                  posterUrl: null,
                  backdropUrl: null,
                  streamingMode: 'DIRECT_PLAY',
                  streamUrl: '/api/v1/media/1/stream',
                  subtitles: [],
                  resumePositionSeconds: null,
                  lastClientPlatform: null,
                  seriesId: null,
                  seasonNumber: null,
                  episodeNumber: null,
                },
              ],
            },
          ],
        }),
      ),
      http.post(`${BASE_URL}/api/v1/auth/device-activate`, async ({ request }) => {
        const body = (await request.json()) as { userCode: string };
        activatedCode = body.userCode;
        return HttpResponse.json({
          pairedDeviceName: 'Living Room Shield TV',
          clientPlatform: 'ANDROID_TV',
          approvedAt: '2026-12-20T00:00:00Z',
        });
      }),
    );

    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => useAuthStore.getState().accessToken,
      getRefreshToken: () => useAuthStore.getState().refreshToken,
    });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });

    render(<App apiClient={apiClient} queryClient={queryClient} />);

    // Act 1: wait for catalog hero & open More Info
    const moreInfoButton = await screen.findByRole('button', { name: /more info/i });
    await user.click(moreInfoButton);
    expect(await screen.findByText(/stream diagnostics/i)).toBeInTheDocument();

    // Close detail modal
    await user.click(screen.getByRole('button', { name: /close details/i }));

    // Act 2: open Pair TV modal and approve 6-digit PIN
    await user.click(screen.getByRole('button', { name: /pair tv/i }));
    await user.type(screen.getByLabelText(/6-digit tv code/i), '731409');
    await user.click(screen.getByRole('button', { name: /approve tv login/i }));

    // Assert
    await waitFor(() => {
      expect(screen.getByRole('status')).toHaveTextContent('Living Room Shield TV');
    });
    expect(activatedCode).toBe('731-409');
  });

  it('should switch cleanly between Home, Movies, and TV Shows views', async () => {
    // Arrange
    const user = userEvent.setup();
    const movieItem = {
      id: 1,
      mediaType: 'MOVIE',
      title: 'Blade Runner 2049',
      overview: 'A young blade runner discovers a long-buried secret.',
      containerFormat: 'mp4',
      videoCodec: 'h264',
      hdrFormat: 'SDR',
      audioCodec: 'aac',
      audioChannels: 6,
      width: 1920,
      height: 1080,
      resolutionBadge: '1080p',
      durationSeconds: 9840,
      releaseYear: 2017,
      ageRating: 'R',
      genres: ['Sci-Fi'],
      posterUrl: null,
      backdropUrl: null,
      streamingMode: 'DIRECT_PLAY',
      streamUrl: '/api/v1/media/1/stream',
      subtitles: [],
      resumePositionSeconds: 120,
      lastClientPlatform: 'WEB',
      seriesId: null,
      seasonNumber: null,
      episodeNumber: null,
    };
    const episodeItem = {
      ...movieItem,
      id: 2,
      mediaType: 'EPISODE',
      title: 'Good News About Hell',
      overview: 'Mark leads a team of office workers.',
      streamUrl: '/api/v1/media/2/stream',
      resumePositionSeconds: null,
      seriesId: 10,
      seasonNumber: 1,
      episodeNumber: 1,
    };

    server.use(
      http.get(`${BASE_URL}/api/v1/health`, () =>
        HttpResponse.json({
          status: 'UP',
          serverName: 'Test Home Server',
          version: '0.1.0',
          serverTime: '2026-12-20T00:00:00Z',
          virtualThreadsActive: true,
        }),
      ),
      http.get(`${BASE_URL}/api/v1/library/sections`, () =>
        HttpResponse.json({
          featuredHero: movieItem,
          continueWatching: [movieItem],
          rows: [
            { id: 'movies', title: 'Movies', items: [movieItem] },
            { id: 'series', title: 'TV Shows & Episodes', items: [episodeItem] },
          ],
        }),
      ),
    );

    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => useAuthStore.getState().accessToken,
      getRefreshToken: () => useAuthStore.getState().refreshToken,
    });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });

    render(<App apiClient={apiClient} queryClient={queryClient} />);

    // Home view shows HeroBanner + both Movies and Episodes
    expect(await screen.findByRole('button', { name: /more info/i })).toBeInTheDocument();
    expect(screen.getByText('Good News About Hell')).toBeInTheDocument();

    // Act 1: switch to Movies
    await user.click(screen.getByRole('button', { name: /^Movies$/i }));
    expect(screen.getByTestId('category-header')).toHaveTextContent('Movies');
    expect(screen.getByTestId('category-header')).toHaveTextContent('1 movie in your library');
    expect(screen.queryByRole('button', { name: /more info/i })).not.toBeInTheDocument();
    expect(screen.queryByText('Good News About Hell')).not.toBeInTheDocument();

    // Act 2: switch to TV Shows
    await user.click(screen.getByRole('button', { name: /^TV Shows$/i }));
    expect(screen.getByTestId('category-header')).toHaveTextContent('TV Shows');
    expect(screen.getByTestId('category-header')).toHaveTextContent('1 episode in your library');
    expect(screen.getByText('Good News About Hell')).toBeInTheDocument();
    expect(screen.queryByText('Blade Runner 2049')).not.toBeInTheDocument();

    // Act 3: switch back to Home
    await user.click(screen.getByRole('button', { name: /^Home$/i }));
    expect(screen.getByRole('button', { name: /more info/i })).toBeInTheDocument();
    expect(screen.queryByTestId('category-header')).not.toBeInTheDocument();
  });
});
