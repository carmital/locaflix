import { create } from 'zustand';
import type { QualityOption } from '../types/index.js';
import type { StorageAdapter } from './storage.js';

export const PREFERENCES_STORAGE_KEY = 'locaflix.client.preferences.v1';

export interface ClientPreferences {
  defaultQuality: QualityOption;
  autoPlay: boolean;
  preferredSubtitleLanguage: string | null;
}

export interface PreferencesStoreState extends ClientPreferences {
  isHydrated: boolean;
  updatePreferences: (
    partial: Partial<ClientPreferences>,
    storage?: StorageAdapter,
  ) => Promise<void>;
  hydrate: (storage: StorageAdapter) => Promise<void>;
  reset: (storage?: StorageAdapter) => Promise<void>;
}

export const DEFAULT_CLIENT_PREFERENCES: ClientPreferences = {
  defaultQuality: 'original',
  autoPlay: true,
  preferredSubtitleLanguage: null,
};

const VALID_QUALITIES: ReadonlySet<string> = new Set<QualityOption>([
  'original',
  'auto',
  '1080p',
  '720p',
  '480p',
]);

export const usePreferencesStore = create<PreferencesStoreState>((set, get) => ({
  ...DEFAULT_CLIENT_PREFERENCES,
  isHydrated: false,

  async updatePreferences(
    partial: Partial<ClientPreferences>,
    storage?: StorageAdapter,
  ): Promise<void> {
    const next: ClientPreferences = {
      defaultQuality: partial.defaultQuality ?? get().defaultQuality,
      autoPlay: partial.autoPlay ?? get().autoPlay,
      preferredSubtitleLanguage:
        partial.preferredSubtitleLanguage !== undefined
          ? normalizeLanguageCode(partial.preferredSubtitleLanguage)
          : get().preferredSubtitleLanguage,
    };

    set(next);

    if (storage) {
      await storage.setItem(PREFERENCES_STORAGE_KEY, JSON.stringify(next));
    }
  },

  async hydrate(storage: StorageAdapter): Promise<void> {
    try {
      const raw = await storage.getItem(PREFERENCES_STORAGE_KEY);
      if (!raw) {
        set({ isHydrated: true });
        return;
      }
      const parsed: unknown = JSON.parse(raw);
      if (isPersistedPreferences(parsed)) {
        set({
          defaultQuality: parsed.defaultQuality,
          autoPlay: parsed.autoPlay,
          preferredSubtitleLanguage: normalizeLanguageCode(parsed.preferredSubtitleLanguage),
          isHydrated: true,
        });
        return;
      }
    } catch {
      // Ignore corrupt persisted preferences
    }
    set({ isHydrated: true });
  },

  async reset(storage?: StorageAdapter): Promise<void> {
    set({ ...DEFAULT_CLIENT_PREFERENCES, isHydrated: true });
    if (storage) {
      await storage.removeItem(PREFERENCES_STORAGE_KEY);
    }
  },
}));

function normalizeLanguageCode(code: string | null): string | null {
  if (code === null) {
    return null;
  }
  const trimmed = code.trim().toLowerCase();
  return trimmed.length > 0 ? trimmed : null;
}

function isPersistedPreferences(value: unknown): value is ClientPreferences {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const obj = value as Record<string, unknown>;
  const qualityOk =
    typeof obj['defaultQuality'] === 'string' && VALID_QUALITIES.has(obj['defaultQuality']);
  const autoPlayOk = typeof obj['autoPlay'] === 'boolean';
  const subtitleOk =
    obj['preferredSubtitleLanguage'] === null ||
    typeof obj['preferredSubtitleLanguage'] === 'string';
  return qualityOk && autoPlayOk && subtitleOk;
}
