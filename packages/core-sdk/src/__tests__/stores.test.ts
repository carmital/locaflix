import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AUTH_STORAGE_KEY, useAuthStore } from '../store/authStore.js';
import { CONNECTION_STORAGE_KEY, useConnectionStore } from '../store/connectionStore.js';
import { usePlayerStore } from '../store/playerStore.js';
import { createMemoryStorageAdapter } from '../store/storage.js';
import type { MediaItem } from '../types/api.js';

const SAMPLE_MEDIA: MediaItem = {
  id: 101,
  mediaType: 'MOVIE',
  title: 'Dune',
  overview: 'Desert planet epic.',
  containerFormat: 'mp4',
  videoCodec: 'h264',
  hdrFormat: 'SDR',
  audioCodec: 'aac',
  audioChannels: 6,
  width: 1920,
  height: 1080,
  resolutionBadge: '1080p',
  durationSeconds: 9300,
  releaseYear: 2021,
  ageRating: 'PG-13',
  genres: ['Sci-Fi'],
  posterUrl: '/api/v1/media/101/artwork/poster',
  backdropUrl: '/api/v1/media/101/artwork/backdrop',
  streamingMode: 'DIRECT_PLAY',
  streamUrl: '/api/v1/media/101/stream',
  subtitles: [],
  resumePositionSeconds: 420,
  lastClientPlatform: 'APPLE_TV',
  seriesId: null,
  seasonNumber: null,
  episodeNumber: null,
};

describe('core-sdk Zustand stores', () => {
  beforeEach(() => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    usePlayerStore.getState().reset();
  });

  it('should persist and rehydrate auth session via platform-agnostic StorageAdapter', async () => {
    // Arrange
    const storage = createMemoryStorageAdapter();

    // Act
    await useAuthStore.getState().setSession(
      {
        accessToken: 'jwt-123',
        refreshToken: 'ref-456',
        expiresInSeconds: 3600,
        user: { id: 1, username: 'admin', displayName: 'Admin', role: 'ADMIN' },
      },
      storage,
    );
    expect(storage.getItem(AUTH_STORAGE_KEY)).toContain('jwt-123');

    useAuthStore.getState().reset();
    expect(useAuthStore.getState().isAuthenticated).toBe(false);

    await useAuthStore.getState().hydrate(storage);

    // Assert
    const hydrated = useAuthStore.getState();
    expect(hydrated.isAuthenticated).toBe(true);
    expect(hydrated.accessToken).toBe('jwt-123');
    expect(hydrated.user?.username).toBe('admin');

    await useAuthStore.getState().clearSession(storage);
    expect(useAuthStore.getState().isAuthenticated).toBe(false);
    expect(storage.getItem(AUTH_STORAGE_KEY)).toBeNull();
  });

  it('should persist endpoints and resolve optimal LAN/WAN connection in connectionStore', async () => {
    // Arrange
    const storage = createMemoryStorageAdapter();
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(
      new Response(
        JSON.stringify({
          status: 'UP',
          serverName: 'Home NAS',
          version: '0.1.0',
          serverTime: '2026-12-20T00:00:00Z',
          virtualThreadsActive: true,
        }),
        { status: 200 },
      ),
    );

    // Act
    await useConnectionStore.getState().setEndpoints(
      {
        localAddress: 'http://192.168.1.50:8080/',
        remoteAddress: 'https://stream.locaflix.example/',
      },
      storage,
    );
    const resolved = await useConnectionStore.getState().probeAndConnect({ fetchImpl: fetchMock });

    // Assert
    expect(storage.getItem(CONNECTION_STORAGE_KEY)).toContain('192.168.1.50');
    expect(resolved.mode).toBe('LAN');
    expect(useConnectionStore.getState().serverName).toBe('Home NAS');
    expect(useConnectionStore.getState().getEffectiveNetworkMode()).toBe('LAN');
  });

  it('should manage player lifecycle, resume position, quality override, and subtitles', () => {
    // Arrange & Act
    usePlayerStore.getState().openMedia(SAMPLE_MEDIA, 'stream-tok', '2026-12-20T06:00:00Z');
    usePlayerStore.getState().setPlaying(true);
    usePlayerStore.getState().setProgress(500, 9300, 620);
    usePlayerStore.getState().setQuality('720p');
    usePlayerStore.getState().setActiveSubtitleTrack(2);

    // Assert
    const state = usePlayerStore.getState();
    expect(state.activeMedia?.id).toBe(101);
    expect(state.isPlaying).toBe(true);
    expect(state.currentTimeSeconds).toBe(500);
    expect(state.selectedQuality).toBe('720p');
    expect(state.effectiveStreamingMode).toBe('HLS_TRANSCODE');
    expect(state.activeSubtitleTrackIndex).toBe(2);

    usePlayerStore.getState().closePlayer();
    expect(usePlayerStore.getState().activeMedia).toBeNull();
    expect(usePlayerStore.getState().status).toBe('idle');
  });
});
