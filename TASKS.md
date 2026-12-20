# Locaflix — Implementation Task Backlog & Git Tracking

This document breaks down the **Locaflix** architecture ([ARCHITECTURE.md](./ARCHITECTURE.md), [HIGH_LEVEL_DESIGN.md](./HIGH_LEVEL_DESIGN.md), [DETAILED_DESIGN.md](./DETAILED_DESIGN.md)) into **52 atomic, commit-sized engineering tasks (`LFX-001` – `LFX-052`)**.

---

## Git Commit & Tracking Protocol

1. **One Task = One Atomic Commit**: Each `LFX-XXX` task is implemented, tested across its required testing tiers, marked `[x]` in this file, and committed individually so the GitHub commit history provides 1:1 traceability.
2. **Commit Message Format**:
   ```text
   [LFX-XXX] <type>(<scope>): <short imperative summary>
   ```
   - **Allowed `<type>`**: `chore`, `feat`, `fix`, `test`, `docs`, `ci`, `perf`
   - **Allowed `<scope>`**: `repo`, `infra`, `server`, `core-sdk`, `web`, `mobile`, `tv`, `e2e`
   - **Example**: `[LFX-008] feat(server): implement 3-tier StreamingDecisionService across 5 client platforms`
3. **Status Legend**:
   - `[ ]` **TODO** — Not started
   - `[~]` **IN PROGRESS** — Currently being implemented
   - `[x]` **DONE** — Implemented, tests passing, committed with `[LFX-XXX]`

---

## Phase Dependency Graph

```mermaid
flowchart LR
    P0["Phase 0: Foundation & CI\n(LFX-001 to LFX-003)"]
    P1["Phase 1: Server Core, SQLite WAL\n& Direct Play (LFX-004 to LFX-011)"]
    P2["Phase 2: JWT, Stream Tokens,\nTV Pairing & mDNS (LFX-012 to LFX-015)"]
    P3["Phase 3: FFmpeg Remux, GPU HLS,\nSubtitles & VTT (LFX-016 to LFX-019)"]
    P4["Phase 4: Shared TypeScript SDK\npackages/core-sdk (LFX-020 to LFX-023)"]
    P5["Phase 5: React 19 Web Client\n& Playwright E2E (LFX-024 to LFX-029)"]
    P6["Phase 6: Settings, About &\nAdmin Config Portal (LFX-030 to LFX-032)"]
    P7["Phase 7: iOS & Android Client\napps/mobile (LFX-033 to LFX-036)"]
    P8["Phase 8: Android TV & Apple TV\napps/tv (LFX-037 to LFX-040)"]
    P9["Phase 9: User Management, SSO,\nInvites & Content RBAC (LFX-041 to LFX-044)"]
    P10["Phase 10: Docker, Tunnels &\nRelease Hardening (LFX-045 to LFX-047)"]
    P11["Phase 11: Mobile & TV Store Releases\nPlay Store & App Store (LFX-048 to LFX-049)"]
    P12["Phase 12: Server CLI Distribution\nHomebrew, apt-get & wget (LFX-050 to LFX-052)"]

    P0 --> P1
    P1 --> P2
    P1 --> P3
    P2 --> P4
    P3 --> P4
    P4 --> P5
    P5 --> P6
    P4 --> P7
    P4 --> P8
    P6 --> P9
    P7 --> P9
    P8 --> P9
    P9 --> P10
    P10 --> P11
    P10 --> P12
```

---

## Master Task Index

| Task ID | Status | Phase | Scope | Summary |
| :--- | :---: | :--- | :--- | :--- |
| **LFX-001** | `[x]` | Phase 0 | `repo` | Initialize Git monorepo, root Node workspaces, `.gitignore`, and baseline docs |
| **LFX-002** | `[x]` | Phase 0 | `server` | Scaffold Spring Boot 4.1.x (Java 25 LTS) server, Virtual Threads & `/api/v1/health` |
| **LFX-003** | `[x]` | Phase 0 | `infra` | Configure GitHub Actions CI workflows for Server, SDK, Clients, and E2E |
| **LFX-004** | `[x]` | Phase 1 | `server` | Configure SQLite WAL mode, Liquibase migrations & implement core JPA domain entities |
| **LFX-005** | `[x]` | Phase 1 | `server` | Implement Spring Data JPA repositories & Virtual Thread WAL concurrency tests |
| **LFX-006** | `[x]` | Phase 1 | `server` | Build filename metadata parser, `FolderScannerService` & `LibraryWatchService` |
| **LFX-007** | `[x]` | Phase 1 | `server` | Implement `FFprobeService` using Java 25 Records & `StructuredTaskScope` |
| **LFX-008** | `[x]` | Phase 1 | `server` | Implement 3-tier `StreamingDecisionService` for Web, iOS, Android, Android TV & Apple TV |
| **LFX-009** | `[x]` | Phase 1 | `server` | Build `MediaStreamController` with 4 MB `ResourceRegion` HTTP 206 Direct Play |
| **LFX-010** | `[x]` | Phase 1 | `server` | Build `CatalogService` & `LibraryController` (`/sections`, `/scan`, `/media/{id}`) |
| **LFX-011** | `[x]` | Phase 1 | `server` | Build cross-device `PlaybackService` & `PlaybackController` (`/playback/progress`) |
| **LFX-012** | `[x]` | Phase 2 | `server` | Implement Spring Security 7.x stateless JWT authentication & login rate limiting |
| **LFX-013** | `[x]` | Phase 2 | `server` | Implement HMAC-signed `StreamTokenService` for native `<video>`, `AVPlayer` & `ExoPlayer` |
| **LFX-014** | `[x]` | Phase 2 | `server` | Implement dual-origin CORS, Private Network Access (`PNA`) filter & JmDNS broadcaster |
| **LFX-015** | `[x]` | Phase 2 | `server` | Implement TV 10-foot QR / 6-digit PIN `DevicePairingService` & endpoints |
| **LFX-016** | `[x]` | Phase 3 | `server` | Build `TranscodingService` supervisor (`-c:v copy` fMP4 Remux, GPU HLS & `-ss` seek) |
| **LFX-017** | `[x]` | Phase 3 | `server` | Build `HlsController` serving virtual VOD `.m3u8`, `init.mp4`, and `.ts`/`.m4s` segments |
| **LFX-018** | `[x]` | Phase 3 | `server` | Implement `SubtitleService` & `SubtitleController` (SRT & embedded MKV -> WebVTT) |
| **LFX-019** | `[x]` | Phase 3 | `server` | Implement `ArtworkService` & `StoryboardService` (posters, backdrops & VTT scrub sprites) |
| **LFX-020** | `[x]` | Phase 4 | `core-sdk` | Scaffold `packages/core-sdk` with TypeScript DTOs & 5-platform capability profiles |
| **LFX-021** | `[x]` | Phase 4 | `core-sdk` | Implement hybrid mDNS + HTTP probe `connectionManager.ts` & typed `LocaflixApiClient` |
| **LFX-022** | `[x]` | Phase 4 | `core-sdk` | Implement shared Zustand stores & TanStack Query hooks (Catalog, Heartbeat, TV Pairing) |
| **LFX-023** | `[x]` | Phase 4 | `core-sdk` | Implement WebVTT `#xywh` storyboard parser & timecode/badge formatters |
| **LFX-024** | `[x]` | Phase 5 | `web` | Scaffold `apps/web` (React 19, Vite, Tailwind dark theme), `LoginView` & `Navbar` |
| **LFX-025** | `[x]` | Phase 5 | `web` | Build `HeroBanner`, horizontal `MediaCarousel` rows & hover-zoom `MediaCard` |
| **LFX-026** | `[x]` | Phase 5 | `web` | Build `MediaDetailModal` (stream specs, episodes) & `PairTvModal` (6-digit TV approval) |
| **LFX-027** | `[x]` | Phase 5 | `web` | Build `VideoPlayerModal` (`<video>` Direct Play + `Hls.js`, keyboard shortcuts, quality) |
| **LFX-028** | `[x]` | Phase 5 | `web` | Build `StoryboardScrubber` hover preview thumbnails & dynamic WebVTT subtitle switcher |
| **LFX-029** | `[x]` | Phase 5 | `e2e` | Build Playwright full-stack E2E suite for Web + Server (`e2e/web`) |
| **LFX-030** | `[x]` | Phase 6 | `web`, `core-sdk` | Build Client Settings Center (endpoints, quality, subtitles) & About Page (versions, credits, copyright) |
| **LFX-031** | `[x]` | Phase 6 | `server` | Implement Admin-only (`ROLE_ADMIN`) Server Configuration API, persisted settings & system telemetry |
| **LFX-032** | `[x]` | Phase 6 | `web`, `e2e` | Build Admin-only Server Configuration Portal UI & RBAC Playwright E2E suite |
| **LFX-033** | `[x]` | Phase 7 | `mobile` | Scaffold `apps/mobile` (React Native iOS & Android), Bonjour/NSD mDNS bridge & Login |
| **LFX-034** | `[x]` | Phase 7 | `mobile` | Build touch-optimized `MobileHomeScreen` & `MobileDetailScreen` |
| **LFX-035** | `[x]` | Phase 7 | `mobile` | Build `MobilePlayerScreen` (`AVPlayer`/`ExoPlayer`, gestures, PiP, AirPlay & heartbeats) |
| **LFX-036** | `[x]` | Phase 7 | `mobile` | Build `QrPairScannerScreen` for instant TV login & Mobile Maestro E2E flows |
| **LFX-037** | `[ ]` | Phase 8 | `tv` | Scaffold `apps/tv` (`react-native-tvos` Android TV & Apple TV) & `TvPairingScreen` |
| **LFX-038** | `[ ]` | Phase 8 | `tv` | Build 10-foot spatial focus navigation (`TvSidebar`, `TvFocusRail`, `TvFocusableCard`) |
| **LFX-039** | `[ ]` | Phase 8 | `tv` | Build `TvDetailScreen` & `TvPlayerScreen` (Siri/D-pad remote keys, 4K HDR Direct Play/Remux) |
| **LFX-040** | `[ ]` | Phase 8 | `e2e` | Implement cross-platform continuity integration & TV Maestro E2E verification |
| **LFX-041** | `[ ]` | Phase 9 | `server`, `web` | Implement OAuth2/OIDC SSO sign-in (Google, Microsoft & Apple accounts) & identity linking |
| **LFX-042** | `[ ]` | Phase 9 | `server`, `web` | Implement shareable signup invite links with pre-assigned role/content scopes & onboarding flow |
| **LFX-043** | `[ ]` | Phase 9 | `server` | Implement user role & content-access RBAC (`ADMIN`/`MEMBER`/`KID`, Movies/TV Shows/Kids enforcement) |
| **LFX-044** | `[ ]` | Phase 9 | `web`, `e2e` | Build Admin User Management & Invite Portal UI, scoped client nav & Playwright RBAC E2E suite |
| **LFX-045** | `[ ]` | Phase 10 | `infra` | Create Docker, Cloudflare Tunnel (`cloudflared`) & Caddy HTTPS deployment configs |
| **LFX-046** | `[ ]` | Phase 10 | `server` | Build Virtual Thread load benchmark & idle transcode session leak/reaper tests |
| **LFX-047** | `[ ]` | Phase 10 | `repo` | Export OpenAPI 3.1 contract, write comprehensive `README.md` & run final 4-tier audit |
| **LFX-048** | `[ ]` | Phase 11 | `mobile`, `infra` | Configure signing, store metadata & CI/CD release of Android & iOS mobile apps to Google Play & Apple App Store |
| **LFX-049** | `[ ]` | Phase 11 | `tv`, `infra` | Configure TV assets, Leanback/tvOS compliance & CI/CD release of Android TV & Apple TV apps to official stores |
| **LFX-050** | `[ ]` | Phase 12 | `infra`, `server` | Package & publish `locaflix-server` to a Homebrew Tap (`brew install` & `brew services` daemon) |
| **LFX-051** | `[ ]` | Phase 12 | `infra`, `server` | Build signed Debian/Ubuntu `.deb` package, `systemd` service & APT repository (`apt-get install locaflix-server`) |
| **LFX-052** | `[ ]` | Phase 12 | `infra`, `server` | Publish standalone `wget` release bundles, SHA-256 checksums & verified one-line shell installer script |

