import { beforeEach, describe, expect, it } from 'vitest';
import {
  DEFAULT_CLIENT_PREFERENCES,
  PREFERENCES_STORAGE_KEY,
  createMemoryStorageAdapter,
  usePreferencesStore,
} from '../index.js';

describe('usePreferencesStore', () => {
  beforeEach(async () => {
    await usePreferencesStore.getState().reset();
  });

  it('should initialize with sensible defaults and persist updates to StorageAdapter', async () => {
    // Arrange
    const storage = createMemoryStorageAdapter();

    // Assert defaults
    expect(usePreferencesStore.getState().defaultQuality).toBe(
      DEFAULT_CLIENT_PREFERENCES.defaultQuality,
    );
    expect(usePreferencesStore.getState().autoPlay).toBe(true);
    expect(usePreferencesStore.getState().preferredSubtitleLanguage).toBeNull();

    // Act
    await usePreferencesStore.getState().updatePreferences(
      {
        defaultQuality: '720p',
        autoPlay: false,
        preferredSubtitleLanguage: ' EN ',
      },
      storage,
    );

    // Assert in-memory & persisted values
    expect(usePreferencesStore.getState().defaultQuality).toBe('720p');
    expect(usePreferencesStore.getState().autoPlay).toBe(false);
    expect(usePreferencesStore.getState().preferredSubtitleLanguage).toBe('en');

    // Hydrate into reset store
    await usePreferencesStore.getState().reset();
    await usePreferencesStore.getState().hydrate(storage);

    expect(usePreferencesStore.getState().defaultQuality).toBe('720p');
    expect(usePreferencesStore.getState().autoPlay).toBe(false);
    expect(usePreferencesStore.getState().preferredSubtitleLanguage).toBe('en');
    expect(usePreferencesStore.getState().isHydrated).toBe(true);
  });

  it('should ignore corrupt persisted JSON and fall back cleanly to defaults', async () => {
    // Arrange
    const storage = createMemoryStorageAdapter();
    await storage.setItem(PREFERENCES_STORAGE_KEY, '{not-valid-json');

    // Act
    await usePreferencesStore.getState().hydrate(storage);

    // Assert
    expect(usePreferencesStore.getState().defaultQuality).toBe('original');
    expect(usePreferencesStore.getState().autoPlay).toBe(true);
    expect(usePreferencesStore.getState().isHydrated).toBe(true);
  });
});
