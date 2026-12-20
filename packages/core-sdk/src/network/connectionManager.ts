import {
  API_V1_PREFIX,
  LAN_PROBE_TIMEOUT_MS,
  MDNS_DISCOVERY_TIMEOUT_MS,
} from '../constants.js';
import type { HealthStatusResponse, NetworkMode } from '../types/api.js';

export interface MdnsDiscoveryAdapter {
  discoverLocalServer(timeoutMs: number): Promise<string | null>;
}

export interface ServerEndpointsConfig {
  localAddress?: string;
  remoteAddress: string;
  mdnsAdapter?: MdnsDiscoveryAdapter;
  probeTimeoutMs?: number;
  mdnsTimeoutMs?: number;
  fetchImpl?: typeof fetch;
}

export interface ResolvedConnection {
  activeBaseUrl: string;
  mode: NetworkMode;
  discoveredViaMdns: boolean;
  health: HealthStatusResponse | null;
}

export interface ConnectivityMonitor {
  reprobe(): Promise<ResolvedConnection>;
  subscribe(listener: (connection: ResolvedConnection) => void): () => void;
}

export function normalizeBaseUrl(rawUrl: string): string {
  return rawUrl.trim().replace(/\/+$/, '');
}

export async function resolveOptimalConnection(
  config: ServerEndpointsConfig,
): Promise<ResolvedConnection> {
  const fetchFn = config.fetchImpl ?? globalThis.fetch;
  const probeTimeoutMs = config.probeTimeoutMs ?? LAN_PROBE_TIMEOUT_MS;
  const mdnsTimeoutMs = config.mdnsTimeoutMs ?? MDNS_DISCOVERY_TIMEOUT_MS;

  let candidateLanUrl =
    config.localAddress && config.localAddress.trim().length > 0
      ? normalizeBaseUrl(config.localAddress)
      : undefined;
  let discoveredViaMdns = false;

  if (!candidateLanUrl && config.mdnsAdapter) {
    try {
      const discovered = await config.mdnsAdapter.discoverLocalServer(mdnsTimeoutMs);
      if (discovered && discovered.trim().length > 0) {
        candidateLanUrl = normalizeBaseUrl(discovered);
        discoveredViaMdns = true;
      }
    } catch {
      // mDNS discovery is best-effort; fall through to WAN
    }
  }

  if (candidateLanUrl) {
    const health = await probeLanHealth(candidateLanUrl, probeTimeoutMs, fetchFn);
    if (health !== null) {
      return {
        activeBaseUrl: candidateLanUrl,
        mode: 'LAN',
        discoveredViaMdns,
        health,
      };
    }
  }

  return {
    activeBaseUrl: normalizeBaseUrl(config.remoteAddress),
    mode: 'WAN',
    discoveredViaMdns: false,
    health: null,
  };
}

export function createConnectivityMonitor(
  getConfig: () => ServerEndpointsConfig,
): ConnectivityMonitor {
  const listeners = new Set<(connection: ResolvedConnection) => void>();

  return {
    async reprobe(): Promise<ResolvedConnection> {
      const resolved = await resolveOptimalConnection(getConfig());
      for (const listener of listeners) {
        listener(resolved);
      }
      return resolved;
    },
    subscribe(listener: (connection: ResolvedConnection) => void): () => void {
      listeners.add(listener);
      return () => {
        listeners.delete(listener);
      };
    },
  };
}

async function probeLanHealth(
  lanBaseUrl: string,
  timeoutMs: number,
  fetchFn: typeof fetch,
): Promise<HealthStatusResponse | null> {
  const controller = new AbortController();
  const timer = setTimeout(() => {
    controller.abort();
  }, timeoutMs);

  try {
    const response = await fetchFn(`${lanBaseUrl}${API_V1_PREFIX}/health`, {
      method: 'GET',
      mode: 'cors',
      signal: controller.signal,
    });
    if (!response.ok) {
      return null;
    }
    const payload: unknown = await response.json();
    if (isHealthStatusResponse(payload)) {
      return payload;
    }
    return null;
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

function isHealthStatusResponse(value: unknown): value is HealthStatusResponse {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const candidate = value as Record<string, unknown>;
  return (
    typeof candidate['status'] === 'string' &&
    candidate['status'].toUpperCase() === 'UP' &&
    typeof candidate['serverName'] === 'string'
  );
}
