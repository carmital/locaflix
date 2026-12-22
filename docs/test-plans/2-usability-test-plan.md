# Priority 2 — Locaflix Usability & Adversarial Challenge Test Plan

**Priority**: `2 / 7`  

This plan outlines a structured, hands-on usability testing session designed to **actively challenge** Locaflix's real live Web + Spring Boot stack (`http://localhost:5173` + `http://localhost:8080`) using our actual multi-resolution demo library (360p/720p/1080p MP4, 1080p/4K HEVC MKV, `Severance` S01E01–E02, and multi-line `.en.srt` subtitles).

Rather than just checking "happy paths," every track intentionally pushes the UI and backend with **impatient user behaviors, mobile screen constraints, edge-case inputs, permission boundaries, and rapid state transitions** to uncover friction, visual glitches, or hidden bugs.

> [!IMPORTANT]
> **Approval Gate**: Nothing will be executed until you review this plan, adjust or add any scenarios you care about most, and approve proceeding.

---

## Testing Method & Live Environment

- **Live Stack**: Local Spring Boot 4.1 / Java 25 server (`:8080`, SQLite WAL `./data/demo.db`) + React 19 Vite Web App (`:5173`).
- **Execution Modes**:
  1. **Live Interactive Browser Testing** (Desktop `1440×900`, Laptop `1280×720`, Mobile Portrait `390×844` & Landscape `844×390`, Tablet `768×1024`) with visual screenshot inspection and console/network error monitoring.
  2. **Adversarial API & State Probing** (testing RBAC enforcement, rate limiting, and edge-case payloads alongside real UI flows).
- **Severity Rubric**:
  - **P0 (Blocker)**: Broken core flow, crash, security/RBAC leak, unplayable video, or data loss.
  - **P1 (Major UX Friction)**: Confusing feedback, clipped mobile controls, audio leak, broken focus/fullscreen, or inaccurate state.
  - **P2 (Polish / Ergonomics)**: Minor alignment, hover timing, wording clarity, or visual contrast tweak.
  - **P3 (Enhancement Idea)**: Optional UX upgrade for future iterations.

---

## Test Personas

| Persona | Role & Scopes | Goal / Mindset |
| :--- | :--- | :--- |
| **Admin (Tal)** | `ADMIN` (`MOVIES`, `TV_SHOWS`, `KIDS`) | Manages library, server settings, invites, and watches 4K HDR content on desktop & phone. |
| **Impatient Mobile Viewer** | `MEMBER` (`MOVIES` only) | Onboards via invite link on a phone, rapidly taps/scrubs, switches orientation, toggles fullscreen & CC. |
| **Kid Profile** | `KID` (`KIDS`, max `PG`) | Browses on tablet/desktop; should only see kid-safe content and never encounter dead ends or mature titles. |
| **Keyboard-Only / Power User** | `ADMIN` | Uses keyboard shortcuts (`Tab`, `Enter`, `Escape`, `Space`/`K`, `J`/`L`, `F`, `M`) exclusively. |

---

## 8 Adversarial Usability Challenge Tracks

### Track 1 — Onboarding, Authentication & Error Recovery
Challenge how forgiving and clear the entry experience is when things go wrong.
- [ ] **Wrong Credentials & Rate-Limit Feedback**: Enter empty fields, wrong password, and intentionally trigger repeated failed logins — verify error messages are human-friendly, don't leak stack traces, and recover cleanly.
- [ ] **Endpoint Misconfiguration Recovery**: Expand **Server Endpoints**, enter an unreachable LAN URL, submit login, inspect timeout/fallback messaging, and recover back to `http://localhost:8080`.
- [ ] **Broken & Reused Invite Links**: Visit `/?invite=invalid-token`, an expired/revoked link, and an already-consumed single-use invite link — verify the UI explains *why* it failed and provides a clean path back to Sign In.
- [ ] **Invite Signup Validation**: Try weak passwords (<8 chars), duplicate usernames, and whitespace-padded usernames on `InviteSignupView`.