---

## Detailed Task Specifications

### Phase 0: Repository, Monorepo Tooling & CI Foundation

#### `LFX-001` — Initialize Git Monorepo, Root Node Workspaces & Baseline Documentation
- **Status**: `[x]`
- **Scope**: `repo` | **Depends On**: None
- **Deliverables**:
  - Initialize Git repository (`git init -b master`), configure `.gitignore` (Java/Maven `target/`, SQLite `.db`/`-wal`/`-shm`, Scratch transcode output, Node `node_modules/`, Vite `dist/`, React Native/Expo, Playwright artifacts) and `.editorconfig`.
  - Create root `package.json` configuring workspaces (`packages/*`, `apps/*`, `e2e`) and shared TypeScript base config (`tsconfig.base.json`).
  - Commit foundational architecture and governance docs (`AGENTS.md`, `ARCHITECTURE.md`, `HIGH_LEVEL_DESIGN.md`, `DETAILED_DESIGN.md`, `TASKS.md`).
- **Verification**: Workspace package resolution check & clean `git status`.
- **Commit**: `[LFX-001] chore(repo): initialize git monorepo, workspaces, and design specifications`

#### `LFX-002` — Scaffold Spring Boot 4.1.x (Java 25 LTS) Server & Health Probe Endpoint
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-001`
- **Deliverables**:
  - Create `server/pom.xml` targeting Java 25 LTS and Spring Boot 4.1.x (`spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `sqlite-jdbc`, `hibernate-community-dialects`, `jjwt`, `jmdns`).
  - Enable Virtual Threads (`spring.threads.virtual.enabled=true`) in `application.yml` and configure `application-test.yml`.
  - Implement `LocaflixApplication.java`, RFC 9457 `GlobalExceptionHandler.java`, and sub-millisecond `HealthController` (`GET /api/v1/health`).
- **Required Tests**:
  - **Unit**: `HealthControllerUnitTest`
  - **Component**: `HealthControllerSliceTest` (`@WebMvcTest`)
  - **Integration**: `LocaflixApplicationTests` (`@SpringBootTest` verifying Virtual Thread executor active)
- **Commit**: `[LFX-002] feat(server): scaffold Spring Boot 4.1.x Java 25 server and health endpoint`

#### `LFX-003` — Configure GitHub Actions CI Pipeline for Monorepo Verification
- **Status**: `[x]`
- **Scope**: `infra` | **Depends On**: `LFX-002`
- **Deliverables**:
  - Create `.github/workflows/ci.yml` with path-aware jobs for `server` (Temurin JDK 25 + FFmpeg + `mvn verify`), `clients` (Node 22 + typecheck + Vitest across `packages/core-sdk`, `apps/web`, `apps/mobile`, `apps/tv`), and `e2e` (Playwright full-stack test job).
  - Add commit message lint step verifying `[LFX-XXX]` prefix on PR commits.
- **Verification**: Validate workflow YAML syntax and run local Maven build check.
- **Commit**: `[LFX-003] ci(infra): configure GitHub Actions monorepo pipeline and task ID lint`

---

### Phase 1: Server Persistence, Ingestion & Direct Play Engine

#### `LFX-004` — Configure SQLite WAL Mode, Liquibase & Core JPA Domain Entities
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-002`
- **Deliverables**:
  - Implement `SqliteWalConfig` initializing `PRAGMA journal_mode=WAL; PRAGMA synchronous=NORMAL; PRAGMA busy_timeout=5000; PRAGMA foreign_keys=ON;` and auto-creating parent DB directories.
  - Configure Liquibase (`db/changelog/db.changelog-master.yaml`, `001-initial-schema.yaml`) with Hibernate `ddl-auto: validate` for PostgreSQL-portable versioned schema migrations.
  - Implement `ClientPlatform` enum (`WEB`, `IOS`, `ANDROID`, `ANDROID_TV`, `APPLE_TV`), `MediaType` (`MOVIE`, `EPISODE`), `HdrFormat` (`SDR`, `HDR10`, `DOLBY_VISION`), `PairingStatus`.
  - Create JPA entities: `User`, `Series`, `Season`, `MediaItem`, `SubtitleTrack`, `PlaybackProgress`, `DevicePairingCode`.
- **Required Tests**:
  - **Unit**: `ClientPlatformTest` & domain entity invariant tests
  - **Integration**: `SqliteWalConfigIntegrationTest` asserting `journal_mode` returns `wal`
- **Commit**: `[LFX-004] feat(server): configure SQLite WAL mode and implement core JPA entities`

#### `LFX-005` — Implement Spring Data JPA Repositories & Virtual Thread WAL Concurrency Tests
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-004`
- **Deliverables**:
  - Implement `UserRepository`, `SeriesRepository`, `SeasonRepository`, `MediaItemRepository`, `SubtitleTrackRepository`, `PlaybackProgressRepository`, `DevicePairingCodeRepository`.
  - Add custom JPQL queries for featured hero lookup, genre/title filtering, episode ordering, and per-user "Continue Watching" (`completed = false` ordered by `updatedAt DESC`).
- **Required Tests**:
  - **Component**: `MediaRepositoryTest` & `PlaybackProgressRepositoryTest` (`@DataJpaTest`)
  - **Integration**: `SqliteWalConcurrencyIntegrationTest` dispatching 50 concurrent Virtual Thread read/write tasks without `SQLITE_BUSY`
- **Commit**: `[LFX-005] feat(server): add JPA repositories and SQLite WAL virtual-thread concurrency tests`

