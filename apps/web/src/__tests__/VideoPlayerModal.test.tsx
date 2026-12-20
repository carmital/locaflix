import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { LocaflixApiClient, usePlayerStore, type MediaItem } from '@locaflix/core-sdk';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { CONTROLS_HIDE_DELAY_MS, VideoPlayerModal } from '../components/VideoPlayerModal.js';

const { hlsLoadSourceMock, hlsAttachMediaMock, hlsDestroyMock, hlsOnMock } = vi.hoisted(() => ({
  hlsLoadSourceMock: vi.fn(),
  hlsAttachMediaMock: vi.fn(),
  hlsDestroyMock: vi.fn(),
  hlsOnMock: vi.fn(),
}));

vi.mock('hls.js', () => {
  class MockHls {
    public static Events = {
      ERROR: 'hlsError',
      MANIFEST_PARSED: 'hlsManifestParsed',
    };
    public static isSupported(): boolean {
      return true;
    }
    public loadSource = hlsLoadSourceMock;
    public attachMedia = hlsAttachMediaMock;
    public destroy = hlsDestroyMock;
    public on = hlsOnMock;
  }
  return { default: MockHls };
});

const DIRECT_PLAY_MEDIA: MediaItem = {
  id: 12,
  mediaType: 'MOVIE',
  title: 'Inception',
  overview: 'Dream heist.',
  containerFormat: 'mp4',
  videoCodec: 'h264',
  hdrFormat: 'SDR',
  audioCodec: 'aac',
  audioChannels: 6,
  width: 1920,
  height: 1080,
  resolutionBadge: '1080p',
  durationSeconds: 600,
  releaseYear: 2010,
  ageRating: 'PG-13',
  genres: ['Sci-Fi'],
  posterUrl: null,
  backdropUrl: null,
  streamingMode: 'DIRECT_PLAY',
  streamUrl: '/api/v1/media/12/stream',
  subtitles: [],
  resumePositionSeconds: null,
  lastClientPlatform: null,
  seriesId: null,
  seasonNumber: null,
  episodeNumber: null,
};

const HLS_MEDIA: MediaItem = {
  ...DIRECT_PLAY_MEDIA,
  id: 13,
  title: 'Dune MKV',
  containerFormat: 'mkv',
  videoCodec: 'hevc',
  streamingMode: 'HLS_TRANSCODE',
  streamUrl: '/api/v1/media/13/hls/master.m3u8?mode=transcode',
};

