import { buildClientHeaders } from '../capabilities/clientProfiles.js';
import {
  API_V1_PREFIX,
  HEADER_AUTHORIZATION,
  STREAM_TOKEN_PARAM,
} from '../constants.js';
import type {
  AdminCacheClearResponse,
  AdminServerConfigDto,
  AdminServerConfigUpdateRequest,
  AdminSystemInfoDto,
  AdminUserDto,
  AuthTokenResponse,
  CatalogSectionsResponse,
  ClientPlatform,
  CreateInviteRequest,
  DeviceActivateRequest,
  DeviceActivateResponse,
  DeviceCodeRequest,
  DeviceCodeResponse,
  DevicePollResponse,
  HealthStatusResponse,
  InviteDto,
  LibraryScanResponse,
  LinkedIdentityDto,
  LoginRequest,
  MediaItem,
  NetworkMode,
  PlaybackHeartbeatRequest,
  PlaybackProgressResponse,
  ProblemDetailPayload,
  PublicInviteInfoDto,
  RefreshTokenRequest,
  SeriesDetail,
  SignupWithInviteRequest,
  SsoCallbackRequest,
  SsoProviderDto,
  StreamTokenResponse,
  UpdateUserAccessRequest,
  UserProfileDto,
} from '../types/api.js';
import { normalizeBaseUrl } from './connectionManager.js';

export class LocaflixApiError extends Error {
  public readonly status: number;
  public readonly title: string;
  public readonly detail: string;
  public readonly problemType: string | undefined;
  public readonly instance: string | undefined;
  public readonly retryAfterSeconds: number | undefined;

  public constructor(params: {
    status: number;
    title: string;
    detail: string;
    problemType?: string;
    instance?: string;
    retryAfterSeconds?: number;
  }) {
    super(params.detail || params.title);
    this.name = 'LocaflixApiError';
    this.status = params.status;
    this.title = params.title;
    this.detail = params.detail;
    this.problemType = params.problemType;
    this.instance = params.instance;
    this.retryAfterSeconds = params.retryAfterSeconds;
  }
}

export interface LocaflixApiClientConfig {
  platform: ClientPlatform;
  getBaseUrl: () => string;
  getNetworkMode: () => NetworkMode;
  getAccessToken: () => string | null;
  getRefreshToken: () => string | null;
  onTokensRefreshed?: (tokens: AuthTokenResponse) => void;
  onAuthExpired?: () => void;
  fetchImpl?: typeof fetch;
}

export interface CatalogQueryParams {
  search?: string;
  genre?: string;
}

interface RequestOptions {
  method: 'GET' | 'POST' | 'PUT' | 'DELETE';
  path: string;
  body?: unknown;
  skipAuth?: boolean;
  responseType?: 'json' | 'text' | 'void';
}

export class LocaflixApiClient {
  private readonly config: LocaflixApiClientConfig;
  private inflightRefresh: Promise<AuthTokenResponse | null> | null = null;

  public constructor(config: LocaflixApiClientConfig) {
    this.config = config;
  }

  public getHealth(): Promise<HealthStatusResponse> {
    return this.request<HealthStatusResponse>({
      method: 'GET',
      path: `${API_V1_PREFIX}/health`,
      skipAuth: true,
    });
  }

  public login(payload: LoginRequest): Promise<AuthTokenResponse> {
    return this.request<AuthTokenResponse>({
      method: 'POST',
      path: `${API_V1_PREFIX}/auth/login`,
      body: payload,
      skipAuth: true,
    });
  }

  public refresh(payload: RefreshTokenRequest): Promise<AuthTokenResponse> {
    return this.request<AuthTokenResponse>({
      method: 'POST',
      path: `${API_V1_PREFIX}/auth/refresh`,
      body: payload,
      skipAuth: true,
    });
  }

  public getMe(): Promise<UserProfileDto> {
    return this.request<UserProfileDto>({
      method: 'GET',
      path: `${API_V1_PREFIX}/auth/me`,
    });
  }

