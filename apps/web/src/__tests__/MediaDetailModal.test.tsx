import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { LocaflixApiClient, type MediaItem } from '@locaflix/core-sdk';
import { describe, expect, it, vi } from 'vitest';
import { MediaDetailModal } from '../components/MediaDetailModal.js';

const EPISODE_ITEM: MediaItem = {
  id: 10,
  mediaType: 'EPISODE',
  title: 'Good News About Hell',
  overview: 'Mark leads a team of office workers whose memories have been surgically divided.',
  containerFormat: 'mkv',
  videoCodec: 'hevc',
  hdrFormat: 'HDR10',
  audioCodec: 'eac3',
  audioChannels: 6,
  width: 3840,
  height: 2160,
  resolutionBadge: '4K Ultra HD',
  durationSeconds: 3420,
  releaseYear: 2022,
  ageRating: 'TV-MA',
  genres: ['Sci-Fi', 'Thriller'],
  posterUrl: null,
  backdropUrl: null,
  streamingMode: 'HLS_TRANSCODE',
  streamUrl: '/api/v1/media/10/hls/master.m3u8?mode=transcode',
  subtitles: [
    { id: 1, streamIndex: 2, languageCode: 'en', label: 'English', embedded: true },
  ],
  resumePositionSeconds: 600,
  lastClientPlatform: 'IOS',
  seriesId: 50,
  seasonNumber: 1,
  episodeNumber: 1,
};

describe('MediaDetailModal', () => {
  it('should show stream diagnostics, subtitles, series episodes, and dismiss on Escape', async () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'jwt',
      getRefreshToken: () => null,
    });
    vi.spyOn(apiClient, 'getSeriesDetail').mockResolvedValue({
      id: 50,
      title: 'Severance',
      overview: 'Workplace thriller',
      releaseYear: 2022,
      ageRating: 'TV-MA',
      posterUrl: null,
      backdropUrl: null,
      seasons: [
        {
          id: 1,
          seasonNumber: 1,
          title: 'Season 1',
          episodes: [EPISODE_ITEM],
        },
      ],
    });

    const onClose = vi.fn();
    const onPlay = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <MediaDetailModal
          item={EPISODE_ITEM}
          apiClient={apiClient}
          onClose={onClose}
          onPlay={onPlay}
        />
      </QueryClientProvider>,
    );

    // Assert diagnostics & series episodes
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(screen.getByText(/stream diagnostics/i)).toBeInTheDocument();
    expect(screen.getByText(/mkv/i)).toBeInTheDocument();
    expect(screen.getByText(/english/i)).toBeInTheDocument();
    await waitFor(() => {
      expect(screen.getByText(/severance — episodes/i)).toBeInTheDocument();
    });

    // Act: click Start Over + press Escape
    fireEvent.click(screen.getByRole('button', { name: /start over/i }));
    expect(onPlay).toHaveBeenCalledWith(EPISODE_ITEM, true);

    fireEvent.keyDown(window, { key: 'Escape' });
    expect(onClose).toHaveBeenCalledTimes(1);
  });
});
