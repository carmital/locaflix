import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import {
  LocaflixApiClient,
  useConnectionStore,
  type CatalogSectionsResponse,
  type MediaItem,
} from '@locaflix/core-sdk';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MobileHomeScreen } from '../screens/MobileHomeScreen.js';

const MOVIE_ITEM: MediaItem = {
  id: 1,
  mediaType: 'MOVIE',
  title: 'Dune: Part Two',
  overview: 'Paul Atreides unites with the Fremen.',
  containerFormat: 'mp4',
  videoCodec: 'h264',
  hdrFormat: 'HDR10',
  audioCodec: 'aac',
  audioChannels: 6,
  width: 3840,
  height: 2160,
  resolutionBadge: '4K Ultra HD',
  durationSeconds: 6000,
  releaseYear: 2024,
  ageRating: 'PG-13',
  genres: ['Sci-Fi'],
  posterUrl: '/api/v1/media/1/artwork/poster',
  backdropUrl: '/api/v1/media/1/artwork/backdrop',
  streamingMode: 'DIRECT_PLAY',
  streamUrl: '/api/v1/media/1/stream',
  subtitles: [],
  resumePositionSeconds: 1500,
  lastClientPlatform: 'IOS',
  seriesId: null,
  seasonNumber: null,
  episodeNumber: null,
};

const EPISODE_ITEM: MediaItem = {
  ...MOVIE_ITEM,
  id: 2,
  mediaType: 'EPISODE',
  title: 'Good News About Hell',
  streamingMode: 'DIRECT_STREAM_REMUX',
  resumePositionSeconds: null,
  seriesId: 10,
  seasonNumber: 1,
  episodeNumber: 1,
};

const MOCK_CATALOG: CatalogSectionsResponse = {
  featuredHero: MOVIE_ITEM,
  continueWatching: [MOVIE_ITEM],
  rows: [
    { id: 'movies', title: 'Movies', items: [MOVIE_ITEM] },
    { id: 'series', title: 'TV Shows & Episodes', items: [EPISODE_ITEM] },
  ],
};

describe('MobileHomeScreen', () => {
  beforeEach(() => {
    useConnectionStore.getState().reset();
    useConnectionStore.getState().setResolvedConnection({
      activeBaseUrl: 'http://192.168.1.50:8080',
      mode: 'LAN',
      discoveredViaMdns: true,
      health: null,
    });
  });

  it('should render LAN badge, featured hero, Continue Watching rail with progress, category tabs, and pull-to-refresh', async () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'IOS',
      getBaseUrl: () => 'http://192.168.1.50:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'ios-jwt',
      getRefreshToken: () => null,
    });
    const catalogSpy = vi.spyOn(apiClient, 'getCatalogSections').mockResolvedValue(MOCK_CATALOG);
    const onSelect = vi.fn();
    const onPlay = vi.fn();
    const onPairTv = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <MobileHomeScreen
          apiClient={apiClient}
          onSelectMedia={onSelect}
          onPlayMedia={onPlay}
          onOpenPairTv={onPairTv}
          onLogout={vi.fn()}
        />
      </QueryClientProvider>,
    );

    // Assert Hero + Continue Watching + LAN Direct badge
    expect(await screen.findByTestId('mobile-hero-card')).toHaveTextContent('Dune: Part Two');
    expect(screen.getByTestId('mobile-network-badge')).toHaveTextContent('LAN Direct');
    expect(screen.getByTestId('mobile-rail-continue-watching')).toBeInTheDocument();
    expect(screen.getByTestId('mobile-card-progress-1')).toBeInTheDocument();

    // Act 1: Play from hero & open Pair TV
    fireEvent.click(screen.getByTestId('mobile-hero-play'));
    expect(onPlay).toHaveBeenCalledWith(MOVIE_ITEM, false);
    fireEvent.click(screen.getByTestId('mobile-open-pair-tv'));
    expect(onPairTv).toHaveBeenCalledTimes(1);

    // Act 2: switch to TV Shows tab -> hides hero and movies, keeps episode
    fireEvent.click(screen.getByRole('tab', { name: 'TV Shows' }));
    expect(screen.queryByTestId('mobile-hero-card')).not.toBeInTheDocument();
    expect(screen.getByText('Good News About Hell')).toBeInTheDocument();

    // Act 3: pull to refresh triggers catalog refetch
    fireEvent.click(screen.getByTestId('mobile-home-refresh'));
    await waitFor(() => {
      expect(catalogSpy).toHaveBeenCalledTimes(2);
    });
  });
});
