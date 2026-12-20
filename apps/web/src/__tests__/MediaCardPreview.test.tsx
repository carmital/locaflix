import { act, fireEvent, render, screen } from '@testing-library/react';
import { LocaflixApiClient, type MediaItem } from '@locaflix/core-sdk';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { HeroBanner } from '../components/HeroBanner.js';
import { MediaCard } from '../components/MediaCard.js';
import {
  HOVER_PREVIEW_DELAY_MS,
  calculatePreviewDurationSeconds,
} from '../lib/previewUtils.js';

const SINTEL_MOVIE: MediaItem = {
  id: 5,
  mediaType: 'MOVIE',
  title: 'Sintel',
  overview: 'Open movie trailer.',
  containerFormat: 'mp4',
  videoCodec: 'h264',
  hdrFormat: 'SDR',
  audioCodec: 'aac',
  audioChannels: 2,
  width: 1920,
  height: 1080,
  resolutionBadge: '1080p',
  durationSeconds: 52,
  releaseYear: 2010,
  ageRating: 'PG',
  genres: ['Fantasy'],
  posterUrl: null,
  backdropUrl: null,
  streamingMode: 'DIRECT_PLAY',
  streamUrl: '/api/v1/media/5/stream',
  subtitles: [],
  resumePositionSeconds: null,
  lastClientPlatform: null,
  seriesId: null,
  seasonNumber: null,
  episodeNumber: null,
};

describe('MediaCard hover video preview', () => {
  beforeEach(() => {
    HTMLMediaElement.prototype.load = vi.fn();
    HTMLMediaElement.prototype.play = vi.fn().mockResolvedValue(undefined);
    HTMLMediaElement.prototype.pause = vi.fn();
  });

  it('should scale preview duration between 10 and 30 seconds according to video length', () => {
    expect(calculatePreviewDurationSeconds(8)).toBe(8);
    expect(calculatePreviewDurationSeconds(10)).toBe(10);
    expect(calculatePreviewDurationSeconds(28)).toBe(10);
    expect(calculatePreviewDurationSeconds(52)).toBe(18);
    expect(calculatePreviewDurationSeconds(7200)).toBe(30);
    expect(calculatePreviewDurationSeconds(0)).toBe(10);
  });

  it('should start muted preview on hover, toggle sound via bottom-right icon, return to poster on completion, and replay on re-hover', async () => {
    // Arrange
    vi.useFakeTimers();
    try {
      const apiClient = new LocaflixApiClient({
        platform: 'WEB',
        getBaseUrl: () => 'http://localhost:8080',
        getNetworkMode: () => 'LAN',
        getAccessToken: () => 'jwt',
        getRefreshToken: () => null,
      });
      const tokenSpy = vi.spyOn(apiClient, 'issueStreamToken').mockResolvedValue({
        streamToken: 'preview-tok-5',
        expiresAt: '2026-12-20T06:00:00Z',
      });
      const onPlay = vi.fn();
      const onSelect = vi.fn();

      render(
        <MediaCard
          item={SINTEL_MOVIE}
          apiClient={apiClient}
          onPlay={onPlay}
          onSelect={onSelect}
        />,
      );

      const card = screen.getByTestId('media-card-5');

      // Act 1: hover over card -> starts muted preview after hover delay
      fireEvent.mouseEnter(card);
      expect(screen.queryByTestId('media-preview-video-5')).not.toBeInTheDocument();

      await act(async () => {
        vi.advanceTimersByTime(HOVER_PREVIEW_DELAY_MS);
        await Promise.resolve();
      });

      const previewVideo = screen.getByTestId('media-preview-video-5') as HTMLVideoElement;
      expect(previewVideo.src).toContain('/api/v1/media/5/stream?streamToken=preview-tok-5');
      expect(previewVideo.muted).toBe(true);
      expect(HTMLMediaElement.prototype.play).toHaveBeenCalled();

      // Act 2: toggle sound via bottom-right icon without launching full player
      const soundBtn = screen.getByTestId('media-preview-mute-5');
      expect(soundBtn).toHaveAttribute('aria-label', 'Unmute Sintel preview');
      fireEvent.click(soundBtn);
      expect(previewVideo.muted).toBe(false);
      expect(soundBtn).toHaveAttribute('aria-label', 'Mute Sintel preview');
      expect(onPlay).not.toHaveBeenCalled();

      // Act 3: reach 18s preview limit -> automatically returns to poster image
      Object.defineProperty(previewVideo, 'currentTime', {
        configurable: true,
        writable: true,
        value: 18.2,
      });
      fireEvent.timeUpdate(previewVideo);
      expect(screen.queryByTestId('media-preview-video-5')).not.toBeInTheDocument();

      // Act 4: hover off and hover back on -> replays preview from start (muted again, reusing cached token)
      fireEvent.mouseLeave(card);
      fireEvent.mouseEnter(card);
      await act(async () => {
        vi.advanceTimersByTime(HOVER_PREVIEW_DELAY_MS);
        await Promise.resolve();
      });

      const replayedVideo = screen.getByTestId('media-preview-video-5') as HTMLVideoElement;
      expect(replayedVideo).toBeInTheDocument();
      expect(replayedVideo.muted).toBe(true);
      expect(tokenSpy).toHaveBeenCalledTimes(1);
    } finally {
      vi.useRealTimers();
    }
  });

  it('should also play muted hover video preview with bottom-right sound toggle on the Featured HeroBanner', async () => {
    // Arrange
    vi.useFakeTimers();
    try {
      const apiClient = new LocaflixApiClient({
        platform: 'WEB',
        getBaseUrl: () => 'http://localhost:8080',
        getNetworkMode: () => 'LAN',
        getAccessToken: () => 'jwt',
        getRefreshToken: () => null,
      });
      vi.spyOn(apiClient, 'issueStreamToken').mockResolvedValue({
        streamToken: 'hero-preview-tok-5',
        expiresAt: '2026-12-20T06:00:00Z',
      });

      render(
        <HeroBanner
          item={SINTEL_MOVIE}
          apiClient={apiClient}
          onPlay={vi.fn()}
          onMoreInfo={vi.fn()}
        />,
      );

      const banner = screen.getByTestId('hero-banner');

      // Act 1: hover over HeroBanner
      fireEvent.mouseEnter(banner);
      await act(async () => {
        vi.advanceTimersByTime(HOVER_PREVIEW_DELAY_MS);
        await Promise.resolve();
      });

      const heroVideo = screen.getByTestId('hero-preview-video') as HTMLVideoElement;
      expect(heroVideo.src).toContain('/api/v1/media/5/stream?streamToken=hero-preview-tok-5');
      expect(heroVideo.muted).toBe(true);

      // Act 2: unmute via bottom-right button
      const muteBtn = screen.getByTestId('hero-preview-mute');
      fireEvent.click(muteBtn);
      expect(heroVideo.muted).toBe(false);

      // Act 3: end returns to backdrop, mouseLeave + mouseEnter replays
      fireEvent.ended(heroVideo);
      expect(screen.queryByTestId('hero-preview-video')).not.toBeInTheDocument();

      fireEvent.mouseLeave(banner);
      fireEvent.mouseEnter(banner);
      await act(async () => {
        vi.advanceTimersByTime(HOVER_PREVIEW_DELAY_MS);
        await Promise.resolve();
      });
      expect(screen.getByTestId('hero-preview-video')).toBeInTheDocument();
    } finally {
      vi.useRealTimers();
    }
  });
});
