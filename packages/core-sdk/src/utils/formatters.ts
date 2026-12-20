import { assertNever, COMPLETION_THRESHOLD_RATIO } from '../constants.js';
import type { ClientPlatform, StreamingMode } from '../types/api.js';

export function formatRuntime(durationSeconds: number): string {
  if (!Number.isFinite(durationSeconds) || durationSeconds <= 0) {
    return '0m';
  }
  const totalMinutes = Math.floor(durationSeconds / 60);
  if (totalMinutes < 1) {
    return '< 1m';
  }
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;
  if (hours === 0) {
    return `${minutes}m`;
  }
  return minutes === 0 ? `${hours}h` : `${hours}h ${minutes}m`;
}

export function formatTimecode(seconds: number): string {
  if (!Number.isFinite(seconds) || seconds < 0) {
    return '00:00';
  }
  const wholeSeconds = Math.floor(seconds);
  const hours = Math.floor(wholeSeconds / 3600);
  const minutes = Math.floor((wholeSeconds % 3600) / 60);
  const secs = wholeSeconds % 60;

  const mm = String(minutes).padStart(2, '0');
  const ss = String(secs).padStart(2, '0');
  if (hours > 0) {
    const hh = String(hours).padStart(2, '0');
    return `${hh}:${mm}:${ss}`;
  }
  return `${mm}:${ss}`;
}

export function calculateProgressPercent(
  positionSeconds: number,
  durationSeconds: number,
): number {
  if (
    !Number.isFinite(positionSeconds) ||
    !Number.isFinite(durationSeconds) ||
    durationSeconds <= 0 ||
    positionSeconds <= 0
  ) {
    return 0;
  }
  const rawPercent = (positionSeconds / durationSeconds) * 100;
  return Math.min(100, Math.max(0, Math.round(rawPercent * 10) / 10));
}

export function isPlaybackCompleted(
  positionSeconds: number,
  durationSeconds: number,
): boolean {
  if (
    !Number.isFinite(positionSeconds) ||
    !Number.isFinite(durationSeconds) ||
    durationSeconds <= 0
  ) {
    return false;
  }
  return positionSeconds / durationSeconds >= COMPLETION_THRESHOLD_RATIO;
}

export function formatAudioChannels(channels: number, audioCodec?: string): string {
  const codec = audioCodec?.trim().toLowerCase() ?? '';
  if (channels >= 8) {
    if (codec === 'truehd' || codec === 'eac3') {
      return '7.1 Atmos';
    }
    return '7.1 Surround';
  }
  if (channels >= 6) {
    return '5.1 Surround';
  }
  if (channels === 2) {
    return 'Stereo';
  }
  if (channels === 1) {
    return 'Mono';
  }
  return `${Math.max(0, channels)}ch`;
}

export function formatStreamingModeBadge(mode: StreamingMode): string {
  switch (mode) {
    case 'DIRECT_PLAY':
      return 'Direct Play';
    case 'DIRECT_STREAM_REMUX':
      return 'Direct Stream';
    case 'HLS_TRANSCODE':
      return 'HLS Transcode';
    default:
      return assertNever(mode);
  }
}

export function formatPlatformLabel(platform: ClientPlatform): string {
  switch (platform) {
    case 'WEB':
      return 'Web';
    case 'IOS':
      return 'iOS';
    case 'ANDROID':
      return 'Android';
    case 'ANDROID_TV':
      return 'Android TV';
    case 'APPLE_TV':
      return 'Apple TV';
    default:
      return assertNever(platform);
  }
}
