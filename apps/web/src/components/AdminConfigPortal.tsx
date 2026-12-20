import { useEffect, useState, type FormEvent, type ReactElement } from 'react';
import {
  useAdminConfig,
  useAdminSystemInfo,
  useAuthStore,
  useClearAdminCache,
  useResetAdminConfig,
  useUpdateAdminConfig,
  type AdminServerConfigDto,
  type AdminServerConfigUpdateRequest,
  type LocaflixApiClient,
} from '@locaflix/core-sdk';
import {
  AlertTriangle,
  CheckCircle2,
  Cpu,
  FolderOpen,
  HardDrive,
  Loader2,
  Lock,
  Network,
  RotateCcw,
  Save,
  ShieldAlert,
  ShieldCheck,
  Trash2,
  Users,
} from 'lucide-react';
import { AdminUsersAndInvitesPanel } from './AdminUsersAndInvitesPanel.js';

export interface AdminConfigPortalProps {
  apiClient: LocaflixApiClient;
}

const HW_ACCEL_MODES: ReadonlyArray<{ value: string; label: string }> = [
  { value: 'auto', label: 'Auto-Detect (GPU if operational, else libx264)' },
  { value: 'h264_nvenc', label: 'NVIDIA NVENC (h264_nvenc)' },
  { value: 'h264_qsv', label: 'Intel Quick Sync (h264_qsv)' },
  { value: 'h264_amf', label: 'AMD AMF (h264_amf)' },
  { value: 'h264_videotoolbox', label: 'Apple VideoToolbox (h264_videotoolbox)' },
  { value: 'h264_vaapi', label: 'Linux VA-API (h264_vaapi)' },
  { value: 'libx264', label: 'CPU Software (libx264)' },
];

function formatBytes(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) {
    return '0 B';
  }
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  let idx = 0;
  let value = bytes;
  while (value >= 1024 && idx < units.length - 1) {
    value /= 1024;
    idx++;
  }
  return `${value >= 10 || idx === 0 ? Math.round(value) : value.toFixed(1)} ${units[idx]}`;
}

function toDraftForm(config: AdminServerConfigDto): AdminFormState {
  return {
    serverName: config.serverName,
    libraryPathsText: config.libraryPaths.join('\n'),
    scratchDir: config.scratchDir,
    directPlayChunkBytes: config.directPlayChunkBytes,
    watchEnabled: config.watchEnabled,
    scanBatchSize: config.scanBatchSize,
    tmdbBaseUrl: config.tmdbBaseUrl,
    ffmpegBinary: config.ffmpegBinary,
    hardwareAccelerationMode: config.hardwareAccelerationMode,
    segmentDurationSeconds: config.segmentDurationSeconds,
    idleTimeoutSeconds: config.idleTimeoutSeconds,
    segmentWaitTimeoutMs: config.segmentWaitTimeoutMs,
    seekAheadThresholdSegments: config.seekAheadThresholdSegments,
    mdnsEnabled: config.mdnsEnabled,
    mdnsServiceName: config.mdnsServiceName,
    localServerUrl: config.localServerUrl,
    remoteServerUrl: config.remoteServerUrl,
    allowedOriginsText: config.allowedOrigins.join('\n'),
    jwtExpirationSeconds: config.jwtExpirationSeconds,
    refreshExpirationSeconds: config.refreshExpirationSeconds,
    streamTokenExpirationSeconds: config.streamTokenExpirationSeconds,
    loginRateLimitMaxAttempts: config.loginRateLimitMaxAttempts,
    loginRateLimitWindowSeconds: config.loginRateLimitWindowSeconds,
  };
}

interface AdminFormState {
  serverName: string;
  libraryPathsText: string;
  scratchDir: string;
  directPlayChunkBytes: number;
  watchEnabled: boolean;
  scanBatchSize: number;
  tmdbBaseUrl: string;
  ffmpegBinary: string;
  hardwareAccelerationMode: string;
  segmentDurationSeconds: number;
  idleTimeoutSeconds: number;
  segmentWaitTimeoutMs: number;
  seekAheadThresholdSegments: number;
  mdnsEnabled: boolean;
  mdnsServiceName: string;
  localServerUrl: string;
  remoteServerUrl: string;
  allowedOriginsText: string;
  jwtExpirationSeconds: number;
  refreshExpirationSeconds: number;
  streamTokenExpirationSeconds: number;
  loginRateLimitMaxAttempts: number;
  loginRateLimitWindowSeconds: number;
}

