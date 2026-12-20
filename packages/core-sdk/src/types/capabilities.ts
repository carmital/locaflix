import type { ClientPlatform, NetworkMode, StreamingMode } from './api.js';

export interface ClientCapabilityProfile {
  platform: ClientPlatform;
  displayName: string;
  directPlayContainers: readonly string[];
  directPlayVideoCodecs: readonly string[];
  directPlayAudioCodecs: readonly string[];
  remuxVideoCodecs: readonly string[];
  preferredHlsSegmentType: 'fmp4' | 'mpegts';
  supportsNativeHls: boolean;
  supportsMdnsDiscovery: boolean;
  isTenFootTv: boolean;
}

export interface MediaPlaybackSpec {
  containerFormat: string;
  videoCodec: string;
  audioCodec: string;
}

export interface ClientRequestHeaders {
  'X-Locaflix-Client-Platform': ClientPlatform;
  'X-Locaflix-Network-Mode': NetworkMode;
}

export interface PredictedPlaybackPlan {
  mode: StreamingMode;
  reason: string;
  segmentType: 'fmp4' | 'mpegts' | null;
}