#### `LFX-006` — Build Filename Metadata Parser, `FolderScannerService` & `LibraryWatchService`
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-005`
- **Deliverables**:
  - Implement `MediaFilenameParser` returning Java 25 `ParsedMediaFilename` records (distinguishing standalone movies `Title (2024)` from episodic TV `Show.Name.S01E02`), Plex/Kodi `NfoMetadataParser`, and clean `MetadataEnricher` / optional TMDB enrichment hook (activated when `TMDB_API_KEY` is configured).
  - Implement `FolderScannerService` using Java NIO `Files.walk` / `DirectoryStream` to index `.mp4`, `.mkv`, `.webm`, `.mov` files and match sidecar `.srt`/`.vtt` subtitles and `poster.jpg`/`backdrop.jpg`.
  - Implement `LibraryWatchService` monitoring media folders on a background Virtual Thread via `WatchService`.
- **Required Tests**:
  - **Unit**: `MediaFilenameParserTest` (movies, multi-episode patterns, 4K/1080p tags, edge cases)
  - **Integration**: `FolderScannerIntegrationTest` using JUnit `@TempDir` verifying automatic Movie & Series/Season/Episode hierarchy creation
- **Commit**: `[LFX-006] feat(server): implement filename parser, NIO folder scanner, and live WatchService`

#### `LFX-007` — Implement `FFprobeService` Using Java 25 Records & `StructuredTaskScope`
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-006`
- **Deliverables**:
  - Define immutable Jackson-mapped Java 25 records (`FFprobeOutput`, `FFprobeStream`, `FFprobeFormat`).
  - Implement `FFprobeService` running `ffprobe` via `ProcessBuilder` inside `StructuredTaskScope` with non-blocking virtual-thread `stdout`/`stderr` readers, 15s timeout protection, HDR10/Dolby Vision detection, resolution badge computation, and graceful fallback when `ffprobe` is absent in unit environments.
- **Required Tests**:
  - **Unit**: `FFprobeParserTest` (4K HEVC HDR10 TrueHD MKV, 1080p H.264 AAC MP4, embedded subtitles)
  - **Integration**: `FFprobeSubprocessIntegrationTest` testing process execution, non-blocking stream draining, and timeout cancellation
- **Commit**: `[LFX-007] feat(server): implement FFprobeService with Java 25 records and StructuredTaskScope`

#### `LFX-008` — Implement 3-Tier `StreamingDecisionService` Across All 5 Client Platforms
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-004`
- **Deliverables**:
  - Create `sealed interface StreamingDecision` (`DirectPlay`, `DirectStreamRemux`, `HlsTranscode`).
  - Implement `StreamingDecisionService` using Java 25 `switch` pattern matching over `ClientPlatform` (`WEB`, `IOS`, `ANDROID`, `ANDROID_TV`, `APPLE_TV`), container, video codec, audio codec, and LAN vs. WAN mode.
  - Implement `HardwareEncoderDetector` probing available FFmpeg encoders (`h264_nvenc`, `h264_qsv`, `h264_amf`, `h264_videotoolbox`, `h264_vaapi`, fallback `libx264`).
- **Required Tests**:
  - **Unit**: Exhaustive `@ParameterizedTest` `StreamingDecisionServiceTest` verifying Android TV Direct Plays MKV/HEVC, Apple TV/iOS selects `DirectStreamRemux` (`-c:v copy` fMP4) for MKV/HEVC and `DirectPlay` for MP4/HEVC, Web Direct Plays MP4/H.264, and WAN selects `HlsTranscode`.
- **Commit**: `[LFX-008] feat(server): implement 3-tier StreamingDecisionService across 5 client platforms`

#### `LFX-009` — Build `MediaStreamController` (`ResourceRegion` HTTP 206 Byte-Range Direct Play)
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-008`
- **Deliverables**:
  - Implement `ByteRangeService` & `MediaStreamController` (`GET /api/v1/media/{id}/stream`) returning `ResponseEntity<ResourceRegion>` with `206 Partial Content`, `Accept-Ranges: bytes`, accurate MIME detection (`video/mp4`, `video/x-matroska`, `video/webm`), and a configurable 4 MB (`4,194,304` bytes) chunk window.
- **Required Tests**:
  - **Unit**: `RangeCalculationTest` (missing `Range` header, `bytes=0-`, mid-file range, EOF tail range, invalid range `416 Requested Range Not Satisfiable`)
  - **Component**: `MediaStreamControllerSliceTest` (`@WebMvcTest`)
  - **Integration**: `DirectPlayStreamingIntegrationTest` streaming multi-megabyte test binary across sequential `Range` requests and verifying SHA-256 integrity
- **Commit**: `[LFX-009] feat(server): implement ResourceRegion HTTP 206 Direct Play streaming controller`

#### `LFX-010` — Build `CatalogService` & `LibraryController` (`/sections`, `/scan`, `/media/{id}`)
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-007`, `LFX-008`
- **Deliverables**:
  - Create Java 25 response records (`MediaItemDto`, `SubtitleTrackDto`, `CatalogRowDto`, `CatalogSectionsResponse`, `SeriesDetailDto`).
  - Implement `CatalogService` & `LibraryController` (`GET /api/v1/library/sections`, `POST /api/v1/library/scan`, `GET /api/v1/media/{id}`, `GET /api/v1/series/{id}`) dynamically computing `streamingMode` and `streamUrl` from request headers (`X-Locaflix-Client-Platform`, `X-Locaflix-Network-Mode`).
- **Required Tests**:
  - **Unit**: `CatalogServiceTest`
  - **Component**: `LibraryControllerSliceTest` (`@WebMvcTest`)
  - **Integration**: `CatalogIntegrationTest`
- **Commit**: `[LFX-010] feat(server): implement CatalogService and LibraryController REST endpoints`

#### `LFX-011` — Build Cross-Device `PlaybackService` & `PlaybackController`
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-010`
- **Deliverables**:
  - Implement `PlaybackService` & `PlaybackController` (`POST /api/v1/playback/progress`, `GET /api/v1/playback/continue-watching`).
  - Automatically mark items `completed = true` at $\ge 92\%$ progress, reset progress if restarted from $< 2\%$, record `lastClientPlatform`, and surface the next unwatched episode in "Continue Watching" when a TV episode finishes.
- **Required Tests**:
  - **Unit**: `PlaybackServiceTest` (92% completion threshold, next-episode promotion)
  - **Component**: `PlaybackControllerSliceTest` (`@WebMvcTest`)
  - **Integration**: `CrossDevicePlaybackIntegrationTest`
- **Commit**: `[LFX-011] feat(server): implement cross-device PlaybackService and progress heartbeat API`

---

### Phase 2: Security, Stream Tokens, TV Pairing & Local Discovery

#### `LFX-012` — Implement Spring Security 7.x Stateless JWT Auth & Rate Limiting
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-005`
- **Deliverables**:
  - Implement `JwtTokenProvider`, `JwtAuthenticationFilter`, `LoginRateLimitFilter` (sliding window per IP), `AuthService`, and `AuthController` (`POST /api/v1/auth/login`, `POST /api/v1/auth/refresh`, `GET /api/v1/auth/me`).
  - Configure `SecurityConfig` (stateless sessions, BCrypt password encoder, initial admin user seeder configurable via env vars).
- **Required Tests**:
  - **Unit**: `JwtTokenProviderTest`, `LoginRateLimitFilterTest`
  - **Component**: `AuthControllerSliceTest` (`@WebMvcTest`)
  - **Integration**: `AuthenticationIntegrationTest` (valid login, invalid credentials `401`, rate limit `429`, protected endpoint enforcement)
- **Commit**: `[LFX-012] feat(server): implement Spring Security 7.x JWT authentication and rate limiting`

#### `LFX-013` — Implement Short-Lived Signed `StreamTokenService` for Native Video Players
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-012`, `LFX-009`
- **Deliverables**:
  - Implement `StreamTokenService` issuing HMAC-SHA256 tokens bound to `(userId, mediaId, expiresAt)` via `POST /api/v1/auth/stream-token`.
  - Update security filter chain so `/stream`, `/hls/**`, `/subtitles/**`, `/artwork/**`, and `/storyboard.vtt` accept either `Authorization: Bearer <jwt>` or `?streamToken=<token>`.
- **Required Tests**:
  - **Unit**: `StreamTokenServiceTest` (valid signature, expired token, cross-mediaId replay rejection, tampered payload)
  - **Integration**: `StreamTokenAuthIntegrationTest` verifying HTTP 206 streaming with `?streamToken=` and `401` without credentials
- **Commit**: `[LFX-013] feat(server): add HMAC-signed stream tokens for native video and track elements`

#### `LFX-014` — Implement Dual-Origin CORS, Private Network Access (`PNA`) & JmDNS Broadcaster
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-012`
- **Deliverables**:
  - Implement `CorsPnaFilter` permitting configured localhost, RFC1918 LAN subnets (`192.168.*.*`, `10.*.*.*`, `172.16-31.*.*`), and remote WAN HTTPS origins, and injecting `Access-Control-Allow-Private-Network: true` on preflight `OPTIONS` requests.
  - Implement `MdnsService` using JmDNS to register `_locaflix._tcp.local.` on active LAN interfaces with clean startup/shutdown lifecycle hooks.
- **Required Tests**:
  - **Unit**: `MdnsServiceTest` (mocked JmDNS registration & graceful close)
  - **Integration**: `SecurityCorsPnaIntegrationTest` verifying CORS `Range` / `Content-Range` exposure and PNA preflight headers
- **Commit**: `[LFX-014] feat(server): add dual-origin CORS, Private Network Access filter, and JmDNS announcer`

#### `LFX-015` — Implement TV 10-Foot QR / 6-Digit PIN Device Pairing Flow
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-012`
- **Deliverables**:
  - Implement `DevicePairingService` & `DevicePairingController`:
    - `POST /api/v1/auth/device-code` (public, rate-limited; generates `deviceCode`, `XXX-XXX` `userCode`, and `locaflix://pair?code=...` `qrPayload`)
    - `POST /api/v1/auth/device-activate` (authenticated Web/Mobile user approves `userCode`)
    - `POST /api/v1/auth/device-poll` (TV polls with `deviceCode`; returns `202 PENDING` or `200 APPROVED` with JWT + LAN/WAN server URLs)
