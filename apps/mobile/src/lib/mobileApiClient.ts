import {
  LocaflixApiClient,
  useAuthStore,
  useConnectionStore,
} from '@locaflix/core-sdk';
import { mobileStorageAdapter, resolveMobileClientPlatform } from '../platform/mobilePlatform.js';

export function createMobileApiClient(os?: string): LocaflixApiClient {
  return new LocaflixApiClient({
    platform: resolveMobileClientPlatform(os),
    getBaseUrl: () => useConnectionStore.getState().activeBaseUrl,
    getNetworkMode: () => useConnectionStore.getState().getEffectiveNetworkMode(),
    getAccessToken: () => useAuthStore.getState().accessToken,
    getRefreshToken: () => useAuthStore.getState().refreshToken,
    onTokensRefreshed: (tokens) => {
      void useAuthStore.getState().setSession(tokens, mobileStorageAdapter);
    },
    onAuthExpired: () => {
      void useAuthStore.getState().clearSession(mobileStorageAdapter);
    },
  });
}

export const mobileApiClient = createMobileApiClient();
