import { execFileSync } from 'node:child_process';
import { existsSync, mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = dirname(fileURLToPath(import.meta.url));
export const E2E_RUNTIME_DIR = resolve(__dirname, '..', '.runtime');
export const E2E_MOVIES_DIR = resolve(E2E_RUNTIME_DIR, 'media', 'movies');
export const E2E_SCRATCH_DIR = resolve(E2E_RUNTIME_DIR, 'scratch');
export const E2E_DB_PATH = resolve(E2E_RUNTIME_DIR, 'locaflix-e2e.db');

function hasFfmpeg() {
  try {
    execFileSync('ffmpeg', ['-version'], { stdio: 'ignore' });
    return true;
  } catch {
    return false;
  }
}

export function prepareE2eFixtures() {
  if (existsSync(E2E_RUNTIME_DIR)) {
    rmSync(E2E_RUNTIME_DIR, { recursive: true, force: true });
  }
  mkdirSync(E2E_MOVIES_DIR, { recursive: true });
  mkdirSync(E2E_SCRATCH_DIR, { recursive: true });

  const mp4Path = resolve(E2E_MOVIES_DIR, 'DirectPlayDemo.2024.1080p.mp4');
  const mkvPath = resolve(E2E_MOVIES_DIR, 'RemuxHlsDemo.2024.2160p.HEVC.mkv');
  const mp4SrtPath = resolve(E2E_MOVIES_DIR, 'DirectPlayDemo.2024.1080p.en.srt');
  const mkvSrtPath = resolve(E2E_MOVIES_DIR, 'RemuxHlsDemo.2024.2160p.HEVC.en.srt');

  const sampleSrt = [
    '1',
    '00:00:00,500 --> 00:00:04,500',
    'Welcome to Locaflix E2E Cinema.',
    '',
    '2',
    '00:00:05,000 --> 00:00:10,000',
    'Direct Play and HLS verified end to end.',
    '',
  ].join('\n');

  writeFileSync(mp4SrtPath, sampleSrt, 'utf8');
  writeFileSync(mkvSrtPath, sampleSrt, 'utf8');
  writeFileSync(
    resolve(E2E_MOVIES_DIR, 'DirectPlayDemo.2024.1080p.nfo'),
    `<?xml version="1.0" encoding="UTF-8"?>
<movie>
  <title>DirectPlay Demo</title>
  <year>2024</year>
  <mpaa>PG-13</mpaa>
  <plot>Playwright full-stack Direct Play verification feature.</plot>
  <genre>Sci-Fi</genre>
</movie>`,
    'utf8',
  );
  writeFileSync(
    resolve(E2E_MOVIES_DIR, 'RemuxHlsDemo.2024.2160p.HEVC.nfo'),
    `<?xml version="1.0" encoding="UTF-8"?>
<movie>
  <title>Remux HLS Demo</title>
  <year>2024</year>
  <mpaa>PG-13</mpaa>
  <plot>Playwright full-stack HLS verification feature.</plot>
  <genre>Action</genre>
</movie>`,
    'utf8',
  );

  if (hasFfmpeg()) {
    console.log('[e2e] Generating real playable 30s H.264 MP4 and HEVC MKV test fixtures via FFmpeg...');
    execFileSync(
      'ffmpeg',
      [
        '-y',
        '-hide_banner',
        '-loglevel',
        'error',
        '-f',
        'lavfi',
        '-i',
        'testsrc=duration=30:size=320x180:rate=24',
        '-f',
        'lavfi',
        '-i',
        'sine=frequency=440:duration=30',
        '-c:v',
        'libx264',
        '-preset',
        'ultrafast',
        '-pix_fmt',
        'yuv420p',
        '-g',
        '24',
        '-movflags',
        '+faststart',
        '-c:a',
        'aac',
        mp4Path,
      ],
      { stdio: 'inherit' },
    );

    execFileSync(
      'ffmpeg',
      [
        '-y',
        '-hide_banner',
        '-loglevel',
        'error',
        '-f',
        'lavfi',
        '-i',
        'testsrc=duration=30:size=320x180:rate=24',
        '-f',
        'lavfi',
        '-i',
        'sine=frequency=520:duration=30',
        '-c:v',
        'libx265',
        '-preset',
        'ultrafast',
        '-pix_fmt',
        'yuv420p',
        '-g',
        '24',
        '-c:a',
        'aac',
        mkvPath,
      ],
      { stdio: 'inherit' },
    );
  } else {
    console.log('[e2e] FFmpeg not found on PATH; writing synthetic MP4/MKV fixtures...');
    const syntheticMp4 = Buffer.alloc(128 * 1024, 0x42);
    Buffer.from([0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70, 0x69, 0x73, 0x6f, 0x6d]).copy(
      syntheticMp4,
      0,
    );
    writeFileSync(mp4Path, syntheticMp4);

    const syntheticMkv = Buffer.alloc(128 * 1024, 0x43);
    Buffer.from([0x1a, 0x45, 0xdf, 0xa3]).copy(syntheticMkv, 0);
    writeFileSync(mkvPath, syntheticMkv);
  }
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  prepareE2eFixtures();
}
