import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';

const MAESTRO_DIR = resolve(__dirname, '../../../../e2e/mobile-tv-maestro');

describe('Mobile Maestro E2E Flow Specifications', () => {
  it('should define valid mobile-browse-and-resume.yaml referencing real Mobile screen testIDs', () => {
    const content = readFileSync(resolve(MAESTRO_DIR, 'mobile-browse-and-resume.yaml'), 'utf8');
    expect(content).toContain('appId: com.locaflix.mobile');
    expect(content).toContain('mobile-login-submit');
    expect(content).toContain('mobile-network-badge');
    expect(content).toContain('mobile-hero-details');
    expect(content).toContain('mobile-rn-video');
    expect(content).toContain('mobile-player-double-tap-right');
    expect(content).toContain('mobile-rail-continue-watching');
  });

  it('should define valid mobile-qr-pair-tv.yaml referencing real QrPairScannerScreen testIDs', () => {
    const content = readFileSync(resolve(MAESTRO_DIR, 'mobile-qr-pair-tv.yaml'), 'utf8');
    expect(content).toContain('appId: com.locaflix.mobile');
    expect(content).toContain('mobile-open-pair-tv');
    expect(content).toContain('mobile-pair-pin-input');
    expect(content).toContain('mobile-pair-submit');
    expect(content).toContain('mobile-pair-success');
  });
});
