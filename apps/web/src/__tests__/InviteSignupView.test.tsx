import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import {
  LocaflixApiClient,
  useAuthStore,
  useConnectionStore,
} from '@locaflix/core-sdk';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { InviteSignupView } from '../components/InviteSignupView.js';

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

describe('InviteSignupView', () => {
  beforeEach(async () => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    await useConnectionStore.getState().setEndpoints({
      localAddress: BASE_URL,
      remoteAddress: BASE_URL,
    });
  });

  it('should display invite summary and sign up invited user with assigned role and scopes', async () => {
    // Arrange
    server.use(
      http.get(`${BASE_URL}/api/v1/auth/invites/invite-xyz`, () =>
        HttpResponse.json({
          assignedRole: 'KID',
          allowedContentScopes: ['KIDS'],
          maxAgeRating: 'PG',
          note: 'Kids Room',
          expiresAt: '2026-12-25T00:00:00Z',
          remainingUses: 1,
          ssoProviders: [],
        }),
      ),
      http.post(`${BASE_URL}/api/v1/auth/signup-with-invite`, () =>
        HttpResponse.json(
          {
            accessToken: 'kid-jwt',
            refreshToken: 'kid-refresh',
            expiresInSeconds: 3600,
            user: {
              id: 7,
              username: 'maya',
              displayName: 'Maya',
              role: 'KID',
              allowedContentScopes: ['KIDS'],
              maxAgeRating: 'PG',
            },
          },
          { status: 201 },
        ),
      ),
    );

    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => null,
      getRefreshToken: () => null,
    });
    const onSignupComplete = vi.fn();

    render(
      <InviteSignupView
        apiClient={apiClient}
        inviteToken="invite-xyz"
        onSignupComplete={onSignupComplete}
        onBackToLogin={vi.fn()}
      />,
    );

    // Assert invite banner rendered
    expect(await screen.findByTestId('invite-summary-banner')).toHaveTextContent('Role: KID');
    expect(screen.getByTestId('invite-summary-banner')).toHaveTextContent('Access: KIDS');

    // Act: Fill signup form and submit
    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'maya' } });
    fireEvent.change(screen.getByLabelText('Display Name'), { target: { value: 'Maya' } });
    fireEvent.change(screen.getByLabelText(/Password/i), { target: { value: 'kidspass123' } });
    fireEvent.click(screen.getByTestId('invite-signup-submit'));

    // Assert session stored & callback invoked
    await waitFor(() => {
      expect(useAuthStore.getState().isAuthenticated).toBe(true);
      expect(useAuthStore.getState().user?.role).toBe('KID');
      expect(onSignupComplete).toHaveBeenCalledTimes(1);
    });
  });
});
