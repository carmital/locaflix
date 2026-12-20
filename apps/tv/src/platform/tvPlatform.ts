import AsyncStorage from '@react-native-async-storage/async-storage';
import { Platform } from 'react-native';
import Zeroconf, { type ZeroconfService } from 'react-native-zeroconf';
import {
  LocaflixApiClient,
  MDNS_DISCOVERY_TIMEOUT_MS,
  normalizeBaseUrl,
  useAuthStore,
  useConnectionStore,
  type ClientPlatform,
  type MdnsDiscoveryAdapter,
  type StorageAdapter,
} from '@locaflix/core-sdk';

export function resolveTvClientPlatform(os: string = Platform.OS): ClientPlatform {
  return os === 'ios' ? 'APPLE_TV' : 'ANDROID_TV';
}

export function resolveTvDeviceName(os: string = Platform.OS): string {
  return os === 'ios' ? 'Living Room Apple TV 4K' : 'Living Room Android TV';
}

export const tvStorageAdapter: StorageAdapter = {
  getItem(key: string): Promise<string | null> {
    return AsyncStorage.getItem(key);
  },
  setItem(key: string, value: string): Promise<void> {
    return AsyncStorage.setItem(key, value);
  },
  removeItem(key: string): Promise<void> {
    return AsyncStorage.removeItem(key);
  },
};

const IPV4_PATTERN = /^\d{1,3}(?:\.\d{1,3}){3}$/;

export function createTvMdnsAdapter(): MdnsDiscoveryAdapter {
  return {
    discoverLocalServer(timeoutMs: number = MDNS_DISCOVERY_TIMEOUT_MS): Promise<string | null> {
      return new Promise((resolve) => {
        let settled = false;
        let client: Zeroconf;
        try {
          client = new Zeroconf();
        } catch {
          resolve(null);
          return;
        }
        const finish = (url: string | null): void => {
          if (settled) {
            return;
          }
          settled = true;
          clearTimeout(timer);
          try {
            client.stop();
            client.removeAllListeners();
          } catch {
            // Ignore teardown noise
          }
          resolve(url);
        };
        const timer = setTimeout(() => finish(null), Math.max(100, timeoutMs));
        client.on('resolved', (service: ZeroconfService) => {
          const ipv4 = service.addresses?.find((a) => IPV4_PATTERN.test(a.trim()));
          const host = (ipv4 ?? service.host ?? '').trim().replace(/\.$/, '');
          if (host.length > 0) {
            const port = service.port > 0 ? service.port : 8080;
            finish(normalizeBaseUrl(`http://${host}:${port}`));
          }
        });
        client.on('error', () => finish(null));
        try {
          client.scan('locaflix', 'tcp', 'local.');
        } catch {
          finish(null);
        }
      });
    },
  };
}

export const tvMdnsAdapter: MdnsDiscoveryAdapter = createTvMdnsAdapter();

export function createTvApiClient(os?: string): LocaflixApiClient {
  return new LocaflixApiClient({
    platform: resolveTvClientPlatform(os),
    getBaseUrl: () => useConnectionStore.getState().activeBaseUrl,
    getNetworkMode: () => useConnectionStore.getState().getEffectiveNetworkMode(),
    getAccessToken: () => useAuthStore.getState().accessToken,
    getRefreshToken: () => useAuthStore.getState().refreshToken,
    onTokensRefreshed: (tokens) => {
      void useAuthStore.getState().setSession(tokens, tvStorageAdapter);
    },
    onAuthExpired: () => {
      void useAuthStore.getState().clearSession(tvStorageAdapter);
    },
  });
}

export const tvApiClient = createTvApiClient();
