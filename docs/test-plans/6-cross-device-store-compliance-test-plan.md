# Priority 6 — Cross-Device, Browser & Official Store Compliance Test Plan

**Priority**: `6 / 7` (Pre-Phase 11 Release Gate)  
**Objective**: Validate platform-specific playback, hardware controls, permissions, and official store review guidelines across **Web browsers**, **iOS (App Store)**, **Android (Google Play)**, **Apple TV (`tvOS` App Store)**, and **Android TV (Google Play TV Track)** prior to Phase 11 store submissions.

> [!IMPORTANT]
> **Approval Gate**: This plan serves as the release readiness checklist ahead of `LFX-048` and `LFX-049` (Phase 11).

---

## Track 1 — Desktop & Mobile Web Browser Matrix (`apps/web`)

Test core journeys (login, hover preview, Direct Play, HLS, subtitles, scrubber, fullscreen, Admin Portal) across:

| Browser | Platform | Key Risk Areas to Verify |
| :--- | :--- | :--- |
| **Chrome** | Windows / macOS / Linux | `HTTP 206`, `Hls.js`, Private Network Access (PNA), keyboard shortcuts |
| **Chrome** | Android (Portrait & Landscape) | `requestFullscreen` + landscape orientation lock, touch scrubber, auto-hide wake on tap |
| **Chrome & Safari** | iOS (iPhone & iPad) | `video.webkitEnterFullscreen()`, native AVPlayer subtitles in fullscreen, muted autoplay policy, native HLS fallback |
| **Safari** | macOS | Native HLS (`application/vnd.apple.mpegurl`) vs `Hls.js`, HEVC Direct Play, WebKit fullscreen |
| **Firefox & Edge** | Desktop | `Hls.js` MSE support, WebVTT cue rendering, CORS preflight |

---

## Track 2 — iOS App & Apple App Store Compliance (`apps/mobile`, `LFX-048`)

- [ ] **Native Playback (`AVPlayer`)**:
  - Direct Play `.mp4` (H.264 & HEVC 4K HDR) and Direct Stream `.mkv` → fMP4 HLS remux without video re-encoding.
  - **Picture-in-Picture (PiP)**: Backgrounding app while PiP is active keeps playing; backgrounding without PiP pauses and flushes playback heartbeat (`AppState`).
  - **AirPlay**: Casting to an Apple TV or AirPlay 2 receiver preserves audio/video sync and resume position.
- [ ] **Touch & Safe-Area Ergonomics**:
  - Verify notch / Dynamic Island / home-indicator insets across iPhone SE, iPhone 15/16 Pro, and iPad split-screen.
  - Verify double-tap left/right ±10s seek, minimum `44×44pt` touch targets, and pull-to-refresh.
- [ ] **Apple App Review Policy Compliance**:
  - `NSLocalNetworkUsageDescription` and `NSBonjourServices` (`_locaflix._tcp`) prompt accurately explains LAN server discovery; app remains usable if user declines Local Network permission (falls back cleanly to manual/WAN URL).
  - `NSCameraUsageDescription` for `QrPairScannerScreen` degrades gracefully to manual 6-digit PIN entry if camera permission is denied.
  - Valid `PrivacyInfo.xcprivacy` privacy manifest declaring required-reason APIs (`UserDefaults` / `AsyncStorage`, file timestamps).
  - Demo/reviewer connection instructions ready so App Review can test without requiring a home NAS.

---

## Track 3 — Android App & Google Play Compliance (`apps/mobile`, `LFX-048`)

- [ ] **Native Playback (`Media3 / ExoPlayer`)**:
  - Direct Play `.mkv` and `.mp4` (H.264/HEVC/HDR10) via HTTP 206 byte-range streaming across Samsung, Pixel, and budget Android hardware decoders.
  - Software decoder fallback when hardware HEVC 10-bit decoder fails on older devices.
  - Audio focus handling (pauses cleanly on incoming phone calls or Bluetooth headphone disconnect).
- [ ] **Android Permissions & Lifecycle**:
  - Android 13+ / 14+ / 15+ target SDK compliance, runtime camera permission for QR pairing, and NSD (`_locaflix._tcp`) local discovery on Android Wi-Fi.
  - ProGuard / R8 release build verification (confirm zero stripped native bridge or serialization classes in signed `.aab`).
  - Google Play Data Safety declarations accurately match zero-telemetry / self-hosted behavior.

---

## Track 4 — Apple TV (`tvOS`) App Store Compliance (`apps/tv`, `LFX-049`)

- [ ] **10-Foot UI & Overscan Safety**:
  - Verify `5%` overscan-safe margins and `>= 24sp` readable typography on 1080p and 4K living-room TVs (zero clipped text/logos).
  - Verify high-contrast focus scaling (`1.08x` + cinema glow ring) is unmistakably visible from 10 feet away.
- [ ] **Siri Remote & Apple tvOS Human Interface Guidelines (Strict Rejection Points!)**:
  - Pressing **Menu / Back** on `TvPlayerScreen` exits to `TvDetailScreen`; on `TvDetailScreen` returns to `TvBrowseScreen`; on root `TvBrowseScreen` exits cleanly to the tvOS Home Screen (Apple rejects apps that trap the Menu button on root!).
  - Zero touch/hover-only interactive elements; `TVFocusGuideView` prevents focus dead-ends when moving between `TvSidebar` and horizontal rails.
  - Hardware media keys (`playPause`, `select`, `left`, `right`, `fastForward`, `rewind`) work reliably on both clickpad and touch-surface Siri Remotes.
- [ ] **QR / 6-Digit PIN Onboarding & Assets**:
  - Verify zero on-screen keyboard typing required to sign in (`TvPairingScreen` + `QrPairScannerScreen` / `PairTvModal`).
  - Verify layered parallax tvOS app icon, Top Shelf preview image, and `PrivacyInfo.xcprivacy`.

---

## Track 5 — Android TV (Google Play TV Track) Compliance (`apps/tv`, `LFX-049`)

- [ ] **Leanback Manifest & Play TV Quality Guidelines**:
  - `android.software.leanback` declared (`required="true"` for TV track or dual-APK), `android.hardware.touchscreen` marked `required="false"`.
  - 320×180 xhdpi TV launcher banner displays crisply on Google TV / Android TV home screens.
  - 100% D-pad navigable (Up/Down/Left/Right/Center/Back) with deterministic rail focus memory (`focusNavigation.ts`) and no mouse/touch requirements.
  - Verify `ANDROID_TV` ExoPlayer Direct Play on 4K HDR `.mkv` + smooth resume handoff to/from `APPLE_TV`, `IOS`, `ANDROID`, and `WEB`.

---

## Deliverables
- **Store Readiness Sign-Off Matrix** (Pass/Fail per platform & store guideline) ready for `LFX-048` and `LFX-049` submission.
