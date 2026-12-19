# TypeScript & React (Web, Mobile & TV) Coding Standards

These coding standards are mandatory for all TypeScript and React workspaces: `packages/core-sdk/`, `apps/web/`, `apps/mobile/`, `apps/tv/`, and `e2e/`.

---

## 1. Strict TypeScript Standards (All Workspaces)

1. **Zero `any` & Strict Mode**:
   - Inherit `tsconfig.base.json` (`strict: true`, `noUncheckedIndexedAccess: true`, `noFallthroughCasesInSwitch: true`).
   - Never use `any` or suppress errors with `@ts-ignore`. Use `unknown` with explicit type guards at untrusted I/O boundaries (JSON responses, QR payloads, WebVTT text, native bridge events).
2. **Explicit Contracts & Discriminated Unions**:
   - Define explicit `interface` / `type` contracts in `packages/core-sdk/src/types/` mirroring server Java 25 `record` DTOs 1:1.
   - Model finite states (e.g., connection status, streaming modes `DIRECT_PLAY | DIRECT_STREAM_REMUX | HLS_TRANSCODE`, pairing lifecycle) as **discriminated unions** handled by exhaustive `switch` blocks with an `assertNever(value: never): never` helper.
3. **Clean Module Hygiene**:
   - Declare explicit return types on all exported functions, SDK hooks, and API client methods.
   - Use `import type { ... }` for type-only imports (`verbatimModuleSyntax` friendly).
   - Prefer named exports over default exports (except where required by Vite/React Native entry points).
   - Replace magic numbers/header names with typed constants (`HEADER_CLIENT_PLATFORM`, `LAN_PROBE_TIMEOUT_MS = 1200`, `HEARTBEAT_INTERVAL_MS = 10_000`).

---

## 2. Monorepo Boundaries & Shared Core SDK (`packages/core-sdk`)

1. **Strict Platform Agnosticism**:
   - `packages/core-sdk` MUST remain **100% pure TypeScript** with zero dependencies on `react-dom`, browser-only DOM globals (`window`, `document`, `localStorage`), or `react-native` native modules.
   - Inject platform-specific integrations through explicit adapter interfaces (`StorageAdapter`, `MdnsDiscoveryAdapter`).
2. **Single Source of Truth**:
   - All API DTOs, client capability profiles (`WEB`, `IOS`, `ANDROID`, `ANDROID_TV`, `APPLE_TV`), LAN/WAN failover logic (`connectionManager.ts`), typed `LocaflixApiClient`, Zustand stores, TanStack Query hooks, and WebVTT/format utilities MUST live in `packages/core-sdk`.
   - Never duplicate API calls, DTO types, or playback heartbeat logic inside `apps/web`, `apps/mobile`, or `apps/tv`.

---

## 3. React 19 & Component Architecture

1. **Focused Functional Components & Custom Hooks**:
   - Write functional components only. Keep components focused on rendering and interaction; extract reusable or complex stateful orchestration into custom `use*` hooks.
   - Use React 19 idioms: accept `ref` directly as a standard prop where supported (avoid unnecessary `forwardRef` wrappers) and keep render functions 100% pure.
   - Define explicit `<ComponentName>Props` interfaces above every component.
2. **Strict `useEffect` & Resource Cleanup Discipline**:
   - Never use `useEffect` for derived state (compute derived values directly during render) or user event handlers.
   - Reserve `useEffect` strictly for external system synchronization: `<video>` / `Hls.js` / `react-native-video` lifecycle, `AbortController` network probes, keyboard or TV remote event listeners, mDNS listeners, and playback heartbeat intervals.
   - Every effect MUST return a cleanup function that destroys `Hls` instances, aborts pending fetches, unsubscribes listeners, clears timers, and flushes the final playback position on unmount.
3. **Targeted Performance Memoization**:
   - Avoid blanket `useMemo`/`useCallback` noise. Use memoization intentionally for large horizontal media rails (`FlatList` / TV focus grids), WebVTT scrub lookups, and stable callbacks passed into media player instances.

---

## 4. State Management (TanStack Query + Zustand)

1. **Server State -> TanStack Query**:
   - All remote server data (`CatalogSectionsResponse`, `MediaItem`, `SeriesDetail`, `StreamTokenResponse`, TV device polling, playback progress mutations) MUST be managed by TanStack Query.
   - Centralize query keys in typed factories (`catalogKeys.sections(filter)`, `mediaKeys.detail(id)`) so mutations invalidate the exact affected caches cleanly (e.g., playback heartbeat invalidating `Continue Watching`).