### Track 2 — Catalog Browsing, Search & Hover Video Preview Stress
Challenge the Netflix/Plex browsing feel under rapid, messy mouse and touch movement.
- [ ] **Rapid Hover-Hopping Stress**: Sweep mouse rapidly across 5+ `MediaCard` thumbnails and up onto the `HeroBanner` within 3 seconds — verify **zero leaked audio**, zero multiple previews playing simultaneously, and clean poster restoration when hovering off.
- [ ] **Unmuted Preview Cleanup**: Hover `HeroBanner` (and a regular card), unmute the bottom-right sound toggle, then abruptly click a category tab, open a modal, or move cursor off — verify audio stops **instantly**.
- [ ] **Preview End-of-Clip Reset**: Let a hover preview play to its end — verify it smoothly returns to the poster image, and re-hovering replays it cleanly.
- [ ] **Search + Category Interaction**: Search for a term (`Nature`, `Severance`, `zzzz-no-match`), then switch between `Home`, `Movies`, `TV Shows`, `Kids`, and clear search via the `X` icon — check for stale results, awkward empty states, or unexpected scroll jumps.
- [ ] **Card Density & Poster Quality**: Inspect all cards for cropped/stretched thumbnails, overlapping resolution/Direct Play badges, and readable titles on long filenames.

### Track 3 — Cinema Player, Scrubber, Subtitles & Controls Ergonomics
Challenge the core viewing experience across both **Direct Play** (MP4) and **HLS Transcode/Remux** (4K HEVC MKV).
- [ ] **Direct Play vs. 4K HEVC MKV Startup**: Launch `Nature 4K Showcase` (MP4) and `Nature 4K HEVC` (MKV) — measure startup feel, autoplay reliability, engine badge accuracy, and buffering feedback.
- [ ] **Scrubber Precision & Storyboard Edges**: Drag and click rapidly along the progress bar (start `0%`, middle `50%`, near-end `98%`) — verify red fill and thumb stay pixel-locked, storyboard preview thumbnail doesn't clip off left/right screen edges, and seeking backward/forward during HLS transcode recovers smoothly.
- [ ] **Subtitle Elevation & Visibility**: Enable `EN (SRT)` on a 2-line subtitle video — verify the bottom line always stays clearly above the time bar when controls are visible, remains well-positioned after controls auto-hide at 5s, and never renders duplicate native + custom captions.
- [ ] **5-Second Auto-Hide & Wake**: Stay idle for 5s while playing — verify controls fade cleanly and cursor hides; move mouse (or tap on mobile) to confirm instant wake; verify controls do **not** vanish while a popover (CC or Quality menu) is open or while paused.
- [ ] **Mid-Playback Quality Switching & Start Over**: Switch `Original` → `720p` → `480p` mid-stream and click the compact **Start from Beginning** icon — verify playback resumes at the expected timestamp (or `0:00`) without getting stuck paused.
- [ ] **Keyboard Shortcut Conflicts**: Test `Space`/`K`, `J`/`L`, `ArrowLeft`/`ArrowRight`, `M`, `F`, `Escape` — check what happens when pressing `Escape` while the CC or Quality menu is open (should it close the popover or exit the whole player?) and verify shortcuts don't fire while typing in search/inputs.

### Track 4 — Mobile Chrome & Responsive Viewport Torture Test
Challenge every screen on real phone & tablet viewports (`390×844` portrait, `844×390` landscape, `768×1024` tablet).
- [ ] **Navbar & Header Overflow**: Inspect `Navbar` at `390px` width — check for cramped/wrapping buttons, search bar usability, LAN/WAN badge truncation, and tap target spacing (`>= 44×44px`).
- [ ] **HeroBanner & Carousels on Narrow Screens**: Check text overlap, button wrapping, and horizontal swipe ergonomics on portrait & landscape phones.
- [ ] **Player Controls & Popovers on Small Screens**: Open `VideoPlayerModal` at `390×844` and `844×390` — check if bottom controls wrap/collide, if CC/Quality popovers clip off-screen, if subtitle text overflows or collides with controls, and verify the new fullscreen fallback logic (`fullscreen.ts`) behaves cleanly.
- [ ] **Modals on Mobile**: Open `MediaDetailModal`, `PairTvModal`, `SettingsAndAboutModal`, and `AdminConfigPortal` on `390×844` — verify smooth internal scrolling, accessible Close buttons, and zero horizontal page overflow.