- **Required Tests**:
  - **Unit**: `DevicePairingServiceTest` (code format, 5-min expiry, single-use consumption)
  - **Component**: `DevicePairingControllerSliceTest` (`@WebMvcTest`)
  - **Integration**: `TvDevicePairingIntegrationTest` testing full TV -> Mobile approval -> TV JWT issuance lifecycle
- **Commit**: `[LFX-015] feat(server): implement TV 10-foot QR and 6-digit PIN device pairing endpoints`

---

### Phase 3: FFmpeg Direct Stream Remux, GPU HLS Transcoding, Subtitles & Storyboards

#### `LFX-016` — Build `TranscodingService` Supervisor (fMP4 Remux, GPU HLS & `-ss` Keyframe Seek)
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-008`
- **Deliverables**:
  - Implement virtual VOD playlist generator calculating exact 3-second segment entries from `durationSeconds`.
  - Implement `TranscodingService` managing active `TranscodeSession`s via Java 25 `StructuredTaskScope` + `ProcessBuilder`:
    - **Tier 2 (`mode=remux`)**: `-c:v copy -c:a aac -hls_segment_type fmp4` (`init.mp4` + `segment_%05d.m4s`)
    - **Tier 3 (`mode=transcode`)**: GPU/CPU H.264 + AAC (`segment_%05d.ts`) across quality profiles (`1080p`, `720p`, `480p`)
    - **Keyframe Seeking**: Cancels current scope and restarts FFmpeg with `-ss <segmentIndex * 3.0> -copyts -start_at_zero -start_number <segmentIndex>` when client jumps ahead/back.
    - **Idle Reaper**: Scheduled Virtual Thread terminating sessions idle $> 60\text{ s}$ and cleaning scratch files.
- **Required Tests**:
  - **Unit**: `VodPlaylistGeneratorTest`, `FFmpegCommandBuilderTest` (remux vs. NVENC/QSV/libx264 flags), `TranscodeSeekAndReaperTest`
  - **Integration**: `TranscodingSupervisorIntegrationTest` verifying subprocess lifecycle, seek restart, and scratch cleanup
- **Commit**: `[LFX-016] feat(server): implement StructuredTaskScope TranscodingService for fMP4 remux and HLS`

#### `LFX-017` — Build `HlsController` for Master Playlists, Init Fragments & Media Segments
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-016`, `LFX-013`
- **Deliverables**:
  - Implement `HlsController` (`GET /api/v1/media/{id}/hls/master.m3u8`, `GET /api/v1/media/{id}/hls/{quality}/index.m3u8`, `GET /api/v1/media/{id}/hls/{quality}/init.mp4`, `GET /api/v1/media/{id}/hls/{quality}/{segment}`) appending `streamToken` to playlist URIs so native Apple `AVPlayer` and `Hls.js` fetch segments seamlessly.
- **Required Tests**:
  - **Component**: `HlsControllerSliceTest` (`@WebMvcTest`)
  - **Integration**: `HlsStreamingIntegrationTest` verifying playlist generation, segment awaiting, and MIME types
- **Commit**: `[LFX-017] feat(server): implement HlsController for adaptive playlists and fMP4/TS segments`

#### `LFX-018` — Implement WebVTT Subtitle Extraction & Conversion Pipeline
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-007`, `LFX-013`
- **Deliverables**:
  - Implement pure-Java `.srt` -> `.vtt` converter (`SrtToWebVttConverter`) for external subtitle files and `StructuredTaskScope` `ffmpeg` extractor for embedded MKV/MP4 subtitle streams, cached on disk.
  - Implement `SubtitleController` (`GET /api/v1/media/{id}/subtitles/{trackIndex}`) returning `text/vtt; charset=UTF-8`.
- **Required Tests**:
  - **Unit**: `SrtToWebVttConverterTest` (timestamps `,` -> `.`, multi-line cues, UTF-8 BOM handling)
  - **Component**: `SubtitleControllerSliceTest` (`@WebMvcTest`)
  - **Integration**: `SubtitlePipelineIntegrationTest`
- **Commit**: `[LFX-018] feat(server): implement SRT and embedded subtitle extraction to WebVTT`

#### `LFX-019` — Implement Poster Artwork Extraction & Timeline Storyboard Sprite Generator
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-007`, `LFX-013`
- **Deliverables**:
  - Implement `ArtworkService` serving local sidecar posters/backdrops or extracting a representative video frame via `ffmpeg`, plus SVG fallback poster generation.
  - Implement `StoryboardService` generating sprite sheets (`storyboard.jpg`) and `storyboard.vtt` (`#xywh=x,y,w,h` cues every 10 seconds), exposed via `GET /api/v1/media/{id}/artwork/{type}`, `GET /api/v1/media/{id}/storyboard.vtt`, and `GET /api/v1/media/{id}/storyboard.jpg`.
- **Required Tests**:
  - **Unit**: `StoryboardVttGeneratorTest` (grid math & timestamp formatting)
  - **Component**: `ArtworkAndStoryboardControllerSliceTest` (`@WebMvcTest`)
  - **Integration**: `StoryboardIntegrationTest`
- **Commit**: `[LFX-019] feat(server): implement artwork frame extraction and WebVTT storyboard sprites`

---

### Phase 4: Shared TypeScript Core SDK (`packages/core-sdk`)

#### `LFX-020` — Scaffold `packages/core-sdk` with TypeScript DTOs & Client Capability Profiles
- **Status**: `[x]`
- **Scope**: `core-sdk` | **Depends On**: `LFX-001`
- **Deliverables**:
  - Initialize `packages/core-sdk` (`@locaflix/core-sdk`) with TypeScript strict mode and Vitest.
  - Create explicit TypeScript interfaces matching all server Java 25 DTOs (`MediaItem`, `CatalogSectionsResponse`, `SubtitleTrack`, `PlaybackHeartbeatRequest`, `DeviceCodeResponse`, `StreamTokenResponse`, `PlayerState`).
  - Implement `clientProfiles.ts` describing codec/container capabilities and headers for `WEB`, `IOS`, `ANDROID`, `ANDROID_TV`, and `APPLE_TV`.
- **Required Tests**:
  - **Unit**: `clientProfiles.test.ts` verifying headers and Direct Play capability helpers per platform
- **Commit**: `[LFX-020] feat(core-sdk): scaffold shared TypeScript SDK, DTOs, and client capability profiles`

#### `LFX-021` — Implement Hybrid mDNS + HTTP Probe `connectionManager.ts` & Typed `LocaflixApiClient`
- **Status**: `[x]`
- **Scope**: `core-sdk` | **Depends On**: `LFX-020`
- **Deliverables**:
  - Implement `resolveOptimalConnection` supporting optional `MdnsDiscoveryAdapter` (for iOS/Android/TV), 1200ms `AbortController` LAN `/api/v1/health` probe, automatic WAN HTTPS fallback, and background connectivity listener hooks.
  - Implement `LocaflixApiClient` wrapping `fetch` with automatic `Authorization: Bearer`, `X-Locaflix-Client-Platform`, `X-Locaflix-Network-Mode` headers, token refresh retry, and typed RFC 9457 `LocaflixApiError`.
- **Required Tests**:
  - **Unit**: `connectionManager.test.ts` (LAN success, 1.2s timeout abort -> WAN fallback, mDNS discovery -> LAN probe)
  - **Integration**: `apiClient.integration.test.ts` (Vitest + MSW testing auth headers, 401 refresh retry, and error handling)
- **Commit**: `[LFX-021] feat(core-sdk): implement LAN/WAN mDNS connection manager and typed API client`

#### `LFX-022` — Implement Shared Zustand Stores & TanStack Query Hooks in `core-sdk`
- **Status**: `[x]`
- **Scope**: `core-sdk` | **Depends On**: `LFX-021`
- **Deliverables**:
  - Create platform-agnostic `StorageAdapter` + Zustand stores: `useAuthStore`, `useConnectionStore`, `usePlayerStore`.
  - Implement TanStack Query hooks: `useCatalogSections`, `useMediaDetail`, `useSeriesDetail`, `useStreamSession`, `usePlaybackHeartbeat` (10s periodic sync + immediate pause/close flush + catalog cache invalidation), and `useDevicePairing` (both TV polling hook and Mobile/Web activation mutation).
- **Required Tests**:
  - **Unit**: `stores.test.ts`
  - **Integration**: `sdkCrossDeviceSync.integration.test.ts` (MSW verifying heartbeat sync, Continue Watching invalidation, and TV pairing flow)
- **Commit**: `[LFX-022] feat(core-sdk): add Zustand stores and TanStack Query hooks for catalog, playback, and pairing`

