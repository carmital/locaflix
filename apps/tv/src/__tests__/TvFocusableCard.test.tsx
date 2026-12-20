import { fireEvent, render, screen } from '@testing-library/react';
import type { MediaItem } from '@locaflix/core-sdk';
import { describe, expect, it, vi } from 'vitest';
import { TvFocusableCard } from '../components/TvFocusableCard.js';

const SAMPLE_MOVIE: MediaItem = {
  id: 101,
  title: 'Interstellar',
  mediaType: 'MOVIE',
  releaseYear: 2014,
  overview: 'A journey beyond our galaxy.',
  ageRating: 'PG-13',
  genres: ['Sci-Fi'],
  posterUrl: '/api/v1/media/101/poster',
  backdropUrl: '/api/v1/media/101/backdrop',
  containerFormat: 'mp4',
  durationSeconds: 10140,
  width: 3840,
  height: 2160,
  videoCodec: 'hevc',
  hdrFormat: 'HDR10',
  audioCodec: 'eac3',
  audioChannels: 6,
  resolutionBadge: '4K HDR',
  streamingMode: 'DIRECT_PLAY',
  streamUrl: '/api/v1/media/101/stream',
  subtitles: [],
  resumePositionSeconds: 2535,
  lastClientPlatform: 'APPLE_TV',
  seasonNumber: null,
  episodeNumber: null,
  seriesId: null,
};

describe('TvFocusableCard', () => {
  it('should update focus state, notify onFocusItem, render progress bar, and invoke onPressItem', () => {
    // Arrange
    const onFocusItem = vi.fn();
    const onPressItem = vi.fn();

    render(
      <TvFocusableCard
        item={SAMPLE_MOVIE}
        activeBaseUrl="http://192.168.1.50:8080"
        accessToken="jwt-token"
        showProgress
        onFocusItem={onFocusItem}
        onPressItem={onPressItem}
      />,
    );

    const card = screen.getByTestId('tv-card-101');
    expect(card).toHaveAttribute('data-focused', 'false');
    expect(screen.getByTestId('tv-card-progress-track-101')).toBeInTheDocument();

    // Act: D-pad focus -> blur -> press
    fireEvent.focus(card);
    expect(card).toHaveAttribute('data-focused', 'true');
    expect(onFocusItem).toHaveBeenCalledWith(SAMPLE_MOVIE);

    fireEvent.blur(card);
    expect(card).toHaveAttribute('data-focused', 'false');

    fireEvent.click(card);

    // Assert
    expect(onPressItem).toHaveBeenCalledWith(SAMPLE_MOVIE);
  });
});
