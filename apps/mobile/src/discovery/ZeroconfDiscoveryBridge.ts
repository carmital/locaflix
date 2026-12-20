import Zeroconf, { type ZeroconfService } from 'react-native-zeroconf';
import {
  MDNS_DISCOVERY_TIMEOUT_MS,
  normalizeBaseUrl,
  type MdnsDiscoveryAdapter,
} from '@locaflix/core-sdk';

export const LOCAFLIX_MDNS_SERVICE_TYPE = 'locaflix';
export const LOCAFLIX_MDNS_PROTOCOL = 'tcp';
export const LOCAFLIX_MDNS_DOMAIN = 'local.';

export interface ZeroconfLike {
  scan(type?: string, protocol?: string, domain?: string): void;
  stop(): void;
  on(event: 'resolved', listener: (service: ZeroconfService) => void): void;
  on(event: 'error', listener: (error: Error) => void): void;
  removeAllListeners(): void;
}

const IPV4_PATTERN = /^\d{1,3}(?:\.\d{1,3}){3}$/;

/**
 * Selects the best reachable LAN host from a resolved Bonjour (iOS) / NSD (Android)
 * Zeroconf service record, preferring RFC1918 IPv4 addresses over IPv6 link-local.
 */
export function buildServiceBaseUrl(service: ZeroconfService): string | null {
  const port = Number.isFinite(service.port) && service.port > 0 ? service.port : 8080;
  const addresses = service.addresses ?? [];

  const preferredIpv4 = addresses.find((addr) => IPV4_PATTERN.test(addr.trim()));
  const rawHost = (preferredIpv4 ?? service.host ?? '').trim().replace(/\.$/, '');
  if (rawHost.length === 0) {
    return null;
  }

  return normalizeBaseUrl(`http://${rawHost}:${port}`);
}

export class ZeroconfDiscoveryBridge implements MdnsDiscoveryAdapter {
  private readonly createClient: () => ZeroconfLike;

  public constructor(createClient: () => ZeroconfLike = () => new Zeroconf()) {
    this.createClient = createClient;
  }

  public discoverLocalServer(timeoutMs: number = MDNS_DISCOVERY_TIMEOUT_MS): Promise<string | null> {
    return new Promise<string | null>((resolve) => {
      let settled = false;
      let client: ZeroconfLike;

      try {
        client = this.createClient();
      } catch {
        resolve(null);
        return;
      }

      const finish = (result: string | null): void => {
        if (settled) {
          return;
        }
        settled = true;
        clearTimeout(timer);
        try {
          client.stop();
          client.removeAllListeners();
        } catch {
          // Ignore native teardown noise
        }
        resolve(result);
      };

      const timer = setTimeout(() => {
        finish(null);
      }, Math.max(100, timeoutMs));

      client.on('resolved', (service) => {
        const url = buildServiceBaseUrl(service);
        if (url !== null) {
          finish(url);
        }
      });

      client.on('error', () => {
        finish(null);
      });

      try {
        client.scan(LOCAFLIX_MDNS_SERVICE_TYPE, LOCAFLIX_MDNS_PROTOCOL, LOCAFLIX_MDNS_DOMAIN);
      } catch {
        finish(null);
      }
    });
  }
}

export const mobileMdnsAdapter = new ZeroconfDiscoveryBridge();