2. **Client UI State -> Zustand (Atomic Selectors)**:
   - Use Zustand strictly for client/session state (`useAuthStore`, `useConnectionStore`, `usePlayerStore`).
   - Always subscribe with **atomic selectors** (`const isPlaying = usePlayerStore((s) => s.isPlaying)`) rather than destructuring the whole store—this prevents 60fps timecode updates from re-rendering unrelated UI overlays.

---

## 5. Styling, Accessibility & Form-Factor Standards

1. **Dark-Mode First Cinematic UX**:
   - Design all screens dark-mode first (`#0a0a0f` obsidian surfaces, accessible WCAG AA contrast, clear codec/4K/HDR/LAN-WAN badges).
2. **Web (`apps/web`)**:
   - Style with Tailwind CSS utility classes (compose conditional classes via a `cn(...)` helper). Restrict inline `style` objects to dynamic computed values only (e.g., progress bar width `%`, storyboard `#xywh` sprite offsets).
   - Enforce keyboard accessibility and ARIA semantics (`role="dialog"`, `aria-modal="true"`, `aria-label` on icon-only controls, `Escape` dismissal, and documented player shortcuts `Space`/`K`, `J`/`L`, `F`, `M`).
3. **Mobile (`apps/mobile` — iOS & Android)**:
   - Respect `SafeAreaView` insets, enforce minimum `44x44pt` touch targets, support pull-to-refresh, double-tap seek gestures, Picture-in-Picture (PiP), and pause/flush heartbeat on app backgrounding (`AppState`).
4. **Living-Room TV (`apps/tv` — Android TV & Apple TV / tvOS)**:
   - Enforce **10-foot UI ergonomics**: `5%` overscan-safe margins, minimum `24sp` readable typography, zero hover/touch-only controls.
   - Use explicit `TVFocusGuideView`, `hasTVPreferredFocus`, deterministic D-pad/Siri Remote focus memory, visible high-contrast focus scaling (`1.08x` + glow ring), and `useTVEventHandler` for hardware remote keys (`playPause`, `select`, `left`, `right`, `fastForward`, `rewind`, `menu`).

---

## 6. Media Player & Hybrid Networking Security

1. **Mandatory Connection & Header Routing**: Never hardcode server URLs or bypass `LocaflixApiClient` / `connectionManager.ts`. Every API request MUST send `X-Locaflix-Client-Platform` and `X-Locaflix-Network-Mode`.
2. **Scoped Stream Tokens Only in Media URLs**: Never append the user's JWT access token to `<video src>`, `Hls.js`, `AVPlayer`, `ExoPlayer`, or `<track src>` URLs. Always request a short-lived media-scoped `?streamToken=` first.
3. **Resilient Playback Heartbeats**: Guard progress heartbeats against `NaN`, `Infinity`, or `duration <= 0`, throttle periodic updates to 10 seconds, and flush immediately on pause, seek completion, and player close.

---

## 7. Testing Standards (Vitest + RTL / RNTL + MSW + Playwright / Maestro)

1. **Naming & Structure**: Use `describe('<Target>', () => { it('should <expected> when <condition>', ...) })` with explicit `// Arrange`, `// Act`, `// Assert` blocks.
2. **User-Centric Queries**: Query elements via accessible roles, labels, and visible text (`getByRole`, `getByLabelText`, `getByText`). Use `data-testid` / `testID` only when no semantic role exists (e.g., `<video>` tags or custom TV focus cards).
3. **Deterministic Async & Network Mocking**:
   - Use **MSW (Mock Service Worker)** for API and store integration tests (`*.integration.test.ts(x)`) rather than ad-hoc global `fetch` stubs.
   - Use `vi.useFakeTimers()` for LAN 1.2s probe timeouts, 3s TV pairing polls, and 10s playback heartbeats—never use real `setTimeout` sleeps in tests.
4. **4-Tier Test Separation**:
   - `*.test.ts` (Unit): Pure TypeScript logic, parsers, formatters, capability profiles, focus math.
   - `*.test.tsx` (Component): Isolated Web (RTL) and Mobile/TV (RNTL) UI & player components.
   - `*.integration.test.ts(x)` (Integration): Multi-store + API client + MSW workflows.
   - `e2e/web/*.spec.ts` (Playwright) & `e2e/mobile-tv-maestro/*.yaml` (Maestro): Full-stack user journeys.
