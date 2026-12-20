import { useEffect, useState, type FormEvent, type ReactElement } from 'react';
import {
  useAuthStore,
  useConnectionStore,
  usePreferencesStore,
  useServerHealth,
  type LocaflixApiClient,
  type QualityOption,
} from '@locaflix/core-sdk';
import {
  CheckCircle2,
  Cpu,
  Film,
  Globe,
  Info,
  Loader2,
  RefreshCw,
  RotateCcw,
  Server,
  ShieldCheck,
  SlidersHorizontal,
  X,
  Zap,
} from 'lucide-react';
import { cn } from '../lib/cn.js';
import { webStorageAdapter } from '../lib/webStorage.js';

export const WEB_APP_VERSION = '0.1.0';
export const LOCAFLIX_CREATOR = 'Tal Carmi';
export const LOCAFLIX_COPYRIGHT = '© 2026 Locaflix by Tal Carmi. All rights reserved.';

export type SettingsTab = 'playback' | 'connection' | 'about' | 'admin';

export interface SettingsAndAboutModalProps {
  apiClient: LocaflixApiClient;
  initialTab?: SettingsTab;
  adminPanel?: ReactElement;
  onClose: () => void;
}

const QUALITY_OPTIONS: ReadonlyArray<{ value: QualityOption; label: string; description: string }> = [
  {
    value: 'original',
    label: 'Original (Direct Play)',
    description: 'Zero-transcode native quality whenever supported by your browser.',
  },
  {
    value: 'auto',
    label: 'Auto (Adaptive HLS)',
    description: 'Adaptive streaming via HLS master playlist.',
  },
  {
    value: '1080p',
    label: '1080p Full HD',
    description: 'Transcode stream to 1080p H.264.',
  },
  {
    value: '720p',
    label: '720p HD',
    description: 'Bandwidth-friendly 720p HD transcode.',
  },
  {
    value: '480p',
    label: '480p SD',
    description: 'Low-bandwidth 480p mobile/WAN fallback.',
  },
];

const SUBTITLE_LANGUAGES: ReadonlyArray<{ value: string; label: string }> = [
  { value: '', label: 'Off (Manual Selection)' },
  { value: 'en', label: 'English (en)' },
  { value: 'he', label: 'Hebrew (he)' },
  { value: 'es', label: 'Spanish (es)' },
  { value: 'fr', label: 'French (fr)' },
  { value: 'de', label: 'German (de)' },
  { value: 'ja', label: 'Japanese (ja)' },
];

const OPEN_SOURCE_CREDITS: ReadonlyArray<{ name: string; role: string }> = [
  { name: 'Spring Boot 4.1 & Java 25 LTS', role: 'Virtual Threads, SQLite WAL & REST API' },
  { name: 'FFmpeg & FFprobe', role: 'Media probing, fMP4 remuxing, HLS transcoding & storyboards' },
  { name: 'React 19 & Vite', role: 'Dark-cinema web application runtime' },
  { name: 'Hls.js', role: 'Adaptive HTTP Live Streaming playback engine' },
  { name: 'TanStack Query & Zustand', role: 'Server cache synchronization & atomic UI state' },
  { name: 'Tailwind CSS & Lucide Icons', role: 'Responsive dark-first styling & iconography' },
];

