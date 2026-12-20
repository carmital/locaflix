import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import {
  LocaflixApiClient,
  useAuthStore,
  useConnectionStore,
  usePreferencesStore,
} from '@locaflix/core-sdk';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import {
  LOCAFLIX_COPYRIGHT,
  LOCAFLIX_CREATOR,
  SettingsAndAboutModal,
  WEB_APP_VERSION,
} from '../components/SettingsAndAboutModal.js';

describe('SettingsAndAboutModal', () => {
  beforeEach(async () => {
    window.localStorage.clear();
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    await usePreferencesStore.getState().reset();
    await useAuthStore.getState().setSession({
      accessToken: 'jwt-user',
      refreshToken: 'refresh-user',
      expiresInSeconds: 3600,
      user: { id: 2, username: 'viewer', displayName: 'Family Viewer', role: 'MEMBER' },
    });
  });

  it('should update playback preferences and reset back to defaults', async () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'jwt-user',
      getRefreshToken: () => null,
    });

    render(
      <QueryClientProvider client={queryClient}>
        <SettingsAndAboutModal apiClient={apiClient} onClose={vi.fn()} />
      </QueryClientProvider>,
    );

    // Non-admin user must never see Server Admin tab
    expect(screen.queryByRole('tab', { name: /server admin/i })).not.toBeInTheDocument();

    // Act: toggle autoplay off, pick 720p quality & English subtitles
    fireEvent.click(screen.getByRole('switch', { name: /auto-play videos on open/i }));
    fireEvent.change(screen.getByLabelText(/default streaming quality/i), {
      target: { value: '720p' },
    });
    fireEvent.change(screen.getByLabelText(/preferred subtitle language/i), {
      target: { value: 'en' },
    });

    // Assert store updated
    expect(usePreferencesStore.getState().autoPlay).toBe(false);
    expect(usePreferencesStore.getState().defaultQuality).toBe('720p');
    expect(usePreferencesStore.getState().preferredSubtitleLanguage).toBe('en');

    // Act: reset preferences
    fireEvent.click(screen.getByRole('button', { name: /reset preferences/i }));
    await waitFor(() => {
      expect(usePreferencesStore.getState().autoPlay).toBe(true);
      expect(usePreferencesStore.getState().defaultQuality).toBe('original');
      expect(usePreferencesStore.getState().preferredSubtitleLanguage).toBeNull();
    });
  });

  it('should display live server version, app version, credits, and copyright on About tab', async () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'jwt-user',
      getRefreshToken: () => null,
    });
    vi.spyOn(apiClient, 'getHealth').mockResolvedValue({
      status: 'UP',
      serverName: 'Cinema NAS',
      version: '0.1.0-SNAPSHOT',
      serverTime: '2026-12-20T00:00:00Z',
      virtualThreadsActive: true,
    });
    const onClose = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <SettingsAndAboutModal apiClient={apiClient} initialTab="about" onClose={onClose} />
      </QueryClientProvider>,
    );

    // Assert
    expect(screen.getByTestId('about-app-version')).toHaveTextContent(`v${WEB_APP_VERSION}`);
    await waitFor(() => {
      expect(screen.getByTestId('about-server-version')).toHaveTextContent('v0.1.0-SNAPSHOT');
    });
    expect(screen.getByText('Cinema NAS')).toBeInTheDocument();
    expect(screen.getByTestId('about-creator')).toHaveTextContent(`Created by ${LOCAFLIX_CREATOR}`);
    expect(screen.getByText('Spring Boot 4.1 & Java 25 LTS')).toBeInTheDocument();
    expect(screen.getByText(LOCAFLIX_COPYRIGHT)).toBeInTheDocument();

    // Escape closes modal
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(onClose).toHaveBeenCalledTimes(1);
  });
});
