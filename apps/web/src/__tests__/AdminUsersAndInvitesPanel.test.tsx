import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import {
  LocaflixApiClient,
  useAuthStore,
  useConnectionStore,
  type AdminUserDto,
  type InviteDto,
} from '@locaflix/core-sdk';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it } from 'vitest';
import { AdminUsersAndInvitesPanel } from '../components/AdminUsersAndInvitesPanel.js';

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

describe('AdminUsersAndInvitesPanel', () => {
  beforeEach(async () => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    await useConnectionStore.getState().setEndpoints({
      localAddress: BASE_URL,
      remoteAddress: BASE_URL,
    });
    await useAuthStore.getState().setSession({
      accessToken: 'admin-jwt',
      refreshToken: 'admin-refresh',
      expiresInSeconds: 3600,
      user: {
        id: 1,
        username: 'admin',
        displayName: 'Admin',
        role: 'ADMIN',
        allowedContentScopes: ['MOVIES', 'TV_SHOWS', 'KIDS'],
        maxAgeRating: 'ALL',
      },
    });
  });

  it('should list users with SSO badges, update content scopes, and create shareable invite links', async () => {
    // Arrange
    const users: AdminUserDto[] = [
      {
        id: 1,
        username: 'admin',
        displayName: 'Tal Admin',
        email: 'tal@example.com',
        role: 'ADMIN',
        status: 'ACTIVE',
        allowedContentScopes: ['MOVIES', 'TV_SHOWS', 'KIDS'],
        maxAgeRating: 'ALL',
        linkedIdentities: [
          { provider: 'GOOGLE', email: 'tal@gmail.com', linkedAt: '2026-12-20T00:00:00Z' },
        ],
        createdAt: '2026-12-20T00:00:00Z',
      },
      {
        id: 2,
        username: 'maya',
        displayName: 'Maya',
        email: null,
        role: 'KID',
        status: 'ACTIVE',
        allowedContentScopes: ['KIDS'],
        maxAgeRating: 'PG',
        linkedIdentities: [],
        createdAt: '2026-12-20T01:00:00Z',
      },
    ];
    const invites: InviteDto[] = [];
    let updatedPayload: unknown = null;

    server.use(
      http.get(`${BASE_URL}/api/v1/admin/users`, () => HttpResponse.json(users)),
      http.get(`${BASE_URL}/api/v1/admin/invites`, () => HttpResponse.json(invites)),
      http.post(`${BASE_URL}/api/v1/admin/invites`, async ({ request }) => {
        const body = (await request.json()) as {
          assignedRole: 'ADMIN' | 'MEMBER' | 'KID';
          allowedContentScopes: ('MOVIES' | 'TV_SHOWS' | 'KIDS')[];
        };
        const created: InviteDto = {
          id: 10,
          assignedRole: body.assignedRole,
          allowedContentScopes: body.allowedContentScopes,
          maxAgeRating: 'ALL',
          maxUses: 1,
          usesCount: 0,
          expiresAt: '2026-12-24T00:00:00Z',
          revokedAt: null,
          note: 'Guest invite',
          status: 'ACTIVE',
          createdAt: '2026-12-21T00:00:00Z',
          inviteToken: 'raw-tok-123',
          shareUrl: 'https://cinema.example.com/signup?invite=raw-tok-123',
        };
        invites.push(created);
        return HttpResponse.json(created, { status: 201 });
      }),
      http.put(`${BASE_URL}/api/v1/admin/users/2/access`, async ({ request }) => {
        updatedPayload = await request.json();
        return HttpResponse.json({
          ...users[1],
          role: 'MEMBER',
          allowedContentScopes: ['KIDS', 'MOVIES'],
        });
      }),
    );

    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => BASE_URL,
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'admin-jwt',
      getRefreshToken: () => 'admin-refresh',
    });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });

    render(
      <QueryClientProvider client={queryClient}>
        <AdminUsersAndInvitesPanel apiClient={apiClient} />
      </QueryClientProvider>,
    );

    // Assert users and SSO badge render
    expect(await screen.findByTestId('admin-user-row-admin')).toHaveTextContent('SSO: GOOGLE');
    expect(screen.getByTestId('admin-user-row-maya')).toBeInTheDocument();

    // Act 1: Generate shareable invite link
    fireEvent.click(screen.getByTestId('create-invite-btn'));
    expect(await screen.findByTestId('generated-invite-url')).toHaveTextContent(
      'https://cinema.example.com/signup?invite=raw-tok-123',
    );

    // Act 2: Grant Maya access to Movies and save
    fireEvent.change(screen.getByTestId('user-role-select-maya'), { target: { value: 'MEMBER' } });
    fireEvent.click(screen.getByTestId('user-scope-maya-movies'));
    fireEvent.click(screen.getByTestId('save-user-access-maya'));

    await waitFor(() => {
      expect(updatedPayload).toMatchObject({
        role: 'MEMBER',
        allowedContentScopes: ['KIDS', 'MOVIES'],
      });
    });
  });
});