  public issueStreamToken(mediaId: number): Promise<StreamTokenResponse> {
    return this.request<StreamTokenResponse>({
      method: 'POST',
      path: `${API_V1_PREFIX}/auth/stream-token`,
      body: { mediaId },
    });
  }

  public getCatalogSections(params?: CatalogQueryParams): Promise<CatalogSectionsResponse> {
    const query = new URLSearchParams();
    if (params?.search && params.search.trim().length > 0) {
      query.set('search', params.search.trim());
    }
    if (params?.genre && params.genre.trim().length > 0) {
      query.set('genre', params.genre.trim());
    }
    const qs = query.toString();
    const path = `${API_V1_PREFIX}/library/sections${qs.length > 0 ? `?${qs}` : ''}`;
    return this.request<CatalogSectionsResponse>({ method: 'GET', path });
  }

  public triggerLibraryScan(): Promise<LibraryScanResponse> {
    return this.request<LibraryScanResponse>({
      method: 'POST',
      path: `${API_V1_PREFIX}/library/scan`,
    });
  }

  public getMediaDetail(mediaId: number): Promise<MediaItem> {
    return this.request<MediaItem>({
      method: 'GET',
      path: `${API_V1_PREFIX}/media/${mediaId}`,
    });
  }

  public getSeriesDetail(seriesId: number): Promise<SeriesDetail> {
    return this.request<SeriesDetail>({
      method: 'GET',
      path: `${API_V1_PREFIX}/series/${seriesId}`,
    });
  }

  public recordPlaybackProgress(
    payload: PlaybackHeartbeatRequest,
  ): Promise<PlaybackProgressResponse> {
    return this.request<PlaybackProgressResponse>({
      method: 'POST',
      path: `${API_V1_PREFIX}/playback/progress`,
      body: payload,
    });
  }

  public getContinueWatching(): Promise<MediaItem[]> {
    return this.request<MediaItem[]>({
      method: 'GET',
      path: `${API_V1_PREFIX}/playback/continue-watching`,
    });
  }

  public initiateDeviceCode(payload: DeviceCodeRequest): Promise<DeviceCodeResponse> {
    return this.request<DeviceCodeResponse>({
      method: 'POST',
      path: `${API_V1_PREFIX}/auth/device-code`,
      body: payload,
      skipAuth: true,
    });
  }

  public activateDeviceCode(payload: DeviceActivateRequest): Promise<DeviceActivateResponse> {
    return this.request<DeviceActivateResponse>({
      method: 'POST',
      path: `${API_V1_PREFIX}/auth/device-activate`,
      body: payload,
    });
  }

  public pollDeviceCode(deviceCode: string): Promise<DevicePollResponse> {
    return this.request<DevicePollResponse>({
      method: 'POST',
      path: `${API_V1_PREFIX}/auth/device-poll`,
      body: { deviceCode },
      skipAuth: true,
    });
  }

  public getStoryboardVtt(mediaId: number, streamToken: string): Promise<string> {
    const encodedToken = encodeURIComponent(streamToken);
    return this.request<string>({
      method: 'GET',
      path: `${API_V1_PREFIX}/media/${mediaId}/storyboard.vtt?${STREAM_TOKEN_PARAM}=${encodedToken}`,
      skipAuth: true,
      responseType: 'text',
    });
  }

  public getAdminConfig(): Promise<AdminServerConfigDto> {
    return this.request<AdminServerConfigDto>({
      method: 'GET',
      path: `${API_V1_PREFIX}/admin/config`,
    });
  }

  public updateAdminConfig(
    payload: AdminServerConfigUpdateRequest,
  ): Promise<AdminServerConfigDto> {
    return this.request<AdminServerConfigDto>({
      method: 'PUT',
      path: `${API_V1_PREFIX}/admin/config`,
      body: payload,
    });
  }

  public resetAdminConfig(): Promise<AdminServerConfigDto> {
    return this.request<AdminServerConfigDto>({
      method: 'POST',
      path: `${API_V1_PREFIX}/admin/config/reset`,
    });
  }

  public getAdminSystemInfo(): Promise<AdminSystemInfoDto> {
    return this.request<AdminSystemInfoDto>({
      method: 'GET',
      path: `${API_V1_PREFIX}/admin/system-info`,
    });
  }