export function SettingsAndAboutModal({
  apiClient,
  initialTab = 'playback',
  adminPanel,
  onClose,
}: SettingsAndAboutModalProps): ReactElement {
  const user = useAuthStore((s) => s.user);
  const isAdmin = user?.role === 'ADMIN';

  const localAddress = useConnectionStore((s) => s.localAddress);
  const remoteAddress = useConnectionStore((s) => s.remoteAddress);
  const activeBaseUrl = useConnectionStore((s) => s.activeBaseUrl);
  const connectionMode = useConnectionStore((s) => s.mode);
  const serverName = useConnectionStore((s) => s.serverName);
  const setEndpoints = useConnectionStore((s) => s.setEndpoints);
  const probeAndConnect = useConnectionStore((s) => s.probeAndConnect);

  const defaultQuality = usePreferencesStore((s) => s.defaultQuality);
  const autoPlay = usePreferencesStore((s) => s.autoPlay);
  const preferredSubtitleLanguage = usePreferencesStore((s) => s.preferredSubtitleLanguage);
  const updatePreferences = usePreferencesStore((s) => s.updatePreferences);
  const resetPreferences = usePreferencesStore((s) => s.reset);

  const [activeTab, setActiveTab] = useState<SettingsTab>(
    initialTab === 'admin' && !isAdmin ? 'playback' : initialTab,
  );
  const [lanDraft, setLanDraft] = useState(localAddress);
  const [wanDraft, setWanDraft] = useState(remoteAddress);
  const [connectionFeedback, setConnectionFeedback] = useState<string | null>(null);
  const [isProbing, setIsProbing] = useState(false);

  const healthQuery = useServerHealth(apiClient, activeTab === 'about' || activeTab === 'connection');

  useEffect(() => {
    setLanDraft(localAddress);
    setWanDraft(remoteAddress);
  }, [localAddress, remoteAddress]);

  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent): void {
      if (event.key === 'Escape') {
        onClose();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [onClose]);

  async function handleSaveEndpoints(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setConnectionFeedback(null);
    setIsProbing(true);
    try {
      await setEndpoints(
        {
          localAddress: lanDraft.trim(),
          remoteAddress: wanDraft.trim() || lanDraft.trim(),
        },
        webStorageAdapter,
      );
      const resolved = await probeAndConnect();
      void healthQuery.refetch();
      setConnectionFeedback(
        `Connected via ${resolved.mode === 'LAN' ? 'LAN Direct' : 'WAN Tunnel'} (${resolved.activeBaseUrl})`,
      );
    } catch {
      setConnectionFeedback('Unable to reach server at the configured endpoints.');
    } finally {
      setIsProbing(false);
    }
  }

  const tabs: ReadonlyArray<{
    id: SettingsTab;
    label: string;
    icon: ReactElement;
  }> = [
    {
      id: 'playback',
      label: 'Playback & Display',
      icon: <SlidersHorizontal className="h-4 w-4" aria-hidden="true" />,
    },
    {
      id: 'connection',
      label: 'Server Connection',
      icon: <Server className="h-4 w-4" aria-hidden="true" />,
    },
    ...(isAdmin && adminPanel
      ? [
          {
            id: 'admin' as const,
            label: 'Server Admin',
            icon: <ShieldCheck className="h-4 w-4 text-amber-400" aria-hidden="true" />,
          },
        ]
      : []),
    {
      id: 'about',
      label: 'About Locaflix',
      icon: <Info className="h-4 w-4" aria-hidden="true" />,
    },
  ];

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Settings and About"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-md"
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="flex max-h-[90vh] w-full max-w-4xl flex-col overflow-hidden rounded-2xl border border-white/15 bg-[#11111b] text-slate-100 shadow-2xl"
      >
        {/* Header */}
        <div className="flex items-center justify-between border-b border-white/10 px-6 py-4">
          <div className="flex items-center gap-2.5">
            <Film className="h-5 w-5 text-red-500" aria-hidden="true" />
            <div>
              <h2 className="text-lg font-bold text-white">Settings &amp; Configuration Center</h2>
              <p className="text-xs text-slate-400">
                Manage playback defaults, server endpoints, and runtime information
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            aria-label="Close settings"
            className="inline-flex h-9 w-9 items-center justify-center rounded-full bg-white/10 text-slate-200 transition hover:bg-red-600 hover:text-white"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        {/* Body with sidebar navigation */}
        <div className="flex min-h-0 flex-1 flex-col md:flex-row">
          <nav
            aria-label="Settings sections"
            className="flex shrink-0 gap-1 overflow-x-auto border-b border-white/10 bg-[#0d0d16] p-3 md:w-56 md:flex-col md:border-b-0 md:border-r"
          >
            {tabs.map((tab) => (
              <button
                key={tab.id}
                type="button"
                role="tab"
                aria-selected={activeTab === tab.id}
                onClick={() => setActiveTab(tab.id)}
                className={cn(
                  'inline-flex shrink-0 items-center gap-2.5 rounded-lg px-3 py-2.5 text-left text-sm font-medium transition',
                  activeTab === tab.id
                    ? 'bg-red-600/20 text-white ring-1 ring-red-500/40'
                    : 'text-slate-400 hover:bg-white/5 hover:text-slate-100',
                )}
              >
                {tab.icon}
                <span>{tab.label}</span>
              </button>
            ))}
          </nav>

          <div className="flex-1 overflow-y-auto p-6">
            {/* TAB 1: Playback & Display */}
            {activeTab === 'playback' && (
              <div className="space-y-6">
                <div>
                  <h3 className="text-base font-bold text-white">Playback Preferences</h3>
                  <p className="mt-1 text-xs text-slate-400">
                    Saved locally on this device and applied automatically when you start a video.
                  </p>
                </div>

                {/* Auto-play toggle */}
                <div className="flex items-center justify-between gap-4 rounded-xl border border-white/10 bg-white/[0.03] p-4">
                  <div>
                    <p className="text-sm font-semibold text-white">Auto-play videos on open</p>
                    <p className="mt-0.5 text-xs text-slate-400">
                      Start playback immediately when selecting a movie or episode.
                    </p>
                  </div>
                  <button
                    type="button"
                    role="switch"
                    aria-checked={autoPlay}
                    aria-label="Auto-play videos on open"
                    onClick={() => {
                      void updatePreferences({ autoPlay: !autoPlay }, webStorageAdapter);
                    }}
                    className={cn(
                      'relative inline-flex h-6 w-11 shrink-0 items-center rounded-full transition',
                      autoPlay ? 'bg-red-600' : 'bg-white/20',
                    )}
                  >
                    <span
                      className={cn(
                        'inline-block h-4 w-4 transform rounded-full bg-white transition',
                        autoPlay ? 'translate-x-6' : 'translate-x-1',
                      )}
                    />
                  </button>
                </div>

                {/* Default quality */}
                <div className="space-y-2 rounded-xl border border-white/10 bg-white/[0.03] p-4">
                  <label htmlFor="pref-default-quality" className="block text-sm font-semibold text-white">
                    Default Streaming Quality
                  </label>
                  <select
                    id="pref-default-quality"
                    aria-label="Default streaming quality"
                    value={defaultQuality}
                    onChange={(e) => {
                      void updatePreferences(
                        { defaultQuality: e.target.value as QualityOption },
                        webStorageAdapter,
                      );
                    }}
                    className="w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-2 text-sm text-white focus:border-red-500 focus:outline-none"
                  >
                    {QUALITY_OPTIONS.map((opt) => (
                      <option key={opt.value} value={opt.value}>
                        {opt.label}
                      </option>
                    ))}
                  </select>
                  <p className="text-xs text-slate-400">
                    {QUALITY_OPTIONS.find((opt) => opt.value === defaultQuality)?.description}
                  </p>
                </div>

                {/* Preferred subtitle language */}
                <div className="space-y-2 rounded-xl border border-white/10 bg-white/[0.03] p-4">
                  <label htmlFor="pref-subtitle-lang" className="block text-sm font-semibold text-white">
                    Preferred Subtitle Language
                  </label>
                  <select
                    id="pref-subtitle-lang"
                    aria-label="Preferred subtitle language"
                    value={preferredSubtitleLanguage ?? ''}
                    onChange={(e) => {
                      void updatePreferences(
                        { preferredSubtitleLanguage: e.target.value || null },
                        webStorageAdapter,
                      );
                    }}
                    className="w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-2 text-sm text-white focus:border-red-500 focus:outline-none"
                  >
                    {SUBTITLE_LANGUAGES.map((lang) => (
                      <option key={lang.value || 'off'} value={lang.value}>
                        {lang.label}
                      </option>
                    ))}
                  </select>
                  <p className="text-xs text-slate-400">
                    Automatically enables a matching WebVTT track when available for a title.
                  </p>
                </div>

                <div className="flex justify-end">
                  <button
                    type="button"
                    onClick={() => {
                      void resetPreferences(webStorageAdapter);
                    }}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-white/15 bg-white/5 px-3 py-1.5 text-xs font-semibold text-slate-300 transition hover:bg-white/10 hover:text-white"
                  >
                    <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Reset Preferences</span>
                  </button>
                </div>
              </div>
            )}

            {/* TAB 2: Server Connection */}
            {activeTab === 'connection' && (
              <div className="space-y-6">
                <div>
                  <h3 className="text-base font-bold text-white">Server Connection &amp; Account</h3>
                  <p className="mt-1 text-xs text-slate-400">
                    Locaflix probes your local LAN endpoint first (1.2s timeout) and falls back to your WAN HTTPS tunnel seamlessly.
                  </p>
                </div>

                {/* Current Status Summary */}
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                  <div className="rounded-xl border border-white/10 bg-white/[0.03] p-4">
                    <p className="text-xs font-medium uppercase tracking-wider text-slate-400">
                      Active Connection
                    </p>
                    <div className="mt-2 flex items-center gap-2">
                      {connectionMode === 'LAN' ? (
                        <Zap className="h-4 w-4 text-emerald-400" aria-hidden="true" />
                      ) : (
                        <Globe className="h-4 w-4 text-amber-400" aria-hidden="true" />
                      )}
                      <span className="text-sm font-bold text-white">
                        {connectionMode === 'LAN'
                          ? 'LAN Direct'
                          : connectionMode === 'WAN'
                            ? 'WAN Tunnel'
                            : 'Probing…'}
                      </span>
                    </div>
                    <p className="mt-1 truncate font-mono text-xs text-slate-400">{activeBaseUrl}</p>
                    {serverName && (
                      <p className="mt-1 text-xs text-slate-300">Server: {serverName}</p>
                    )}
                  </div>

                  <div className="rounded-xl border border-white/10 bg-white/[0.03] p-4">
                    <p className="text-xs font-medium uppercase tracking-wider text-slate-400">
                      Signed-In Profile
                    </p>
                    <p className="mt-2 text-sm font-bold text-white">
                      {user?.displayName ?? user?.username ?? 'Guest'}
                    </p>
                    <p className="mt-0.5 text-xs text-slate-400">@{user?.username ?? 'unknown'}</p>
                    <span
                      className={cn(
                        'mt-2 inline-flex rounded-full px-2 py-0.5 text-[11px] font-semibold',
                        isAdmin
                          ? 'bg-amber-500/20 text-amber-300 ring-1 ring-amber-500/40'
                          : 'bg-white/10 text-slate-300',
                      )}
                    >
                      Role: {user?.role ?? 'MEMBER'}
                    </span>
                  </div>
                </div>

                <form onSubmit={(e) => void handleSaveEndpoints(e)} className="space-y-4">
                  <div>
                    <label htmlFor="settings-lan-url" className="block text-xs font-semibold text-slate-300">
                      LAN Local URL
                    </label>
                    <input
                      id="settings-lan-url"
                      type="url"
                      value={lanDraft}
                      onChange={(e) => setLanDraft(e.target.value)}
                      placeholder="http://192.168.1.50:8080"
                      className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-2 font-mono text-sm text-white focus:border-red-500 focus:outline-none"
                    />
                  </div>

                  <div>
                    <label htmlFor="settings-wan-url" className="block text-xs font-semibold text-slate-300">
                      WAN Tunnel URL
                    </label>
                    <input
                      id="settings-wan-url"
                      type="url"
                      value={wanDraft}
                      onChange={(e) => setWanDraft(e.target.value)}
                      placeholder="https://stream.example.com"
                      className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-2 font-mono text-sm text-white focus:border-red-500 focus:outline-none"
                    />
                  </div>

                  {connectionFeedback && (
                    <div
                      role="status"
                      className="flex items-center gap-2 rounded-lg border border-emerald-500/30 bg-emerald-950/40 px-3 py-2 text-xs text-emerald-200"
                    >
                      <CheckCircle2 className="h-4 w-4 shrink-0 text-emerald-400" aria-hidden="true" />
                      <span>{connectionFeedback}</span>
                    </div>
                  )}

                  <button
                    type="submit"
                    disabled={isProbing}
                    className="inline-flex items-center gap-2 rounded-lg bg-red-600 px-4 py-2 text-sm font-semibold text-white transition hover:bg-red-500 disabled:opacity-50"
                  >
                    {isProbing ? (
                      <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                    ) : (
                      <RefreshCw className="h-4 w-4" aria-hidden="true" />
                    )}
                    <span>Save &amp; Reconnect</span>
                  </button>
                </form>
              </div>
            )}

            {/* TAB 3: Admin-Only Server Configuration Portal (LFX-032) */}
            {activeTab === 'admin' && isAdmin && adminPanel && (
              <div>{adminPanel}</div>
            )}

            {/* TAB 4: About Locaflix */}
            {activeTab === 'about' && (
              <div className="space-y-6">
                <div className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-white/10 bg-gradient-to-br from-[#1b1224] via-[#12121d] to-[#0a0a0f] p-5">
                  <div className="flex items-center gap-3">
                    <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-red-600/20 ring-1 ring-red-500/40">
                      <Film className="h-6 w-6 text-red-500" aria-hidden="true" />
                    </div>
                    <div>
                      <h3 className="text-xl font-extrabold tracking-tight text-white">
                        LOCA<span className="text-red-500">FLIX</span>
                      </h3>
                      <p className="text-xs text-slate-300">
                        Self-Hosted Private 4K Media Streaming Engine
                      </p>
                      <p data-testid="about-creator" className="mt-1 text-xs font-medium text-red-300">
                        Created by <span className="font-bold text-white">{LOCAFLIX_CREATOR}</span>
                      </p>
                    </div>
                  </div>
                  <span className="rounded-full border border-white/15 bg-white/10 px-3 py-1 font-mono text-xs font-semibold text-white">
                    Web App v{WEB_APP_VERSION}
                  </span>
                </div>

                {/* Live Version & Runtime Grid */}
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                  <div className="rounded-xl border border-white/10 bg-white/[0.03] p-4">
                    <p className="text-xs font-medium uppercase tracking-wider text-slate-400">
                      Client Application
                    </p>
                    <dl className="mt-2 space-y-1.5 text-xs">
                      <div className="flex justify-between">
                        <dt className="text-slate-400">Version</dt>
                        <dd data-testid="about-app-version" className="font-mono font-semibold text-white">
                          v{WEB_APP_VERSION}
                        </dd>
                      </div>
                      <div className="flex justify-between">
                        <dt className="text-slate-400">Platform</dt>
                        <dd className="font-mono text-slate-200">WEB (React 19 + Core SDK)</dd>
                      </div>
                      <div className="flex justify-between">
                        <dt className="text-slate-400">Network Mode</dt>
                        <dd className="font-mono text-slate-200">{connectionMode}</dd>
                      </div>
                    </dl>
                  </div>

                  <div className="rounded-xl border border-white/10 bg-white/[0.03] p-4">
                    <div className="flex items-center justify-between">
                      <p className="text-xs font-medium uppercase tracking-wider text-slate-400">
                        Connected Server
                      </p>
                      <Cpu className="h-4 w-4 text-red-400" aria-hidden="true" />
                    </div>
                    {healthQuery.isLoading ? (
                      <div className="mt-3 flex items-center gap-2 text-xs text-slate-400">
                        <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                        <span>Checking server health…</span>
                      </div>
                    ) : healthQuery.isSuccess ? (
                      <dl className="mt-2 space-y-1.5 text-xs">
                        <div className="flex justify-between">
                          <dt className="text-slate-400">Server Name</dt>
                          <dd className="font-semibold text-white">{healthQuery.data.serverName}</dd>
                        </div>
                        <div className="flex justify-between">
                          <dt className="text-slate-400">Server Version</dt>
                          <dd data-testid="about-server-version" className="font-mono font-semibold text-white">
                            v{healthQuery.data.version}
                          </dd>
                        </div>
                        <div className="flex justify-between">
                          <dt className="text-slate-400">Java 25 Virtual Threads</dt>
                          <dd className="font-mono text-emerald-400">
                            {healthQuery.data.virtualThreadsActive ? 'Active' : 'Standard'}
                          </dd>
                        </div>
                      </dl>
                    ) : (
                      <p className="mt-3 text-xs text-amber-300">
                        Server health details unavailable.
                      </p>
                    )}
                  </div>
                </div>

                {/* Open-Source Credits */}
                <div className="rounded-xl border border-white/10 bg-white/[0.03] p-4">
                  <h4 className="text-xs font-bold uppercase tracking-wider text-slate-300">
                    Open-Source Credits &amp; Architecture
                  </h4>
                  <ul className="mt-3 grid grid-cols-1 gap-2 sm:grid-cols-2">
                    {OPEN_SOURCE_CREDITS.map((credit) => (
                      <li
                        key={credit.name}
                        className="rounded-lg border border-white/5 bg-black/30 px-3 py-2"
                      >
                        <p className="text-xs font-semibold text-white">{credit.name}</p>
                        <p className="mt-0.5 text-[11px] text-slate-400">{credit.role}</p>
                      </li>
                    ))}
                  </ul>
                </div>

                {/* Copyright & License */}
                <div className="border-t border-white/10 pt-4 text-center text-xs text-slate-400">
                  <p className="font-semibold text-slate-200">{LOCAFLIX_COPYRIGHT}</p>
                  <p className="mt-1">
                    Designed for private home cinema streaming — Direct Play first, hardware-accelerated when needed.
                  </p>
                </div>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
