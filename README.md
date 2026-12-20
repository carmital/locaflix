# Locaflix — Self-Hosted Private 4K Home Cinema Platform

Locaflix is a zero-cloud, multi-platform home cinema server and client suite built for **instant zero-transcode LAN Direct Play** and **adaptive WAN streaming** across **Web, iOS, Android, Android TV, and Apple TV (tvOS)**.

Created by **Tal Carmi**.

---

## Key Capabilities

- **3-Tier Adaptive Streaming Engine (Direct Play First)**:
  1. **Direct Play (`HTTP 206` Byte-Range)**: Streams untouched original files in 4 MB `ResourceRegion` chunks directly from disk with zero CPU transcoding whenever the target device supports the container & codec.
  2. **Direct Stream (fMP4 HLS Remux, `-c:v copy`)**: Wraps compatible H.264/HEVC video streams (e.g., `.mkv` for Apple TV / iOS `AVPlayer`) into fragmented MP4 HLS without re-encoding video.
  3. **Hardware-Accelerated HLS Transcode**: Automatically detects NVIDIA NVENC, Apple VideoToolbox, Intel Quick Sync, AMD AMF, or Linux VA-API (falling back to `libx264`), supervised by Java 25 `StructuredTaskScope` with automatic seek restarts and idle process reaping.
- **5 Native & Web Client Platforms Powered by One Shared SDK (`@locaflix/core-sdk`)**:
  - **Web (`apps/web`)**: React 19, Vite, Tailwind CSS dark cinema UI, hover video previews, WebVTT storyboard scrub thumbnails, elevated dynamic subtitle switcher, keyboard shortcuts, Settings Center, About page, and Admin Server Configuration & User Management Portal.
  - **Mobile (`apps/mobile`)**: React Native for iOS (`AVPlayer`, AirPlay, PiP) & Android (`Media3/ExoPlayer`), Bonjour/NSD mDNS auto-discovery, double-tap seek gestures, and QR/PIN TV pairing scanner.
  - **Living-Room TV (`apps/tv`)**: `react-native-tvos` for Android TV & Apple TV (`tvOS`), `5%` overscan-safe 10-foot UI, D-pad/Siri Remote spatial focus navigation, hardware remote media keys, and zero-typing QR + 6-digit PIN login.
- **User Management, OIDC SSO & Per-User Content RBAC**:
  - **SSO Sign-In**: OIDC JWKS verification for **Google**, **Microsoft**, and **Apple** accounts.
  - **Shareable Signup Invite Links**: Admins generate single-use or multi-use expiring invite URLs (`/signup?invite=<token>`) with pre-assigned roles and content permissions.
  - **Role & Content Access Enforcement**: Assign `ADMIN`, `MEMBER`, or `KID` roles and granular **Movies**, **TV Shows**, and **Kids** (rating-capped `G`/`PG`/`TV-Y`/`TV-G`/`TV-PG`) permissions enforced across catalog, media details, Direct Play streams, HLS playlists, and playback heartbeats.
- **Hybrid LAN/WAN Networking**:
  - Local LAN auto-discovery via mDNS (`_locaflix._tcp.local.`) with a 1.2s health probe and automatic WAN HTTPS tunnel fallback (Cloudflare Tunnel or Caddy).

---

## Monorepo Architecture

```text
Locaflix/
├── server/                    # Java 25 LTS, Spring Boot 4.1.x, Virtual Threads, SQLite (WAL), Liquibase, FFmpeg/FFprobe
├── packages/core-sdk/         # Pure TypeScript SDK: API client, LAN/WAN connection manager, Zustand stores, TanStack Query hooks
├── apps/web/                  # React 19 + Vite + Tailwind CSS + Hls.js Web App
├── apps/mobile/               # React Native (iOS & Android) Mobile App
├── apps/tv/                   # React Native TV (Android TV & Apple TV / tvOS) 10-Foot App
├── e2e/                       # Playwright full-stack Web+Server E2E & Maestro Mobile/TV E2E flows
├── infra/                     # Cloudflare Tunnel (cloudflared) & Caddy HTTPS reverse proxy templates
├── docs/openapi.json          # Exported OpenAPI 3.1.0 API specification
├── Dockerfile                 # Multi-stage Java 25 + FFmpeg + bundled Web UI production container
└── docker-compose.yml         # Production compose with optional Cloudflare Tunnel, Caddy, and GPU profiles
```

---

## Prerequisites

- **Java 25 LTS** (Eclipse Temurin 25 recommended)
- **Apache Maven 3.9+**
- **Node.js 22+ / 24+** and **npm 10+**
- **FFmpeg & FFprobe** available on `PATH`

---

## Quick Start (Local Development)

### 1. Organize Your Media Folders

```text
media/
├── movies/
│   ├── Dune.Part.Two.2024.2160p.HEVC.mkv
│   ├── Dune.Part.Two.2024.2160p.HEVC.en.srt
│   └── Dune.Part.Two.2024.2160p.HEVC-poster.jpg
└── series/
    └── Andor/
        └── Season 01/
            ├── Andor.S01E01.1080p.mp4
            └── Andor.S01E01.1080p.en.srt
```

### 2. Install JS Dependencies & Build Shared SDK

```bash
npm ci
npm run build:sdk
```

### 3. Run the Java 25 Spring Boot Server

```bash
mvn -f server/pom.xml spring-boot:run
```

The server starts on `http://localhost:8080`, initializes SQLite in WAL mode via Liquibase, bootstraps the initial admin account (`admin` / `locaflix-admin` by default — override via `LOCAFLIX_ADMIN_PASSWORD`), and exposes the OpenAPI 3.1 spec at `GET /api/v1/openapi.json`.

### 4. Run the React 19 Web Client

```bash
npm --workspace=@locaflix/web run dev
```

Open `http://localhost:5173`, sign in, and click **Scan Library** (or configure library paths in **Server Admin Portal**).

---

## Production Deployment (Docker, Cloudflare Tunnel & Caddy)

Create a `.env` file with a strong 32+ character `LOCAFLIX_JWT_SECRET` and `LOCAFLIX_ADMIN_PASSWORD`, then launch:

```bash
# LAN-only (bundled Web UI + Server on port 8080)
docker compose up -d --build

# Zero-open-port WAN access via Cloudflare Tunnel
cp infra/cloudflared/config.example.yml infra/cloudflared/config.yml
docker compose --profile tunnel up -d

# Automatic Let's Encrypt HTTPS via Caddy
LOCAFLIX_DOMAIN=stream.yourdomain.com docker compose --profile caddy up -d
```

To enable **Google, Microsoft, or Apple SSO**, configure the corresponding environment variables (`LOCAFLIX_SSO_GOOGLE_ENABLED=true`, `LOCAFLIX_SSO_GOOGLE_CLIENT_ID=...`, etc.) in `.env` or `docker-compose.yml`.

---

## 4-Tier Automated Testing

Locaflix enforces comprehensive 4-tier automated test coverage across all workspaces:

```bash
# Server (Java 25 — Unit, @WebMvcTest/@DataJpaTest Component, Full @SpringBootTest Integration & Stress)
mvn -f server/pom.xml verify

# TypeScript & React (core-sdk, web, mobile, tv, e2e)
npm run typecheck
npm run test:unit
npm run test:component
npm run test:integration

# Full-Stack Playwright E2E (boots real Spring Boot JAR + Vite Web App + generated FFmpeg fixtures)
npm run test:e2e
```

---

## Credits & License

Created by **Tal Carmi**.  
© 2026 Locaflix. All rights reserved.
