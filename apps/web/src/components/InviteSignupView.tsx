import { useEffect, useState, type FormEvent, type ReactElement } from 'react';
import {
  LocaflixApiError,
  useAuthStore,
  type LocaflixApiClient,
  type PublicInviteInfoDto,
} from '@locaflix/core-sdk';
import { Film, Loader2, ShieldCheck, UserPlus } from 'lucide-react';
import { webStorageAdapter } from '../lib/webStorage.js';

export interface InviteSignupViewProps {
  apiClient: LocaflixApiClient;
  inviteToken: string;
  onSignupComplete: () => void;
  onBackToLogin: () => void;
}

export function InviteSignupView({
  apiClient,
  inviteToken,
  onSignupComplete,
  onBackToLogin,
}: InviteSignupViewProps): ReactElement {
  const setSession = useAuthStore((s) => s.setSession);

  const [inviteInfo, setInviteInfo] = useState<PublicInviteInfoDto | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  const [username, setUsername] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  useEffect(() => {
    let active = true;
    async function loadInvite(): Promise<void> {
      setIsLoading(true);
      setLoadError(null);
      try {
        const info = await apiClient.inspectInvite(inviteToken);
        if (active) {
          setInviteInfo(info);
        }
      } catch (err: unknown) {
        if (active) {
          setLoadError(
            err instanceof LocaflixApiError
              ? err.detail || 'This invite link is invalid or expired.'
              : 'Unable to validate invite link.',
          );
        }
      } finally {
        if (active) {
          setIsLoading(false);
        }
      }
    }
    void loadInvite();
    return () => {
      active = false;
    };
  }, [apiClient, inviteToken]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (!username.trim() || !displayName.trim() || password.length < 8) {
      setSubmitError('Please fill in username, display name, and a password of at least 8 characters.');
      return;
    }

    setIsSubmitting(true);
    setSubmitError(null);
    try {
      const auth = await apiClient.signupWithInvite({
        inviteToken,
        username: username.trim(),
        displayName: displayName.trim(),
        password,
        email: email.trim() || undefined,
      });
      await setSession(auth, webStorageAdapter);
      onSignupComplete();
    } catch (err: unknown) {
      setSubmitError(
        err instanceof LocaflixApiError
          ? err.detail || err.title
          : 'Unable to create your account right now.',
      );
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <main className="relative flex min-h-screen items-center justify-center bg-[#0a0a0f] px-4 py-12 text-slate-100">
      <section className="w-full max-w-md rounded-2xl border border-white/10 bg-[#12121c]/95 p-8 shadow-2xl">
        <div className="mb-6 text-center">
          <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-xl bg-red-600/20 text-red-500 ring-1 ring-red-500/40">
            <Film className="h-6 w-6" aria-hidden="true" />
          </div>
          <h1 className="text-2xl font-extrabold text-white">You&apos;re Invited to Locaflix</h1>
          <p className="mt-1 text-xs text-slate-400">
            Create your account to join this private home cinema server
          </p>
        </div>

        {isLoading && (
          <div className="flex items-center justify-center gap-2 py-8 text-sm text-slate-400">
            <Loader2 className="h-4 w-4 animate-spin text-red-500" aria-hidden="true" />
            Validating invite link…
          </div>
        )}

        {!isLoading && loadError && (
          <div className="space-y-4">
            <div
              role="alert"
              data-testid="invite-invalid-alert"
              className="rounded-lg border border-red-500/40 bg-red-950/50 p-4 text-sm text-red-200"
            >
              {loadError}
            </div>
            <button
              type="button"
              onClick={onBackToLogin}
              className="w-full rounded-lg border border-white/15 bg-white/5 px-4 py-2.5 text-sm font-semibold text-white hover:bg-white/10"
            >
              Back to Sign In
            </button>
          </div>
        )}

        {!isLoading && inviteInfo && (
          <>
            <div
              data-testid="invite-summary-banner"
              className="mb-5 rounded-xl border border-emerald-500/30 bg-emerald-950/30 p-3.5 text-xs text-emerald-100"
            >
              <div className="flex items-center gap-2 font-semibold text-emerald-300">
                <ShieldCheck className="h-4 w-4" aria-hidden="true" />
                Role: {inviteInfo.assignedRole}
              </div>
              <p className="mt-1 text-emerald-200/90">
                Access: {inviteInfo.allowedContentScopes.join(', ')}
                {inviteInfo.maxAgeRating !== 'ALL' ? ` (Max rating: ${inviteInfo.maxAgeRating})` : ''}
              </p>
              {inviteInfo.note && <p className="mt-1 text-slate-300">{inviteInfo.note}</p>}
            </div>

            <form onSubmit={handleSubmit} className="space-y-3.5" noValidate>
              <div>
                <label htmlFor="invite-username" className="mb-1 block text-xs font-medium text-slate-300">
                  Username
                </label>
                <input
                  id="invite-username"
                  type="text"
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  placeholder="maya"
                  className="w-full rounded-lg border border-white/10 bg-black/50 px-3 py-2 text-sm text-white focus:border-red-500 focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="invite-display-name" className="mb-1 block text-xs font-medium text-slate-300">
                  Display Name
                </label>
                <input
                  id="invite-display-name"
                  type="text"
                  value={displayName}
                  onChange={(e) => setDisplayName(e.target.value)}
                  placeholder="Maya"
                  className="w-full rounded-lg border border-white/10 bg-black/50 px-3 py-2 text-sm text-white focus:border-red-500 focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="invite-email" className="mb-1 block text-xs font-medium text-slate-300">
                  Email (optional, for SSO linking)
                </label>
                <input
                  id="invite-email"
                  type="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="maya@example.com"
                  className="w-full rounded-lg border border-white/10 bg-black/50 px-3 py-2 text-sm text-white focus:border-red-500 focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="invite-password" className="mb-1 block text-xs font-medium text-slate-300">
                  Password (min 8 characters)
                </label>
                <input
                  id="invite-password"
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="••••••••"
                  className="w-full rounded-lg border border-white/10 bg-black/50 px-3 py-2 text-sm text-white focus:border-red-500 focus:outline-none"
                />
              </div>

              {submitError && (
                <div
                  role="alert"
                  className="rounded-lg border border-red-500/40 bg-red-950/50 px-3 py-2 text-xs text-red-200"
                >
                  {submitError}
                </div>
              )}

              <button
                type="submit"
                disabled={isSubmitting}
                data-testid="invite-signup-submit"
                className="flex w-full items-center justify-center gap-2 rounded-lg bg-red-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-red-500 disabled:opacity-60"
              >
                {isSubmitting ? (
                  <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                ) : (
                  <UserPlus className="h-4 w-4" aria-hidden="true" />
                )}
                {isSubmitting ? 'Creating Account…' : 'Create Account & Sign In'}
              </button>

              <button
                type="button"
                onClick={onBackToLogin}
                className="w-full py-1 text-center text-xs text-slate-400 hover:text-white"
              >
                Already have an account? Sign in
              </button>
            </form>
          </>
        )}
      </section>
    </main>
  );
}