### Track 5 — Multi-User RBAC, Kids Safety & Admin Portal Edge Cases
Challenge the new Phase 9 user management & Phase 6 admin portal with tricky real-world admin & guest actions.
- [ ] **End-to-End Invite → Restricted Guest Journey**: As Admin, create a **Movies-only** invite and a **Kids-only (`KID`, `PG`)** invite; copy share links; open them in clean sessions; confirm `Navbar` dynamically hides unauthorized categories and catalog shows zero leaked items.
- [ ] **Direct URL / API Tampering**: While signed in as the Movies-only or Kids user, try directly calling restricted TV episode/mature movie endpoints and `/api/v1/admin/*` — verify clean `403 Forbidden` with RFC 9457 error handling and zero leaked titles or streams.
- [ ] **Admin Self-Lockout & Destructive Guardrails**: In **Users & Invite Links**, try demoting, suspending, or deleting the **last active Admin** — verify the UI displays a clear, understandable error alert rather than silently failing or locking the admin out.
- [ ] **Admin Server Config Validation**: Enter invalid paths (`../etc`), negative chunk/timeout numbers, or empty library paths in **Server Settings & Telemetry** — verify clear inline error feedback, and verify **Reset to Startup Defaults** restores everything cleanly.
- [ ] **About Page & Preferences Persistence**: Change default quality, auto-play, and preferred subtitle language in Settings, reload the page, and verify preferences persist; inspect **About** tab for live server version, Java 25 Virtual Threads badge, and **Tal Carmi** credit.

### Track 6 — Cross-Device Continuity & TV Pairing Ergonomics
Challenge resume accuracy, series progression, and TV activation UX.
- [ ] **Resume Thresholds (`<2%`, Mid-Movie, `>=92%`)**: Watch a video for 5s (<2%) vs 40% vs 95% — verify `Continue Watching` card appears only for mid-progress items, shows accurate resume timestamp, and disappears upon completion.
- [ ] **Series Next-Episode Promotion**: Open `Severance` in `MediaDetailModal`, switch seasons/episodes, finish S01E01 (`>=92%`), and verify S01E02 is promoted cleanly.
- [ ] **TV Pairing UX (`PairTvModal`)**: Test invalid PINs (`000-000`), lowercase/dashless formats (`842910` vs `842-910`), expired PINs, and approving a real live `/api/v1/auth/device-code` session.

### Track 7 — Accessibility (A11y) & Keyboard-Only Walkthrough
Challenge usability for keyboard-only and assistive-technology users.
- [ ] **Tab Order & Focus Visibility**: Tab through `LoginView`, `Navbar`, `HeroBanner`, `MediaCard`, and every modal — verify visible focus rings and zero invisible/trapped focus states.
- [ ] **Modal Focus & `Escape` Handling**: Verify all modals declare `role="dialog"` + `aria-modal="true"`, close cleanly on `Escape` and backdrop click, and have readable contrast (`WCAG AA`) on dark `#0a0a0f` surfaces.
- [ ] **Console & Network Cleanliness**: Assert **zero** uncaught React errors, console warnings, unhandled promise rejections, or unexpected `4xx`/`5xx` requests during normal journeys.

### Track 8 — Resilience, Rapid Churn & State Recovery
Challenge stability when users act unpredictably.
- [ ] **Rapid Player Open → Close → Reopen Churn**: Open a video, close it within 500ms, immediately open another 4K MKV, close it, reopen — check for leaked audio, orphaned Hls.js errors, or stale subtitle overlays from the previous video.
- [ ] **Browser Refresh Mid-Session**: Refresh on filtered category, mid-search, inside Settings, and during `InviteSignupView` — confirm graceful hydration without flash-of-login-screen bugs or lost sessions.
- [ ] **Zero-Test-Data Pollution Cleanup**: Ensure all temporary test users, invites, and config edits created during testing are cleaned up at the end so your local demo environment remains pristine.

---

## Deliverables After Testing

Once you approve this plan and I execute all 8 tracks, I will deliver:
1. **Usability & Exploratory Findings Report** (markdown artifact) with:
   - Pass/Fail scorecard across all 8 tracks
   - Evidence screenshots of any discovered issues (desktop & mobile viewports)
   - Prioritized **Issue Backlog (`P0`–`P3`)** with exact root causes and recommended fixes
2. **Option to Fix**: You can choose which findings (e.g., all `P0`/`P1` items or everything) you want me to fix right away with regression tests.

---

### Review Questions Before We Start
1. Are there any specific workflows or pain points (e.g. Mobile Chrome, 4K HEVC scrubbing, Kids mode, Admin Portal) you want me to test **extra heavily**?
2. After completing the usability audit, do you want me to **report all findings first for your review**, or **automatically fix any `P0`/`P1` bugs found** as part of the run?