  public clearAdminCache(): Promise<AdminCacheClearResponse> {
    return this.request<AdminCacheClearResponse>({
      method: 'POST',
      path: `${API_V1_PREFIX}/admin/cache/clear`,
    });
  }

  public getSsoProviders(): Promise<SsoProviderDto[]> {
    return this.request<SsoProviderDto[]>({
      method: 'GET',
      path: `${API_V1_PREFIX}/auth/sso/providers`,
      skipAuth: true,
    });
  }

  public loginWithSso(payload: SsoCallbackRequest): Promise<AuthTokenResponse> {
    return this.request<AuthTokenResponse>({
      method: 'POST',
      path: `${API_V1_PREFIX}/auth/sso/callback`,
      body: payload,
      skipAuth: true,
    });
  }

  public linkSsoIdentity(payload: SsoCallbackRequest): Promise<LinkedIdentityDto> {
    return this.request<LinkedIdentityDto>({
      method: 'POST',
      path: `${API_V1_PREFIX}/auth/sso/link`,
      body: payload,
    });
  }

  public inspectInvite(token: string): Promise<PublicInviteInfoDto> {
    return this.request<PublicInviteInfoDto>({
      method: 'GET',
      path: `${API_V1_PREFIX}/auth/invites/${encodeURIComponent(token)}`,
      skipAuth: true,
    });
  }

  public signupWithInvite(payload: SignupWithInviteRequest): Promise<AuthTokenResponse> {
    return this.request<AuthTokenResponse>({
      method: 'POST',
      path: `${API_V1_PREFIX}/auth/signup-with-invite`,
      body: payload,
      skipAuth: true,
    });
  }

  public listAdminInvites(): Promise<InviteDto[]> {
    return this.request<InviteDto[]>({
      method: 'GET',
      path: `${API_V1_PREFIX}/admin/invites`,
    });
  }

  public createAdminInvite(payload: CreateInviteRequest): Promise<InviteDto> {
    return this.request<InviteDto>({
      method: 'POST',
      path: `${API_V1_PREFIX}/admin/invites`,
      body: payload,
    });
  }

  public revokeAdminInvite(inviteId: number): Promise<void> {
    return this.request<void>({
      method: 'DELETE',
      path: `${API_V1_PREFIX}/admin/invites/${inviteId}`,
      responseType: 'void',
    });
  }

  public listAdminUsers(): Promise<AdminUserDto[]> {
    return this.request<AdminUserDto[]>({
      method: 'GET',
      path: `${API_V1_PREFIX}/admin/users`,
    });
  }

  public updateAdminUserAccess(
    userId: number,
    payload: UpdateUserAccessRequest,
  ): Promise<AdminUserDto> {
    return this.request<AdminUserDto>({
      method: 'PUT',
      path: `${API_V1_PREFIX}/admin/users/${userId}/access`,
      body: payload,
    });
  }

  public suspendAdminUser(userId: number): Promise<AdminUserDto> {
    return this.request<AdminUserDto>({
      method: 'POST',
      path: `${API_V1_PREFIX}/admin/users/${userId}/suspend`,
    });
  }

  public activateAdminUser(userId: number): Promise<AdminUserDto> {
    return this.request<AdminUserDto>({
      method: 'POST',
      path: `${API_V1_PREFIX}/admin/users/${userId}/activate`,
    });
  }

  public deleteAdminUser(userId: number): Promise<void> {
    return this.request<void>({
      method: 'DELETE',
      path: `${API_V1_PREFIX}/admin/users/${userId}`,
      responseType: 'void',
    });
  }

  public buildAuthenticatedMediaUrl(relativeOrAbsolutePath: string, streamToken: string): string {
    const trimmed = relativeOrAbsolutePath.trim();
    if (trimmed.startsWith('http://') || trimmed.startsWith('https://')) {
      return trimmed;
    }
    const baseUrl = normalizeBaseUrl(this.config.getBaseUrl());
    const normalizedPath = trimmed.startsWith('/') ? trimmed : `/${trimmed}`;
    const separator = normalizedPath.includes('?') ? '&' : '?';
    return `${baseUrl}${normalizedPath}${separator}${STREAM_TOKEN_PARAM}=${encodeURIComponent(streamToken)}`;
  }

