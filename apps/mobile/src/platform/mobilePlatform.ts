import AsyncStorage from '@react-native-async-storage/async-storage';
import { Platform } from 'react-native';
import type { ClientPlatform, StorageAdapter } from '@locaflix/core-sdk';

export const MOBILE_APP_VERSION = '0.1.0';
export const MOBILE_CREATOR_CREDIT = '© 2026 Locaflix by Tal Carmi. All rights reserved.';

/**
 * Maps React Native OS onto the Locaflix ClientPlatform enum for optimal
 * streaming decisions (iOS AVPlayer fMP4 Direct Stream vs Android ExoPlayer MKV Direct Play).
 */
export function resolveMobileClientPlatform(os: string = Platform.OS): ClientPlatform {
  return os === 'ios' ? 'IOS' : 'ANDROID';
}

export const mobileStorageAdapter: StorageAdapter = {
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
