import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { LocaflixApiClient } from '@locaflix/core-sdk';
import { describe, expect, it, vi } from 'vitest';
import { PairTvModal } from '../components/PairTvModal.js';

describe('PairTvModal', () => {
  it('should format 6-digit PIN and activate TV device successfully', async () => {
    // Arrange
    const user = userEvent.setup();
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'WEB',
      getBaseUrl: () => 'http://localhost:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'jwt',
      getRefreshToken: () => null,
    });
    const activateSpy = vi.spyOn(apiClient, 'activateDeviceCode').mockResolvedValue({
      pairedDeviceName: 'Living Room Apple TV',
      clientPlatform: 'APPLE_TV',
      approvedAt: '2026-12-20T00:00:00Z',
    });

    render(
      <QueryClientProvider client={queryClient}>
        <PairTvModal apiClient={apiClient} onClose={vi.fn()} />
      </QueryClientProvider>,
    );

    // Act
    await user.type(screen.getByLabelText(/6-digit tv code/i), '842910');
    await user.click(screen.getByRole('button', { name: /approve tv login/i }));

    // Assert
    await waitFor(() => {
      expect(screen.getByRole('status')).toHaveTextContent('Living Room Apple TV');
    });
    expect(activateSpy).toHaveBeenCalledWith({ userCode: '842-910' });
  });
});