#### `LFX-023` — Implement WebVTT Storyboard Parser & Shared Formatting Utilities
- **Status**: `[x]`
- **Scope**: `core-sdk` | **Depends On**: `LFX-020`
- **Deliverables**:
  - Implement `vttParser.ts` parsing `storyboard.vtt` `#xywh=x,y,w,h` cues and binary-searching hover timestamps in $O(\log n)$.
  - Implement `formatters.ts` (duration `2h 14m`, scrub timecode `01:12:09`, progress percentage clamping, audio channel labels `5.1 Surround` / `7.1 Atmos` / `Stereo`).
- **Required Tests**:
  - **Unit**: `vttParser.test.ts`, `formatters.test.ts`
- **Commit**: `[LFX-023] feat(core-sdk): implement WebVTT storyboard parser and media display formatters`

---

### Phase 5: React 19 Web Client (`apps/web`) & Full-Stack Playwright E2E

#### `LFX-024` — Scaffold `apps/web` (React 19, Vite, Tailwind Dark Theme), `LoginView` & `Navbar`
- **Status**: `[x]`
- **Scope**: `web` | **Depends On**: `LFX-022`
- **Deliverables**:
  - Scaffold `apps/web` with React 19, Vite, Tailwind CSS dark cinema palette (`#0a0a0f` obsidian surfaces, crimson/amber accents), Lucide icons, and `@locaflix/core-sdk`.
  - Build `LoginView.tsx` (credentials + collapsible LAN/WAN server endpoint configuration) and `Navbar.tsx` (debounced search bar, category tabs, live **"⚡ LAN Direct" / "🌐 WAN Tunnel"** status badge, "Pair TV" button, and user profile menu).
- **Required Tests**:
  - **Component**: `LoginView.test.tsx`, `Navbar.test.tsx` (Vitest + React Testing Library)
- **Commit**: `[LFX-024] feat(web): scaffold React 19 web client, dark theme, LoginView, and Navbar`

#### `LFX-025` — Build `HeroBanner`, Horizontal `MediaCarousel` Rows & Hover-Zoom `MediaCard`
- **Status**: `[x]`
- **Scope**: `web` | **Depends On**: `LFX-024`, `LFX-023`
- **Deliverables**:
  - Build `HeroBanner.tsx` (cinematic backdrop vignette, resolution/HDR/audio badges, overview, Play/Resume from `XX:XX`, and More Info button).
  - Build `MediaCarousel.tsx` & `MediaCard.tsx` (smooth horizontal scroll rails, hover scale preview, Direct Play/HLS badge, and red/amber progress bar on "Continue Watching" cards).
- **Required Tests**:
  - **Component**: `CatalogComponents.test.tsx` (Vitest + RTL verifying badges, progress bars, and action callbacks)
- **Commit**: `[LFX-025] feat(web): build HeroBanner, MediaCarousel, and MediaCard catalog components`

#### `LFX-026` — Build `MediaDetailModal` & `PairTvModal` (6-Digit TV Activation UI)
- **Status**: `[x]`
- **Scope**: `web` | **Depends On**: `LFX-025`
- **Deliverables**:
  - Build `MediaDetailModal.tsx` showing full codec/bitrate/HDR stream diagnostics, why `DIRECT_PLAY` / `DIRECT_STREAM_REMUX` / `HLS_TRANSCODE` was chosen, audio/subtitle tracks, and TV Series Season/Episode selector.
  - Build `PairTvModal.tsx` allowing the user to enter a 6-digit TV code (`XXX-XXX`) to authenticate an Apple TV or Android TV on their account.
- **Required Tests**:
  - **Component**: `MediaDetailModal.test.tsx`, `PairTvModal.test.tsx` (Vitest + RTL)
  - **Integration**: `webCatalogAndPairing.integration.test.tsx` (Vitest + MSW)
- **Commit**: `[LFX-026] feat(web): build MediaDetailModal and PairTvModal with RTL and MSW tests`

#### `LFX-027` — Build Custom `VideoPlayerModal` (Direct Play `<video>` + `Hls.js` Engine)
- **Status**: `[x]`
- **Scope**: `web` | **Depends On**: `LFX-026`
- **Deliverables**:
  - Build `VideoPlayerModal.tsx` supporting native HTML5 `<video>` byte-range streaming for `DIRECT_PLAY` and `Hls.js` for `DIRECT_STREAM_REMUX` / `HLS_TRANSCODE` (with native HLS fallback on Safari).
  - Add auto-hiding cinema control bar, resume/start-over prompt, keyboard shortcuts (`Space`/`K`, `J`/`L` ±10s, `ArrowLeft`/`ArrowRight`, `F` fullscreen, `M` mute, `Escape` close), quality switcher (`Original (Direct Play)`, `Auto (HLS)`, `1080p`, `720p`, `480p`), and 10s heartbeat integration.
- **Required Tests**:
  - **Component**: `VideoPlayerModal.test.tsx` (engine selection, keyboard shortcuts, quality switching, unmount heartbeat flush)
- **Commit**: `[LFX-027] feat(web): build VideoPlayerModal with Direct Play, Hls.js, and keyboard controls`

#### `LFX-028` — Build `StoryboardScrubber` Hover Thumbnails & Dynamic WebVTT Subtitle Switcher
- **Status**: `[x]`
- **Scope**: `web` | **Depends On**: `LFX-027`
- **Deliverables**:
  - Build `StoryboardScrubber.tsx` fetching `storyboard.vtt` and rendering floating sprite-cropped preview thumbnails + hover timestamp above the timeline scrub bar.
  - Add interactive subtitle popover menu toggling `<track kind="subtitles">` WebVTT streams on the fly.
- **Required Tests**:
  - **Component**: `StoryboardScrubber.test.tsx` & subtitle track selection tests (Vitest + RTL)
- **Commit**: `[LFX-028] feat(web): add WebVTT storyboard hover scrubber and dynamic subtitle selector`

#### `LFX-029` — Build Playwright Full-Stack E2E Suite for Web + Server (`e2e/web`)
- **Status**: `[x]`
- **Scope**: `e2e` | **Depends On**: `LFX-019`, `LFX-028`
- **Deliverables**:
  - Configure `e2e/playwright.config.ts` with automated test fixture generation (generating valid lightweight H.264 MP4 and HEVC MKV sample videos + `.srt` files) and live Spring Boot + Vite server startup.
  - Implement Playwright specs:
    - `auth.spec.ts` (login, invalid login error, logout, protected routes)
    - `catalog-and-lan-wan.spec.ts` (LAN Direct vs. WAN Tunnel badge, search, detail modal)
    - `direct-play-and-hls.spec.ts` (verifies `HTTP 206` Direct Play on MP4, HLS `.m3u8` on MKV, subtitle toggle, storyboard scrub preview)
    - `playback-progress.spec.ts` (play -> seek -> close -> verify "Continue Watching" card & resume)
    - `tv-pairing-approval.spec.ts` (TV requests `/device-code`, Web user approves in `PairTvModal`, TV `/device-poll` receives JWT)
- **Required Tests**:
  - **E2E**: All 5 Playwright full-stack E2E test suites green
- **Commit**: `[LFX-029] test(e2e): implement full-stack Playwright E2E suite for Web and Spring Boot server`

---

### Phase 6: Settings Center, About Page & Admin-Only Server Configuration Portal

#### `LFX-030` — Build Client Settings Center & About Page (`apps/web`, `packages/core-sdk`)
- **Status**: `[x]`
- **Scope**: `web`, `core-sdk` | **Depends On**: `LFX-024`, `LFX-027`
- **Deliverables**:
  - Add a **Settings & About** entry point (gear icon in `Navbar`) opening a dedicated Configuration Center with tabs for **Playback & Display**, **Server Connection**, and **About**.
  - **Settings**: Persist client preferences in `StorageAdapter` (LAN/WAN endpoint URLs with live connection test & mode probe, preferred playback quality default, auto-play toggle, default subtitle language preference).
  - **About Page**: Display client app version, live server version & Java 25 Virtual Threads status (from `/api/v1/health`), active server name/mode, open-source technology credits (Spring Boot, FFmpeg, React, Hls.js, SQLite, Lucide), and Locaflix copyright & license notice.
- **Required Tests**:
  - **Unit**: `preferencesStore.test.ts` (`core-sdk` preference persistence & defaults)
  - **Component**: `SettingsAndAboutModal.test.tsx` (RTL testing preference changes, endpoint re-probe, and About version/credits rendering)
  - **Integration**: `settingsAndAbout.integration.test.tsx` (MSW verifying live `/api/v1/health` version rendering & preference persistence)
- **Commit**: `[LFX-030] feat(web): add client Settings Center and About page with app/server versions and credits`

