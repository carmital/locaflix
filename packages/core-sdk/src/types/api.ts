export type ClientPlatform = 'WEB' | 'IOS' | 'ANDROID' | 'ANDROID_TV' | 'APPLE_TV';
export type NetworkMode = 'LAN' | 'WAN';
export type ConnectionMode = NetworkMode | 'PROBING';
export type StreamingMode = 'DIRECT_PLAY' | 'DIRECT_STREAM_REMUX' | 'HLS_TRANSCODE';
export type MediaType = 'MOVIE' | 'EPISODE';
export type HdrFormat = 'SDR' | 'HDR10' | 'DOLBY_VISION';
export type QualityOption = 'original' | 'auto' | '1080p' | '720p' | '480p';

export interface HealthStatusResponse {
  status: string;
  serverName: string;
  version: string;
  serverTime: string;
  virtualThreadsActive: boolean;
}

export interface UserProfileDto {
  id: number;
  username: string;
  displayName: string;
  role: string;
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface RefreshTokenRequest {
  refreshToken: string;
}

export interface AuthTokenResponse {
  accessToken: string;
  refreshToken: string;
  expiresInSeconds: number;
  user: UserProfileDto;
}

export interface StreamTokenRequest {
  mediaId: number;
}

export interface StreamTokenResponse {
  streamToken: string;
  expiresAt: string;
}

export interface SubtitleTrack {
  id: number;
  streamIndex: number;
  languageCode: string;
  label: string;
  embedded: boolean;
}

export interface MediaItem {
  id: number;
  mediaType: MediaType;
  title: string;
  overview: string | null;
  containerFormat: string;
  videoCodec: string;
  hdrFormat: HdrFormat;
  audioCodec: string;
  audioChannels: number;
  width: number;
  height: number;
  resolutionBadge: string;
  durationSeconds: number;
  releaseYear: number | null;
  ageRating: string | null;
  genres: string[];
  posterUrl: string | null;
  backdropUrl: string | null;
  streamingMode: StreamingMode;
  streamUrl: string;
  subtitles: SubtitleTrack[];
  resumePositionSeconds: number | null;
  lastClientPlatform: ClientPlatform | null;
  seriesId: number | null;
  seasonNumber: number | null;
  episodeNumber: number | null;
}

export interface CatalogRow {
  id: string;
  title: string;
  items: MediaItem[];
}

export interface CatalogSectionsResponse {
  featuredHero: MediaItem | null;
  continueWatching: MediaItem[];
  rows: CatalogRow[];
}

export interface SeasonDetail {
  id: number;
  seasonNumber: number;
  title: string;
  episodes: MediaItem[];
}

export interface SeriesDetail {
  id: number;
  title: string;
  overview: string | null;
  releaseYear: number | null;
  ageRating: string | null;
  posterUrl: string | null;
  backdropUrl: string | null;
  seasons: SeasonDetail[];
}

export interface LibraryScanResponse {
  indexedCount: number;
}

export interface PlaybackHeartbeatRequest {
  mediaId: number;
  positionSeconds: number;
  durationSeconds: number;
}

export interface PlaybackProgressResponse {
  mediaId: number;
  positionSeconds: number;
  durationSeconds: number;
  progressPercent: number;
  completed: boolean;
  lastClientPlatform: ClientPlatform;
  updatedAt: string;
  nextEpisodeMediaId: number | null;
}

export interface DeviceCodeRequest {
  platform: ClientPlatform;
  deviceName: string;
}

export interface DeviceCodeResponse {
  deviceCode: string;
  userCode: string;
  qrPayload: string;
  expiresInSeconds: number;
  pollIntervalSeconds: number;
}

export interface DeviceActivateRequest {
  userCode: string;
}

export interface DeviceActivateResponse {
  pairedDeviceName: string;
  clientPlatform: ClientPlatform;
  approvedAt: string;
}

export interface DevicePollRequest {
  deviceCode: string;
}

export type DevicePollResponse =
  | {
      status: 'PENDING';
      accessToken: null;
      refreshToken: null;
      expiresInSeconds: null;
      user: null;
      localServerUrl: null;
      remoteServerUrl: null;
    }
  | {
      status: 'APPROVED';
      accessToken: string;
      refreshToken: string;
      expiresInSeconds: number;
      user: UserProfileDto;
      localServerUrl: string;
      remoteServerUrl: string;
    };

export interface ProblemDetailPayload {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  timestamp?: string;
}