describe('VideoPlayerModal', () => {
  beforeEach(() => {
    usePlayerStore.getState().reset();
    hlsLoadSourceMock.mockClear();
    hlsAttachMediaMock.mockClear();
    hlsDestroyMock.mockClear();
    hlsOnMock.mockClear();
    HTMLMediaElement.prototype.load = vi.fn();
    HTMLMediaElement.prototype.play = vi.fn().mockResolvedValue(undefined);
    HTMLMediaElement.prototype.pause = vi.fn();
  });

  it('should use Direct Play <video src> with scoped streamToken, support keyboard shortcuts, and flush heartbeat on close', async () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'secret-user-jwt',
      getRefreshToken: () => null,
    });
    vi.spyOn(apiClient, 'issueStreamToken').mockResolvedValue({
      streamToken: 'scoped-tok-12',
      expiresAt: '2026-12-20T06:00:00Z',
    });
    const progressSpy = vi.spyOn(apiClient, 'recordPlaybackProgress').mockResolvedValue({
      mediaId: 12,
      positionSeconds: 10,
      durationSeconds: 600,
      progressPercent: 1.7,
      completed: false,
      lastClientPlatform: 'WEB',
      updatedAt: '2026-12-20T00:00:00Z',
      nextEpisodeMediaId: null,
    });
    const onClose = vi.fn();

    const { unmount } = render(
      <QueryClientProvider client={queryClient}>
        <VideoPlayerModal item={DIRECT_PLAY_MEDIA} apiClient={apiClient} onClose={onClose} />
      </QueryClientProvider>,
    );

    // Assert Direct Play src uses streamToken (never JWT) and autoplays automatically
    const video = screen.getByTestId('locaflix-video-element') as HTMLVideoElement;
    await waitFor(() => {
      expect(video.src).toContain('/api/v1/media/12/stream?streamToken=scoped-tok-12');
    });
    expect(video.src).not.toContain('secret-user-jwt');
    expect(hlsLoadSourceMock).not.toHaveBeenCalled();
    expect(HTMLMediaElement.prototype.play).toHaveBeenCalled();

    // Act: Keyboard shortcuts (L = +10s, M = mute, Escape = close & flush)
    fireEvent.keyDown(window, { key: 'l' });
    expect(video.currentTime).toBe(10);

    fireEvent.keyDown(window, { key: 'm' });
    expect(usePlayerStore.getState().isMuted).toBe(true);

    fireEvent.keyDown(window, { key: 'Escape' });
    unmount();

    // Assert: every flushed progress call preserves positionSeconds=10 (never clobbered to 0 on unmount)
    await waitFor(() => {
      expect(progressSpy).toHaveBeenCalled();
    });
    for (const [payload] of progressSpy.mock.calls) {
      expect(payload.positionSeconds).toBe(10);
    }
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('should restart at 0 seconds and resume playback when Start from Beginning is clicked', async () => {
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
      streamToken: 'scoped-tok-restart',
      expiresAt: '2026-12-20T06:00:00Z',
    });
    const progressSpy = vi.spyOn(apiClient, 'recordPlaybackProgress').mockResolvedValue({
      mediaId: 12,
      positionSeconds: 0,
      durationSeconds: 600,
      progressPercent: 0,
      completed: false,
      lastClientPlatform: 'WEB',
      updatedAt: '2026-12-20T00:00:00Z',
      nextEpisodeMediaId: null,
    });

    render(
      <QueryClientProvider client={queryClient}>
        <VideoPlayerModal item={DIRECT_PLAY_MEDIA} apiClient={apiClient} onClose={vi.fn()} />
      </QueryClientProvider>,
    );

    const video = screen.getByTestId('locaflix-video-element') as HTMLVideoElement;
    await waitFor(() => {
      expect(video.src).toContain('scoped-tok-restart');
    });

    // Seek forward first, then click Start from Beginning
    fireEvent.keyDown(window, { key: 'l' });
    expect(video.currentTime).toBe(10);
    (HTMLMediaElement.prototype.play as ReturnType<typeof vi.fn>).mockClear();

    fireEvent.click(screen.getByRole('button', { name: /start from beginning/i }));

    // Assert
    expect(video.currentTime).toBe(0);
    expect(usePlayerStore.getState().currentTimeSeconds).toBe(0);
    expect(HTMLMediaElement.prototype.play).toHaveBeenCalled();
    await waitFor(() => {
      expect(progressSpy).toHaveBeenCalledWith(
        expect.objectContaining({ mediaId: 12, positionSeconds: 0 }),
      );
    });
  });

  it('should attach Hls.js for HLS streams, switch quality to 720p, and destroy Hls on unmount', async () => {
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
      streamToken: 'scoped-tok-13',
      expiresAt: '2026-12-20T06:00:00Z',
    });
    vi.spyOn(apiClient, 'recordPlaybackProgress').mockResolvedValue({
      mediaId: 13,
      positionSeconds: 0,
      durationSeconds: 600,
      progressPercent: 0,
      completed: false,
      lastClientPlatform: 'WEB',
      updatedAt: '2026-12-20T00:00:00Z',
      nextEpisodeMediaId: null,
    });

    const { unmount } = render(
      <QueryClientProvider client={queryClient}>
        <VideoPlayerModal item={HLS_MEDIA} apiClient={apiClient} onClose={vi.fn()} />
      </QueryClientProvider>,
    );

    // Assert Hls.js loads master playlist with streamToken and binds MANIFEST_PARSED autoplay
    await waitFor(() => {
      expect(hlsLoadSourceMock).toHaveBeenCalledWith(
        'http://localhost:8080/api/v1/media/13/hls/master.m3u8?mode=transcode&streamToken=scoped-tok-13',
      );
    });
    const manifestParsedCall = hlsOnMock.mock.calls.find(
      ([eventName]) => eventName === 'hlsManifestParsed',
    );
    expect(manifestParsedCall).toBeDefined();
    (manifestParsedCall?.[1] as (() => void) | undefined)?.();
    expect(HTMLMediaElement.prototype.play).toHaveBeenCalled();

    // Act: open quality selector and pick 720p
    fireEvent.click(screen.getByRole('button', { name: /quality settings/i }));
    fireEvent.click(screen.getByRole('menuitemradio', { name: '720p' }));

    await waitFor(() => {
      expect(hlsLoadSourceMock).toHaveBeenCalledWith(
        'http://localhost:8080/api/v1/media/13/hls/720p/index.m3u8?mode=transcode&streamToken=scoped-tok-13',
      );
    });

    // Unmount cleans up Hls.js instance
    unmount();
    expect(hlsDestroyMock).toHaveBeenCalled();
  });

  it('should hide time bar and controls after 5 seconds of inactivity and reappear on mouse movement', async () => {
    // Arrange
    vi.useFakeTimers();
    try {
      const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
      const apiClient = new LocaflixApiClient({
        platform: 'WEB',
        getBaseUrl: () => 'http://localhost:8080',
        getNetworkMode: () => 'LAN',
        getAccessToken: () => 'jwt',
        getRefreshToken: () => null,
      });
      vi.spyOn(apiClient, 'issueStreamToken').mockResolvedValue({
        streamToken: 'scoped-tok-hide',
        expiresAt: '2026-12-20T06:00:00Z',
      });
      vi.spyOn(apiClient, 'recordPlaybackProgress').mockResolvedValue({
        mediaId: 12,
        positionSeconds: 0,
        durationSeconds: 600,
        progressPercent: 0,
        completed: false,
        lastClientPlatform: 'WEB',
        updatedAt: '2026-12-20T00:00:00Z',
        nextEpisodeMediaId: null,
      });

      render(
        <QueryClientProvider client={queryClient}>
          <VideoPlayerModal item={DIRECT_PLAY_MEDIA} apiClient={apiClient} onClose={vi.fn()} />
        </QueryClientProvider>,
      );

      const dialog = screen.getByRole('dialog');
      const bottomControls = screen.getByTestId('player-bottom-controls');
      const topBar = screen.getByTestId('player-top-bar');

      // Initially visible
      expect(bottomControls).toHaveAttribute('data-visible', 'true');
      expect(topBar).toHaveAttribute('data-visible', 'true');

      // Still visible at 4.9s
      act(() => {
        vi.advanceTimersByTime(CONTROLS_HIDE_DELAY_MS - 100);
      });
      expect(bottomControls).toHaveAttribute('data-visible', 'true');

      // Hidden at 5.0s
      act(() => {
        vi.advanceTimersByTime(100);
      });
      expect(bottomControls).toHaveAttribute('data-visible', 'false');
      expect(topBar).toHaveAttribute('data-visible', 'false');

      // Mouse movement over video window immediately restores controls and resets the 5s timer
      fireEvent.mouseMove(dialog);
      expect(bottomControls).toHaveAttribute('data-visible', 'true');
      expect(topBar).toHaveAttribute('data-visible', 'true');

      // Moving mouse again at 3s resets the 5s timer so controls stay visible at 6s
      act(() => {
        vi.advanceTimersByTime(3_000);
      });
      fireEvent.mouseMove(dialog);
      act(() => {
        vi.advanceTimersByTime(3_000);
      });
      expect(bottomControls).toHaveAttribute('data-visible', 'true');

      // After full 5s of idle from last movement -> hides again
      act(() => {
        vi.advanceTimersByTime(2_000);
      });
      expect(bottomControls).toHaveAttribute('data-visible', 'false');
    } finally {
      vi.useRealTimers();
    }
  });

  it('should render active multi-line subtitles in the elevated overlay positioned above the time bar', async () => {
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
      streamToken: 'scoped-tok-sub-overlay',
      expiresAt: '2026-12-20T06:00:00Z',
    });
    vi.spyOn(apiClient, 'recordPlaybackProgress').mockResolvedValue({
      mediaId: 12,
      positionSeconds: 0,
      durationSeconds: 600,
      progressPercent: 0,
      completed: false,
      lastClientPlatform: 'WEB',
      updatedAt: '2026-12-20T00:00:00Z',
      nextEpisodeMediaId: null,
    });

    const mediaWithSub: MediaItem = {
      ...DIRECT_PLAY_MEDIA,
      subtitles: [{ id: 1, streamIndex: 0, languageCode: 'en', label: 'EN (SRT)', embedded: false }],
    };

    render(
      <QueryClientProvider client={queryClient}>
        <VideoPlayerModal item={mediaWithSub} apiClient={apiClient} onClose={vi.fn()} />
      </QueryClientProvider>,
    );

    const video = screen.getByTestId('locaflix-video-element') as HTMLVideoElement;
    const listeners = new Map<string, () => void>();
    const mockTrack = {
      mode: 'disabled' as TextTrackMode,
      activeCues: [{ text: 'First subtitle line\n<i>Second subtitle line</i>' }],
      addEventListener: (event: string, fn: () => void) => listeners.set(event, fn),
      removeEventListener: (event: string) => listeners.delete(event),
    };
    Object.defineProperty(video, 'textTracks', {
      configurable: true,
      value: [mockTrack],
    });

    // Act: enable English subtitle track
    fireEvent.click(screen.getByRole('button', { name: /subtitles/i }));
    fireEvent.click(screen.getByRole('menuitemradio', { name: /EN \(SRT\)/i }));

    // Assert: native track set to 'hidden' (preventing low duplicate caption) and elevated overlay renders clean lines
    await waitFor(() => {
      expect(mockTrack.mode).toBe('hidden');
      const overlay = screen.getByTestId('subtitle-overlay');
      expect(overlay).toHaveTextContent('First subtitle line');
      expect(overlay).toHaveTextContent('Second subtitle line');
      expect(overlay.className).toContain('bottom-32');
    });
  });

  it('should invoke video.webkitEnterFullscreen on iOS Mobile Chrome and stay in sync with fullscreen events', async () => {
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
      streamToken: 'scoped-tok-fs',
      expiresAt: '2026-12-20T06:00:00Z',
    });

    render(
      <QueryClientProvider client={queryClient}>
        <VideoPlayerModal item={DIRECT_PLAY_MEDIA} apiClient={apiClient} onClose={vi.fn()} />
      </QueryClientProvider>,
    );

    const dialog = screen.getByRole('dialog');
    const video = screen.getByTestId('locaflix-video-element') as HTMLVideoElement & {
      webkitEnterFullscreen?: () => void;
    };
    Object.defineProperty(dialog, 'requestFullscreen', { value: undefined, configurable: true });
    Object.defineProperty(video, 'requestFullscreen', { value: undefined, configurable: true });
    const webkitEnterSpy = vi.fn();
    video.webkitEnterFullscreen = webkitEnterSpy;

    // Act 1: Click fullscreen toggle -> calls video.webkitEnterFullscreen()
    fireEvent.click(screen.getByRole('button', { name: /enter fullscreen/i }));

    await waitFor(() => {
      expect(webkitEnterSpy).toHaveBeenCalledTimes(1);
      expect(screen.getByRole('button', { name: /exit fullscreen/i })).toBeInTheDocument();
    });

    // Act 2: Native browser exits fullscreen -> icon automatically reverts to Enter fullscreen
    act(() => {
      video.dispatchEvent(new Event('webkitendfullscreen'));
    });

    expect(screen.getByRole('button', { name: /enter fullscreen/i })).toBeInTheDocument();
  });
});
