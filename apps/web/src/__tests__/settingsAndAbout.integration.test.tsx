import { QueryClient } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {
  LocaflixApiClient,
  PREFERENCES_STORAGE_KEY,
  useAuthStore,
  useConnectionStore,
  usePreferencesStore,
} from '@locaflix/core-sdk';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it } from 'vitest';
import { App } from '../App.js';

const BASE_URL = 'http://localhost:8080';
const server = setupServer();

beforeAll(() => {
  server.listen({ onUnhandledRequest: 'error' });
});

afterEach(() => {
  server.resetHandlers();
});

afterAll(() => {
  server.close();
});

describe('Settings Center & About Page (MSW Integration)', () => {
  beforeEach(async () => {
    window.localStorage.clear();
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    await usePreferencesStore.getState().reset();
    await useConnectionStore.getState().setEndpoints({
      localAddress: BASE_URL,
      remoteAddress: BASE_URL,
    });
    await useAuthStore.getState().setSession({
      accessToken: 'web-jwt',
      refreshToken: 'web-refresh',
      expiresInSeconds: 3600,
      user: { id: 1, username: 'admin', displayName: 'Locaflix Admin', role: 'ADMIN' },
    });
  });

  it('should open Settings from Navbar, persist playback preferences, and render live server version on About tab', async () => {
    // Arrange
    const user = userEvent.setup();
    server.use(
      http.get(`${BASE_URL}/api/v1/health`, () =>
        HttpResponse.json({
          status: 'UP',
          serverName: 'Living Room Media Server',
          version: '0.1.0',
          serverTime: '2026-12-20T00:00:00Z',
          virtualThreadsActive: true,
        }),
      ),
      http.get(`${BASE_URL}/api/v1/library/sections`, () =>
        HttpResponse.json({
          featuredHero: null,
          continueWatching: [],
          rows: [],
        }),
      ),
    );

    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => useAuthStore.getState().accessToken,
      getRefreshToken: () => useAuthStore.getState().refreshToken,
    });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });

    render(<App apiClient={apiClient} queryClient={queryClient} />);

    // Act 1: open Settings modal via Navbar gear button
    const settingsBtn = await screen.findByRole('button', { name: /settings and about/i });
    await user.click(settingsBtn);

    expect(screen.getByRole('dialog', { name: /settings and about/i })).toBeInTheDocument();

    // Act 2: change default quality to 1080p and verify persistence
    await user.selectOptions(screen.getByLabelText(/default streaming quality/i), '1080p');
    const persisted = window.localStorage.getItem(PREFERENCES_STORAGE_KEY);
    expect(persisted).toContain('"defaultQuality":"1080p"');

    // Act 3: switch to About tab and verify live /api/v1/health info + credits
    await user.click(screen.getByRole('tab', { name: /about locaflix/i }));
    await waitFor(() => {
      expect(screen.getByTestId('about-server-version')).toHaveTextContent('v0.1.0');
    });
    expect(screen.getByText('Living Room Media Server')).toBeInTheDocument();
    expect(screen.getByText(/© 2026 Locaflix/i)).toBeInTheDocument();
  });
});