  public buildSubtitleUrl(mediaId: number, trackIndex: number, streamToken: string): string {
    return this.buildAuthenticatedMediaUrl(
      `${API_V1_PREFIX}/media/${mediaId}/subtitles/${trackIndex}`,
      streamToken,
    );
  }

  public buildStoryboardImageUrl(mediaId: number, streamToken: string): string {
    return this.buildAuthenticatedMediaUrl(
      `${API_V1_PREFIX}/media/${mediaId}/storyboard.jpg`,
      streamToken,
    );
  }

  public buildArtworkUrl(
    mediaId: number,
    artworkType: 'poster' | 'backdrop',
    streamToken: string,
  ): string {
    return this.buildAuthenticatedMediaUrl(
      `${API_V1_PREFIX}/media/${mediaId}/artwork/${artworkType}`,
      streamToken,
    );
  }

  private async request<T>(options: RequestOptions, isRetry = false): Promise<T> {
    const fetchFn = this.config.fetchImpl ?? globalThis.fetch;
    const baseUrl = normalizeBaseUrl(this.config.getBaseUrl());
    const url = `${baseUrl}${options.path}`;

    const headers: Record<string, string> = {
      ...buildClientHeaders(this.config.platform, this.config.getNetworkMode()),
    };

    if (options.body !== undefined) {
      headers['Content-Type'] = 'application/json';
    }

    if (!options.skipAuth) {
      const accessToken = this.config.getAccessToken();
      if (accessToken) {
        headers[HEADER_AUTHORIZATION] = `Bearer ${accessToken}`;
      }
    }

    const response = await fetchFn(url, {
      method: options.method,
      headers,
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
    });

    if (response.status === 401 && !options.skipAuth && !isRetry) {
      const refreshed = await this.tryRefreshTokens();
      if (refreshed !== null) {
        return this.request<T>(options, true);
      }
    }

    if (!response.ok) {
      throw await parseApiError(response);
    }

    if (options.responseType === 'void' || response.status === 204) {
      return undefined as T;
    }

    if (options.responseType === 'text') {
      return (await response.text()) as T;
    }

    return (await response.json()) as T;
  }

  private async tryRefreshTokens(): Promise<AuthTokenResponse | null> {
    const refreshToken = this.config.getRefreshToken();
    if (!refreshToken) {
      this.config.onAuthExpired?.();
      return null;
    }

    if (this.inflightRefresh !== null) {
      return this.inflightRefresh;
    }

    const refreshPromise = (async (): Promise<AuthTokenResponse | null> => {
      try {
        const refreshed = await this.refresh({ refreshToken });
        this.config.onTokensRefreshed?.(refreshed);
        return refreshed;
      } catch {
        this.config.onAuthExpired?.();
        return null;
      } finally {
        this.inflightRefresh = null;
      }
    })();

    this.inflightRefresh = refreshPromise;
    return refreshPromise;
  }
}

async function parseApiError(response: Response): Promise<LocaflixApiError> {
  const retryAfterHeader = response.headers.get('Retry-After');
  const retryAfterSeconds =
    retryAfterHeader !== null && /^\d+$/.test(retryAfterHeader.trim())
      ? Number.parseInt(retryAfterHeader.trim(), 10)
      : undefined;

  let problem: ProblemDetailPayload | null = null;
  try {
    const raw: unknown = await response.json();
    if (typeof raw === 'object' && raw !== null) {
      problem = raw as ProblemDetailPayload;
    }
  } catch {
    // Non-JSON error response
  }

  return new LocaflixApiError({
    status: problem?.status ?? response.status,
    title: problem?.title ?? (response.statusText || 'Request Failed'),
    detail: problem?.detail ?? `HTTP ${response.status} error`,
    problemType: problem?.type,
    instance: problem?.instance,
    retryAfterSeconds,
  });
}
