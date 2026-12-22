# Priority 7 — Deployment, Packaging & Upgrade Acceptance Test Plan

**Priority**: `7 / 7` (Pre-Phase 12 Distribution Gate)  
**Objective**: Verify that fresh users and existing self-hosters can cleanly install, configure, upgrade, and uninstall Locaflix Server across every official distribution channel (**Docker / Docker Compose**, **Homebrew**, **Debian/Ubuntu `.deb` + APT**, and **standalone `wget` installer**) with zero manual debugging.

> [!IMPORTANT]
> **Approval Gate**: Docker tracks can be validated immediately against Phase 10 deliverables; Homebrew, `.deb`/APT, and `wget` tracks gate `LFX-050`, `LFX-051`, and `LFX-052` (Phase 12).

---

## Track 1 — Docker & Docker Compose Production Acceptance (`LFX-045`)

- [ ] **Clean Multi-Stage Container Build (`Dockerfile`)**:
  - Build image with `--no-cache` — verify Node 24 builds `@locaflix/core-sdk` + `@locaflix/web`, bundles static UI inside Spring Boot JAR, and final `eclipse-temurin:25-jre-noble` image includes `ffmpeg` & `ffprobe`.
  - Verify container runs as non-root `locaflix` user (`id` check inside container).
  - Verify container serves **both** Web UI (`GET /`) and API (`GET /api/v1/health`, `GET /api/v1/openapi.json`) from port `8080`.
- [ ] **Docker Compose Profiles (`docker-compose.yml`)**:
  - **Missing Required Secrets Check**: Run `docker compose up` without `LOCAFLIX_JWT_SECRET` or `LOCAFLIX_ADMIN_PASSWORD` — verify Compose fails fast with clear error message rather than booting with weak defaults.
  - **LAN Profile**: Boot with `.env` + mounted media volumes (`:ro`) — verify `/api/v1/health` transitions to `healthy`, library scans mounted media, and SQLite DB persists across `docker compose down && docker compose up`.
  - **Cloudflare Tunnel Profile (`--profile tunnel`)**: Validate `infra/cloudflared/config.example.yml` syntax and service dependency ordering (`condition: service_healthy`).
  - **Caddy HTTPS Profile (`--profile caddy`)**: Validate `caddy validate --config /etc/caddy/Caddyfile` passes with zero warnings.
  - **GPU Passthrough Smoke Test** (where host GPU exists): Verify `/dev/dri` (VA-API/QSV) or NVIDIA runtime exposes hardware encoder to `HardwareEncoderDetector`.

---

## Track 2 — Homebrew Tap Installation & Service Lifecycle (`LFX-050`)

- [ ] **Formula Lint & Audit**: Run `brew audit --strict` and `brew style` on `packaging/homebrew/locaflix-server.rb` with zero errors.
- [ ] **Clean macOS / Linuxbrew Install**:
  - `brew tap carmital/locaflix && brew install locaflix-server`
  - Verify `openjdk@25` and `ffmpeg` dependencies install automatically and `locaflix-server --version` succeeds.
- [ ] **Daemon Service Lifecycle**:
  - `brew services start locaflix-server` → responds `200 UP` on `/api/v1/health`.
  - Config persists in `$(brew --prefix)/etc/locaflix` and SQLite DB persists in `$(brew --prefix)/var/locaflix`.
  - `brew services restart` and `brew services stop` shut down gracefully without orphaned FFmpeg processes.
- [ ] **Upgrade & Uninstall**:
  - `brew upgrade locaflix-server` preserves user DB, watch history, and config.
  - `brew uninstall locaflix-server` removes binaries cleanly without deleting user media folders.

---

## Track 3 — Debian / Ubuntu `.deb` Package & Signed APT Repo (`LFX-051`)

- [ ] **Package Structure & Lint**:
  - Verify `dpkg --info` and `lintian` checks on generated `.deb` package.
  - Verify `Depends:` declares `ffmpeg` (and Java 25 runtime or bundled JRE).
- [ ] **Clean Ubuntu/Debian Container Install**:
  - Add GPG signing key + APT source list, run `apt-get update && sudo apt-get install -y locaflix-server`.
  - Verify unprivileged `locaflix` system user created, files installed under `/opt/locaflix/`, launcher at `/usr/bin/locaflix-server`, config at `/etc/locaflix/application.yml` (`0640` permissions), and `systemd` unit `/lib/systemd/system/locaflix.service` enabled.
- [ ] **Systemd & Upgrade Check**:
  - Verify `systemctl start/status/restart locaflix` reaches `/api/v1/health` `200 UP`.
  - Verify `apt-get upgrade` preserves `/etc/locaflix/application.yml` (marked as `conffile`) and `/var/lib/locaflix/locaflix.db`.
  - Verify `apt-get remove` preserves user data while `apt-get purge` cleans config/state cleanly.

---

## Track 4 — Standalone `wget` Release Bundles & Verified One-Line Installer (`LFX-052`)

- [ ] **Static Shell Audit**: Run `shellcheck` on `packaging/scripts/install.sh` (POSIX `/bin/sh` strict compliance, zero warnings).
- [ ] **Checksums & Tamper Rejection**:
  - Verify `SHA256SUMS.txt` matches every published archive (`linux-amd64.tar.gz`, `linux-arm64.tar.gz`, `macos-arm64.tar.gz`, `windows-amd64.zip`).
  - **Negative Test**: Tamper with 1 byte of a downloaded archive — verify `install.sh` aborts immediately with a non-zero exit code and does **not** extract or execute the archive.
- [ ] **Cross-OS Clean Install**:
  - Run `wget -qO- <url>/install.sh | sh` in clean Linux (Debian/Alpine/Ubuntu) and macOS temp environments.
  - Verify installer prints clear remediation messages if Java 25 or FFmpeg is missing instead of cryptic stack traces.

---

## Track 5 — Hostile Host Environment Diagnostics (All Channels)

- [ ] **Port `8080` Already In Use**: Start another process on `:8080`, then launch Locaflix — verify clear, actionable startup error suggesting `LOCAFLIX_PORT`.
- [ ] **Missing `ffmpeg` / `ffprobe` on `PATH`**: Start server without FFmpeg installed — verify server still boots, Direct Play still functions, and Admin System Telemetry clearly flags missing FFmpeg binary.
- [ ] **Read-Only Data Directory**: Point `LOCAFLIX_DB_PATH` to an unwritable path — verify immediate, readable permission error.
- [ ] **In-Place Upgrade Continuity (`v0.1.0` → `v0.2.0`)**: Upgrade an active installation containing admin settings, SSO identities, invite links, users, and watch progress — verify 100% zero-downtime data preservation.

---

## Deliverables
- **Packaging & Upgrade Acceptance Report** across Docker, Homebrew, APT/Debian, and `wget` channels, feeding directly into Phase 12 release automation.
