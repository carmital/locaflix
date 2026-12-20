import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen } from '@testing-library/react';
import { LocaflixApiClient, type MediaItem, type SeriesDetail } from '@locaflix/core-sdk';
import { describe, expect, it, vi } from 'vitest';
import { MobileDetailScreen } from '../screens/MobileDetailScreen.js';

const EPISODE_ONE: MediaItem = {
  id: 21,
  mediaType: 'EPISODE',
  title: 'Good News About Hell',
  overview: 'Mark leads a team of office workers.',
  containerFormat: 'mkv',
  videoCodec: 'hevc',
  hdrFormat: 'HDR10',
  audioCodec: 'eac3',
  audioChannels: 6,
  width: 3840,
  height: 2160,
  resolutionBadge: '4K Ultra HD',
  durationSeconds: 3200,
  releaseYear: 2022,
  ageRating: 'TV-MA',
  genres: ['Sci-Fi', 'Thriller'],
  posterUrl: null,
  backdropUrl: null,
  streamingMode: 'DIRECT_STREAM_REMUX',
  streamUrl: '/api/v1/media/21/hls/master.m3u8?mode=remux&segmentType=fmp4',
  subtitles: [{ id: 1, streamIndex: 0, languageCode: 'en', label: 'EN (SRT)', embedded: false }],
  resumePositionSeconds: 600,
  lastClientPlatform: 'APPLE_TV',
  seriesId: 10,
  seasonNumber: 1,
  episodeNumber: 1,
};

const EPISODE_TWO: MediaItem = {
  ...EPISODE_ONE,
  id: 22,
  title: 'Half Loop',
  episodeNumber: 2,
  resumePositionSeconds: null,
};

const SERIES_DETAIL: SeriesDetail = {
  id: 10,
  title: 'Severance',
  overview: 'Workplace thriller.',
  releaseYear: 2022,
  ageRating: 'TV-MA',
  posterUrl: null,
  backdropUrl: null,
  seasons: [
    { id: 100, seasonNumber: 1, title: 'Season 1', episodes: [EPISODE_ONE] },
    { id: 101, seasonNumber: 2, title: 'Season 2', episodes: [EPISODE_TWO] },
  ],
};

describe('MobileDetailScreen', () => {
  it('should render Direct Stream specs, subtitles, Resume/Start Over actions, and season/episode picker', async () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'IOS',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'ios-jwt',
      getRefreshToken: () => null,
    });
    vi.spyOn(apiClient, 'getSeriesDetail').mockResolvedValue(SERIES_DETAIL);
    const onPlay = vi.fn();
    const onBack = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <MobileDetailScreen
          item={EPISODE_ONE}
          apiClient={apiClient}
          onBack={onBack}
          onPlay={onPlay}
        />
      </QueryClientProvider>,
    );

    // Assert diagnostics & resume button
    expect(screen.getByTestId('mobile-detail-mode-badge')).toHaveTextContent('Direct Stream');
    expect(screen.getByText('EN (SRT)')).toBeInTheDocument();

    fireEvent.click(screen.getByTestId('mobile-detail-play'));
    expect(onPlay).toHaveBeenCalledWith(EPISODE_ONE, false);

    fireEvent.click(screen.getByTestId('mobile-detail-start-over'));
    expect(onPlay).toHaveBeenCalledWith(EPISODE_ONE, true);

    // Switch to Season 2 and tap Episode 2
    const season2Tab = await screen.findByRole('tab', { name: 'Season 2' });
    fireEvent.click(season2Tab);
    fireEvent.click(screen.getByTestId('mobile-episode-22'));
    expect(onPlay).toHaveBeenCalledWith(EPISODE_TWO, false);

    fireEvent.click(screen.getByTestId('mobile-detail-back'));
    expect(onBack).toHaveBeenCalledTimes(1);
  });
});