#### `LFX-031` — Implement Admin-Only (`ROLE_ADMIN`) Server Configuration API & System Telemetry
- **Status**: `[x]`
- **Scope**: `server` | **Depends On**: `LFX-012`, `LFX-016`
- **Deliverables**:
  - Add Liquibase migration & JPA entity/repository (`server_settings`) persisting runtime-editable server configurations (media library paths, auto-watch enabled, scan batch size, FFmpeg/FFprobe paths, hardware acceleration mode, transcode bitrate ladder & idle reaper timeout, Direct Play chunk size, mDNS toggle, allowed LAN/WAN CORS origins, login rate-limit threshold).
  - Implement `AdminConfigService` & `AdminConfigController` (`GET /api/v1/admin/config`, `PUT /api/v1/admin/config`, `POST /api/v1/admin/config/reset`, `GET /api/v1/admin/system-info`, `POST /api/v1/admin/cache/clear`) strictly guarded by Spring Security **`hasRole("ADMIN")`** (`403 Forbidden` for `MEMBER`/`KID` users).
  - Validate paths against traversal/invalid locations, mask sensitive secrets (never return raw JWT/HMAC keys), and log all admin configuration mutations.
- **Required Tests**:
  - **Unit**: `AdminConfigServiceTest` (validation, secret masking, default fallback & reset)
  - **Component**: `AdminConfigControllerSliceTest` (`@WebMvcTest` verifying `200 OK` for `ADMIN`, `403 Forbidden` for `MEMBER`/`KID`, `401 Unauthorized` unauthenticated)
  - **Integration**: `AdminConfigIntegrationTest` (SQLite persistence, live config reload, and RBAC enforcement)
- **Commit**: `[LFX-031] feat(server): implement admin-only Server Configuration API and system telemetry`

#### `LFX-032` — Build Admin-Only Server Configuration Portal UI & RBAC E2E Suite
- **Status**: `[x]`
- **Scope**: `web`, `core-sdk`, `e2e` | **Depends On**: `LFX-030`, `LFX-031`
- **Deliverables**:
  - Extend `LocaflixApiClient` & TanStack Query hooks in `packages/core-sdk` with typed admin configuration DTOs and mutations.
  - Build **Server Administration Portal** UI in `apps/web` accessible **exclusively** when `user.role === 'ADMIN'` (hidden from non-admin users in the UI and gated if navigated to directly):
    - **Media Libraries**: Manage library root paths, toggle file watcher, configure batch size, trigger scan.
    - **Transcoding & Hardware**: View detected GPU encoders, configure FFmpeg/FFprobe binaries, hardware accel mode, idle timeout, and Direct Play chunk size.
    - **Network & Security**: Configure mDNS discovery, allowed WAN/LAN origins, and login rate-limit policy.
    - **System Telemetry & Maintenance**: Live Java/OS/Server version, active FFmpeg transcode sessions, scratch/artwork cache size with one-click cache clear.
  - Add Playwright full-stack E2E spec (`e2e/web/admin-config-portal.spec.ts`) verifying admin updates persist across reloads and non-admin accounts are blocked.
- **Required Tests**:
  - **Component**: `AdminConfigPortal.test.tsx` (RTL testing form validation, save/reset states, and non-admin visibility hide)
  - **Integration**: `adminPortalRbac.integration.test.tsx` (MSW)
  - **E2E**: `e2e/web/admin-config-portal.spec.ts` (Playwright)
- **Commit**: `[LFX-032] feat(web): build admin-only Server Configuration Portal UI and RBAC E2E tests`

---

### Phase 7: Mobile Client — iOS & Android (`apps/mobile`)

#### `LFX-033` — Scaffold `apps/mobile` (React Native iOS & Android), mDNS Bridge & Login
- **Status**: `[x]`
- **Scope**: `mobile` | **Depends On**: `LFX-022`
- **Deliverables**:
  - Scaffold `apps/mobile` (React Native TypeScript) consuming `@locaflix/core-sdk`, mapping `Platform.OS === 'ios' ? 'IOS' : 'ANDROID'`.
  - Implement `ZeroconfDiscoveryBridge.ts` discovering `_locaflix._tcp.local.` (Bonjour on iOS, NSD on Android) and feeding `resolveOptimalConnection`.
  - Build `MobileLoginScreen.tsx` with auto-discovered local server pill and manual fallback input.
- **Required Tests**:
  - **Unit**: `ZeroconfDiscoveryBridge.test.ts`
  - **Component**: `MobileLoginScreen.test.tsx` (Vitest + React Native Testing Library)
- **Commit**: `[LFX-033] feat(mobile): scaffold React Native iOS/Android app, mDNS discovery, and login`

#### `LFX-034` — Build Touch-Optimized `MobileHomeScreen` & `MobileDetailScreen`
- **Status**: `[x]`
- **Scope**: `mobile` | **Depends On**: `LFX-033`
- **Deliverables**:
  - Build `MobileHomeScreen.tsx` (featured hero card, pull-to-refresh, horizontal `FlatList` rails for "Continue Watching", Movies, and Series, LAN/WAN badge).
  - Build `MobileDetailScreen.tsx` (Direct Play / fMP4 Remux badge, technical specs, season/episode picker, instant Play/Resume button).
- **Required Tests**:
  - **Component**: `MobileHomeScreen.test.tsx`, `MobileDetailScreen.test.tsx` (RNTL)
- **Commit**: `[LFX-034] feat(mobile): build touch-optimized MobileHomeScreen and MobileDetailScreen`

#### `LFX-035` — Build `MobilePlayerScreen` (`AVPlayer` / `ExoPlayer`, Gestures & PiP)
- **Status**: `[x]`
- **Scope**: `mobile` | **Depends On**: `LFX-034`
- **Deliverables**:
  - Build `MobilePlayerScreen.tsx` wrapping `react-native-video` configured for `AVPlayer` on iOS (Direct Play MP4 & fMP4 HLS Remux, Picture-in-Picture, AirPlay) and `Media3/ExoPlayer` on Android (Direct Play MKV/MP4 byte-range streaming).
  - Implement `TouchPlayerOverlay.tsx` (double-tap left/right ±10s seek, scrub slider, WebVTT subtitle bottom sheet, 10s playback heartbeat).
- **Required Tests**:
  - **Component**: `MobilePlayerScreen.test.tsx` (RNTL testing controls, double-tap seek, PiP toggle, and heartbeat flush)
  - **Integration**: `mobilePlaybackSync.integration.test.tsx` (MSW)
- **Commit**: `[LFX-035] feat(mobile): build MobilePlayerScreen with AVPlayer/ExoPlayer, gestures, and PiP`

#### `LFX-036` — Build `QrPairScannerScreen` for Instant TV Pairing & Mobile Maestro E2E Flows
- **Status**: `[x]`
- **Scope**: `mobile`, `e2e` | **Depends On**: `LFX-035`
- **Deliverables**:
  - Build `QrPairScannerScreen.tsx` parsing `locaflix://pair?code=XXXXXX` QR codes (plus manual 6-digit PIN entry) and calling `device-activate` to log in an Apple TV or Android TV in one tap.
  - Author Maestro E2E flows in `e2e/mobile-tv-maestro/mobile-browse-and-resume.yaml` and `mobile-qr-pair-tv.yaml`.
- **Required Tests**:
  - **Unit**: `qrPayloadParser.test.ts`
  - **Component**: `QrPairScannerScreen.test.tsx` (RNTL)
  - **E2E**: Maestro flow validation
- **Commit**: `[LFX-036] feat(mobile): add QR TV pairing scanner and Mobile Maestro E2E test flows`

---

### Phase 8: Living-Room TV Client — Android TV & Apple TV (`apps/tv`)

#### `LFX-037` — Scaffold `apps/tv` (`react-native-tvos` Android TV & Apple TV) & `TvPairingScreen`
- **Status**: `[x]`
- **Scope**: `tv` | **Depends On**: `LFX-022`
- **Deliverables**:
  - Scaffold `apps/tv` using `react-native-tvos` targeting both **Android TV** (`ANDROID_TV`) and **Apple TV / tvOS** (`APPLE_TV`) with `5%` overscan-safe margins and large 10-foot typography.
  - Build `TvPairingScreen.tsx` auto-discovering the LAN server via mDNS, calling `/api/v1/auth/device-code`, rendering a crisp QR code + 6-digit PIN (`842-910`), and polling `/api/v1/auth/device-poll` every 3s until approved.
- **Required Tests**:
  - **Component & Integration**: `TvPairingScreen.test.tsx` (RNTL + MSW verifying QR/PIN display, polling loop, expiration refresh, and transition to browse screen upon approval)
- **Commit**: `[LFX-037] feat(tv): scaffold react-native-tvos app and build QR/PIN TvPairingScreen`

#### `LFX-038` — Build 10-Foot Spatial Focus Navigation (`TvSidebar`, `TvFocusRail`, `TvFocusableCard`)
- **Status**: `[x]`
- **Scope**: `tv` | **Depends On**: `LFX-037`
- **Deliverables**:
  - Implement spatial D-pad / Siri Remote focus engine (`focusNavigation.ts`) using `TVFocusGuideView` and `hasTVPreferredFocus`.
  - Build `TvSidebar.tsx` (Search, Home, Movies, Series, Settings), `TvHeroSpotlight.tsx` (auto-updating backdrop as user moves D-pad focus across cards), `TvFocusRail.tsx`, and `TvFocusableCard.tsx` (`1.08x` focus zoom + cinema glow border + progress bar).
