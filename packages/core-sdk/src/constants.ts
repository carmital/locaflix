export const HEADER_CLIENT_PLATFORM = 'X-Locaflix-Client-Platform';
export const HEADER_NETWORK_MODE = 'X-Locaflix-Network-Mode';
export const HEADER_AUTHORIZATION = 'Authorization';

export const LAN_PROBE_TIMEOUT_MS = 1_200;
export const MDNS_DISCOVERY_TIMEOUT_MS = 1_000;
export const HEARTBEAT_INTERVAL_MS = 10_000;
export const DEVICE_POLL_INTERVAL_MS = 3_000;
export const COMPLETION_THRESHOLD_RATIO = 0.92;
export const STREAM_TOKEN_PARAM = 'streamToken';
export const API_V1_PREFIX = '/api/v1';

export function assertNever(value: never): never {
  throw new Error(`Unexpected exhaustive switch value: ${String(value)}`);
}
