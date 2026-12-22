# Locaflix — Test Plans Suite (Prioritized)

This directory contains the **7 prioritized test plans** for Locaflix, ordered using the **Household & Daily Viewer First** strategy (`1` = highest priority, `7` = lowest priority).

| Priority | Plan | Focus | Target Phases |
| :---: | :--- | :--- | :--- |
| **1** | [1-media-compatibility-matrix-test-plan.md](./1-media-compatibility-matrix-test-plan.md) | Video/audio codecs, HDR10/Dolby Vision, containers, RTL/international subtitles & messy library naming across all 5 platforms | Core Engine (`Phases 1, 3, 5–8`) |
| **2** | [2-usability-test-plan.md](./2-usability-test-plan.md) | 8-track adversarial UX testing across Desktop & Mobile Chrome, hover previews, scrubber, subtitles, RBAC & Admin Portal | Web & Core UX (`Phases 5–9`) |
| **3** | [3-hybrid-network-failover-test-plan.md](./3-hybrid-network-failover-test-plan.md) | LAN mDNS ↔ WAN Tunnel failover, Wi-Fi/5G handoff, network throttling, FFmpeg/server crash recovery & SQLite backup/restore | Networking & Resilience (`Phases 1–10`) |
| **4** | [4-security-pentest-plan.md](./4-security-pentest-plan.md) | 9-domain security & OWASP Agentic pen-test (Auth, OIDC SSO, Invites, RBAC, FFmpeg/XXE/SSRF, CORS/PNA, Agentic attacks) | Security & Governance (`Phases 2, 6, 9, 10`) |
| **5** | [5-performance-load-soak-test-plan.md](./5-performance-load-soak-test-plan.md) | TTFF/seek latency, multi-room 4K concurrency ceilings, JVM/Hls.js memory soak, SQLite WAL growth & scratch disk exhaustion | Scale & 24/7 Stability (`Phases 3, 10`) |
| **6** | [6-cross-device-store-compliance-test-plan.md](./6-cross-device-store-compliance-test-plan.md) | Cross-browser quirks, iOS/tvOS App Store & Android/Android TV Google Play review compliance | Store Releases (`Phase 11`) |
| **7** | [7-deployment-packaging-upgrade-test-plan.md](./7-deployment-packaging-upgrade-test-plan.md) | Clean-host installs & in-place upgrades for Docker, Cloudflare Tunnel, Caddy, Homebrew, `.deb`/APT & `wget` | Packaging & Distribution (`Phases 10, 12`) |
