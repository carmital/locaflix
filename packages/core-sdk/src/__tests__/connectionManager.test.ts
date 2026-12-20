import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  createConnectivityMonitor,
  normalizeBaseUrl,
  resolveOptimalConnection,
  type MdnsDiscoveryAdapter,
} from '../network/connectionManager.js';

describe('connectionManager', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('should select LAN mode when local health probe succeeds', async () => {
    // Arrange
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(
      new Response(
        JSON.stringify({
          status: 'UP',
          serverName: 'Locaflix Home',
          version: '0.1.0',
          serverTime: '2026-12-20T00:00:00Z',
          virtualThreadsActive: true,
        }),
        { status: 200, headers: { 'Content-Type': 'application/json' } },
      ),
    );

    // Act
    const result = await resolveOptimalConnection({
      localAddress: 'http://192.168.1.50:8080/',
      remoteAddress: 'https://stream.locaflix.example/',
      fetchImpl: fetchMock,
    });

    // Assert
    expect(result.mode).toBe('LAN');
    expect(result.activeBaseUrl).toBe('http://192.168.1.50:8080');
    expect(result.discoveredViaMdns).toBe(false);
    expect(result.health?.serverName).toBe('Locaflix Home');
    expect(fetchMock).toHaveBeenCalledWith(
      'http://192.168.1.50:8080/api/v1/health',
      expect.objectContaining({ method: 'GET', mode: 'cors' }),
    );
  });

  it('should abort LAN probe after 1200ms timeout and fall back to WAN', async () => {
    // Arrange
    vi.useFakeTimers();
    const fetchMock = vi.fn<typeof fetch>().mockImplementation(
      (_input, init) =>
        new Promise<Response>((_resolve, reject) => {
          init?.signal?.addEventListener('abort', () => {
            reject(new DOMException('Aborted', 'AbortError'));
          });
        }),
    );

    // Act
    const resolutionPromise = resolveOptimalConnection({
      localAddress: 'http://192.168.1.99:8080',
      remoteAddress: 'https://stream.locaflix.example',
      fetchImpl: fetchMock,
    });

    await vi.advanceTimersByTimeAsync(1_250);
    const result = await resolutionPromise;

    // Assert
    expect(result.mode).toBe('WAN');
    expect(result.activeBaseUrl).toBe('https://stream.locaflix.example');
    expect(result.health).toBeNull();
  });

  it('should auto-discover LAN address via mDNS adapter and probe health', async () => {
    // Arrange
    const mdnsAdapter: MdnsDiscoveryAdapter = {
      discoverLocalServer: vi.fn().mockResolvedValue('http://192.168.1.77:8080'),
    };
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(
      new Response(
        JSON.stringify({
          status: 'UP',
          serverName: 'Living Room Server',
          version: '0.1.0',
          serverTime: '2026-12-20T00:00:00Z',
          virtualThreadsActive: true,
        }),
        { status: 200 },
      ),
    );

    // Act
    const result = await resolveOptimalConnection({
      remoteAddress: 'https://stream.locaflix.example',
      mdnsAdapter,
      fetchImpl: fetchMock,
    });

    // Assert
    expect(mdnsAdapter.discoverLocalServer).toHaveBeenCalledWith(1_000);
    expect(result.mode).toBe('LAN');
    expect(result.discoveredViaMdns).toBe(true);
    expect(result.activeBaseUrl).toBe('http://192.168.1.77:8080');
  });

  it('should notify connectivity monitor subscribers on reprobe and normalize trailing slashes', async () => {
    // Arrange
    const fetchMock = vi.fn<typeof fetch>().mockRejectedValue(new Error('Network down'));
    const monitor = createConnectivityMonitor(() => ({
      localAddress: 'http://192.168.1.50:8080',
      remoteAddress: 'https://stream.locaflix.example///',
      fetchImpl: fetchMock,
    }));
    const listener = vi.fn();
    const unsubscribe = monitor.subscribe(listener);

    // Act
    const resolved = await monitor.reprobe();
    unsubscribe();
    await monitor.reprobe();

    // Assert
    expect(normalizeBaseUrl('http://localhost:8080///')).toBe('http://localhost:8080');
    expect(resolved.mode).toBe('WAN');
    expect(resolved.activeBaseUrl).toBe('https://stream.locaflix.example');
    expect(listener).toHaveBeenCalledTimes(1);
  });
});
