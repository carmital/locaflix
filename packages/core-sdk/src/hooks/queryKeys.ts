import type { CatalogQueryParams } from '../network/apiClient.js';

export const catalogKeys = {
  all: ['catalog'] as const,
  sections: (params?: CatalogQueryParams) =>
    ['catalog', 'sections', params?.search ?? '', params?.genre ?? ''] as const,
};

export const mediaKeys = {
  all: ['media'] as const,
  detail: (mediaId: number) => ['media', 'detail', mediaId] as const,
};

export const seriesKeys = {
  all: ['series'] as const,
  detail: (seriesId: number) => ['series', 'detail', seriesId] as const,
};

export const playbackKeys = {
  all: ['playback'] as const,
  continueWatching: () => ['playback', 'continue-watching'] as const,
};

export const streamKeys = {
  token: (mediaId: number) => ['stream', 'token', mediaId] as const,
  storyboardVtt: (mediaId: number) => ['stream', 'storyboard-vtt', mediaId] as const,
};

export const pairingKeys = {
  poll: (deviceCode: string) => ['pairing', 'poll', deviceCode] as const,
};

export const healthKeys = {
  status: () => ['health', 'status'] as const,
};

export const adminKeys = {
  all: ['admin'] as const,
  config: () => ['admin', 'config'] as const,
  systemInfo: () => ['admin', 'system-info'] as const,
  users: () => ['admin', 'users'] as const,
  invites: () => ['admin', 'invites'] as const,
};

export const ssoKeys = {
  providers: () => ['auth', 'sso', 'providers'] as const,
};
