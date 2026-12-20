import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import {
  LocaflixApiClient,
  useAuthStore,
  useConnectionStore,
  type MdnsDiscoveryAdapter,
} from '@locaflix/core-sdk';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { TvPairingScreen } from '../screens/TvPairingScreen.js';

const BASE_URL = 'http://192.168.1.50:8080';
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

describe('TvPairingScreen (Component & MSW Integration)', () => {
  beforeEach(async () => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    await useConnectionStore.getState().setEndpoints({
      localAddress: BASE_URL,
      remoteAddress: BASE_URL,
    });
  });

  it('should discover server, render QR/PIN code, poll until APPROVED, store JWT, and transition to browse', async () => {
    // Arrange
    let pollCount = 0;
    const mdnsAdapter: MdnsDiscoveryAdapter = {
      discoverLocalServer: vi.fn().mockResolvedValue(BASE_URL),
    };

    server.use(
      http.get(`${BASE_URL}/api/v1/health`, () =>
        HttpResponse.json({
          status: 'UP',
          serverName: 'Cinema NAS',
          version: '0.1.0',
          serverTime: '2026-12-20T00:00:00Z',
          virtualThreadsActive: true,
        }),
      ),
      http.post(`${BASE_URL}/api/v1/auth/device-code`, () =>
        HttpResponse.json({
          deviceCode: 'dev-code-tv-1',
          userCode: '842-910',
          qrPayload: 'locaflix://pair?code=842910',
          expiresInSeconds: 300,
          pollIntervalSeconds: 3,
        }),
      ),
      http.post(`${BASE_URL}/api/v1/auth/device-poll`, () => {
        pollCount += 1;
        if (pollCount === 1) {
          return HttpResponse.json({
            status: 'APPROVED',
            accessToken: 'tv-approved-jwt',
            refreshToken: 'tv-approved-refresh',
            expiresInSeconds: 3600,
            user: { id: 1, username: 'admin', displayName: 'Admin', role: 'ADMIN' },
            localServerUrl: BASE_URL,
            remoteServerUrl: 'https://cinema.example.com',
          });
        }
        return HttpResponse.json({
          status: 'PENDING',
          accessToken: null,
          refreshToken: null,
          expiresInSeconds: null,
          user: null,
          localServerUrl: null,
          remoteServerUrl: null,
        });
      }),
    );

    const apiClient = new LocaflixApiClient({
      platform: 'APPLE_TV',
      getBaseUrl: () => useConnectionStore.getState().activeBaseUrl,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => useAuthStore.getState().accessToken,
      getRefreshToken: () => useAuthStore.getState().refreshToken,
    });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const onPaired = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <TvPairingScreen
          apiClient={apiClient}
          mdnsAdapter={mdnsAdapter}
          onPaired={onPaired}
        />
      </QueryClientProvider>,
    );

    // Assert QR payload & 6-digit PIN displayed
    expect(await screen.findByTestId('tv-pairing-user-code')).toHaveTextContent('842-910');
    expect(screen.getByTestId('tv-pairing-qr-payload')).toHaveTextContent(
      'locaflix://pair?code=842910',
    );

    // Assert APPROVED poll stores JWT & invokes onPaired transition
    await waitFor(() => {
      expect(useAuthStore.getState().isAuthenticated).toBe(true);
      expect(useAuthStore.getState().accessToken).toBe('tv-approved-jwt');
      expect(onPaired).toHaveBeenCalledTimes(1);
    });
  });

  it('should display expired state on 410 Gone and allow refreshing a new pairing code', async () => {
    // Arrange
    let codeIndex = 0;
    const mdnsAdapter: MdnsDiscoveryAdapter = {
      discoverLocalServer: vi.fn().mockResolvedValue(BASE_URL),
    };

    server.use(
      http.get(`${BASE_URL}/api/v1/health`, () =>
        HttpResponse.json({
          status: 'UP',
          serverName: 'Cinema NAS',
          version: '0.1.0',
          serverTime: '2026-12-20T00:00:00Z',
          virtualThreadsActive: true,
        }),
      ),
      http.post(`${BASE_URL}/api/v1/auth/device-code`, () => {
        codeIndex += 1;
        return HttpResponse.json({
          deviceCode: `dev-code-${codeIndex}`,
          userCode: codeIndex === 1 ? '111-222' : '333-444',
          qrPayload: codeIndex === 1 ? 'locaflix://pair?code=111222' : 'locaflix://pair?code=333444',
          expiresInSeconds: 300,
          pollIntervalSeconds: 3,
        });
      }),
      http.post(`${BASE_URL}/api/v1/auth/device-poll`, async ({ request }) => {
        const body = (await request.json()) as { deviceCode: string };
        if (body.deviceCode === 'dev-code-1') {
          return HttpResponse.json(
            { status: 410, title: 'Pairing Code Expired', detail: 'Expired' },
            { status: 410 },
          );
        }
        return HttpResponse.json({
          status: 'PENDING',
          accessToken: null,
          refreshToken: null,
          expiresInSeconds: null,
          user: null,
          localServerUrl: null,
          remoteServerUrl: null,
        });
      }),
    );

    const apiClient = new LocaflixApiClient({
      platform: 'ANDROID_TV',
      getBaseUrl: () => useConnectionStore.getState().activeBaseUrl,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => null,
      getRefreshToken: () => null,
    });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });

    render(
      <QueryClientProvider client={queryClient}>
        <TvPairingScreen apiClient={apiClient} mdnsAdapter={mdnsAdapter} />
      </QueryClientProvider>,
    );

    // Wait for 410 expired alert
    expect(await screen.findByTestId('tv-pairing-expired')).toBeInTheDocument();

    // Act: select Refresh Code button -> renders fresh 333-444 code
    fireEvent.click(screen.getByTestId('tv-pairing-refresh-btn'));
    expect(await screen.findByTestId('tv-pairing-user-code')).toHaveTextContent('333-444');
  });
});
