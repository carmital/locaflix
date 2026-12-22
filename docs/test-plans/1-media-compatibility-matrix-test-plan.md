# Priority 1 — Media Compatibility, Codec & Subtitle Matrix Test Plan

**Priority**: `1 / 7` (Highest)  
**Objective**: Verify that Locaflix's FFprobe metadata pipeline, `StreamingDecisionService` (Direct Play → Direct Stream fMP4 Remux → HLS Transcode), subtitle normalization pipeline, and library scanner handle messy, real-world home media files cleanly across all 5 client platforms (`WEB`, `IOS`, `ANDROID`, `ANDROID_TV`, `APPLE_TV`).

> [!IMPORTANT]
> **Approval Gate**: This plan is ready for review. No fixture generation or test execution will begin until approved.

---

## Severity Rubric
- **P0 (Blocker)**: Valid media file fails to play, produces silent audio or black screen, crashes FFprobe/FFmpeg, or corrupts DB indexing.
- **P1 (Major)**: Wrong streaming tier chosen (e.g., unnecessarily transcoding a Direct-Play-capable file), garbled non-ASCII/RTL subtitles, or broken episode ordering.
- **P2 (Polish)**: Minor badge mismatch (e.g., `4K` vs `4K HDR`), slow thumbnail extraction, or suboptimal fallback metadata.

---

## Track 1 — Video Codec, Bit-Depth, HDR & Container Matrix

Verify `StreamingDecisionService` picks the optimal tier and renders clean video + audio without stutter or color washout.

| Case | Container | Video Codec | Resolution / HDR | Audio Codec | Expected `WEB` | Expected `IOS` / `APPLE_TV` | Expected `ANDROID` / `ANDROID_TV` |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **M-01** | `.mp4` | H.264 8-bit | 1080p SDR | AAC 2.0 | `DIRECT_PLAY` (206) | `DIRECT_PLAY` (206) | `DIRECT_PLAY` (206) |
| **M-02** | `.mp4` | H.264 8-bit | 4K 2160p SDR | AAC 5.1 | `DIRECT_PLAY` (206) | `DIRECT_PLAY` (206) | `DIRECT_PLAY` (206) |
| **M-03** | `.mp4` | H.265 / HEVC 10-bit | 4K HDR10 | AAC / EAC3 | `HLS_TRANSCODE` (or Safari Direct) | `DIRECT_PLAY` (206) | `DIRECT_PLAY` (206) |
| **M-04** | `.mkv` | H.264 8-bit | 1080p SDR | AAC 2.0 | `DIRECT_STREAM_REMUX` | `DIRECT_STREAM_REMUX` (fMP4) | `DIRECT_PLAY` (206) |
| **M-05** | `.mkv` | H.265 / HEVC 10-bit | 4K HDR10 | EAC3 5.1 | `HLS_TRANSCODE` | `DIRECT_STREAM_REMUX` (fMP4) | `DIRECT_PLAY` (206) |
| **M-06** | `.mkv` | H.265 / HEVC 10-bit | 4K Dolby Vision | TrueHD 7.1 Atmos | `HLS_TRANSCODE` (audio→AAC) | `DIRECT_STREAM_REMUX` (audio→AAC) | `DIRECT_PLAY` / Audio Remux |
| **M-07** | `.mkv` | H.264 High 10 (10-bit) | 1080p (Anime) | FLAC / Opus | `HLS_TRANSCODE` (8-bit yuv420p) | `HLS_TRANSCODE` | `HLS_TRANSCODE` / Direct |
| **M-08** | `.webm` | VP9 / AV1 | 1080p / 4K | Opus | Verify decision & playback | `HLS_TRANSCODE` | `DIRECT_PLAY` / `HLS_TRANSCODE` |
| **M-09** | `.avi` / `.mov` / `.m4v` | MPEG-4 / Xvid / ProRes | 480p–1080p | MP3 / PCM | `HLS_TRANSCODE` | `HLS_TRANSCODE` / `DIRECT_PLAY` | `HLS_TRANSCODE` / `DIRECT_PLAY` |
| **M-10** | `.mp4` | H.264 Variable Frame Rate (VFR) | 1080p | AAC | Audio/video stays in sync after seeking | In sync after seeking | In sync after seeking |

