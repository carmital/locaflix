import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import {
  LocaflixApiClient,
  LocaflixApiError,
  useAuthStore,
  useConnectionStore,
  type MdnsDiscoveryAdapter,
} from '@locaflix/core-sdk';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MobileLoginScreen } from '../screens/MobileLoginScreen.js';

describe('MobileLoginScreen', () => {
  beforeEach(() => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
  });

  it('should show auto-discovered mDNS LAN server pill and sign in with manual fallback', async () => {
    // Arrange
    const mdnsAdapter: MdnsDiscoveryAdapter = {
      discoverLocalServer: vi.fn().mockResolvedValue('http://192.168.1.99:8080'),
    };
    const apiClient = new LocaflixApiClient({
      platform: 'IOS',
      getBaseUrl: () => useConnectionStore.getState().activeBaseUrl,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => useAuthStore.getState().accessToken,
      getRefreshToken: () => useAuthStore.getState().refreshToken,
    });
    vi.spyOn(useConnectionStore.getState(), 'probeAndConnect').mockResolvedValue({
      activeBaseUrl: 'http://192.168.1.99:8080',
      mode: 'LAN',
      discoveredViaMdns: true,
      health: null,
    });
    const loginSpy = vi.spyOn(apiClient, 'login').mockResolvedValue({
      accessToken: 'ios-jwt',
      refreshToken: 'ios-refresh',
      expiresInSeconds: 3600,
      user: { id: 1, username: 'admin', displayName: 'Admin', role: 'ADMIN' },
    });

    render(<MobileLoginScreen apiClient={apiClient} mdnsAdapter={mdnsAdapter} />);

    // Assert auto-discovered LAN pill appears
    expect(await screen.findByTestId('discovered-lan-pill')).toHaveTextContent(
      'http://192.168.1.99:8080',
    );

    // Act: enter password and submit
    fireEvent.change(screen.getByTestId('mobile-login-password'), {
      target: { value: 'locaflix-admin' },
    });
    fireEvent.click(screen.getByTestId('mobile-login-submit'));

    // Assert session stored
    await waitFor(() => {
      expect(loginSpy).toHaveBeenCalledWith({ username: 'admin', password: 'locaflix-admin' });
      expect(useAuthStore.getState().isAuthenticated).toBe(true);
      expect(useAuthStore.getState().accessToken).toBe('ios-jwt');
    });
  });

  it('should render rate-limit 429 Retry-After error cleanly when sign-in is rejected', async () => {
    // Arrange
    const mdnsAdapter: MdnsDiscoveryAdapter = {
      discoverLocalServer: vi.fn().mockResolvedValue(null),
    };
    const apiClient = new LocaflixApiClient({
      platform: 'ANDROID',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => null,
      getRefreshToken: () => null,
    });
    vi.spyOn(useConnectionStore.getState(), 'probeAndConnect').mockResolvedValue({
      activeBaseUrl: 'http://localhost:8080',
      mode: 'LAN',
      discoveredViaMdns: false,
      health: null,
    });
    vi.spyOn(apiClient, 'login').mockRejectedValue(
      new LocaflixApiError({
        status: 429,
        title: 'Too Many Requests',
        detail: 'Rate limit exceeded',
        retryAfterSeconds: 45,
      }),
    );

    render(<MobileLoginScreen apiClient={apiClient} mdnsAdapter={mdnsAdapter} />);

    // Act
    fireEvent.change(screen.getByTestId('mobile-login-password'), {
      target: { value: 'wrong' },
    });
    fireEvent.click(screen.getByTestId('mobile-login-submit'));

    // Assert
    expect(await screen.findByTestId('mobile-login-error')).toHaveTextContent('45s');
    expect(useAuthStore.getState().isAuthenticated).toBe(false);
  });
});
