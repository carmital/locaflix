import { fireEvent, render, screen } from '@testing-library/react';
import {
  LocaflixApiClient,
  useAuthStore,
  useConnectionStore,
  type SsoProviderDto,
} from '@locaflix/core-sdk';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { LoginView } from '../components/LoginView.js';

const BASE_URL = 'http://192.168.1.50:8080';
const server = setupServer();

beforeAll(() => {
  server.listen({ onUnhandledRequest: 'bypass' });
});

afterEach(() => {
  server.resetHandlers();
});

afterAll(() => {
  server.close();
});

describe('LoginView SSO Providers', () => {
  beforeEach(async () => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    await useConnectionStore.getState().setEndpoints({
      localAddress: BASE_URL,
      remoteAddress: BASE_URL,
    });
  });

  it('should render Continue with Google, Microsoft, and Apple buttons when enabled by server', async () => {
    // Arrange
    const providers: SsoProviderDto[] = [
      {
        provider: 'GOOGLE',
        displayName: 'Google',
        clientId: 'google-cid',
        authorizationEndpoint: 'https://accounts.google.com/o/oauth2/v2/auth',
        enabled: true,
      },
      {
        provider: 'MICROSOFT',
        displayName: 'Microsoft',
        clientId: 'ms-cid',
        authorizationEndpoint: 'https://login.microsoftonline.com/common/oauth2/v2.0/authorize',
        enabled: true,
      },
      {
        provider: 'APPLE',
        displayName: 'Apple',
        clientId: 'apple-cid',
        authorizationEndpoint: 'https://appleid.apple.com/auth/authorize',
        enabled: true,
      },
    ];

    server.use(
      http.get(`${BASE_URL}/api/v1/auth/sso/providers`, () => HttpResponse.json(providers)),
    );

    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => null,
      getRefreshToken: () => null,
    });
    const onSsoSelect = vi.fn();

    render(<LoginView apiClient={apiClient} onSsoSelect={onSsoSelect} />);

    // Assert
    expect(await screen.findByTestId('sso-btn-google')).toHaveTextContent('Continue with Google');
    expect(screen.getByTestId('sso-btn-microsoft')).toHaveTextContent('Continue with Microsoft');
    expect(screen.getByTestId('sso-btn-apple')).toHaveTextContent('Continue with Apple');

    // Act
    fireEvent.click(screen.getByTestId('sso-btn-apple'));
    expect(onSsoSelect).toHaveBeenCalledWith(providers[2]);
  });
});