- [ ] **Hardware Encoder Fallback Check**: Test hardware encoding selection (`NVENC` / `VideoToolbox` / `QSV` / `AMF` / `VA-API`) and verify graceful fallback to `libx264` when GPU encoder is unavailable or fails on 10-bit input.
- [ ] **Zero-Video or Zero-Audio Streams**: Test audio-less video clips and files with multiple video/audio tracks (`-map 0:v:0 -map 0:a:0?`) to confirm FFmpeg never crashes on missing audio.

---

## Track 2 — Audio Surround Downmix & Multi-Track Handling

- [ ] **5.1 / 7.1 Surround → Stereo Downmix**: Verify TrueHD 7.1, DTS-HD MA, AC3 5.1, and EAC3 5.1 transcode/remux cleanly to stereo AAC (`-ac 2 -b:a 192k`) without clipped dialogue or silent center channels.
- [ ] **Multi-Audio Files**: Index a file with English + Hebrew + Japanese audio tracks; verify the primary track plays cleanly and FFprobe metadata accurately reports codec & channel count (`5.1 Surround`, `7.1 Atmos`, `Stereo`).

---

## Track 3 — Subtitles, International Encodings & RTL Languages

- [ ] **External `.srt` & `.vtt` Discovery**: Verify sidecar matching patterns (`.en.srt`, `.he.srt`, `.es.vtt`, `.forced.en.srt`, plain `.srt`) all register as selectable tracks.
- [ ] **Right-to-Left (RTL) Languages (Hebrew / Arabic)**:
  - Verify Hebrew (`.he.srt`) punctuation (periods, question marks, numbers) renders cleanly in RTL order without reversed punctuation on the elevated custom subtitle overlay (`VideoPlayerModal`) and native mobile/TV players.
- [ ] **Character Encodings**:
  - Test UTF-8 with BOM, UTF-8 without BOM, Windows-1255 (legacy Hebrew `.srt`), and ISO-8859-1 (European accents `é`, `ü`, `ñ`) — verify no mojibake (`???` or garbled glyphs).
- [ ] **Subtitle Formatting & Edge Cases**:
  - Multi-line cues (2–3 lines), inline HTML tags (`<i>`, `<b>`, `<font color="...">`), millisecond timing edge cases (`00:00:00,000`), overlapping cues, and malformed/empty `.srt` files (verify graceful degradation, never crashing the player).
- [ ] **Embedded vs. External Track Mixing**: Verify a `.mkv` containing embedded SubRip/ASS tracks alongside external `.srt` files exposes both cleanly without index collisions.

---

## Track 4 — Messy Real-World Library Naming & Folder Structures

- [ ] **Movie Naming Variants**:
  - `Movie.Name.2024.2160p.UHD.BluRay.x265-GROUP.mkv`
  - `Movie Name (2024) [1080p]/Movie Name (2024).mp4`
  - Unicode / Hebrew / Japanese filenames (e.g., `סרט לדוגמה (2024).mp4`, `千と千尋の神隠し (2001).mkv`)
  - Missing year, extra dots, brackets, hyphens, and apostrophes (`Ocean's Eleven (2001).mp4`).
- [ ] **TV Series Naming Variants**:
  - Standard `Series/Season 01/Show.S01E01.Title.mkv`
  - Multi-episode files (`S01E01E02`), `Season 00` / `Specials`, single-digit seasons (`1x01`), and flat series folders without `Season XX` subfolders.
- [ ] **Artwork & Metadata Sidecars**:
  - Verify local `-poster.jpg`, `poster.png`, `folder.jpg`, `-fanart.jpg`, `.nfo`, TMDB fallback, and automatic FFmpeg frame extraction when no artwork exists.
- [ ] **Corrupted, Truncated & Non-Media Files**:
  - Place a 0-byte `.mp4`, a truncated half-downloaded `.mkv`, a `.txt` renamed to `.mp4`, and `.DS_Store`/`Thumbs.db`/`.part` temp files inside a library folder.
  - **Expected**: Scanner logs a clean warning, skips broken files without aborting the batch, and continues indexing all valid titles.

---

## Deliverables
- **Codec & Subtitle Compatibility Matrix Report** (`Pass / Remux / Transcode / Fail` per platform and format).
- Prioritized list of parser, FFmpeg flag, or RTL subtitle fixes with unit & integration regression fixtures.
