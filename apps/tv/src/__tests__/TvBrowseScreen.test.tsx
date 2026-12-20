import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen } from '@testing-library/react';
import {
  LocaflixApiClient,
  useAuthStore,
  useConnectionStore,
  type MediaItem,
} from '@locaflix/core-sdk';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { TvBrowseScreen } from '../screens/TvBrowseScreen.js';

const BASE_URL = 'http://192.168.1.50:8080';
const server = setupServer();

const MOVIE_A: MediaItem = {
  id: 1,
  title: 'Dune Part Two',
  mediaType: 'MOVIE',
  releaseYear: 2024,
  overview: 'Paul Atreides unites with the Fremen.',
  ageRating: 'PG-13',
  genres: ['Sci-Fi'],
  posterUrl: '/api/v1/media/1/poster',
  backdropUrl: '/api/v1/media/1/backdrop',
  containerFormat: 'mkv',
  durationSeconds: 9960,
  width: 3840,
  height: 2160,
  videoCodec: 'hevc',
  hdrFormat: 'HDR10',
  audioCodec: 'eac3',
  audioChannels: 6,
  resolutionBadge: '4K HDR',
  streamingMode: 'DIRECT_STREAM_REMUX',
  streamUrl: '/api/v1/media/1/hls/master.m3u8',
  subtitles: [],
  resumePositionSeconds: 1500,
  lastClientPlatform: 'APPLE_TV',
  seasonNumber: null,
  episodeNumber: null,
  seriesId: null,
};

const EPISODE_B: MediaItem = {
  id: 2,
  title: 'Andor — Reckoning',
  mediaType: 'EPISODE',
  releaseYear: 2022,
  overview: 'Cassian makes a fateful escape.',
  ageRating: 'TV-14',
  genres: ['Sci-Fi'],
  posterUrl: '/api/v1/media/2/poster',
  backdropUrl: '/api/v1/media/2/backdrop',
  containerFormat: 'mp4',
  durationSeconds: 2600,
  width: 1920,
  height: 1080,
  videoCodec: 'h264',
  hdrFormat: 'SDR',
  audioCodec: 'aac',
  audioChannels: 2,
  resolutionBadge: '1080p',
  streamingMode: 'DIRECT_PLAY',
  streamUrl: '/api/v1/media/2/stream',
  subtitles: [],
  resumePositionSeconds: null,
  lastClientPlatform: null,
  seasonNumber: 1,
  episodeNumber: 3,
  seriesId: 10,
};

beforeAll(() => {
  server.listen({ onUnhandledRequest: 'error' });
});

afterEach(() => {
  server.resetHandlers();
});

afterAll(() => {
  server.close();
});

describe('TvBrowseScreen', () => {
  beforeEach(async () => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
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

  it('should update TvHeroSpotlight when D-pad focus moves across cards and filter via TvSidebar', async () => {
    // Arrange
    server.use(
      http.get(`${BASE_URL}/api/v1/library/sections`, () =>
        HttpResponse.json({
          featuredHero: MOVIE_A,
          continueWatching: [MOVIE_A],
          rows: [
            { id: 'movies', title: 'Movies', items: [MOVIE_A] },
            { id: 'series', title: 'TV Series', items: [EPISODE_B] },
          ],
        }),
      ),
    );

    const apiClient = new LocaflixApiClient({
      platform: 'APPLE_TV',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'tv-jwt',
      getRefreshToken: () => 'tv-refresh',
    });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const onSelectMedia = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <TvBrowseScreen
          apiClient={apiClient}
          onSelectMedia={onSelectMedia}
          onSignOut={vi.fn()}
        />
      </QueryClientProvider>,
    );

    // Wait for catalog render
    expect(await screen.findByTestId('tv-hero-title')).toHaveTextContent('Dune Part Two');
    expect(screen.getByTestId('tv-rail-guide-continue-watching')).toBeInTheDocument();

    // Act: Move D-pad focus to Episode B card -> hero spotlight updates dynamically
    const episodeCard = screen.getByTestId('tv-card-2');
    fireEvent.focus(episodeCard);
    expect(screen.getByTestId('tv-hero-title')).toHaveTextContent('Andor — Reckoning');

    // Act: Switch sidebar to Series -> Movies rail hidden, Episode card still selectable
    fireEvent.click(screen.getByTestId('tv-nav-series'));
    expect(screen.queryByTestId('tv-rail-movies')).not.toBeInTheDocument();
    expect(screen.getByTestId('tv-rail-series')).toBeInTheDocument();

    // Act: Select card -> invokes onSelectMedia
    fireEvent.click(screen.getByTestId('tv-card-2'));
    expect(onSelectMedia).toHaveBeenCalledWith(EPISODE_B);
  });
});
