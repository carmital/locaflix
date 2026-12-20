import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import {
  LocaflixApiClient,
  useAuthStore,
  type AdminServerConfigDto,
  type AdminSystemInfoDto,
} from '@locaflix/core-sdk';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AdminConfigPortal } from '../components/AdminConfigPortal.js';

const MOCK_ADMIN_CONFIG: AdminServerConfigDto = {
  serverName: 'Locaflix Cinema Server',
  libraryPaths: ['./movies', './series'],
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
  localServerUrl: 'http://localhost:8080',
  remoteServerUrl: 'https://stream.example.com',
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

const MOCK_SYS_INFO: AdminSystemInfoDto = {
  serverName: 'Locaflix Cinema Server',
  serverVersion: '0.1.0',
  javaVersion: '25.0.5',
  osName: 'Windows 11',
  osArch: 'amd64',
  virtualThreadsActive: true,
  activeEncoder: 'libx264',
  activeTranscodeSessions: 1,
  totalMediaItems: 11,
  totalUsers: 2,
  scratchDir: './data/scratch',
  scratchBytesUsed: 2_048_000,
  artworkCacheBytesUsed: 512_000,
  storyboardCacheBytesUsed: 256_000,
  serverTime: '2026-12-20T18:00:00Z',
};

describe('AdminConfigPortal', () => {
  beforeEach(() => {
    useAuthStore.getState().reset();
  });

  it('should block non-admin users from viewing or fetching admin configuration', async () => {
    // Arrange
    await useAuthStore.getState().setSession({
      accessToken: 'user-jwt',
      refreshToken: 'user-refresh',
      expiresInSeconds: 3600,
      user: { id: 2, username: 'viewer', displayName: 'Viewer', role: 'USER' },
    });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'user-jwt',
      getRefreshToken: () => null,
    });
    const getConfigSpy = vi.spyOn(apiClient, 'getAdminConfig');

    render(
      <QueryClientProvider client={queryClient}>
        <AdminConfigPortal apiClient={apiClient} />
      </QueryClientProvider>,
    );

    // Assert
    expect(screen.getByTestId('admin-access-denied')).toBeInTheDocument();
    expect(getConfigSpy).not.toHaveBeenCalled();
  });

  it('should render telemetry, save updated configuration, clear cache, and reset defaults for ADMIN users', async () => {
    // Arrange
    await useAuthStore.getState().setSession({
      accessToken: 'admin-jwt',
      refreshToken: 'admin-refresh',
      expiresInSeconds: 3600,
      user: { id: 1, username: 'admin', displayName: 'Admin', role: 'ADMIN' },
    });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'admin-jwt',
      getRefreshToken: () => null,
    });
    vi.spyOn(apiClient, 'getAdminConfig').mockResolvedValue(MOCK_ADMIN_CONFIG);
    vi.spyOn(apiClient, 'getAdminSystemInfo').mockResolvedValue(MOCK_SYS_INFO);
    const updateSpy = vi.spyOn(apiClient, 'updateAdminConfig').mockResolvedValue({
      ...MOCK_ADMIN_CONFIG,
      serverName: 'Home 4K Theater',
      hasPersistedOverrides: true,
    });
    const clearSpy = vi.spyOn(apiClient, 'clearAdminCache').mockResolvedValue({
      deletedFiles: 6,
      reclaimedBytes: 4096,
      clearedAt: '2026-12-20T18:05:00Z',
    });
    const resetSpy = vi.spyOn(apiClient, 'resetAdminConfig').mockResolvedValue(MOCK_ADMIN_CONFIG);

    render(
      <QueryClientProvider client={queryClient}>
        <AdminConfigPortal apiClient={apiClient} />
      </QueryClientProvider>,
    );

    // Assert telemetry & masked secret loaded
    const serverNameInput = await screen.findByLabelText(/server name/i);
    expect(serverNameInput).toHaveValue('Locaflix Cinema Server');
    expect(screen.getByTestId('admin-active-encoder')).toHaveTextContent('libx264');
    expect(screen.getByTestId('admin-jwt-secret-masked')).toHaveTextContent('********');

    // Act 1: update server name and save
    fireEvent.change(serverNameInput, { target: { value: 'Home 4K Theater' } });
    fireEvent.click(screen.getByRole('button', { name: /save server configuration/i }));
    await waitFor(() => {
      expect(updateSpy).toHaveBeenCalledWith(
        expect.objectContaining({ serverName: 'Home 4K Theater' }),
      );
    });
    expect(screen.getByRole('status')).toHaveTextContent(/saved and persisted/i);

    // Act 2: clear cache
    fireEvent.click(screen.getByRole('button', { name: /clear cache/i }));
    await waitFor(() => {
      expect(clearSpy).toHaveBeenCalledTimes(1);
    });
    expect(screen.getByRole('status')).toHaveTextContent(/cleared 6 cached files/i);

    // Act 3: reset defaults
    fireEvent.click(screen.getByRole('button', { name: /reset to startup defaults/i }));
    await waitFor(() => {
      expect(resetSpy).toHaveBeenCalledTimes(1);
    });
  });
});
