import { create } from 'zustand';
import type { AuthTokenResponse, UserProfileDto } from '../types/api.js';
import type { StorageAdapter } from './storage.js';

export const AUTH_STORAGE_KEY = 'locaflix.auth.session.v1';

interface PersistedAuthSession {
  accessToken: string;
  refreshToken: string;
  user: UserProfileDto;
}

export interface AuthStoreState {
  accessToken: string | null;
  refreshToken: string | null;
  user: UserProfileDto | null;
  isAuthenticated: boolean;
  isHydrated: boolean;
  setSession: (tokens: AuthTokenResponse, storage?: StorageAdapter) => Promise<void>;
  clearSession: (storage?: StorageAdapter) => Promise<void>;
  hydrate: (storage: StorageAdapter) => Promise<void>;
  reset: () => void;
}

const INITIAL_AUTH_STATE = {
  accessToken: null,
  refreshToken: null,
  user: null,
  isAuthenticated: false,
  isHydrated: false,
} as const;

export const useAuthStore = create<AuthStoreState>((set) => ({
  ...INITIAL_AUTH_STATE,

  async setSession(tokens: AuthTokenResponse, storage?: StorageAdapter): Promise<void> {
    set({
      accessToken: tokens.accessToken,
      refreshToken: tokens.refreshToken,
      user: tokens.user,
      isAuthenticated: true,
      isHydrated: true,
    });
    if (storage) {
      const payload: PersistedAuthSession = {
        accessToken: tokens.accessToken,
        refreshToken: tokens.refreshToken,
        user: tokens.user,
      };
      await storage.setItem(AUTH_STORAGE_KEY, JSON.stringify(payload));
    }
  },

  async clearSession(storage?: StorageAdapter): Promise<void> {
    set({
      accessToken: null,
      refreshToken: null,
      user: null,
      isAuthenticated: false,
      isHydrated: true,
    });
    if (storage) {
      await storage.removeItem(AUTH_STORAGE_KEY);
    }
  },

  async hydrate(storage: StorageAdapter): Promise<void> {
    try {
      const raw = await storage.getItem(AUTH_STORAGE_KEY);
      if (!raw) {
        set({ isHydrated: true });
        return;
      }
      const parsed: unknown = JSON.parse(raw);
      if (isPersistedAuthSession(parsed)) {
        set({
          accessToken: parsed.accessToken,
          refreshToken: parsed.refreshToken,
          user: parsed.user,
          isAuthenticated: true,
          isHydrated: true,
        });
        return;
      }
    } catch {
      // Corrupt storage payload — reset cleanly
    }
    set({ ...INITIAL_AUTH_STATE, isHydrated: true });
  },

  reset(): void {
    set({ ...INITIAL_AUTH_STATE });
  },
}));

function isPersistedAuthSession(value: unknown): value is PersistedAuthSession {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const obj = value as Record<string, unknown>;
  const user = obj['user'] as Record<string, unknown> | undefined;
  return (
    typeof obj['accessToken'] === 'string' &&
    typeof obj['refreshToken'] === 'string' &&
    typeof user === 'object' &&
    user !== null &&
    typeof user['id'] === 'number' &&
    typeof user['username'] === 'string'
  );
}
