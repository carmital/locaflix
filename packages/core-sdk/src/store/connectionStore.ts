import { create } from 'zustand';
import {
  normalizeBaseUrl,
  resolveOptimalConnection,
  type MdnsDiscoveryAdapter,
  type ResolvedConnection,
} from '../network/connectionManager.js';
import type { ConnectionMode, NetworkMode } from '../types/api.js';
import type { StorageAdapter } from './storage.js';

export const CONNECTION_STORAGE_KEY = 'locaflix.connection.endpoints.v1';

interface PersistedEndpoints {
  localAddress: string;
  remoteAddress: string;
}

export interface ProbeConnectionOptions {
  mdnsAdapter?: MdnsDiscoveryAdapter;
  probeTimeoutMs?: number;
  fetchImpl?: typeof fetch;
}

export interface ConnectionStoreState {
  localAddress: string;
  remoteAddress: string;
  activeBaseUrl: string;
  mode: ConnectionMode;
  discoveredViaMdns: boolean;
  serverName: string | null;
  lastProbedAt: number | null;
  setEndpoints: (
    endpoints: { localAddress?: string; remoteAddress: string },
    storage?: StorageAdapter,
  ) => Promise<void>;
  setResolvedConnection: (resolved: ResolvedConnection) => void;
  probeAndConnect: (options?: ProbeConnectionOptions) => Promise<ResolvedConnection>;
  getEffectiveNetworkMode: () => NetworkMode;
  hydrate: (storage: StorageAdapter) => Promise<void>;
  reset: () => void;
}

const DEFAULT_LOCAL_URL = 'http://localhost:8080';
const DEFAULT_REMOTE_URL = 'http://localhost:8080';

const INITIAL_CONNECTION_STATE = {
  localAddress: DEFAULT_LOCAL_URL,
  remoteAddress: DEFAULT_REMOTE_URL,
  activeBaseUrl: DEFAULT_LOCAL_URL,
  mode: 'PROBING' as ConnectionMode,
  discoveredViaMdns: false,
  serverName: null,
  lastProbedAt: null,
};

export const useConnectionStore = create<ConnectionStoreState>((set, get) => ({
  ...INITIAL_CONNECTION_STATE,

  async setEndpoints(
    endpoints: { localAddress?: string; remoteAddress: string },
    storage?: StorageAdapter,
  ): Promise<void> {
    const localAddress = endpoints.localAddress ? normalizeBaseUrl(endpoints.localAddress) : '';
    const remoteAddress = normalizeBaseUrl(endpoints.remoteAddress);
    const activeBaseUrl = localAddress.length > 0 ? localAddress : remoteAddress;

    set({
      localAddress,
      remoteAddress,
      activeBaseUrl,
    });

    if (storage) {
      const payload: PersistedEndpoints = { localAddress, remoteAddress };
      await storage.setItem(CONNECTION_STORAGE_KEY, JSON.stringify(payload));
    }
  },

  setResolvedConnection(resolved: ResolvedConnection): void {
    set({
      activeBaseUrl: resolved.activeBaseUrl,
      mode: resolved.mode,
      discoveredViaMdns: resolved.discoveredViaMdns,
      serverName: resolved.health?.serverName ?? null,
      lastProbedAt: Date.now(),
    });
  },

  async probeAndConnect(options?: ProbeConnectionOptions): Promise<ResolvedConnection> {
    const { localAddress, remoteAddress } = get();
    set({ mode: 'PROBING' });

    const resolved = await resolveOptimalConnection({
      localAddress: localAddress.length > 0 ? localAddress : undefined,
      remoteAddress: remoteAddress.length > 0 ? remoteAddress : DEFAULT_REMOTE_URL,
      mdnsAdapter: options?.mdnsAdapter,
      probeTimeoutMs: options?.probeTimeoutMs,
      fetchImpl: options?.fetchImpl,
    });

    get().setResolvedConnection(resolved);
    return resolved;
  },

  getEffectiveNetworkMode(): NetworkMode {
    return get().mode === 'WAN' ? 'WAN' : 'LAN';
  },

  async hydrate(storage: StorageAdapter): Promise<void> {
    try {
      const raw = await storage.getItem(CONNECTION_STORAGE_KEY);
      if (!raw) {
        return;
      }
      const parsed: unknown = JSON.parse(raw);
      if (isPersistedEndpoints(parsed)) {
        const localAddress = normalizeBaseUrl(parsed.localAddress);
        const remoteAddress = normalizeBaseUrl(parsed.remoteAddress);
        set({
          localAddress,
          remoteAddress,
          activeBaseUrl: localAddress.length > 0 ? localAddress : remoteAddress,
        });
      }
    } catch {
      // Ignore corrupt stored endpoints
    }
  },

  reset(): void {
    set({ ...INITIAL_CONNECTION_STATE });
  },
}));

function isPersistedEndpoints(value: unknown): value is PersistedEndpoints {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const obj = value as Record<string, unknown>;
  return typeof obj['localAddress'] === 'string' && typeof obj['remoteAddress'] === 'string';
}
