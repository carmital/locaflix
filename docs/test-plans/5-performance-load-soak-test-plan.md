# Priority 5 — Performance, Load & 24/7 Endurance (Soak) Test Plan

**Priority**: `5 / 7`  
**Objective**: Establish measurable latency, throughput, concurrency, and long-running stability baselines for Locaflix Server (Java 25 Virtual Threads + SQLite WAL + FFmpeg) and Web/Client runtimes on realistic home-server hardware (mini-PC, NAS, Raspberry Pi, Docker).

> [!IMPORTANT]
> **Approval Gate**: This plan is ready for review. Benchmarks should run after Priorities 1–4 fixes land so baseline metrics remain accurate.

---

## Target SLAs & Acceptance Thresholds

| Metric | Target SLA | Failure Threshold |
| :--- | :--- | :--- |
| **Health Probe (`/api/v1/health`)** | `< 20ms` p95 (LAN) | `> 200ms` p95 |
| **Catalog Sections Load (`/library/sections`, 1,000 items)** | `< 150ms` p95 | `> 500ms` p95 |
| **Direct Play Time-to-First-Frame (TTFF)** | `< 500ms` (LAN) | `> 1,500ms` |
| **Direct Stream (fMP4 Remux) TTFF** | `< 2.0s` | `> 5.0s` |
| **HLS Transcode (1080p/4K→720p) TTFF & Seek Recovery** | `< 3.5s` | `> 8.0s` |
| **SQLite Write Errors (`SQLITE_BUSY`) Under Load** | `0` errors | Any `SQLITE_BUSY` |
| **Idle Server Memory Footprint (JVM RSS)** | `< 350 MB` | Unbounded growth over time |
| **Leaked FFmpeg Processes After Idle Timeout** | `0` processes | Any surviving orphan |

---

## Track 1 — Playback Latency & Seeking Benchmarks

- [ ] **TTFF Matrix**: Measure cold-start time-to-first-frame across:
  - 1080p H.264 MP4 (`DIRECT_PLAY` HTTP 206)
  - 4K HEVC MP4 (`DIRECT_PLAY` HTTP 206)
  - 4K HEVC MKV (`DIRECT_STREAM_REMUX` fMP4)
  - 4K HEVC MKV forced to `720p` / `480p` (`HLS_TRANSCODE`)
- [ ] **Rapid Scrubbing Latency**: Perform 10 sequential timeline seeks across a 2-hour movie (both Direct Play and HLS Transcode) — measure time to resume playback and confirm old FFmpeg processes terminate within `< 500ms` of seek restart.
- [ ] **Storyboard & Artwork Generation Speed**: Measure cold vs. cached `/artwork/poster`, `/storyboard.vtt`, and `/storyboard.jpg` response times on 4K high-bitrate files.

---

## Track 2 — Multi-Room Concurrent Streaming Load Test

Simulate a busy household streaming simultaneously across rooms on Java 25 Virtual Threads:
- [ ] **Mixed Household Profile (15-minute sustained run)**:
  - 4× concurrent **4K Direct Play** clients fetching 4 MB `HTTP 206` chunks continuously
  - 2× concurrent **HLS Transcode / Remux** clients (with periodic timeline seeks)
  - 10× clients sending **playback heartbeats** every 10 seconds
  - 5× clients browsing `/library/sections` and searching simultaneously
  - 1× background **incremental library scan** triggered mid-load
- [ ] **Assertions**:
  - Zero `SQLITE_BUSY`, zero `5xx`, zero dropped byte ranges, Virtual Threads remain unpinned (no carrier thread starvation via `-Djdk.tracePinnedThreads=short`).
  - Server CPU, JVM heap, open file descriptors, and disk I/O stay bounded and recover to idle baseline within 90s after load stops.

---

## Track 3 — Large Library Indexing & Query Scaling

- [ ] **1,000+ Media Item Benchmark**: Seed a temporary synthetic library of 1,000+ movies and TV episodes (with sidecar `.srt` and `.nfo` files).
  - Measure full initial scan time, incremental no-change rescan time, and `Stream.gather(Gatherers.windowFixed(50))` batch commit latency.
  - Measure `/api/v1/library/sections`, `?search=...`, `?genre=...`, and `ContentAccessPolicy` RBAC filtering response times (p50 / p95 / p99).
  - Verify zero N+1 Hibernate queries (`spring.jpa.open-in-view=false`, `JOIN FETCH` check).

---

## Track 4 — 24/7 Endurance (Soak) & Resource Exhaustion Testing

- [ ] **Server Soak Run (2–6 Hours Accelerated)**: Continuously cycle catalog loads, Direct Play reads, periodic HLS start/seek/reap cycles, and heartbeat writes.
  - Track JVM heap before/after GC (no monotonic memory leak).
  - Track SQLite `-wal` and `-shm` file sizes (verify WAL auto-checkpoint keeps `-wal` bounded).
  - Track open sockets / file handles (no leaked `FileSystemResource` or subprocess stdout/stderr pipes).
- [ ] **Browser Client Memory Soak (`apps/web`)**:
  - Play a long video via `Hls.js` and open/close `VideoPlayerModal` + hover-preview cards 50 times consecutively.
  - Capture Chrome DevTools Heap Snapshots before and after — verify detached `<video>` elements, `Hls` workers, `requestAnimationFrame` loops, and event listeners are 100% garbage-collected.
- [ ] **Scratch Disk Exhaustion Handling**:
  - Run transcodes against a size-constrained scratch volume (e.g., small loopback/tmpfs or quota) — verify FFmpeg failure surfaces cleanly (`503 Transcoding Unavailable`), cleans up partial files, and does not corrupt the SQLite DB.

---

## Deliverables
- **Performance & Soak Benchmark Report** (p50/p95/p99 latency tables, Virtual Thread pinning check, heap/WAL charts, and recommended minimum hardware specs for `README.md`).
