import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';

describe('TV Maestro E2E flow validation', () => {
  it('should define valid Maestro TV pairing, browse, and playback steps matching TV testIDs', () => {
    // Arrange
    const flowPath = resolve(
      process.cwd(),
      '../../e2e/mobile-tv-maestro/tv-pairing-and-playback.yaml',
    );

    // Act
    const content = readFileSync(flowPath, 'utf-8');

    // Assert
    expect(content).toContain('appId: com.locaflix.tv');
    expect(content).toContain('tv-pairing-user-code');
    expect(content).toContain('tv-hero-spotlight');
    expect(content).toContain('tv-sidebar-guide');
    expect(content).toContain('tv-detail-play');
    expect(content).toContain('tv-player-scrub-track');
    expect(content).toContain('tv-player-subtitle-overlay');
    expect(content).toContain('tv-player-exit');
  });
});
