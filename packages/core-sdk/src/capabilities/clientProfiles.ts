import {
  assertNever,
  HEADER_CLIENT_PLATFORM,
  HEADER_NETWORK_MODE,
} from '../constants.js';
import type { ClientPlatform, NetworkMode } from '../types/api.js';
import type {
  ClientCapabilityProfile,
  ClientRequestHeaders,
  MediaPlaybackSpec,
  PredictedPlaybackPlan,
} from '../types/capabilities.js';

const CLIENT_CAPABILITY_PROFILES: Readonly<Record<ClientPlatform, ClientCapabilityProfile>> = {
  WEB: {
    platform: 'WEB',
    displayName: 'Web Browser',
    directPlayContainers: ['mp4', 'webm'],
    directPlayVideoCodecs: ['h264', 'av1', 'vp9'],
    directPlayAudioCodecs: ['aac', 'mp3', 'opus', 'flac'],
    remuxVideoCodecs: ['h264'],
    preferredHlsSegmentType: 'mpegts',
    supportsNativeHls: false,
    supportsMdnsDiscovery: false,
    isTenFootTv: false,
  },
  IOS: {
    platform: 'IOS',
    displayName: 'iOS (AVPlayer)',
    directPlayContainers: ['mp4', 'mov', 'm4v'],
    directPlayVideoCodecs: ['h264', 'hevc'],
    directPlayAudioCodecs: ['aac', 'ac3', 'eac3', 'mp3', 'alac'],
    remuxVideoCodecs: ['h264', 'hevc'],
    preferredHlsSegmentType: 'fmp4',
    supportsNativeHls: true,
    supportsMdnsDiscovery: true,
    isTenFootTv: false,
  },
  ANDROID: {
    platform: 'ANDROID',
    displayName: 'Android (ExoPlayer)',
    directPlayContainers: ['mp4', 'mkv', 'webm', 'm4v'],
    directPlayVideoCodecs: ['h264', 'hevc', 'av1', 'vp9'],
    directPlayAudioCodecs: ['aac', 'ac3', 'eac3', 'mp3', 'opus', 'flac'],
    remuxVideoCodecs: ['h264', 'hevc', 'av1', 'vp9'],
    preferredHlsSegmentType: 'fmp4',
    supportsNativeHls: true,
    supportsMdnsDiscovery: true,
    isTenFootTv: false,
  },
  ANDROID_TV: {
    platform: 'ANDROID_TV',
    displayName: 'Android TV (ExoPlayer)',
    directPlayContainers: ['mp4', 'mkv', 'webm', 'm4v'],
    directPlayVideoCodecs: ['h264', 'hevc', 'av1', 'vp9'],
    directPlayAudioCodecs: ['aac', 'ac3', 'eac3', 'dts', 'truehd', 'mp3', 'opus', 'flac'],
    remuxVideoCodecs: ['h264', 'hevc', 'av1', 'vp9'],
    preferredHlsSegmentType: 'fmp4',
    supportsNativeHls: true,
    supportsMdnsDiscovery: true,
    isTenFootTv: true,
  },
  APPLE_TV: {
    platform: 'APPLE_TV',
    displayName: 'Apple TV (tvOS AVPlayer)',
    directPlayContainers: ['mp4', 'mov', 'm4v'],
    directPlayVideoCodecs: ['h264', 'hevc'],
    directPlayAudioCodecs: ['aac', 'ac3', 'eac3', 'mp3', 'alac'],
    remuxVideoCodecs: ['h264', 'hevc'],
    preferredHlsSegmentType: 'fmp4',
    supportsNativeHls: true,
    supportsMdnsDiscovery: true,
    isTenFootTv: true,
  },
};

export function getClientProfile(platform: ClientPlatform): ClientCapabilityProfile {
  return CLIENT_CAPABILITY_PROFILES[platform];
}

export function getAllClientProfiles(): readonly ClientCapabilityProfile[] {
  return Object.values(CLIENT_CAPABILITY_PROFILES);
}

