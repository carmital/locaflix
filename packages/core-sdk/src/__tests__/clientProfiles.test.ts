import { describe, expect, it } from 'vitest';
import {
  buildClientHeaders,
  canDirectPlay,
  getAllClientProfiles,
  getClientProfile,
  predictPlaybackPlan,
} from '../capabilities/clientProfiles.js';
import { HEADER_CLIENT_PLATFORM, HEADER_NETWORK_MODE } from '../constants.js';

describe('clientProfiles', () => {
  it('should expose profiles for all 5 target client platforms', () => {
    // Arrange & Act
    const profiles = getAllClientProfiles();

    // Assert
    expect(profiles.map((p) => p.platform)).toEqual([
      'WEB',
      'IOS',
      'ANDROID',
      'ANDROID_TV',
      'APPLE_TV',
    ]);
    expect(getClientProfile('APPLE_TV').isTenFootTv).toBe(true);
    expect(getClientProfile('ANDROID_TV').isTenFootTv).toBe(true);
    expect(getClientProfile('WEB').supportsMdnsDiscovery).toBe(false);
    expect(getClientProfile('IOS').supportsMdnsDiscovery).toBe(true);
  });

  it('should build mandatory client platform and network mode headers', () => {
    // Arrange & Act
    const headers = buildClientHeaders('APPLE_TV', 'LAN');

    // Assert
    expect(headers[HEADER_CLIENT_PLATFORM]).toBe('APPLE_TV');
    expect(headers[HEADER_NETWORK_MODE]).toBe('LAN');
  });

  it('should match server 3-tier streaming matrix across platforms on LAN and WAN', () => {
    // Arrange
    const mkvHevcTrueHd = { containerFormat: 'mkv', videoCodec: 'hevc', audioCodec: 'truehd' };
    const mp4HevcAac = { containerFormat: 'mp4', videoCodec: 'hevc', audioCodec: 'aac' };
    const mp4H264Aac = { containerFormat: 'mp4', videoCodec: 'h264', audioCodec: 'aac' };
    const mkvH264Aac = { containerFormat: 'mkv', videoCodec: 'h264', audioCodec: 'aac' };

    // Act & Assert — Android TV Direct Plays MKV HEVC TrueHD
    expect(canDirectPlay('ANDROID_TV', mkvHevcTrueHd, 'LAN')).toBe(true);

    // Android Mobile remuxes TrueHD audio on MKV HEVC
    expect(predictPlaybackPlan('ANDROID', mkvHevcTrueHd, 'LAN')).toMatchObject({
      mode: 'DIRECT_STREAM_REMUX',
      segmentType: 'fmp4',
    });

    // Apple TV & iOS Direct Play MP4 HEVC AAC, and Direct Stream Remux MKV HEVC -> fMP4
    expect(canDirectPlay('APPLE_TV', mp4HevcAac, 'LAN')).toBe(true);
    expect(predictPlaybackPlan('IOS', mkvHevcTrueHd, 'LAN')).toMatchObject({
      mode: 'DIRECT_STREAM_REMUX',
      segmentType: 'fmp4',
    });

    // Web Direct Plays MP4 H.264 AAC, remuxes MKV H.264, transcodes MKV HEVC
    expect(canDirectPlay('WEB', mp4H264Aac, 'LAN')).toBe(true);
    expect(predictPlaybackPlan('WEB', mkvH264Aac, 'LAN')).toMatchObject({
      mode: 'DIRECT_STREAM_REMUX',
      segmentType: 'mpegts',
    });
    expect(predictPlaybackPlan('WEB', mkvHevcTrueHd, 'LAN').mode).toBe('HLS_TRANSCODE');

    // WAN always forces adaptive HLS transcode regardless of platform
    expect(predictPlaybackPlan('ANDROID_TV', mp4H264Aac, 'WAN').mode).toBe('HLS_TRANSCODE');
    expect(predictPlaybackPlan('WEB', mp4H264Aac, 'WAN').mode).toBe('HLS_TRANSCODE');
  });
});
