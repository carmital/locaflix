import type { MediaItem, QualityOption, StreamingMode } from './api.js';

export type PlayerStatus = 'idle' | 'loading' | 'playing' | 'paused' | 'buffering' | 'ended' | 'error';

export interface PlayerState {
  activeMedia: MediaItem | null;
  streamToken: string | null;
  streamTokenExpiresAt: string | null;
  status: PlayerStatus;
  isPlaying: boolean;
  isMuted: boolean;
  volume: number;
  currentTimeSeconds: number;
  durationSeconds: number;
  bufferedSeconds: number;
  selectedQuality: QualityOption;
  effectiveStreamingMode: StreamingMode | null;
  activeSubtitleTrackIndex: number | null;
  errorMessage: string | null;
}