export function buildClientHeaders(
  platform: ClientPlatform,
  networkMode: NetworkMode,
): ClientRequestHeaders {
  return {
    [HEADER_CLIENT_PLATFORM]: platform,
    [HEADER_NETWORK_MODE]: networkMode,
  };
}

export function canDirectPlay(
  platform: ClientPlatform,
  spec: MediaPlaybackSpec,
  networkMode: NetworkMode = 'LAN',
): boolean {
  return predictPlaybackPlan(platform, spec, networkMode).mode === 'DIRECT_PLAY';
}

export function predictPlaybackPlan(
  platform: ClientPlatform,
  spec: MediaPlaybackSpec,
  networkMode: NetworkMode,
): PredictedPlaybackPlan {
  if (networkMode === 'WAN') {
    return {
      mode: 'HLS_TRANSCODE',
      reason: 'WAN adaptive streaming required',
      segmentType: 'mpegts',
    };
  }

  const profile = getClientProfile(platform);
  const container = normalizeToken(spec.containerFormat);
  const videoCodec = normalizeToken(spec.videoCodec);
  const audioCodec = normalizeToken(spec.audioCodec);

  const containerOk = profile.directPlayContainers.includes(container);
  const videoOk = profile.directPlayVideoCodecs.includes(videoCodec);
  const audioOk = profile.directPlayAudioCodecs.includes(audioCodec);

  switch (platform) {
    case 'ANDROID_TV':
      if (containerOk && videoOk) {
        return {
          mode: 'DIRECT_PLAY',
          reason: 'Android TV ExoPlayer plays container and video natively',
          segmentType: null,
        };
      }
      return {
        mode: 'HLS_TRANSCODE',
        reason: `Unsupported Android TV video codec: ${videoCodec}`,
        segmentType: 'mpegts',
      };
    case 'ANDROID':
      if (containerOk && videoOk && audioOk) {
        return {
          mode: 'DIRECT_PLAY',
          reason: 'Android ExoPlayer plays container, video, and audio natively',
          segmentType: null,
        };
      }
      if (containerOk && videoOk) {
        return {
          mode: 'DIRECT_STREAM_REMUX',
          reason: `Remux audio (${audioCodec}) to AAC for Android mobile`,
          segmentType: 'fmp4',
        };
      }
      return {
        mode: 'HLS_TRANSCODE',
        reason: `Unsupported Android video codec: ${videoCodec}`,
        segmentType: 'mpegts',
      };
    case 'IOS':
    case 'APPLE_TV':
      if (containerOk && videoOk && audioOk) {
        return {
          mode: 'DIRECT_PLAY',
          reason: 'Apple AVPlayer plays container, video, and audio natively',
          segmentType: null,
        };
      }
      if (profile.remuxVideoCodecs.includes(videoCodec)) {
        return {
          mode: 'DIRECT_STREAM_REMUX',
          reason: `Remux ${container} to fMP4 HLS for Apple AVPlayer (-c:v copy)`,
          segmentType: 'fmp4',
        };
      }
      return {
        mode: 'HLS_TRANSCODE',
        reason: `Video codec ${videoCodec} requires transcode for Apple AVPlayer`,
        segmentType: 'mpegts',
      };
    case 'WEB':
      if (containerOk && videoOk && audioOk) {
        return {
          mode: 'DIRECT_PLAY',
          reason: 'Web browser plays container, video, and audio natively',
          segmentType: null,
        };
      }
      if (profile.remuxVideoCodecs.includes(videoCodec)) {
        return {
          mode: 'DIRECT_STREAM_REMUX',
          reason: `Remux H.264 ${container} to HLS for browser playback`,
          segmentType: 'mpegts',
        };
      }
      return {
        mode: 'HLS_TRANSCODE',
        reason: `Browser requires H.264/AAC HLS transcode for ${videoCodec}/${audioCodec}`,
        segmentType: 'mpegts',
      };
    default:
      return assertNever(platform);
  }
}

function normalizeToken(value: string): string {
  return value.trim().toLowerCase();
}
