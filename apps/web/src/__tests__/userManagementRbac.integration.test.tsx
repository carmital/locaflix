import { render, screen } from '@testing-library/react';
import { useAuthStore, useConnectionStore } from '@locaflix/core-sdk';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Navbar } from '../components/Navbar.js';

describe('User Management & Content-Access Navigation RBAC (Integration)', () => {
  beforeEach(async () => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    await useConnectionStore.getState().setEndpoints({
      localAddress: 'http://192.168.1.50:8080',
      remoteAddress: 'http://192.168.1.50:8080',
    });
  });

  it('should display only Movies tab for Movies-only MEMBER and hide TV Shows, Kids, and Admin portal', async () => {
    // Arrange
    await useAuthStore.getState().setSession({
      accessToken: 'member-jwt',
      refreshToken: 'member-ref',
      expiresInSeconds: 3600,
      user: {
        id: 2,
        username: 'moviesguest',
        displayName: 'Movies Guest',
        role: 'MEMBER',
        allowedContentScopes: ['MOVIES'],
        maxAgeRating: 'ALL',
      },
    });

    // Act
    render(
      <Navbar
        activeCategory="all"
        onCategoryChange={vi.fn()}
        searchQuery=""
        onSearchChange={vi.fn()}
        onOpenPairTv={vi.fn()}
        onOpenSettings={vi.fn()}
        onOpenAdminPortal={vi.fn()}
        onLogout={vi.fn()}
      />,
    );

    // Assert
    expect(screen.getByRole('button', { name: 'Home' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Movies' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'TV Shows' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Kids' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /server admin portal/i })).not.toBeInTheDocument();
  });

  it('should display only Kids tab for KID role and all tabs plus Admin button for ADMIN', async () => {
    // Arrange KID
    await useAuthStore.getState().setSession({
      accessToken: 'kid-jwt',
      refreshToken: 'kid-ref',
      expiresInSeconds: 3600,
      user: {
        id: 3,
        username: 'maya',
        displayName: 'Maya',
        role: 'KID',
        allowedContentScopes: ['KIDS'],
        maxAgeRating: 'PG',
      },
    });

    const { rerender } = render(
      <Navbar
        activeCategory="all"
        onCategoryChange={vi.fn()}
        searchQuery=""
        onSearchChange={vi.fn()}
        onOpenPairTv={vi.fn()}
        onOpenSettings={vi.fn()}
        onOpenAdminPortal={vi.fn()}
        onLogout={vi.fn()}
      />,
    );

    expect(screen.getByRole('button', { name: 'Kids' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Movies' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'TV Shows' })).not.toBeInTheDocument();

    // Switch to ADMIN
    await useAuthStore.getState().setSession({
      accessToken: 'admin-jwt',
      refreshToken: 'admin-ref',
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

    rerender(
      <Navbar
        activeCategory="all"
        onCategoryChange={vi.fn()}
        searchQuery=""
        onSearchChange={vi.fn()}
        onOpenPairTv={vi.fn()}
        onOpenSettings={vi.fn()}
        onOpenAdminPortal={vi.fn()}
        onLogout={vi.fn()}
      />,
    );

    expect(screen.getByRole('button', { name: 'Movies' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'TV Shows' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Kids' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /server admin portal/i })).toBeInTheDocument();
  });
});
