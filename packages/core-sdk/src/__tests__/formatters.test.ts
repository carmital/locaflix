import { describe, expect, it } from 'vitest';
import {
  calculateProgressPercent,
  formatAudioChannels,
  formatPlatformLabel,
  formatRuntime,
  formatStreamingModeBadge,
  formatTimecode,
  isPlaybackCompleted,
} from '../utils/formatters.js';

describe('formatters', () => {
  it('should format runtime durations cleanly across hours and minutes', () => {
    // Act & Assert
    expect(formatRuntime(8040)).toBe('2h 14m');
    expect(formatRuntime(7200)).toBe('2h');
    expect(formatRuntime(2880)).toBe('48m');
    expect(formatRuntime(30)).toBe('< 1m');
    expect(formatRuntime(0)).toBe('0m');
  });

  it('should format scrub timecodes with leading zeroes and NaN guards', () => {
    // Act & Assert
    expect(formatTimecode(4329)).toBe('01:12:09');
    expect(formatTimecode(125)).toBe('02:05');
    expect(formatTimecode(0)).toBe('00:00');
    expect(formatTimecode(Number.NaN)).toBe('00:00');
    expect(formatTimecode(-5)).toBe('00:00');
  });

  it('should clamp progress percentages and enforce 92% completion threshold', () => {
    // Act & Assert
    expect(calculateProgressPercent(500, 1000)).toBe(50);
    expect(calculateProgressPercent(1200, 1000)).toBe(100);
    expect(calculateProgressPercent(-10, 1000)).toBe(0);
    expect(calculateProgressPercent(100, 0)).toBe(0);

    expect(isPlaybackCompleted(919, 1000)).toBe(false);
    expect(isPlaybackCompleted(920, 1000)).toBe(true);
  });

  it('should format audio channels, streaming mode badges, and client platform labels', () => {
    // Act & Assert
    expect(formatAudioChannels(8, 'truehd')).toBe('7.1 Atmos');
    expect(formatAudioChannels(8, 'dts')).toBe('7.1 Surround');
    expect(formatAudioChannels(6, 'eac3')).toBe('5.1 Surround');
    expect(formatAudioChannels(2, 'aac')).toBe('Stereo');
    expect(formatAudioChannels(1, 'aac')).toBe('Mono');

    expect(formatStreamingModeBadge('DIRECT_PLAY')).toBe('Direct Play');
    expect(formatStreamingModeBadge('DIRECT_STREAM_REMUX')).toBe('Direct Stream');
    expect(formatStreamingModeBadge('HLS_TRANSCODE')).toBe('HLS Transcode');

    expect(formatPlatformLabel('APPLE_TV')).toBe('Apple TV');
    expect(formatPlatformLabel('ANDROID_TV')).toBe('Android TV');
  });
});
