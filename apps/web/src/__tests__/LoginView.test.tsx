import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {
  LocaflixApiClient,
  LocaflixApiError,
  useAuthStore,
  useConnectionStore,
} from '@locaflix/core-sdk';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { LoginView } from '../components/LoginView.js';

describe('LoginView', () => {
  beforeEach(() => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    vi.spyOn(useConnectionStore.getState(), 'probeAndConnect').mockResolvedValue({
      activeBaseUrl: 'http://localhost:8080',
      mode: 'LAN',
      discoveredViaMdns: false,
      health: null,
    });
  });

  it('should authenticate user and store session on valid credentials', async () => {
    // Arrange
    const user = userEvent.setup();
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => null,
      getRefreshToken: () => null,
    });
    const loginSpy = vi.spyOn(apiClient, 'login').mockResolvedValue({
      accessToken: 'jwt-valid',
      refreshToken: 'refresh-valid',
      expiresInSeconds: 3600,
      user: { id: 1, username: 'admin', displayName: 'Locaflix Admin', role: 'ADMIN' },
    });
    const onSuccess = vi.fn();

    render(<LoginView apiClient={apiClient} onLoginSuccess={onSuccess} />);

    // Act
    await user.type(screen.getByLabelText(/username/i), 'admin');
    await user.type(screen.getByLabelText(/password/i), 'secret-pass');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    // Assert
    await waitFor(() => {
      expect(onSuccess).toHaveBeenCalledTimes(1);
    });
    expect(loginSpy).toHaveBeenCalledWith({ username: 'admin', password: 'secret-pass' });
    expect(useAuthStore.getState().isAuthenticated).toBe(true);
  });

  it('should display RFC 9457 error alert when login fails and allow toggling LAN/WAN endpoints', async () => {
    // Arrange
    const user = userEvent.setup();
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => null,
      getRefreshToken: () => null,
    });
    vi.spyOn(apiClient, 'login').mockRejectedValue(
      new LocaflixApiError({
        status: 401,
        title: 'Unauthorized',
        detail: 'Invalid username or password.',
      }),
    );

    render(<LoginView apiClient={apiClient} />);

    // Act: expand server endpoints accordion
    await user.click(screen.getByRole('button', { name: /server endpoints/i }));
    expect(screen.getByLabelText(/lan local url/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/wan tunnel url/i)).toBeInTheDocument();

    await user.type(screen.getByLabelText(/username/i), 'admin');
    await user.type(screen.getByLabelText(/password/i), 'wrong');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    // Assert
    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Invalid username or password.');
  });
});
