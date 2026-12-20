import { create } from 'zustand';
import type { MediaItem, QualityOption, StreamingMode } from '../types/api.js';
import type { PlayerState, PlayerStatus } from '../types/player.js';

export interface PlayerStoreActions {
  openMedia: (media: MediaItem, streamToken: string | null, expiresAt: string | null) => void;
  setStreamSession: (streamToken: string, expiresAt: string) => void;
  closePlayer: () => void;
  setStatus: (status: PlayerStatus) => void;
  setPlaying: (isPlaying: boolean) => void;
  setProgress: (currentTimeSeconds: number, durationSeconds: number, bufferedSeconds?: number) => void;
  setVolume: (volume: number) => void;
  toggleMute: () => void;
  setQuality: (quality: QualityOption) => void;
  setActiveSubtitleTrack: (trackIndex: number | null) => void;
  setError: (message: string | null) => void;
  reset: () => void;
}

export type PlayerStoreState = PlayerState & PlayerStoreActions;

const INITIAL_PLAYER_STATE: PlayerState = {
  activeMedia: null,
  streamToken: null,
  streamTokenExpiresAt: null,
  status: 'idle',
  isPlaying: false,
  isMuted: false,
  volume: 1,
  currentTimeSeconds: 0,
  durationSeconds: 0,
  bufferedSeconds: 0,
  selectedQuality: 'original',
  effectiveStreamingMode: null,
  activeSubtitleTrackIndex: null,
  errorMessage: null,
};

export const usePlayerStore = create<PlayerStoreState>((set) => ({
  ...INITIAL_PLAYER_STATE,

  openMedia(media: MediaItem, streamToken: string | null, expiresAt: string | null): void {
    const defaultQuality: QualityOption =
      media.streamingMode === 'DIRECT_PLAY' ? 'original' : 'auto';
    set({
      activeMedia: media,
      streamToken,
      streamTokenExpiresAt: expiresAt,
      status: 'loading',
      isPlaying: false,
      currentTimeSeconds: media.resumePositionSeconds ?? 0,
      durationSeconds: media.durationSeconds,
      bufferedSeconds: 0,
      selectedQuality: defaultQuality,
      effectiveStreamingMode: media.streamingMode,
      activeSubtitleTrackIndex: null,
      errorMessage: null,
    });
  },

  setStreamSession(streamToken: string, expiresAt: string): void {
    set({ streamToken, streamTokenExpiresAt: expiresAt });
  },

  closePlayer(): void {
    set({ ...INITIAL_PLAYER_STATE });
  },

  setStatus(status: PlayerStatus): void {
    set({
      status,
      isPlaying: status === 'playing',
    });
  },

  setPlaying(isPlaying: boolean): void {
    set((state) => ({
      isPlaying,
      status: isPlaying ? 'playing' : state.status === 'playing' ? 'paused' : state.status,
    }));
  },

  setProgress(
    currentTimeSeconds: number,
    durationSeconds: number,
    bufferedSeconds?: number,
  ): void {
    set((state) => ({
      currentTimeSeconds: Number.isFinite(currentTimeSeconds)
        ? Math.max(0, currentTimeSeconds)
        : state.currentTimeSeconds,
      durationSeconds:
        Number.isFinite(durationSeconds) && durationSeconds > 0
          ? durationSeconds
          : state.durationSeconds,
      bufferedSeconds:
        bufferedSeconds !== undefined && Number.isFinite(bufferedSeconds)
          ? Math.max(0, bufferedSeconds)
          : state.bufferedSeconds,
    }));
  },

  setVolume(volume: number): void {
    const clamped = Math.min(1, Math.max(0, volume));
    set({ volume: clamped, isMuted: clamped === 0 });
  },

  toggleMute(): void {
    set((state) => ({ isMuted: !state.isMuted }));
  },

  setQuality(quality: QualityOption): void {
    set((state) => {
      let effectiveStreamingMode: StreamingMode | null = state.effectiveStreamingMode;
      if (state.activeMedia !== null) {
        if (quality === 'original') {
          effectiveStreamingMode = state.activeMedia.streamingMode;
        } else if (quality === 'auto') {
          effectiveStreamingMode =
            state.activeMedia.streamingMode === 'DIRECT_PLAY'
              ? 'HLS_TRANSCODE'
              : state.activeMedia.streamingMode;
        } else {
          effectiveStreamingMode = 'HLS_TRANSCODE';
        }
      }
      return { selectedQuality: quality, effectiveStreamingMode };
    });
  },

  setActiveSubtitleTrack(trackIndex: number | null): void {
    set({ activeSubtitleTrackIndex: trackIndex });
  },

  setError(message: string | null): void {
    set({
      errorMessage: message,
      status: message ? 'error' : 'idle',
      isPlaying: false,
    });
  },

  reset(): void {
    set({ ...INITIAL_PLAYER_STATE });
  },
}));
