import { fireEvent, render, screen } from '@testing-library/react';
import { useAuthStore, useConnectionStore } from '@locaflix/core-sdk';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { Navbar } from '../components/Navbar.js';

describe('Navbar', () => {
  beforeEach(() => {
    useAuthStore.getState().reset();
    useConnectionStore.getState().reset();
    void useAuthStore.getState().setSession({
      accessToken: 'jwt',
      refreshToken: 'ref',
      expiresInSeconds: 3600,
      user: { id: 1, username: 'admin', displayName: 'Cinema Admin', role: 'ADMIN' },
    });
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('should render LAN Direct badge, switch categories, and invoke Pair TV and Sign Out', () => {
    // Arrange
    useConnectionStore.getState().setResolvedConnection({
      activeBaseUrl: 'http://192.168.1.50:8080',
      mode: 'LAN',
      discoveredViaMdns: false,
      health: null,
    });
    const onCategoryChange = vi.fn();
    const onOpenPairTv = vi.fn();
    const onLogout = vi.fn();

    render(
      <Navbar
        activeCategory="all"
        onCategoryChange={onCategoryChange}
        searchQuery=""
        onSearchChange={vi.fn()}
        onOpenPairTv={onOpenPairTv}
        onLogout={onLogout}
      />,
    );

    // Act
    fireEvent.click(screen.getByRole('button', { name: 'Movies' }));
    fireEvent.click(screen.getByRole('button', { name: /pair tv/i }));
    fireEvent.click(screen.getByRole('button', { name: /sign out/i }));

    // Assert
    expect(screen.getByTestId('network-mode-badge')).toHaveTextContent('LAN Direct');
    expect(screen.getByText('Cinema Admin')).toBeInTheDocument();
    expect(onCategoryChange).toHaveBeenCalledWith('movies');
    expect(onOpenPairTv).toHaveBeenCalledTimes(1);
    expect(onLogout).toHaveBeenCalledTimes(1);
  });

  it('should show WAN Tunnel badge and debounce search input changes', () => {
    // Arrange
    vi.useFakeTimers();
    useConnectionStore.getState().setResolvedConnection({
      activeBaseUrl: 'https://stream.locaflix.example',
      mode: 'WAN',
      discoveredViaMdns: false,
      health: null,
    });
    const onSearchChange = vi.fn();

    render(
      <Navbar
        activeCategory="all"
        onCategoryChange={vi.fn()}
        searchQuery=""
        onSearchChange={onSearchChange}
        onOpenPairTv={vi.fn()}
        onLogout={vi.fn()}
      />,
    );

    // Act
    fireEvent.change(screen.getByRole('searchbox', { name: /search library/i }), {
      target: { value: 'Dune' },
    });
    expect(onSearchChange).not.toHaveBeenCalled();

    vi.advanceTimersByTime(260);

    // Assert
    expect(screen.getByTestId('network-mode-badge')).toHaveTextContent('WAN Tunnel');
    expect(onSearchChange).toHaveBeenCalledWith('Dune');
  });
});
