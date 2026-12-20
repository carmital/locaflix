import { fireEvent, render, screen } from '@testing-library/react';
import type { MediaItem } from '@locaflix/core-sdk';
import { describe, expect, it, vi } from 'vitest';
import { HeroBanner } from '../components/HeroBanner.js';
import { MediaCarousel } from '../components/MediaCarousel.js';

const HERO_MOVIE: MediaItem = {
  id: 1,
  mediaType: 'MOVIE',
  title: 'Dune: Part Two',
  overview: 'Paul Atreides unites with the Fremen.',
  containerFormat: 'mp4',
  videoCodec: 'h264',
  hdrFormat: 'HDR10',
  audioCodec: 'truehd',
  audioChannels: 8,
  width: 3840,
  height: 2160,
  resolutionBadge: '4K Ultra HD',
  durationSeconds: 9960,
  releaseYear: 2024,
  ageRating: 'PG-13',
  genres: ['Sci-Fi', 'Adventure'],
  posterUrl: null,
  backdropUrl: null,
  streamingMode: 'DIRECT_PLAY',
  streamUrl: '/api/v1/media/1/stream',
  subtitles: [],
  resumePositionSeconds: 1845,
  lastClientPlatform: 'APPLE_TV',
  seriesId: null,
  seasonNumber: null,
  episodeNumber: null,
};

const SECOND_MOVIE: MediaItem = {
  ...HERO_MOVIE,
  id: 2,
  title: 'Arrival',
  hdrFormat: 'SDR',
  resolutionBadge: '1080p',
  streamingMode: 'HLS_TRANSCODE',
  resumePositionSeconds: 500,
  durationSeconds: 1000,
};

describe('Catalog components (HeroBanner, MediaCarousel, MediaCard)', () => {
  it('should render HeroBanner with 4K/HDR/Atmos/Direct Play badges and Resume timecode action', () => {
    // Arrange
    const onPlay = vi.fn();
    const onMoreInfo = vi.fn();

    render(<HeroBanner item={HERO_MOVIE} onPlay={onPlay} onMoreInfo={onMoreInfo} />);

    // Act
    fireEvent.click(screen.getByRole('button', { name: /resume from 30:45/i }));
    fireEvent.click(screen.getByRole('button', { name: /more info/i }));

    // Assert
    expect(screen.getByText('Dune: Part Two')).toBeInTheDocument();
    expect(screen.getByText('4K Ultra HD')).toBeInTheDocument();
    expect(screen.getByText('HDR10')).toBeInTheDocument();
    expect(screen.getByText('7.1 Atmos')).toBeInTheDocument();
    expect(screen.getByText('Direct Play')).toBeInTheDocument();
    expect(onPlay).toHaveBeenCalledWith(HERO_MOVIE);
    expect(onMoreInfo).toHaveBeenCalledWith(HERO_MOVIE);
  });

  it('should render MediaCarousel rows with Continue Watching progress bar and callbacks', () => {
    // Arrange
    const onSelect = vi.fn();
    const onPlay = vi.fn();

    render(
      <MediaCarousel
        id="continue-watching"
        title="Continue Watching"
        items={[SECOND_MOVIE]}
        showProgress
        onSelectItem={onSelect}
        onPlayItem={onPlay}
      />,
    );

    // Act
    fireEvent.click(screen.getByRole('button', { name: 'Play Arrival' }));
    fireEvent.click(screen.getByText('Arrival'));

    // Assert
    expect(screen.getByRole('heading', { name: 'Continue Watching' })).toBeInTheDocument();
    expect(screen.getByText('HLS Transcode')).toBeInTheDocument();
    expect(screen.getByTestId('media-progress-2')).toHaveStyle({ width: '50%' });
    expect(onPlay).toHaveBeenCalledWith(SECOND_MOVIE);
    expect(onSelect).toHaveBeenCalledWith(SECOND_MOVIE);
  });
});