export function AdminConfigPortal({ apiClient }: AdminConfigPortalProps): ReactElement {
  const user = useAuthStore((s) => s.user);
  const isAdmin = user?.role === 'ADMIN';

  const configQuery = useAdminConfig(apiClient, isAdmin);
  const systemInfoQuery = useAdminSystemInfo(apiClient, isAdmin);
  const updateMutation = useUpdateAdminConfig(apiClient);
  const resetMutation = useResetAdminConfig(apiClient);
  const clearCacheMutation = useClearAdminCache(apiClient);
  const [portalSection, setPortalSection] = useState<'config' | 'users'>('config');

  const [form, setForm] = useState<AdminFormState | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    if (configQuery.data) {
      setForm(toDraftForm(configQuery.data));
    }
  }, [configQuery.data]);

  if (!isAdmin) {
    return (
      <div
        role="alert"
        data-testid="admin-access-denied"
        className="flex flex-col items-center justify-center rounded-xl border border-red-500/40 bg-red-950/30 p-8 text-center"
      >
        <ShieldAlert className="h-10 w-10 text-red-400" aria-hidden="true" />
        <h3 className="mt-3 text-base font-bold text-white">Administrator Access Required</h3>
        <p className="mt-1 max-w-md text-xs text-slate-300">
          Server configuration and system maintenance controls are restricted exclusively to server administrators.
        </p>
      </div>
    );
  }

  async function handleSave(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (!form) {
      return;
    }
    setStatusMessage(null);
    setErrorMessage(null);

    const payload: AdminServerConfigUpdateRequest = {
      serverName: form.serverName.trim(),
      libraryPaths: form.libraryPathsText
        .split(/\r?\n/)
        .map((line) => line.trim())
        .filter((line) => line.length > 0),
      scratchDir: form.scratchDir.trim(),
      directPlayChunkBytes: form.directPlayChunkBytes,
      watchEnabled: form.watchEnabled,
      scanBatchSize: form.scanBatchSize,
      tmdbBaseUrl: form.tmdbBaseUrl.trim(),
      ffmpegBinary: form.ffmpegBinary.trim(),
      hardwareAccelerationMode: form.hardwareAccelerationMode,
      segmentDurationSeconds: form.segmentDurationSeconds,
      idleTimeoutSeconds: form.idleTimeoutSeconds,
      segmentWaitTimeoutMs: form.segmentWaitTimeoutMs,
      seekAheadThresholdSegments: form.seekAheadThresholdSegments,
      mdnsEnabled: form.mdnsEnabled,
      mdnsServiceName: form.mdnsServiceName.trim(),
      localServerUrl: form.localServerUrl.trim(),
      remoteServerUrl: form.remoteServerUrl.trim(),
      allowedOrigins: form.allowedOriginsText
        .split(/\r?\n/)
        .map((line) => line.trim())
        .filter((line) => line.length > 0),
      jwtExpirationSeconds: form.jwtExpirationSeconds,
      refreshExpirationSeconds: form.refreshExpirationSeconds,
      streamTokenExpirationSeconds: form.streamTokenExpirationSeconds,
      loginRateLimitMaxAttempts: form.loginRateLimitMaxAttempts,
      loginRateLimitWindowSeconds: form.loginRateLimitWindowSeconds,
    };

    try {
      const saved = await updateMutation.mutateAsync(payload);
      setForm(toDraftForm(saved));
      setStatusMessage('Server configuration saved and persisted to SQLite.');
    } catch (err: unknown) {
      setErrorMessage(err instanceof Error ? err.message : 'Failed to save server configuration.');
    }
  }

  async function handleReset(): Promise<void> {
    setStatusMessage(null);
    setErrorMessage(null);
    try {
      const defaults = await resetMutation.mutateAsync();
      setForm(toDraftForm(defaults));
      setStatusMessage('Server configuration reset to startup defaults.');
    } catch (err: unknown) {
      setErrorMessage(err instanceof Error ? err.message : 'Failed to reset server configuration.');
    }
  }

  async function handleClearCache(): Promise<void> {
    setStatusMessage(null);
    setErrorMessage(null);
    try {
      const result = await clearCacheMutation.mutateAsync();
      setStatusMessage(
        `Cleared ${result.deletedFiles} cached files (${formatBytes(result.reclaimedBytes)} reclaimed).`,
      );
    } catch (err: unknown) {
      setErrorMessage(err instanceof Error ? err.message : 'Failed to clear cache.');
    }
  }

  if (configQuery.isLoading || !form) {
    return (
      <div className="flex items-center justify-center gap-2 py-12 text-sm text-slate-400">
        <Loader2 className="h-5 w-5 animate-spin text-red-500" aria-hidden="true" />
        <span>Loading server configuration…</span>
      </div>
    );
  }

  if (configQuery.isError) {
    return (
      <div role="alert" className="rounded-xl border border-red-500/40 bg-red-950/40 p-4 text-sm text-red-200">
        Unable to load server configuration. Verify your administrator session.
      </div>
    );
  }

  const sysInfo = systemInfoQuery.data;
  const config = configQuery.data;

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-amber-500/30 bg-amber-500/10 p-4">
        <div className="flex items-center gap-2.5">
          <ShieldCheck className="h-5 w-5 text-amber-400" aria-hidden="true" />
          <div>
            <h3 className="text-sm font-bold text-white">Server Administration Portal</h3>
            <p className="text-xs text-amber-200/80">
              Admin-only controls for all Locaflix server settings, hardware transcoding, and cache maintenance.
            </p>
          </div>
        </div>
        {config?.hasPersistedOverrides && (
          <span
            data-testid="admin-overrides-badge"
            className="rounded-full bg-amber-500/20 px-2.5 py-1 text-[11px] font-semibold text-amber-200 ring-1 ring-amber-400/40"
          >
            Custom Overrides Active
          </span>
        )}
      </div>

      {/* Portal Sub-Navigation: Server Settings vs Users & Invites */}
      <div className="flex gap-2 border-b border-white/10 pb-3" role="tablist" aria-label="Admin Portal Sections">
        <button
          type="button"
          role="tab"
          aria-selected={portalSection === 'config'}
          data-testid="admin-tab-server-settings"
          onClick={() => setPortalSection('config')}
          className={
            portalSection === 'config'
              ? 'inline-flex items-center gap-2 rounded-lg bg-white/15 px-3.5 py-2 text-xs font-semibold text-white'
              : 'inline-flex items-center gap-2 rounded-lg bg-white/5 px-3.5 py-2 text-xs font-medium text-slate-400 hover:text-white'
          }
        >
          <ShieldCheck className="h-3.5 w-3.5" aria-hidden="true" />
          Server Settings &amp; Telemetry
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={portalSection === 'users'}
          data-testid="admin-tab-users-invites"
          onClick={() => setPortalSection('users')}
          className={
            portalSection === 'users'
              ? 'inline-flex items-center gap-2 rounded-lg bg-white/15 px-3.5 py-2 text-xs font-semibold text-white'
              : 'inline-flex items-center gap-2 rounded-lg bg-white/5 px-3.5 py-2 text-xs font-medium text-slate-400 hover:text-white'
          }
        >
          <Users className="h-3.5 w-3.5" aria-hidden="true" />
          Users &amp; Invite Links
        </button>
      </div>

      {portalSection === 'users' ? (
        <AdminUsersAndInvitesPanel apiClient={apiClient} />
      ) : (
        <div className="space-y-6">

      {/* System Telemetry & Maintenance */}
      {sysInfo && (
        <section className="space-y-3 rounded-xl border border-white/10 bg-white/[0.03] p-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <HardDrive className="h-4 w-4 text-red-400" aria-hidden="true" />
              <h4 className="text-xs font-bold uppercase tracking-wider text-slate-200">
                System Telemetry &amp; Cache
              </h4>
            </div>
            <button
              type="button"
              onClick={() => void handleClearCache()}
              disabled={clearCacheMutation.isPending}
              className="inline-flex items-center gap-1.5 rounded-lg border border-white/15 bg-white/5 px-3 py-1.5 text-xs font-semibold text-slate-200 transition hover:border-red-500/50 hover:bg-red-600/20 disabled:opacity-50"
            >
              {clearCacheMutation.isPending ? (
                <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
              ) : (
                <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
              )}
              <span>Clear Cache</span>
            </button>
          </div>

          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            <div className="rounded-lg bg-black/30 p-3">
              <p className="text-[11px] text-slate-400">Runtime</p>
              <p data-testid="admin-java-version" className="mt-0.5 font-mono text-xs font-semibold text-white">
                Java {sysInfo.javaVersion}
              </p>
              <p className="text-[10px] text-slate-400">
                {sysInfo.osName} ({sysInfo.osArch})
              </p>
            </div>
            <div className="rounded-lg bg-black/30 p-3">
              <p className="text-[11px] text-slate-400">Active Encoder</p>
              <p data-testid="admin-active-encoder" className="mt-0.5 font-mono text-xs font-semibold text-emerald-400">
                {sysInfo.activeEncoder}
              </p>
              <p className="text-[10px] text-slate-400">
                {sysInfo.activeTranscodeSessions} active sessions
              </p>
            </div>
            <div className="rounded-lg bg-black/30 p-3">
              <p className="text-[11px] text-slate-400">Library &amp; Users</p>
              <p className="mt-0.5 font-mono text-xs font-semibold text-white">
                {sysInfo.totalMediaItems} items
              </p>
              <p className="text-[10px] text-slate-400">{sysInfo.totalUsers} accounts</p>
            </div>
            <div className="rounded-lg bg-black/30 p-3">
              <p className="text-[11px] text-slate-400">Scratch / Cache</p>
              <p className="mt-0.5 font-mono text-xs font-semibold text-white">
                {formatBytes(sysInfo.scratchBytesUsed)}
              </p>
              <p className="text-[10px] text-slate-400">
                Art {formatBytes(sysInfo.artworkCacheBytesUsed)} · VTT {formatBytes(sysInfo.storyboardCacheBytesUsed)}
              </p>
            </div>
          </div>
        </section>
      )}

      {statusMessage && (
        <div
          role="status"
          className="flex items-center gap-2 rounded-lg border border-emerald-500/30 bg-emerald-950/40 px-3 py-2 text-xs text-emerald-200"
        >
          <CheckCircle2 className="h-4 w-4 shrink-0 text-emerald-400" aria-hidden="true" />
          <span>{statusMessage}</span>
        </div>
      )}

      {errorMessage && (
        <div
          role="alert"
          className="flex items-center gap-2 rounded-lg border border-red-500/40 bg-red-950/40 px-3 py-2 text-xs text-red-200"
        >
          <AlertTriangle className="h-4 w-4 shrink-0 text-red-400" aria-hidden="true" />
          <span>{errorMessage}</span>
        </div>
      )}

      {/* Configuration Form */}
      <form onSubmit={(e) => void handleSave(e)} className="space-y-5">
        {/* Section 1: Media Libraries & Scanning */}
        <section className="space-y-4 rounded-xl border border-white/10 bg-white/[0.03] p-4">
          <div className="flex items-center gap-2">
            <FolderOpen className="h-4 w-4 text-red-400" aria-hidden="true" />
            <h4 className="text-xs font-bold uppercase tracking-wider text-slate-200">
              General &amp; Media Libraries
            </h4>
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label htmlFor="admin-server-name" className="block text-xs font-medium text-slate-300">
                Server Name
              </label>
              <input
                id="admin-server-name"
                type="text"
                required
                value={form.serverName}
                onChange={(e) => setForm({ ...form, serverName: e.target.value })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 text-sm text-white focus:border-red-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="admin-scratch-dir" className="block text-xs font-medium text-slate-300">
                Scratch &amp; Cache Directory
              </label>
              <input
                id="admin-scratch-dir"
                type="text"
                required
                value={form.scratchDir}
                onChange={(e) => setForm({ ...form, scratchDir: e.target.value })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>
          </div>

          <div>
            <label htmlFor="admin-library-paths" className="block text-xs font-medium text-slate-300">
              Media Library Root Paths (one per line)
            </label>
            <textarea
              id="admin-library-paths"
              rows={3}
              value={form.libraryPathsText}
              onChange={(e) => setForm({ ...form, libraryPathsText: e.target.value })}
              className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-2 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <div>
              <label htmlFor="admin-chunk-bytes" className="block text-xs font-medium text-slate-300">
                Direct Play Chunk (bytes)
              </label>
              <input
                id="admin-chunk-bytes"
                type="number"
                min={65536}
                max={33554432}
                value={form.directPlayChunkBytes}
                onChange={(e) => setForm({ ...form, directPlayChunkBytes: Number(e.target.value) })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="admin-scan-batch" className="block text-xs font-medium text-slate-300">
                Scan Batch Size
              </label>
              <input
                id="admin-scan-batch"
                type="number"
                min={1}
                max={500}
                value={form.scanBatchSize}
                onChange={(e) => setForm({ ...form, scanBatchSize: Number(e.target.value) })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>

            <div className="flex items-end pb-1">
              <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-medium text-slate-200">
                <input
                  type="checkbox"
                  checked={form.watchEnabled}
                  onChange={(e) => setForm({ ...form, watchEnabled: e.target.checked })}
                  className="h-4 w-4 accent-red-600"
                />
                <span>Live Folder Watcher</span>
              </label>
            </div>
          </div>
        </section>

        {/* Section 2: Transcoding & Hardware Acceleration */}
        <section className="space-y-4 rounded-xl border border-white/10 bg-white/[0.03] p-4">
          <div className="flex items-center gap-2">
            <Cpu className="h-4 w-4 text-red-400" aria-hidden="true" />
            <h4 className="text-xs font-bold uppercase tracking-wider text-slate-200">
              Transcoding &amp; Hardware Acceleration
            </h4>
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label htmlFor="admin-ffmpeg-bin" className="block text-xs font-medium text-slate-300">
                FFmpeg Binary Path
              </label>
              <input
                id="admin-ffmpeg-bin"
                type="text"
                required
                value={form.ffmpegBinary}
                onChange={(e) => setForm({ ...form, ffmpegBinary: e.target.value })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="admin-hw-accel" className="block text-xs font-medium text-slate-300">
                Hardware Acceleration Mode
              </label>
              <select
                id="admin-hw-accel"
                value={form.hardwareAccelerationMode}
                onChange={(e) => setForm({ ...form, hardwareAccelerationMode: e.target.value })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 text-xs text-white focus:border-red-500 focus:outline-none"
              >
                {HW_ACCEL_MODES.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <div>
              <label htmlFor="admin-segment-sec" className="block text-xs font-medium text-slate-300">
                HLS Segment (sec)
              </label>
              <input
                id="admin-segment-sec"
                type="number"
                step="0.5"
                min={1}
                max={15}
                value={form.segmentDurationSeconds}
                onChange={(e) => setForm({ ...form, segmentDurationSeconds: Number(e.target.value) })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="admin-idle-timeout" className="block text-xs font-medium text-slate-300">
                Idle Reaper Timeout (sec)
              </label>
              <input
                id="admin-idle-timeout"
                type="number"
                min={10}
                max={3600}
                value={form.idleTimeoutSeconds}
                onChange={(e) => setForm({ ...form, idleTimeoutSeconds: Number(e.target.value) })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="admin-wait-timeout" className="block text-xs font-medium text-slate-300">
                Segment Wait (ms)
              </label>
              <input
                id="admin-wait-timeout"
                type="number"
                min={500}
                max={120000}
                value={form.segmentWaitTimeoutMs}
                onChange={(e) => setForm({ ...form, segmentWaitTimeoutMs: Number(e.target.value) })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>
          </div>
        </section>

        {/* Section 3: Networking & Discovery */}
        <section className="space-y-4 rounded-xl border border-white/10 bg-white/[0.03] p-4">
          <div className="flex items-center gap-2">
            <Network className="h-4 w-4 text-red-400" aria-hidden="true" />
            <h4 className="text-xs font-bold uppercase tracking-wider text-slate-200">
              Networking &amp; Local Discovery
            </h4>
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label htmlFor="admin-local-url" className="block text-xs font-medium text-slate-300">
                Advertised Local LAN URL
              </label>
              <input
                id="admin-local-url"
                type="text"
                required
                value={form.localServerUrl}
                onChange={(e) => setForm({ ...form, localServerUrl: e.target.value })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="admin-remote-url" className="block text-xs font-medium text-slate-300">
                Advertised Remote WAN URL
              </label>
              <input
                id="admin-remote-url"
                type="text"
                value={form.remoteServerUrl}
                onChange={(e) => setForm({ ...form, remoteServerUrl: e.target.value })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label htmlFor="admin-mdns-name" className="block text-xs font-medium text-slate-300">
                mDNS / Bonjour Service Name
              </label>
              <input
                id="admin-mdns-name"
                type="text"
                required
                value={form.mdnsServiceName}
                onChange={(e) => setForm({ ...form, mdnsServiceName: e.target.value })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>

            <div className="flex items-end pb-1">
              <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-medium text-slate-200">
                <input
                  type="checkbox"
                  checked={form.mdnsEnabled}
                  onChange={(e) => setForm({ ...form, mdnsEnabled: e.target.checked })}
                  className="h-4 w-4 accent-red-600"
                />
                <span>Enable mDNS LAN Broadcast</span>
              </label>
            </div>
          </div>

          <div>
            <label htmlFor="admin-allowed-origins" className="block text-xs font-medium text-slate-300">
              Allowed CORS Origins (one per line)
            </label>
            <textarea
              id="admin-allowed-origins"
              rows={2}
              value={form.allowedOriginsText}
              onChange={(e) => setForm({ ...form, allowedOriginsText: e.target.value })}
              className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-2 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
            />
          </div>
        </section>

        {/* Section 4: Security & Rate Limiting */}
        <section className="space-y-4 rounded-xl border border-white/10 bg-white/[0.03] p-4">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Lock className="h-4 w-4 text-red-400" aria-hidden="true" />
              <h4 className="text-xs font-bold uppercase tracking-wider text-slate-200">
                Security &amp; Rate Limiting
              </h4>
            </div>
            <span
              data-testid="admin-jwt-secret-masked"
              className="font-mono text-[11px] text-slate-400"
            >
              JWT Secret: {config?.jwtSecretMasked ?? '********'}
            </span>
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <div>
              <label htmlFor="admin-jwt-ttl" className="block text-xs font-medium text-slate-300">
                Access JWT TTL (sec)
              </label>
              <input
                id="admin-jwt-ttl"
                type="number"
                min={60}
                value={form.jwtExpirationSeconds}
                onChange={(e) => setForm({ ...form, jwtExpirationSeconds: Number(e.target.value) })}
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="admin-rate-max" className="block text-xs font-medium text-slate-300">
                Max Login Attempts
              </label>
              <input
                id="admin-rate-max"
                type="number"
                min={1}
                max={1000}
                value={form.loginRateLimitMaxAttempts}
                onChange={(e) =>
                  setForm({ ...form, loginRateLimitMaxAttempts: Number(e.target.value) })
                }
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="admin-rate-window" className="block text-xs font-medium text-slate-300">
                Rate Limit Window (sec)
              </label>
              <input
                id="admin-rate-window"
                type="number"
                min={1}
                max={3600}
                value={form.loginRateLimitWindowSeconds}
                onChange={(e) =>
                  setForm({ ...form, loginRateLimitWindowSeconds: Number(e.target.value) })
                }
                className="mt-1 w-full rounded-lg border border-white/15 bg-[#0a0a0f] px-3 py-1.5 font-mono text-xs text-white focus:border-red-500 focus:outline-none"
              />
            </div>
          </div>
        </section>

        {/* Actions */}
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-white/10 pt-4">
          <button
            type="button"
            onClick={() => void handleReset()}
            disabled={resetMutation.isPending}
            className="inline-flex items-center gap-1.5 rounded-lg border border-white/15 bg-white/5 px-3.5 py-2 text-xs font-semibold text-slate-300 transition hover:bg-white/10 hover:text-white disabled:opacity-50"
          >
            {resetMutation.isPending ? (
              <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
            ) : (
              <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
            )}
            <span>Reset to Startup Defaults</span>
          </button>

          <button
            type="submit"
            disabled={updateMutation.isPending}
            className="inline-flex items-center gap-2 rounded-lg bg-red-600 px-5 py-2 text-sm font-semibold text-white transition hover:bg-red-500 disabled:opacity-50"
          >
            {updateMutation.isPending ? (
              <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
            ) : (
              <Save className="h-4 w-4" aria-hidden="true" />
            )}
            <span>Save Server Configuration</span>
          </button>
        </div>
      </form>
        </div>
      )}
    </div>
  );
}