- **Required Tests**:
  - **Unit**: `focusNavigation.test.ts` (directional clamping & rail memory)
  - **Component**: `TvFocusableCard.test.tsx`, `TvBrowseScreen.test.tsx` (RNTL simulating focus/blur events)
- **Commit**: `[LFX-038] feat(tv): implement 10-foot D-pad/Siri Remote spatial focus navigation and browse UI`

#### `LFX-039` — Build `TvDetailScreen` & `TvPlayerScreen` (Remote Media Keys & 4K HDR Direct Play/Remux)
- **Status**: `[x]`
- **Scope**: `tv` | **Depends On**: `LFX-038`
- **Deliverables**:
  - Build `TvDetailScreen.tsx` (D-pad navigable Play/Resume buttons, season/episode rails, audio & subtitle track selector).
  - Build `TvPlayerScreen.tsx` & `TvRemoteHandler.ts` binding hardware remote events (`playPause`, `select`, `left`, `right`, `up`, `down`, `fastForward`, `rewind`, `menu`) to timeline scrubbing and track overlays, playing 4K HDR MKV/MP4 via Direct Play on Android TV (`ExoPlayer`) and Direct Play / fMP4 Remux on Apple TV (`AVPlayer`).
- **Required Tests**:
  - **Component**: `TvPlayerScreen.test.tsx` (RNTL testing remote event handling, scrub bar, subtitle selection, and heartbeat sync)
- **Commit**: `[LFX-039] feat(tv): build TvDetailScreen and TvPlayerScreen with hardware remote controls`

#### `LFX-040` — Cross-Platform Continuity Integration & TV Maestro E2E Verification
- **Status**: `[x]`
- **Scope**: `e2e`, `core-sdk`, `server` | **Depends On**: `LFX-029`, `LFX-036`, `LFX-039`
- **Deliverables**:
  - Build automated multi-client continuity integration suite (`CrossPlatformContinuityIntegrationTest`) verifying:
    1. Pair `APPLE_TV` via 6-digit PIN from `IOS`
    2. Start 4K HEVC `.mkv` on `APPLE_TV` (asserting `DIRECT_STREAM_REMUX` fMP4) and pause at `25:00`
    3. Resume on `ANDROID_TV` / `ANDROID` (asserting `DIRECT_PLAY` `HTTP 206` from `25:00`) and pause at `50:00`
    4. Complete playback at `95%` on `WEB` and verify item leaves "Continue Watching" across all 5 platforms
  - Author TV Maestro E2E flow (`e2e/mobile-tv-maestro/tv-pairing-and-playback.yaml`).
- **Required Tests**:
  - **Integration & E2E**: Full multi-platform handoff test suite passing
- **Commit**: `[LFX-040] test(e2e): add 5-platform playback continuity tests and TV Maestro E2E suite`

---

### Phase 9: User Management, SSO (Google / Microsoft / Apple), Invite Links & Content RBAC

#### `LFX-041` — Implement OAuth2 / OIDC SSO Sign-In (Google, Microsoft & Apple Accounts)
- **Status**: `[x]`
- **Scope**: `server`, `core-sdk`, `web` | **Depends On**: `LFX-012`, `LFX-031`
- **Deliverables**:
  - Add Liquibase migration (`003-user-management-sso.yaml`) creating `user_identities` (`provider` in `GOOGLE | MICROSOFT | APPLE`, `provider_subject`, `email`, `linked_at`) and extending `users` with `email`, `status` (`ACTIVE | SUSPENDED`), `allowed_content_scopes` (`MOVIES`, `TV_SHOWS`, `KIDS`), and `max_age_rating`.
  - Implement `SsoAuthService` & `SsoAuthController` (`GET /api/v1/auth/sso/providers`, `POST /api/v1/auth/sso/callback`, `POST /api/v1/auth/sso/link`) verifying OIDC ID tokens / PKCE callbacks from **Google**, **Microsoft**, and **Apple** via JWKS validation and issuing standard Locaflix stateless JWT + refresh tokens.
  - Extend `LoginView` and `@locaflix/core-sdk` to render enabled **Continue with Google / Microsoft / Apple** SSO buttons dynamically based on server configuration.
- **Required Tests**:
  - **Unit**: `SsoTokenVerifierTest` (valid/expired/wrong-audience JWKS verification for Google, Microsoft, Apple)
  - **Component**: `SsoAuthControllerSliceTest` (`@WebMvcTest`), `LoginViewSso.test.tsx` (RTL)
  - **Integration**: `SsoAuthIntegrationTest`
- **Commit**: `[LFX-041] feat(server): implement Google, Microsoft, and Apple OIDC SSO authentication`

#### `LFX-042` — Implement Shareable Signup Invite Links & Self-Service Onboarding
- **Status**: `[x]`
- **Scope**: `server`, `core-sdk`, `web` | **Depends On**: `LFX-041`
- **Deliverables**:
  - Add `signup_invites` table (`invite_token_hash`, `created_by_user_id`, `assigned_role`, `allowed_content_scopes`, `max_age_rating`, `max_uses`, `uses_count`, `expires_at`, `revoked_at`, `note`).
  - Implement Admin Invite API (`POST /api/v1/admin/invites`, `GET /api/v1/admin/invites`, `DELETE /api/v1/admin/invites/{id}`) generating shareable signup URLs (`https://<server>/signup?invite=<token>`) with pre-assigned role (`ADMIN`, `MEMBER`, `KID`), content access (`MOVIES`, `TV_SHOWS`, `KIDS`), expiry, and usage cap.
  - Implement public invite verification & signup (`GET /api/v1/auth/invites/{token}`, `POST /api/v1/auth/signup-with-invite`) supporting both local username/password creation and Google/Microsoft/Apple SSO signup, plus `InviteSignupView.tsx` in `apps/web`.
- **Required Tests**:
  - **Unit**: `InviteServiceTest` (hash verification, single/multi-use exhaustion, expiry & revocation)
  - **Component**: `InviteControllerSliceTest`, `InviteSignupView.test.tsx`
  - **Integration**: `InviteSignupIntegrationTest`
- **Commit**: `[LFX-042] feat(server): add shareable signup invite links and invited user onboarding`

#### `LFX-043` — Implement User Role Management & Content-Access RBAC (Movies, TV Shows, Kids & Admin)
- **Status**: `[ ]`
- **Scope**: `server` | **Depends On**: `LFX-041`, `LFX-042`
- **Deliverables**:
  - Implement `ContentAccessPolicy` enforcing per-user content permissions (`MOVIES`, `TV_SHOWS`, `KIDS` with kid-safe rating ceiling such as `G` / `PG` / `TV-Y` / `TV-G` / `TV-PG`) across `CatalogService` (`/library/sections`, `/media/{id}`, `/series/{id}`), `StreamTokenService`, `MediaStreamController`, `HlsController`, and `PlaybackService` (`403 Forbidden` on unauthorized direct media/stream access).
  - Implement Admin User Management API (`GET /api/v1/admin/users`, `PUT /api/v1/admin/users/{id}/access`, `POST /api/v1/admin/users/{id}/suspend`, `POST /api/v1/admin/users/{id}/activate`, `DELETE /api/v1/admin/users/{id}`) with last-admin lockout protection.
- **Required Tests**:
  - **Unit**: `ContentAccessPolicyTest` (Movies-only, TV-only, Kids rating filter, Admin unrestricted), `AdminUserServiceTest` (last-admin guard)
  - **Component**: `AdminUserControllerSliceTest` (`403` for non-admins)
  - **Integration**: `ContentAccessEnforcementIntegrationTest`
- **Commit**: `[LFX-043] feat(server): enforce per-user Movies, TV Shows, Kids, and Admin RBAC across catalog and streams`

#### `LFX-044` — Build Admin User Management & Invite Portal UI & RBAC E2E Suite
- **Status**: `[ ]`
- **Scope**: `web`, `core-sdk`, `e2e` | **Depends On**: `LFX-032`, `LFX-042`, `LFX-043`
- **Deliverables**:
  - Add **Users & Invites** panel inside the Admin-only Server Configuration Portal (`apps/web`):
    - Manage household/guest users: assign roles (`ADMIN` / `MEMBER` / `KID`), toggle access to **Movies**, **TV Shows**, and **Kids**, view linked Google/Microsoft/Apple SSO identities, and suspend/activate/remove users.
    - Generate & copy shareable signup invite links with preset role, content access, expiry, and usage limit; revoke active invites.
  - Dynamically adapt navigation categories in `apps/web` (`Home`, `Movies`, `TV Shows`, `Kids`) to the signed-in user's assigned content permissions.
  - Author Playwright full-stack E2E spec (`e2e/web/user-management-and-invites.spec.ts`) covering invite creation -> guest signup -> content restriction enforcement (`403` on unauthorized category) -> admin role/access updates.
- **Required Tests**:
  - **Component**: `AdminUsersAndInvitesPanel.test.tsx` (RTL)
  - **Integration**: `userManagementRbac.integration.test.tsx` (MSW)
  - **E2E**: `e2e/web/user-management-and-invites.spec.ts` (Playwright)
- **Commit**: `[LFX-044] feat(web): build Admin Users and Invite Link portal with content-access RBAC E2E tests`

---

### Phase 10: Production Deployment, Tunnel Templates & Release Hardening

