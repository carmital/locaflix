import {
  LocaflixApiClient,
  useAuthStore,
  useConnectionStore,
} from '@locaflix/core-sdk';
import { webStorageAdapter } from './webStorage.js';

export function createWebApiClient(): LocaflixApiClient {
  return new LocaflixApiClient({
    platform: 'WEB',
    getBaseUrl: () => useConnectionStore.getState().activeBaseUrl,
    getNetworkMode: () => useConnectionStore.getState().getEffectiveNetworkMode(),
    getAccessToken: () => useAuthStore.getState().accessToken,
    getRefreshToken: () => useAuthStore.getState().refreshToken,
    onTokensRefreshed: (tokens) => {
      void useAuthStore.getState().setSession(tokens, webStorageAdapter);
    },
    onAuthExpired: () => {
      void useAuthStore.getState().clearSession(webStorageAdapter);
    },
  });
}

export const webApiClient = createWebApiClient();

export function getDefaultServerEndpoints(): { localAddress: string; remoteAddress: string } {
  const envLocal = import.meta.env.VITE_LOCAL_SERVER_URL as string | undefined;
  const envRemote = import.meta.env.VITE_REMOTE_SERVER_URL as string | undefined;
  return {
    localAddress: envLocal?.trim() || 'http://localhost:8080',
    remoteAddress: envRemote?.trim() || envLocal?.trim() || 'http://localhost:8080',
  };
}
