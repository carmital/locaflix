import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { LocaflixApiClient, usePlayerStore, type MediaItem } from '@locaflix/core-sdk';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { StoryboardScrubber } from '../components/StoryboardScrubber.js';
import { VideoPlayerModal } from '../components/VideoPlayerModal.js';

const SAMPLE_STORYBOARD_VTT = `WEBVTT

00:00:00.000 --> 00:00:10.000
storyboard.jpg?streamToken=tok-9#xywh=0,0,160,90

00:00:10.000 --> 00:00:20.000
storyboard.jpg?streamToken=tok-9#xywh=160,0,160,90

00:00:50.000 --> 00:01:00.000
storyboard.jpg?streamToken=tok-9#xywh=0,90,160,90
`;

const MEDIA_WITH_SUBTITLES: MediaItem = {
  id: 9,
  mediaType: 'MOVIE',
  title: 'Arrival',
  overview: 'Linguist communicates with visitors.',
  containerFormat: 'mp4',
  videoCodec: 'h264',
  hdrFormat: 'SDR',
  audioCodec: 'aac',
  audioChannels: 6,
  width: 1920,
  height: 1080,
  resolutionBadge: '1080p',
  durationSeconds: 100,
  releaseYear: 2016,
  ageRating: 'PG-13',
  genres: ['Sci-Fi'],
  posterUrl: null,
  backdropUrl: null,
  streamingMode: 'DIRECT_PLAY',
  streamUrl: '/api/v1/media/9/stream',
  subtitles: [
    { id: 1, streamIndex: 0, languageCode: 'en', label: 'English', embedded: false },
    { id: 2, streamIndex: 3, languageCode: 'es', label: 'Spanish', embedded: true },
  ],
  resumePositionSeconds: null,
  lastClientPlatform: null,
  seriesId: null,
  seasonNumber: null,
  episodeNumber: null,
};

describe('StoryboardScrubber & Dynamic Subtitle Switcher', () => {
  beforeEach(() => {
    usePlayerStore.getState().reset();
    HTMLMediaElement.prototype.load = vi.fn();
    HTMLMediaElement.prototype.play = vi.fn().mockResolvedValue(undefined);
    HTMLMediaElement.prototype.pause = vi.fn();
  });

  it('should render hover sprite thumbnail with exact #xywh offset and hover timestamp', async () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'jwt',
      getRefreshToken: () => null,
    });
    vi.spyOn(apiClient, 'getStoryboardVtt').mockResolvedValue(SAMPLE_STORYBOARD_VTT);
    const onSeek = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <StoryboardScrubber
          mediaId={9}
          apiClient={apiClient}
          streamToken="tok-9"
          currentTime={5}
          duration={100}
          onSeek={onSeek}
        />
      </QueryClientProvider>,
    );

    const track = screen.getByTestId('storyboard-scrub-track');
    vi.spyOn(track, 'getBoundingClientRect').mockReturnValue({
      left: 0,
      right: 200,
      width: 200,
      top: 0,
      bottom: 20,
      height: 20,
      x: 0,
      y: 0,
      toJSON: () => ({}),
    });

    // Act: hover at 55% (55 seconds -> cue at 00:00:50 -> x=0, y=90)
    await waitFor(() => {
      fireEvent.mouseMove(track, { clientX: 110 });
      expect(screen.getByTestId('storyboard-sprite-frame')).toBeInTheDocument();
    });

    // Assert
    const spriteFrame = screen.getByTestId('storyboard-sprite-frame');
    expect(spriteFrame).toHaveStyle({
      width: '160px',
      height: '90px',
      backgroundPosition: '-0px -90px',
    });
    expect(screen.getByTestId('storyboard-preview')).toHaveTextContent('00:55');

    // Leave hides preview
    fireEvent.mouseLeave(track);
    expect(screen.queryByTestId('storyboard-preview')).not.toBeInTheDocument();
  });

  it('should keep the red progress fill and scrubber thumb dot synchronized on fractional timestamps', () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'jwt',
      getRefreshToken: () => null,
    });

    // Act: 2.5s out of 10s = exact 25%
    render(
      <QueryClientProvider client={queryClient}>
        <StoryboardScrubber
          mediaId={9}
          apiClient={apiClient}
          streamToken={null}
          currentTime={2.5}
          duration={10}
          onSeek={vi.fn()}
        />
      </QueryClientProvider>,
    );

    // Assert: fill width and thumb left position match identically, and range uses continuous step="any"
    expect(screen.getByTestId('storyboard-progress-fill')).toHaveStyle({ width: '25%' });
    expect(screen.getByTestId('storyboard-progress-thumb')).toHaveStyle({ left: '25%' });
    expect(screen.getByRole('slider', { name: /seek timeline/i })).toHaveAttribute('step', 'any');
  });

  it('should render WebVTT subtitle tracks with streamToken and switch tracks dynamically', async () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'jwt',
      getRefreshToken: () => null,
    });
    vi.spyOn(apiClient, 'issueStreamToken').mockResolvedValue({
      streamToken: 'tok-sub-9',
      expiresAt: '2026-12-20T06:00:00Z',
    });
    vi.spyOn(apiClient, 'getStoryboardVtt').mockResolvedValue(SAMPLE_STORYBOARD_VTT);
    vi.spyOn(apiClient, 'recordPlaybackProgress').mockResolvedValue({
      mediaId: 9,
      positionSeconds: 0,
      durationSeconds: 100,
      progressPercent: 0,
      completed: false,
      lastClientPlatform: 'WEB',
      updatedAt: '2026-12-20T00:00:00Z',
      nextEpisodeMediaId: null,
    });

    const { container } = render(
      <QueryClientProvider client={queryClient}>
        <VideoPlayerModal item={MEDIA_WITH_SUBTITLES} apiClient={apiClient} onClose={vi.fn()} />
      </QueryClientProvider>,
    );

    // Assert <track> elements created with ?streamToken=
    await waitFor(() => {
      const tracks = container.querySelectorAll('track');
      expect(tracks).toHaveLength(2);
      expect(tracks[0]?.getAttribute('src')).toBe(
        'http://localhost:8080/api/v1/media/9/subtitles/0?streamToken=tok-sub-9',
      );
      expect(tracks[1]?.getAttribute('src')).toBe(
        'http://localhost:8080/api/v1/media/9/subtitles/3?streamToken=tok-sub-9',
      );
    });

    // Act: open Subtitles menu and select Spanish (streamIndex 3)
    fireEvent.click(screen.getByRole('button', { name: /subtitles/i }));
    fireEvent.click(screen.getByRole('menuitemradio', { name: /spanish/i }));

    // Assert active track updated
    expect(usePlayerStore.getState().activeSubtitleTrackIndex).toBe(3);

    // Toggle back to Off
    fireEvent.click(screen.getByRole('button', { name: /subtitles/i }));
    fireEvent.click(screen.getByRole('menuitemradio', { name: 'Off' }));
    expect(usePlayerStore.getState().activeSubtitleTrackIndex).toBeNull();
  });
});
