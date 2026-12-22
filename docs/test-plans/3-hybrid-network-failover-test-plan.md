# Priority 3 — Hybrid Network, Failover & Disaster Recovery Test Plan

**Priority**: `3 / 7`  
**Objective**: Challenge Locaflix's defining hybrid architecture—automatic local LAN mDNS discovery, 1.2-second LAN probe with seamless WAN HTTPS tunnel fallback, mid-stream network handoffs, crash recovery, and SQLite/Liquibase data safety.

> [!IMPORTANT]
> **Approval Gate**: This plan is ready for review. No chaos/disruption tests will run against your live environment until approved.

---

## Severity Rubric
- **P0 (Blocker)**: Unrecoverable app freeze on network loss, SQLite database corruption (`SQLITE_CORRUPT`), leaked zombie FFmpeg processes after crash, or watch-history loss on restart/migration.
- **P1 (Major)**: LAN probe hangs past 1.2s blocking WAN fallback, infinite 401 refresh loop on reconnect, or stale LAN IP permanently locking out a mobile client.
- **P2 (Polish)**: Delayed LAN/WAN badge update, noisy console retries while offline, or unclear reconnect banner wording.

---

## Track 1 — LAN Discovery (`mDNS`) & 1.2s Probe Failover (`connectionManager.ts`)

- [ ] **Happy-Path LAN Selection**: Start server on LAN + configure both LAN & WAN URLs — verify client probes LAN `/api/v1/health`, resolves in `< 200ms`, displays **"LAN Direct"**, and routes Direct Play streams over local LAN.
- [ ] **LAN Unreachable (Blackhole / Timeout > 1.2s)**: Point LAN URL to a non-routable IP (e.g., `http://192.0.2.1:8080` causing TCP hang) while WAN URL is healthy — verify `AbortController` aborts the LAN probe at `1200ms`, fails over cleanly to **"WAN Tunnel"**, and never freezes UI startup.
- [ ] **LAN Refused (Instant Connection Reset)**: Stop LAN port / bind wrong port while WAN is healthy — verify instant fallback (`< 300ms`) without waiting the full 1.2s timeout.
- [ ] **Both LAN & WAN Offline**: Bring both endpoints down — verify clear offline error message, preserved cached credentials (not forcibly logging user out on transient outage!), and one-click retry once server returns.
- [ ] **mDNS / Bonjour / NSD Edge Cases (`ZeroconfDiscoveryBridge`)**:
  - Blocked multicast / guest Wi-Fi (no `_locaflix._tcp.local.` announcements) → graceful fallback to saved LAN/WAN URLs.
  - Server DHCP IP changes from `192.168.1.50` to `192.168.1.88` → mDNS rediscovers new LAN address automatically.
  - Multiple Locaflix servers on the same LAN → deterministic selection without oscillation.

---

## Track 2 — Mid-Playback Network Handoff & Bandwidth Throttling

- [ ] **Wi-Fi (LAN) → Cellular / Remote (WAN) Mid-Movie**:
  - Start 4K Direct Play on LAN; switch client network to simulated WAN (or toggle endpoints in Settings).
  - Verify playback position is flushed, client switches to WAN adaptive HLS cleanly, and resumes from the exact second left off.
- [ ] **WAN → LAN Return Handoff**: Return to home Wi-Fi, re-probe connection, and verify **"LAN Direct"** restores Direct Play without re-login.
- [ ] **Bandwidth Throttling & Packet Loss (Chrome DevTools Network Emulation)**:
  - Simulate **Slow 4G / 3G** (`1.5 Mbps`, `150ms RTT`) and **5% packet loss** during HLS playback (`Hls.js`):
    - Verify ABR ladder steps down (`1080p` → `720p` → `480p`) smoothly without fatal playback failure.
    - Verify brief **Offline → Online (10s drop)** recovers playback and replays queued playback heartbeat once connectivity returns.
- [ ] **Cloudflare Tunnel & Caddy Reverse Proxy Streaming Verification**:
  - Verify `HTTP 206` byte-range headers (`Accept-Ranges`, `Content-Range`, `Content-Length`) pass through unbuffered (`flush_interval -1` in Caddy, long keep-alive in `cloudflared`).
  - Verify `?streamToken=` HLS segment fetches and WebVTT subtitles work behind HTTPS reverse proxies with zero mixed-content errors.

---

## Track 3 — Process Crash, Server Restart & Orphan Cleanup

- [ ] **Kill FFmpeg Mid-Transcode**: Manually terminate an active `ffmpeg` child process while a user is streaming HLS — verify server detects process exit cleanly, returns a clean RFC 9457 `503` (or restarts on next segment request), and cleans up partial scratch files.
- [ ] **Abrupt Server Restart Mid-Session**: Stop and restart the Spring Boot server while a Web/Mobile client is open:
  - Verify client detects recovery on next user action or health probe.
  - Verify any active transcode scratch directories from the prior run are cleaned up or safely ignored on reboot.
  - Verify `LibraryWatchService` resumes watching configured library folders automatically.
- [ ] **Client Abrupt Close / Tab Kill**: Close browser tab mid-video (simulating power loss or swipe-kill on mobile) — verify prior 10s heartbeat preserved recent watch progress and server's idle reaper terminates the abandoned FFmpeg process after `idleTimeoutSeconds` (`60s`).

---

## Track 4 — SQLite WAL Integrity, Backup/Restore & Schema Upgrades

- [ ] **Hot Backup Under Active Load**: Copy/snapshot SQLite DB (`sqlite3 .backup` or WAL checkpoint) while active heartbeats and scans are running — verify restored DB boots cleanly with zero `SQLITE_CORRUPT` errors and zero lost watch progress, users, invites, or admin config overrides.
- [ ] **Upgrading Older DB Schema**: Start latest server JAR against a SQLite DB created at Phase 1 / Phase 6 (`001` + `002` migrations only) — verify Liquibase `003-user-management-sso.yaml` and `004-signup-invites.yaml` apply cleanly in-place with zero broken foreign keys and all existing users/progress intact.
- [ ] **Read-Only Media Disk & Disconnected NAS Mount**: Simulate an unmounted/offline NAS media folder during startup and during a manual library scan — verify server stays `UP`, returns clean `404` on unavailable files instead of crashing, and does **not** wipe user watch history for temporarily offline drives.

---

## Deliverables
- **Hybrid Network & Recovery Scorecard** (LAN probe timing measurements, failover behavior, crash/orphan audit, and backup/restore verification log).
- Automated regression tests for any discovered failover or recovery edge cases.
