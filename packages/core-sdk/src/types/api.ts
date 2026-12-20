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

export type ContentScope = 'MOVIES' | 'TV_SHOWS' | 'KIDS';
export type SsoProviderType = 'GOOGLE' | 'MICROSOFT' | 'APPLE';

export interface UserProfileDto {
  id: number;
  username: string;
  displayName: string;
  role: string;
  allowedContentScopes?: ContentScope[];
  maxAgeRating?: string;
}

export interface SsoProviderDto {
  provider: SsoProviderType;
  displayName: string;
  clientId: string;
  authorizationEndpoint: string;
  enabled: boolean;
}

export interface SsoCallbackRequest {
  provider: SsoProviderType;
  idToken: string;
}

export interface LinkedIdentityDto {
  provider: SsoProviderType;
  email: string | null;
  linkedAt: string;
}

export interface CreateInviteRequest {
  assignedRole: 'ADMIN' | 'MEMBER' | 'KID';
  allowedContentScopes: ContentScope[];
  maxAgeRating?: string;
  maxUses?: number;
  expiresInHours?: number;
  note?: string;
}

export interface InviteDto {
  id: number;
  assignedRole: 'ADMIN' | 'MEMBER' | 'KID';
  allowedContentScopes: ContentScope[];
  maxAgeRating: string;
  maxUses: number;
  usesCount: number;
  expiresAt: string;
  revokedAt: string | null;
  note: string | null;
  status: 'ACTIVE' | 'EXPIRED' | 'REVOKED' | 'EXHAUSTED';
  createdAt: string;
  inviteToken: string | null;
  shareUrl: string | null;
}

export interface PublicInviteInfoDto {
  assignedRole: 'ADMIN' | 'MEMBER' | 'KID';
  allowedContentScopes: ContentScope[];
  maxAgeRating: string;
  note: string | null;
  expiresAt: string;
  remainingUses: number;
  ssoProviders: SsoProviderDto[];
}

export interface SignupWithInviteRequest {
  inviteToken: string;
  username: string;
  displayName: string;
  password?: string;
  email?: string;
  ssoProvider?: SsoProviderType;
  ssoIdToken?: string;
}

export interface AdminUserDto {
  id: number;
  username: string;
  displayName: string;
  email: string | null;
  role: 'ADMIN' | 'MEMBER' | 'KID' | 'USER';
  status: 'ACTIVE' | 'SUSPENDED';
  allowedContentScopes: ContentScope[];
  maxAgeRating: string;
  linkedIdentities: LinkedIdentityDto[];
  createdAt: string;
}

export interface UpdateUserAccessRequest {
  role: 'ADMIN' | 'MEMBER' | 'KID';
  allowedContentScopes: ContentScope[];
  maxAgeRating?: string;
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

export interface AdminServerConfigDto {
  serverName: string;
  libraryPaths: string[];
  scratchDir: string;
  directPlayChunkBytes: number;
  watchEnabled: boolean;
  scanBatchSize: number;
  tmdbConfigured: boolean;
  tmdbBaseUrl: string;
  ffmpegBinary: string;
  hardwareAccelerationMode: string;
  segmentDurationSeconds: number;
  idleTimeoutSeconds: number;
  segmentWaitTimeoutMs: number;
  seekAheadThresholdSegments: number;
  mdnsEnabled: boolean;
  mdnsServiceName: string;
  localServerUrl: string;
  remoteServerUrl: string;
  allowedOrigins: string[];
  jwtExpirationSeconds: number;
  refreshExpirationSeconds: number;
  streamTokenExpirationSeconds: number;
  loginRateLimitMaxAttempts: number;
  loginRateLimitWindowSeconds: number;
  jwtSecretMasked: string;
  hasPersistedOverrides: boolean;
  lastUpdatedAt: string | null;
  lastUpdatedBy: string | null;
}

export interface AdminServerConfigUpdateRequest {
  serverName: string;
  libraryPaths: string[];
  scratchDir: string;
  directPlayChunkBytes: number;
  watchEnabled: boolean;
  scanBatchSize: number;
  tmdbBaseUrl: string;
  ffmpegBinary: string;
  hardwareAccelerationMode: string;
  segmentDurationSeconds: number;
  idleTimeoutSeconds: number;
  segmentWaitTimeoutMs: number;
  seekAheadThresholdSegments: number;
  mdnsEnabled: boolean;
  mdnsServiceName: string;
  localServerUrl: string;
  remoteServerUrl: string;
  allowedOrigins: string[];
  jwtExpirationSeconds: number;
  refreshExpirationSeconds: number;
  streamTokenExpirationSeconds: number;
  loginRateLimitMaxAttempts: number;
  loginRateLimitWindowSeconds: number;
}

export interface AdminSystemInfoDto {
  serverName: string;
  serverVersion: string;
  javaVersion: string;
  osName: string;
  osArch: string;
  virtualThreadsActive: boolean;
  activeEncoder: string;
  activeTranscodeSessions: number;
  totalMediaItems: number;
  totalUsers: number;
  scratchDir: string;
  scratchBytesUsed: number;
  artworkCacheBytesUsed: number;
  storyboardCacheBytesUsed: number;
  serverTime: string;
}

export interface AdminCacheClearResponse {
  deletedFiles: number;
  reclaimedBytes: number;
  clearedAt: string;
}
