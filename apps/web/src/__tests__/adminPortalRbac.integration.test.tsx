import { QueryClient } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {
  LocaflixApiClient,
  useAuthStore,
  useConnectionStore,
  usePreferencesStore,
  type AdminServerConfigDto,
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

const INITIAL_CONFIG: AdminServerConfigDto = {
  serverName: 'Locaflix Home',
  libraryPaths: ['./movies'],
  scratchDir: './data/scratch',
  directPlayChunkBytes: 4_194_304,
  watchEnabled: true,
  scanBatchSize: 50,
  tmdbConfigured: false,
  tmdbBaseUrl: 'https://api.themoviedb.org/3',
  ffmpegBinary: 'ffmpeg',
  hardwareAccelerationMode: 'auto',
  segmentDurationSeconds: 3.0,
  idleTimeoutSeconds: 60,
  segmentWaitTimeoutMs: 15_000,
  seekAheadThresholdSegments: 4,
  mdnsEnabled: true,
  mdnsServiceName: 'Locaflix',
  localServerUrl: BASE_URL,
  remoteServerUrl: '',
  allowedOrigins: ['http://localhost:5173'],
  jwtExpirationSeconds: 3600,
  refreshExpirationSeconds: 604_800,
  streamTokenExpirationSeconds: 14_400,
  loginRateLimitMaxAttempts: 10,
  loginRateLimitWindowSeconds: 60,
  jwtSecretMasked: '********',
  hasPersistedOverrides: false,
  lastUpdatedAt: null,
  lastUpdatedBy: null,
};

describe('Admin Server Configuration Portal RBAC (MSW Integration)', () => {
  beforeEach(async () => {
    window.localStorage.clear();
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    await usePreferencesStore.getState().reset();
    await useConnectionStore.getState().setEndpoints({
      localAddress: BASE_URL,
      remoteAddress: BASE_URL,
    });
  });

  it('should hide Admin button and Server Admin tab for non-admin USER accounts', async () => {
    // Arrange
    const user = userEvent.setup();
    await useAuthStore.getState().setSession({
      accessToken: 'member-jwt',
      refreshToken: 'member-refresh',
      expiresInSeconds: 3600,
      user: { id: 2, username: 'alice', displayName: 'Alice', role: 'USER' },
    });

    server.use(
      http.get(`${BASE_URL}/api/v1/health`, () =>
        HttpResponse.json({
          status: 'UP',
          serverName: 'Locaflix Home',
          version: '0.1.0',
          serverTime: '2026-12-20T00:00:00Z',
          virtualThreadsActive: true,
        }),
      ),
      http.get(`${BASE_URL}/api/v1/library/sections`, () =>
        HttpResponse.json({ featuredHero: null, continueWatching: [], rows: [] }),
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

    // Assert Admin shortcut is hidden in Navbar
    const settingsBtn = await screen.findByRole('button', { name: /settings and about/i });
    expect(screen.queryByRole('button', { name: /server admin portal/i })).not.toBeInTheDocument();

    // Open Settings and verify Server Admin tab is hidden
    await user.click(settingsBtn);
    expect(screen.queryByRole('tab', { name: /server admin/i })).not.toBeInTheDocument();
  });

  it('should allow ADMIN user to open Server Admin Portal, update settings, and persist via PUT /api/v1/admin/config', async () => {
    // Arrange
    const user = userEvent.setup();
    let storedConfig: AdminServerConfigDto = { ...INITIAL_CONFIG };

    await useAuthStore.getState().setSession({
      accessToken: 'admin-jwt',
      refreshToken: 'admin-refresh',
      expiresInSeconds: 3600,
      user: { id: 1, username: 'admin', displayName: 'Locaflix Admin', role: 'ADMIN' },
    });

    server.use(
      http.get(`${BASE_URL}/api/v1/health`, () =>
        HttpResponse.json({
          status: 'UP',
          serverName: storedConfig.serverName,
          version: '0.1.0',
          serverTime: '2026-12-20T00:00:00Z',
          virtualThreadsActive: true,
        }),
      ),
      http.get(`${BASE_URL}/api/v1/library/sections`, () =>
        HttpResponse.json({ featuredHero: null, continueWatching: [], rows: [] }),
      ),
      http.get(`${BASE_URL}/api/v1/admin/config`, () => HttpResponse.json(storedConfig)),
      http.get(`${BASE_URL}/api/v1/admin/system-info`, () =>
        HttpResponse.json({
          serverName: storedConfig.serverName,
          serverVersion: '0.1.0',
          javaVersion: '25.0.5',
          osName: 'Linux',
          osArch: 'amd64',
          virtualThreadsActive: true,
          activeEncoder: 'libx264',
          activeTranscodeSessions: 0,
          totalMediaItems: 5,
          totalUsers: 2,
          scratchDir: './data/scratch',
          scratchBytesUsed: 1024,
          artworkCacheBytesUsed: 512,
          storyboardCacheBytesUsed: 512,
          serverTime: '2026-12-20T00:00:00Z',
        }),
      ),
      http.put(`${BASE_URL}/api/v1/admin/config`, async ({ request }) => {
        const body = (await request.json()) as Partial<AdminServerConfigDto>;
        storedConfig = {
          ...storedConfig,
          ...body,
          hasPersistedOverrides: true,
          lastUpdatedBy: 'admin',
          lastUpdatedAt: '2026-12-20T18:10:00Z',
        };
        return HttpResponse.json(storedConfig);
      }),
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

    // Act: click Admin shortcut in Navbar
    const adminBtn = await screen.findByRole('button', { name: /server admin portal/i });
    await user.click(adminBtn);

    const nameInput = await screen.findByLabelText(/server name/i);
    await user.clear(nameInput);
    await user.type(nameInput, 'Basement 4K Vault');
    await user.click(screen.getByRole('button', { name: /save server configuration/i }));

    // Assert
    await waitFor(() => {
      expect(screen.getByTestId('admin-overrides-badge')).toBeInTheDocument();
    });
    expect(storedConfig.serverName).toBe('Basement 4K Vault');
  });
});