#### `LFX-045` — Create Docker, Cloudflare Tunnel (`cloudflared`) & Caddy HTTPS Configs
- **Status**: `[ ]`
- **Scope**: `infra` | **Depends On**: `LFX-019`, `LFX-028`, `LFX-044`
- **Deliverables**:
  - Create multi-stage `Dockerfile` building `apps/web` and `server/` into a production Java 25 LTS + FFmpeg container image with optional GPU passthrough profiles.
  - Create `docker-compose.yml` + `infra/cloudflared/config.example.yml` (zero-open-port WAN tunnel) + `infra/caddy/Caddyfile` (automatic Let's Encrypt HTTPS + local TLS option).
- **Required Tests**:
  - **Integration**: Config validation test & container build/health-probe verification script
- **Commit**: `[LFX-045] feat(infra): add Docker, Cloudflare Tunnel, and Caddy HTTPS deployment configurations`

#### `LFX-046` — Virtual Thread Load Benchmarking & Transcode Reaper Hardening
- **Status**: `[ ]`
- **Scope**: `server` | **Depends On**: `LFX-017`
- **Deliverables**:
  - Implement `ServerLoadAndReaperStabilityTest` simulating simultaneous byte-range Direct Play streams, concurrent playback heartbeats across Virtual Threads, live folder indexing, and rapid HLS seek restarts, asserting zero `SQLITE_BUSY` errors, zero leaked FFmpeg processes, and deterministic scratch directory cleanup.
- **Required Tests**:
  - **Integration / Stress**: `ServerLoadAndReaperStabilityTest` passing under high concurrency
- **Commit**: `[LFX-046] test(server): add Virtual Thread load benchmark and FFmpeg process reaper stress tests`

#### `LFX-047` — OpenAPI 3.1 Contract Export, `README.md` & Final 4-Tier Release Audit
- **Status**: `[ ]`
- **Scope**: `repo` | **Depends On**: `LFX-032`, `LFX-040`, `LFX-044`, `LFX-045`, `LFX-046`
- **Deliverables**:
  - Configure Springdoc OpenAPI 3.1 spec generation (`docs/openapi.json`) documenting all endpoints and platform headers.
  - Write comprehensive root `README.md` covering architecture overview, local setup, media folder organization, LAN mDNS discovery, Cloudflare Tunnel WAN setup, SSO/invite user management, and running Web, iOS, Android, Android TV, and Apple TV apps + all 4 test tiers.
  - Run full monorepo test verification (Unit + Component + Integration + E2E) and mark `LFX-047` complete.
- **Required Tests**:
  - **All 4 Tiers**: Full green build across `server`, `packages/core-sdk`, `apps/web`, `apps/mobile`, `apps/tv`, and `e2e`
- **Commit**: `[LFX-047] docs(repo): export OpenAPI 3.1 spec, add comprehensive README, and complete 4-tier audit`

---

### Phase 11: Mobile & TV Official Store Deployment & Release (Google Play & Apple App Store)

#### `LFX-048` — Release Mobile Apps (`apps/mobile`) to Google Play Store & Apple App Store
- **Status**: `[ ]`
- **Scope**: `mobile`, `infra` | **Depends On**: `LFX-036`, `LFX-044`, `LFX-047`
- **Deliverables**:
  - **Android (Google Play Store)**: Configure release keystore signing (`release.keystore` via encrypted CI secrets), ProGuard/R8 shrinking rules, Android App Bundle (`.aab`) build pipeline, Play Console internal/closed/production track deployment via Fastlane `supply` / GitHub Actions, store listing copy, screenshots, privacy policy & camera/network permission declarations.
  - **iOS (Apple App Store)**: Configure App Store Connect bundle ID (`com.locaflix.mobile`), automatic signing / Fastlane `match`, TestFlight & App Store submission workflow, privacy manifest (`PrivacyInfo.xcprivacy`), `NSLocalNetworkUsageDescription` + `_locaflix._tcp` Bonjour App Review notes, and store screenshots.
- **Required Tests**:
  - **Integration / Release Verification**: Release config & Fastlane lane validation, signed `.aab`/`.ipa` build dry-run checks, and store metadata/manifest schema tests
- **Commit**: `[LFX-048] feat(mobile): configure Google Play and Apple App Store release pipelines and metadata`

#### `LFX-049` — Release Living-Room TV Apps (`apps/tv`) to Google Play (Android TV) & Apple App Store (tvOS)
- **Status**: `[ ]`
- **Scope**: `tv`, `infra` | **Depends On**: `LFX-040`, `LFX-048`
- **Deliverables**:
  - **Android TV (Google Play TV Track)**: Configure Android TV Leanback manifest flags (`android.software.leanback`, `android.hardware.touchscreen=false`), 320×180 xhdpi TV banner, 10-foot screenshots, D-pad-only review checklist, and signed `.aab` upload workflow for the Android TV Play Store track.
  - **Apple TV (`tvOS` App Store)**: Configure `tvOS` bundle ID (`com.locaflix.tv`), Top Shelf & parallax layered app icon assets, Siri Remote navigation compliance checklist, `PrivacyInfo.xcprivacy`, and TestFlight / tvOS App Store Connect release workflow.
- **Required Tests**:
  - **Integration / Release Verification**: TV manifest/Leanback & tvOS Info.plist compliance validation tests and Fastlane release lane dry-run checks
- **Commit**: `[LFX-049] feat(tv): configure Android TV and Apple TV (tvOS) official store release pipelines`

---

### Phase 12: Server CLI & Package Manager Distribution (Homebrew, `apt-get` & `wget`)

> Note: Locaflix Server is self-hosted infrastructure and is intentionally distributed via developer/sysadmin package managers (`brew`, `apt-get`, `wget`, Docker) rather than desktop App Store / Microsoft Store channels.

#### `LFX-050` — Publish Locaflix Server to Homebrew Tap (`brew install` & `brew services`)
- **Status**: `[ ]`
- **Scope**: `infra`, `server` | **Depends On**: `LFX-047`
- **Deliverables**:
  - Author Homebrew Formula (`packaging/homebrew/locaflix-server.rb`) declaring dependencies (`openjdk@25`, `ffmpeg`), wrapper launcher CLI (`locaflix-server`), default config directory (`etc/locaflix`), data directory (`var/locaflix`), and `service` stanza for `brew services start locaflix-server`.
  - Add GitHub Actions release automation updating the `homebrew-locaflix` tap formula URL and SHA-256 digest automatically on every tagged GitHub Release (`v*.*.*`).
- **Required Tests**:
  - **Integration**: `brew audit --strict` / Ruby syntax & formula validation check in CI + formula test block (`locaflix-server --version` / health check)
- **Commit**: `[LFX-050] feat(infra): add Homebrew tap formula and automated release publishing for locaflix-server`

#### `LFX-051` — Build Signed Debian/Ubuntu `.deb` Package & APT Repository (`apt-get install`)
- **Status**: `[ ]`
- **Scope**: `infra`, `server` | **Depends On**: `LFX-047`
- **Deliverables**:
  - Build `.deb` packaging script/definition (`packaging/deb/`, e.g., via `nfpm` or `dpkg-deb`) installing the Spring Boot fat JAR + bundled web client under `/opt/locaflix/`, launcher `/usr/bin/locaflix-server`, config `/etc/locaflix/application.yml`, dedicated unprivileged `locaflix` system user, and `systemd` unit `/lib/systemd/system/locaflix.service` (`Depends: ffmpeg`).
  - Automate GPG-signed APT repository metadata generation (`Packages.gz`, `Release`, `InRelease`) published via GitHub Pages / Releases so Debian & Ubuntu hosts can install via `apt-get update && sudo apt-get install locaflix-server`.
- **Required Tests**:
  - **Integration**: Automated Ubuntu container `.deb` install, `dpkg --info` / `lintian` verification, and service startup `/api/v1/health` probe test
- **Commit**: `[LFX-051] feat(infra): add Debian/Ubuntu .deb package, systemd service, and signed APT repo workflow`

#### `LFX-052` — Publish Direct `wget` Standalone Release Bundles & Verified One-Line Installer
- **Status**: `[ ]`
- **Scope**: `infra`, `server` | **Depends On**: `LFX-047`
- **Deliverables**:
  - Configure GitHub Release workflow publishing versioned standalone archives (`locaflix-server-<version>-linux-amd64.tar.gz`, `linux-arm64.tar.gz`, `macos-arm64.tar.gz`, `windows-amd64.zip`) with bundled web assets and `SHA256SUMS.txt`.
  - Author POSIX-compliant one-line installer script (`packaging/scripts/install.sh`) supporting `wget -qO- https://github.com/carmital/locaflix/releases/latest/download/install.sh | sh`: verifies SHA-256 checksum, checks Java 25 + FFmpeg availability, installs to `/usr/local/lib/locaflix`, and optionally configures `systemd` / `launchd`.
- **Required Tests**:
  - **Unit / Integration**: `shellcheck` lint validation + isolated temp-dir installer test verifying download extraction, SHA-256 verification, and tamper rejection
- **Commit**: `[LFX-052] feat(infra): add standalone wget release bundles, checksums, and verified installer script`
