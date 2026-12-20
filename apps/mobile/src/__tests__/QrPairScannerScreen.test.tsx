import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { Pressable, Text } from 'react-native';
import { LocaflixApiClient, LocaflixApiError } from '@locaflix/core-sdk';
import { describe, expect, it, vi } from 'vitest';
import { QrPairScannerScreen } from '../screens/QrPairScannerScreen.js';

describe('QrPairScannerScreen', () => {
  it('should approve Apple TV in one tap when QR camera detects a locaflix://pair payload', async () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'IOS',
      getBaseUrl: () => 'http://192.168.1.50:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'ios-jwt',
      getRefreshToken: () => null,
    });
    const activateSpy = vi.spyOn(apiClient, 'activateDeviceCode').mockResolvedValue({
      pairedDeviceName: 'Living Room Apple TV 4K',
      clientPlatform: 'APPLE_TV',
      approvedAt: '2026-12-20T00:00:00Z',
    });

    render(
      <QueryClientProvider client={queryClient}>
        <QrPairScannerScreen
          apiClient={apiClient}
          onBack={vi.fn()}
          renderCameraScanner={(onDetected) => (
            <Pressable
              testID="simulate-qr-scan"
              onPress={() => onDetected('locaflix://pair?code=842910')}
            >
              <Text>Simulate Scan</Text>
            </Pressable>
          )}
        />
      </QueryClientProvider>,
    );

    // Act: simulate QR scan
    fireEvent.click(screen.getByTestId('simulate-qr-scan'));

    // Assert
    await waitFor(() => {
      expect(activateSpy).toHaveBeenCalledWith({ userCode: '842-910' });
      expect(screen.getByTestId('mobile-pair-success')).toHaveTextContent(
        'Living Room Apple TV 4K',
      );
    });
  });

  it('should format manual 6-digit PIN entry and display RFC 9457 error if code expired', async () => {
    // Arrange
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const apiClient = new LocaflixApiClient({
      platform: 'ANDROID',
      getBaseUrl: () => 'http://192.168.1.50:8080',
      getNetworkMode: () => 'LAN',
      getAccessToken: () => 'android-jwt',
      getRefreshToken: () => null,
    });
    vi.spyOn(apiClient, 'activateDeviceCode').mockRejectedValue(
      new LocaflixApiError({
        status: 410,
        title: 'Pairing Code Expired',
        detail: 'Pairing code has expired. Refresh the TV screen.',
      }),
    );

    render(
      <QueryClientProvider client={queryClient}>
        <QrPairScannerScreen apiClient={apiClient} onBack={vi.fn()} />
      </QueryClientProvider>,
    );

    // Act: type 6 digits -> auto-formatted to 914-208
    const pinInput = screen.getByTestId('mobile-pair-pin-input');
    fireEvent.change(pinInput, { target: { value: '914208' } });
    expect(pinInput).toHaveValue('914-208');

    fireEvent.click(screen.getByTestId('mobile-pair-submit'));

    // Assert error banner
    expect(await screen.findByTestId('mobile-pair-error')).toHaveTextContent(
      'Pairing code has expired',
    );
  });
});
