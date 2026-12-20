import { useEffect, useState, type FormEvent, type ReactElement } from 'react';
import {
  LocaflixApiError,
  useAuthStore,
  useConnectionStore,
  type LocaflixApiClient,
  type SsoProviderDto,
} from '@locaflix/core-sdk';
import { ChevronDown, ChevronUp, Film, Globe, Loader2, Lock, Server, User, Zap } from 'lucide-react';
import { webStorageAdapter } from '../lib/webStorage.js';

export interface LoginViewProps {
  apiClient: LocaflixApiClient;
  onLoginSuccess?: () => void;
  onSsoSelect?: (provider: SsoProviderDto) => void;
}

export function LoginView({
  apiClient,
  onLoginSuccess,
  onSsoSelect,
}: LoginViewProps): ReactElement {
  const storedLocal = useConnectionStore((s) => s.localAddress);
  const storedRemote = useConnectionStore((s) => s.remoteAddress);
  const connectionMode = useConnectionStore((s) => s.mode);
  const setEndpoints = useConnectionStore((s) => s.setEndpoints);
  const probeAndConnect = useConnectionStore((s) => s.probeAndConnect);
  const setSession = useAuthStore((s) => s.setSession);

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [localUrl, setLocalUrl] = useState(storedLocal);
  const [remoteUrl, setRemoteUrl] = useState(storedRemote);
  const [showEndpoints, setShowEndpoints] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [ssoProviders, setSsoProviders] = useState<SsoProviderDto[]>([]);

  useEffect(() => {
    let active = true;
    async function loadProviders(): Promise<void> {
      try {
        const list = await apiClient.getSsoProviders();
        if (active && Array.isArray(list)) {
          setSsoProviders(list.filter((p) => p.enabled));
        }
      } catch {
        // Gracefully hide SSO buttons when server has no SSO or is unreachable
      }
    }
    void loadProviders();
    return () => {
      active = false;
    };
  }, [apiClient]);

  function handleSsoClick(provider: SsoProviderDto): void {
    if (onSsoSelect) {
      onSsoSelect(provider);
      return;
    }
    const redirectUri = `${window.location.origin}/auth/sso/callback`;
    const params = new URLSearchParams({
      client_id: provider.clientId,
      redirect_uri: redirectUri,
      response_type: 'id_token',
      scope: 'openid email profile',
      state: provider.provider,
    });
    window.location.assign(`${provider.authorizationEndpoint}?${params.toString()}`);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (!username.trim() || !password) {
      setErrorMessage('Please enter both username and password.');
      return;
    }

    setIsSubmitting(true);
    setErrorMessage(null);

    try {
      await setEndpoints(
        {
          localAddress: localUrl.trim(),
          remoteAddress: remoteUrl.trim() || localUrl.trim(),
        },
        webStorageAdapter,
      );
      await probeAndConnect();

      const authResponse = await apiClient.login({
        username: username.trim(),
        password,
      });
      await setSession(authResponse, webStorageAdapter);
      onLoginSuccess?.();
    } catch (error: unknown) {
      if (error instanceof LocaflixApiError) {
        setErrorMessage(error.detail || error.title);
      } else {
        setErrorMessage('Unable to reach your Locaflix server. Check your server URLs and try again.');
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <main className="relative flex min-h-screen items-center justify-center overflow-hidden bg-[#0a0a0f] px-4 py-12">
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-0 bg-[radial-gradient(ellipse_at_top,_rgba(229,9,20,0.18),_transparent_55%),radial-gradient(ellipse_at_bottom_right,_rgba(245,158,11,0.10),_transparent_45%)]"
      />

      <section className="relative z-10 w-full max-w-md rounded-2xl border border-white/10 bg-[#12121c]/90 p-8 shadow-2xl backdrop-blur-xl">
        <div className="mb-8 text-center">
          <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-xl bg-red-600/20 text-red-500 ring-1 ring-red-500/40">
            <Film className="h-6 w-6" aria-hidden="true" />
          </div>
          <h1 className="text-3xl font-extrabold tracking-tight text-white">
            LOCA<span className="text-red-500">FLIX</span>
          </h1>
          <p className="mt-1 text-sm text-slate-400">
            Private 4K Home Cinema — LAN Direct &amp; WAN Adaptive
          </p>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div>
            <label htmlFor="login-username" className="mb-1.5 block text-xs font-medium uppercase tracking-wider text-slate-300">
              Username
            </label>
            <div className="relative">
              <User className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-500" aria-hidden="true" />
              <input
                id="login-username"
                name="username"
                type="text"
                autoComplete="username"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                placeholder="admin"
                className="w-full rounded-lg border border-white/10 bg-black/50 py-2.5 pl-10 pr-3 text-sm text-white placeholder-slate-500 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
              />
            </div>
          </div>

          <div>
            <label htmlFor="login-password" className="mb-1.5 block text-xs font-medium uppercase tracking-wider text-slate-300">
              Password
            </label>
            <div className="relative">
              <Lock className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-500" aria-hidden="true" />
              <input
                id="login-password"
                name="password"
                type="password"
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                className="w-full rounded-lg border border-white/10 bg-black/50 py-2.5 pl-10 pr-3 text-sm text-white placeholder-slate-500 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
              />
            </div>
          </div>

          <div className="rounded-lg border border-white/10 bg-black/30">
            <button
              type="button"
              onClick={() => setShowEndpoints((prev) => !prev)}
              aria-expanded={showEndpoints}
              className="flex w-full items-center justify-between px-3.5 py-2.5 text-left text-xs font-medium text-slate-300 transition hover:text-white"
            >
              <span className="flex items-center gap-2">
                <Server className="h-3.5 w-3.5 text-amber-400" aria-hidden="true" />
                Server Endpoints ({connectionMode})
              </span>
              {showEndpoints ? (
                <ChevronUp className="h-4 w-4 text-slate-400" aria-hidden="true" />
              ) : (
                <ChevronDown className="h-4 w-4 text-slate-400" aria-hidden="true" />
              )}
            </button>

            {showEndpoints && (
              <div className="space-y-3 border-t border-white/10 px-3.5 py-3">
                <div>
                  <label htmlFor="endpoint-local" className="mb-1 flex items-center gap-1.5 text-xs text-slate-400">
                    <Zap className="h-3 w-3 text-emerald-400" aria-hidden="true" />
                    LAN Local URL
                  </label>
                  <input
                    id="endpoint-local"
                    type="url"
                    value={localUrl}
                    onChange={(e) => setLocalUrl(e.target.value)}
                    placeholder="http://192.168.1.50:8080"
                    className="w-full rounded-md border border-white/10 bg-black/60 px-3 py-1.5 text-xs text-slate-100 placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
                  />
                </div>
                <div>
                  <label htmlFor="endpoint-remote" className="mb-1 flex items-center gap-1.5 text-xs text-slate-400">
                    <Globe className="h-3 w-3 text-amber-400" aria-hidden="true" />
                    WAN Tunnel URL
                  </label>
                  <input
                    id="endpoint-remote"
                    type="url"
                    value={remoteUrl}
                    onChange={(e) => setRemoteUrl(e.target.value)}
                    placeholder="https://stream.yourdomain.com"
                    className="w-full rounded-md border border-white/10 bg-black/60 px-3 py-1.5 text-xs text-slate-100 placeholder-slate-500 focus:border-amber-500 focus:outline-none"
                  />
                </div>
              </div>
            )}
          </div>

          {errorMessage && (
            <div
              role="alert"
              className="rounded-lg border border-red-500/40 bg-red-950/50 px-3.5 py-2.5 text-xs text-red-200"
            >
              {errorMessage}
            </div>
          )}

          <button
            type="submit"
            disabled={isSubmitting}
            className="flex w-full items-center justify-center gap-2 rounded-lg bg-red-600 px-4 py-2.5 text-sm font-semibold text-white shadow-lg shadow-red-900/30 transition hover:bg-red-500 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {isSubmitting && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
            {isSubmitting ? 'Connecting…' : 'Sign In'}
          </button>
        </form>

        {ssoProviders.length > 0 && (
          <div className="mt-6 space-y-3" data-testid="sso-providers-section">
            <div className="relative flex items-center justify-center">
              <span className="w-full border-t border-white/10" />
              <span className="bg-[#12121c] px-3 text-[11px] uppercase tracking-wider text-slate-400">
                Or continue with
              </span>
              <span className="w-full border-t border-white/10" />
            </div>
            <div className="space-y-2">
              {ssoProviders.map((provider) => (
                <button
                  key={provider.provider}
                  type="button"
                  data-testid={`sso-btn-${provider.provider.toLowerCase()}`}
                  onClick={() => handleSsoClick(provider)}
                  className="flex w-full items-center justify-center gap-2 rounded-lg border border-white/15 bg-white/5 px-4 py-2.5 text-sm font-medium text-white transition hover:border-white/30 hover:bg-white/10"
                >
                  Continue with {provider.displayName}
                </button>
              ))}
            </div>
          </div>
        )}
      </section>
    </main>
  );
}
