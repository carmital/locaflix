import type { ZeroconfService } from 'react-native-zeroconf';
import { describe, expect, it, vi } from 'vitest';
import {
  LOCAFLIX_MDNS_DOMAIN,
  LOCAFLIX_MDNS_PROTOCOL,
  LOCAFLIX_MDNS_SERVICE_TYPE,
  ZeroconfDiscoveryBridge,
  buildServiceBaseUrl,
  type ZeroconfLike,
} from '../discovery/ZeroconfDiscoveryBridge.js';
import { mobileStorageAdapter, resolveMobileClientPlatform } from '../platform/mobilePlatform.js';

function createFakeZeroconf(): {
  client: ZeroconfLike;
  scanSpy: ReturnType<typeof vi.fn>;
  stopSpy: ReturnType<typeof vi.fn>;
  removeListenersSpy: ReturnType<typeof vi.fn>;
  emitResolved: (service: ZeroconfService) => void;
  emitError: (error: Error) => void;
} {
  let onResolved: ((service: ZeroconfService) => void) | null = null;
  let onError: ((error: Error) => void) | null = null;
  const scanSpy = vi.fn();
  const stopSpy = vi.fn();
  const removeListenersSpy = vi.fn();

  const client: ZeroconfLike = {
    scan: scanSpy,
    stop: stopSpy,
    on(event: 'resolved' | 'error', listener: ((arg: never) => void)): void {
      if (event === 'resolved') {
        onResolved = listener as (service: ZeroconfService) => void;
      } else {
        onError = listener as (error: Error) => void;
      }
    },
    removeAllListeners: removeListenersSpy,
  };

  return {
    client,
    scanSpy,
    stopSpy,
    removeListenersSpy,
    emitResolved(service: ZeroconfService): void {
      onResolved?.(service);
    },
    emitError(error: Error): void {
      onError?.(error);
    },
  };
}

describe('ZeroconfDiscoveryBridge & mobilePlatform', () => {
  it('should map iOS and Android OS strings to ClientPlatform enum values', () => {
    expect(resolveMobileClientPlatform('ios')).toBe('IOS');
    expect(resolveMobileClientPlatform('android')).toBe('ANDROID');
  });

  it('should prefer IPv4 LAN addresses over IPv6 when building discovered server URLs', () => {
    // Arrange & Act
    const url = buildServiceBaseUrl({
      name: 'Locaflix',
      host: 'locaflix-nas.local.',
      port: 8080,
      addresses: ['fe80::1', '192.168.1.42'],
    });

    // Assert
    expect(url).toBe('http://192.168.1.42:8080');
  });

  it('should scan _locaflix._tcp.local., resolve LAN URL, and stop cleanly on first match', async () => {
    // Arrange
    const fake = createFakeZeroconf();
    const bridge = new ZeroconfDiscoveryBridge(() => fake.client);

    // Act
    const promise = bridge.discoverLocalServer(1_000);
    fake.emitResolved({
      name: 'Locaflix Home',
      host: 'cinema.local.',
      port: 8080,
      addresses: ['192.168.68.55'],
    });
    const discovered = await promise;

    // Assert
    expect(fake.scanSpy).toHaveBeenCalledWith(
      LOCAFLIX_MDNS_SERVICE_TYPE,
      LOCAFLIX_MDNS_PROTOCOL,
      LOCAFLIX_MDNS_DOMAIN,
    );
    expect(discovered).toBe('http://192.168.68.55:8080');
    expect(fake.stopSpy).toHaveBeenCalledTimes(1);
    expect(fake.removeListenersSpy).toHaveBeenCalledTimes(1);
  });

  it('should return null cleanly when mDNS discovery times out or emits an error', async () => {
    // Arrange
    vi.useFakeTimers();
    try {
      const timeoutFake = createFakeZeroconf();
      const timeoutBridge = new ZeroconfDiscoveryBridge(() => timeoutFake.client);

      const timeoutPromise = timeoutBridge.discoverLocalServer(1_000);
      vi.advanceTimersByTime(1_000);
      expect(await timeoutPromise).toBeNull();
      expect(timeoutFake.stopSpy).toHaveBeenCalledTimes(1);

      const errorFake = createFakeZeroconf();
      const errorBridge = new ZeroconfDiscoveryBridge(() => errorFake.client);
      const errorPromise = errorBridge.discoverLocalServer(1_000);
      errorFake.emitError(new Error('NSD unavailable'));
      expect(await errorPromise).toBeNull();
      expect(errorFake.stopSpy).toHaveBeenCalledTimes(1);
    } finally {
      vi.useRealTimers();
    }
  });

  it('should persist and retrieve values through mobileStorageAdapter', async () => {
    await mobileStorageAdapter.setItem('k', 'v');
    expect(await mobileStorageAdapter.getItem('k')).toBe('v');
    await mobileStorageAdapter.removeItem('k');
    expect(await mobileStorageAdapter.getItem('k')).toBeNull();
  });
});
