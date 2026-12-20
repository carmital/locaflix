import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { LocaflixApiClient, usePlayerStore, type MediaItem } from '@locaflix/core-sdk';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MobilePlayerScreen } from '../screens/MobilePlayerScreen.js';
import { emitMockAppStateChange } from './mocks/reactNativeMock.js';
import { mockVideoRecorder, resetMockVideoRecorder } from './mocks/reactNativeVideoMock.js';

const IOS_REMUX_MEDIA: MediaItem = {
  id: 30,
  mediaType: 'MOVIE',
  title: 'Interstellar 4K MKV',
  overview: 'Space exploration.',
  containerFormat: 'mkv',
  videoCodec: 'hevc',
  hdrFormat: 'HDR10',
  audioCodec: 'aac',
  audioChannels: 6,
  width: 3840,
  height: 2160,
  resolutionBadge: '4K Ultra HD',
  durationSeconds: 1000,
  releaseYear: 2014,
  ageRating: 'PG-13',
  genres: ['Sci-Fi'],
  posterUrl: null,
  backdropUrl: null,
  streamingMode: 'DIRECT_STREAM_REMUX',
  streamUrl: '/api/v1/media/30/hls/master.m3u8?mode=remux&segmentType=fmp4',
  subtitles: [
    { id: 1, streamIndex: 0, languageCode: 'en', label: 'English', embedded: false },
  ],
  resumePositionSeconds: 120,
  lastClientPlatform: 'IOS',
  seriesId: null,
  seasonNumber: null,
  episodeNumber: null,
};

describe('MobilePlayerScreen', () => {
  beforeEach(() => {
    usePlayerStore.getState().reset();
    resetMockVideoRecorder();
  });

  it('should mount AVPlayer with scoped streamToken, AirPlay, WebVTT sheet, double-tap seek, PiP, and AppState background flush', async () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'IOS',
      getBaseUrl: () => 'http://192.168.1.50:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'secret-user-jwt',
      getRefreshToken: () => null,
    });
    vi.spyOn(apiClient, 'issueStreamToken').mockResolvedValue({
      streamToken: 'mobile-scoped-30',
      expiresAt: '2026-12-20T06:00:00Z',
    });
    const progressSpy = vi.spyOn(apiClient, 'recordPlaybackProgress').mockResolvedValue({
      mediaId: 30,
      positionSeconds: 130,
      durationSeconds: 1000,
      progressPercent: 13,
      completed: false,
      lastClientPlatform: 'IOS',
      updatedAt: '2026-12-20T00:00:00Z',
      nextEpisodeMediaId: null,
    });
    const onClose = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <MobilePlayerScreen item={IOS_REMUX_MEDIA} apiClient={apiClient} onClose={onClose} />
      </QueryClientProvider>,
    );

    // Assert Video mounted with scoped streamToken (never JWT), AirPlay enabled, 1 WebVTT track
    const videoEl = await screen.findByTestId('mobile-rn-video');
    expect(videoEl).toHaveAttribute(
      'data-source-uri',
      'http://192.168.1.50:8080/api/v1/media/30/hls/master.m3u8?mode=remux&segmentType=fmp4&streamToken=mobile-scoped-30',
    );
    expect(videoEl.getAttribute('data-source-uri')).not.toContain('secret-user-jwt');
    expect(videoEl).toHaveAttribute('data-airplay', 'true');
    expect(videoEl).toHaveAttribute('data-text-track-count', '1');

    // Simulate AVPlayer onLoad -> seeks to resume position 120s
    act(() => {
      mockVideoRecorder.lastProps?.onLoad?.({ duration: 1000, currentTime: 0 });
    });
    expect(mockVideoRecorder.lastSeekTime).toBe(120);

    // Double-tap right zone -> seeks +10s to 130s
    const rightZone = screen.getByTestId('mobile-player-double-tap-right');
    fireEvent.click(rightZone);
    fireEvent.click(rightZone);
    expect(mockVideoRecorder.lastSeekTime).toBe(130);
    expect(screen.getByTestId('mobile-gesture-feedback')).toHaveTextContent('+10s');

    // Open WebVTT subtitle sheet and select English
    fireEvent.click(screen.getByTestId('mobile-player-subtitles-btn'));
    fireEvent.click(screen.getByTestId('mobile-subtitle-option-0'));
    expect(screen.getByTestId('mobile-rn-video')).toHaveAttribute(
      'data-selected-text-track',
      'index:0',
    );

    // Toggle Picture-in-Picture on then off
    fireEvent.click(screen.getByTestId('mobile-player-pip'));
    expect(mockVideoRecorder.enterPiPCalls).toBe(1);
    fireEvent.click(screen.getByTestId('mobile-player-pip'));
    expect(mockVideoRecorder.exitPiPCalls).toBe(1);

    // App backgrounding (when PiP off) pauses playback and flushes heartbeat
    progressSpy.mockClear();
    act(() => {
      emitMockAppStateChange('background');
    });
    await waitFor(() => {
      expect(usePlayerStore.getState().isPlaying).toBe(false);
      expect(progressSpy).toHaveBeenCalledWith(
        expect.objectContaining({ mediaId: 30, positionSeconds: 130 }),
      );
    });

    // Close player invokes onClose
    fireEvent.click(screen.getByTestId('mobile-player-close'));
    expect(onClose).toHaveBeenCalledTimes(1);
  });
});
