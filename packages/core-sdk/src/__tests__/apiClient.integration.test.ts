import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { HEADER_CLIENT_PLATFORM, HEADER_NETWORK_MODE } from '../constants.js';
import { LocaflixApiClient, LocaflixApiError } from '../network/apiClient.js';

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

describe('LocaflixApiClient (MSW Integration)', () => {
  it('should attach Authorization and client capability headers on every API call', async () => {
    // Arrange
    let capturedPlatform: string | null = null;
    let capturedNetwork: string | null = null;
    let capturedAuth: string | null = null;

    server.use(
      http.get(`${BASE_URL}/api/v1/library/sections`, ({ request }) => {
        capturedPlatform = request.headers.get(HEADER_CLIENT_PLATFORM);
        capturedNetwork = request.headers.get(HEADER_NETWORK_MODE);
        capturedAuth = request.headers.get('Authorization');
        return HttpResponse.json({
          featuredHero: null,
          continueWatching: [],
          rows: [],
        });
      }),
    );

    const client = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'jwt-access-123',
      getRefreshToken: () => 'jwt-refresh-456',
    });

    // Act
    const sections = await client.getCatalogSections({ search: 'Dune' });

    // Assert
    expect(sections.rows).toEqual([]);
    expect(capturedPlatform).toBe('WEB');
    expect(capturedNetwork).toBe('LAN');
    expect(capturedAuth).toBe('Bearer jwt-access-123');
  });

  it('should refresh access token on 401 and replay the original request transparently', async () => {
    // Arrange
    let currentAccessToken = 'expired-jwt';
    let currentRefreshToken = 'valid-refresh-jwt';
    let meAttempts = 0;

    server.use(
      http.get(`${BASE_URL}/api/v1/auth/me`, ({ request }) => {
        meAttempts += 1;
        if (request.headers.get('Authorization') === 'Bearer expired-jwt') {
          return HttpResponse.json(
            { status: 401, title: 'Unauthorized', detail: 'Token expired' },
            { status: 401 },
          );
        }
        return HttpResponse.json({
          id: 1,
          username: 'admin',
          displayName: 'Locaflix Admin',
          role: 'ADMIN',
        });
      }),
      http.post(`${BASE_URL}/api/v1/auth/refresh`, () =>
        HttpResponse.json({
          accessToken: 'fresh-jwt-999',
          refreshToken: 'fresh-refresh-999',
          expiresInSeconds: 3600,
          user: { id: 1, username: 'admin', displayName: 'Locaflix Admin', role: 'ADMIN' },
        }),
      ),
    );

    const onTokensRefreshed = vi.fn((tokens) => {
      currentAccessToken = tokens.accessToken;
      currentRefreshToken = tokens.refreshToken;
    });

    const client = new LocaflixApiClient({
      platform: 'IOS',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'WAN',
      getAccessToken: () => currentAccessToken,
      getRefreshToken: () => currentRefreshToken,
      onTokensRefreshed,
    });

    // Act
    const profile = await client.getMe();

    // Assert
    expect(meAttempts).toBe(2);
    expect(onTokensRefreshed).toHaveBeenCalledTimes(1);
    expect(profile.username).toBe('admin');
    expect(currentAccessToken).toBe('fresh-jwt-999');
  });

  it('should throw typed RFC 9457 LocaflixApiError with Retry-After on 429 and build scoped streamToken URLs', async () => {
    // Arrange
    server.use(
      http.post(`${BASE_URL}/api/v1/auth/login`, () =>
        HttpResponse.json(
          {
            type: 'https://locaflix.dev/problems/rate-limit-exceeded',
            title: 'Too Many Requests',
            status: 429,
            detail: 'Too many authentication attempts.',
          },
          { status: 429, headers: { 'Retry-After': '60' } },
        ),
      ),
    );

    const client = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => `${BASE_URL}/`,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => null,
      getRefreshToken: () => null,
    });

    // Act & Assert — 429 ProblemDetail
    await expect(client.login({ username: 'admin', password: 'wrong' })).rejects.toMatchObject({
      name: 'LocaflixApiError',
      status: 429,
      title: 'Too Many Requests',
      retryAfterSeconds: 60,
    } satisfies Partial<LocaflixApiError>);

    // Act & Assert — scoped streamToken URLs never expose JWT
    expect(client.buildAuthenticatedMediaUrl('/api/v1/media/42/stream', 'tok.abc')).toBe(
      `${BASE_URL}/api/v1/media/42/stream?streamToken=tok.abc`,
    );
    expect(
      client.buildAuthenticatedMediaUrl('/api/v1/media/42/hls/master.m3u8?mode=remux', 'tok.abc'),
    ).toBe(`${BASE_URL}/api/v1/media/42/hls/master.m3u8?mode=remux&streamToken=tok.abc`);
  });
});
