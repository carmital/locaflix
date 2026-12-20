import { useState, type FormEvent, type ReactElement } from 'react';
import {
  useActivateAdminUser,
  useAdminInvites,
  useAdminUsers,
  useCreateAdminInvite,
  useDeleteAdminUser,
  useRevokeAdminInvite,
  useSuspendAdminUser,
  useUpdateAdminUserAccess,
  type AdminUserDto,
  type ContentScope,
  type LocaflixApiClient,
} from '@locaflix/core-sdk';
import {
  Check,
  Copy,
  Link2,
  Loader2,
  ShieldCheck,
  Trash2,
  UserCheck,
  UserPlus,
  UserX,
  Users,
} from 'lucide-react';

export interface AdminUsersAndInvitesPanelProps {
  apiClient: LocaflixApiClient;
}

const ALL_SCOPES: ReadonlyArray<{ id: ContentScope; label: string }> = [
  { id: 'MOVIES', label: 'Movies' },
  { id: 'TV_SHOWS', label: 'TV Shows' },
  { id: 'KIDS', label: 'Kids' },
];

const AGE_RATING_OPTIONS = ['ALL', 'PG-13', 'PG', 'G'] as const;

interface UserAccessDraft {
  role: 'ADMIN' | 'MEMBER' | 'KID';
  scopes: ContentScope[];
  maxAgeRating: string;
}

function normalizeEditableRole(role: AdminUserDto['role']): 'ADMIN' | 'MEMBER' | 'KID' {
  if (role === 'ADMIN' || role === 'KID') {
    return role;
  }
  return 'MEMBER';
}

export function AdminUsersAndInvitesPanel({
  apiClient,
}: AdminUsersAndInvitesPanelProps): ReactElement {
  const usersQuery = useAdminUsers(apiClient, true);
  const invitesQuery = useAdminInvites(apiClient, true);

  const updateAccessMutation = useUpdateAdminUserAccess(apiClient);
  const suspendMutation = useSuspendAdminUser(apiClient);
  const activateMutation = useActivateAdminUser(apiClient);
  const deleteUserMutation = useDeleteAdminUser(apiClient);
  const createInviteMutation = useCreateAdminInvite(apiClient);
  const revokeInviteMutation = useRevokeAdminInvite(apiClient);

  const [drafts, setDrafts] = useState<Record<number, UserAccessDraft>>({});
  const [inviteRole, setInviteRole] = useState<'ADMIN' | 'MEMBER' | 'KID'>('MEMBER');
  const [inviteScopes, setInviteScopes] = useState<ContentScope[]>(['MOVIES', 'TV_SHOWS']);
  const [inviteMaxRating, setInviteMaxRating] = useState<string>('ALL');
  const [inviteMaxUses, setInviteMaxUses] = useState<number>(1);
  const [inviteExpiresHours, setInviteExpiresHours] = useState<number>(72);
  const [inviteNote, setInviteNote] = useState<string>('');
  const [generatedShareUrl, setGeneratedShareUrl] = useState<string | null>(null);
  const [copiedLink, setCopiedLink] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  function getUserDraft(user: AdminUserDto): UserAccessDraft {
    return (
      drafts[user.id] ?? {
        role: normalizeEditableRole(user.role),
        scopes: user.allowedContentScopes.length > 0 ? [...user.allowedContentScopes] : ['MOVIES'],
        maxAgeRating: user.maxAgeRating || 'ALL',
      }
    );
  }

  function updateUserDraft(user: AdminUserDto, patch: Partial<UserAccessDraft>): void {
    const current = getUserDraft(user);
    setDrafts((prev) => ({
      ...prev,
      [user.id]: { ...current, ...patch },
    }));
  }

  function toggleUserScope(user: AdminUserDto, scope: ContentScope): void {
    const current = getUserDraft(user);
    const exists = current.scopes.includes(scope);
    const nextScopes = exists
      ? current.scopes.filter((s) => s !== scope)
      : [...current.scopes, scope];
    if (nextScopes.length === 0) {
      return;
    }
    updateUserDraft(user, { scopes: nextScopes });
  }

  function toggleInviteScope(scope: ContentScope): void {
    setInviteScopes((prev) => {
      if (prev.includes(scope)) {
        return prev.length > 1 ? prev.filter((s) => s !== scope) : prev;
      }
      return [...prev, scope];
    });
  }

  async function handleSaveUserAccess(user: AdminUserDto): Promise<void> {
    setFeedback(null);
    setErrorMessage(null);
    const draft = getUserDraft(user);
    try {
      await updateAccessMutation.mutateAsync({
        userId: user.id,
        payload: {
          role: draft.role,
          allowedContentScopes: draft.scopes,
          maxAgeRating: draft.maxAgeRating,
        },
      });
      setFeedback(`Updated access permissions for ${user.username}.`);
    } catch (err: unknown) {
      setErrorMessage(err instanceof Error ? err.message : 'Unable to update user access.');
    }
  }

  async function handleCreateInvite(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setFeedback(null);
    setErrorMessage(null);
    setCopiedLink(false);
    try {
      const created = await createInviteMutation.mutateAsync({
        assignedRole: inviteRole,
        allowedContentScopes: inviteScopes,
        maxAgeRating: inviteMaxRating,
        maxUses: inviteMaxUses,
        expiresInHours: inviteExpiresHours,
        note: inviteNote.trim() || undefined,
      });
      const fallbackUrl =
        created.shareUrl ??
        (created.inviteToken
          ? `${window.location.origin}/signup?invite=${created.inviteToken}`
          : null);
      setGeneratedShareUrl(fallbackUrl);
      setInviteNote('');
      setFeedback('Shareable signup invite link created.');
    } catch (err: unknown) {
      setErrorMessage(err instanceof Error ? err.message : 'Unable to create invite link.');
    }
  }

  async function handleCopyShareUrl(): Promise<void> {
    if (!generatedShareUrl) {
      return;
    }
    try {
      if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
        await navigator.clipboard.writeText(generatedShareUrl);
      }
      setCopiedLink(true);
    } catch {
      setCopiedLink(false);
    }
  }

  return (
    <div className="space-y-6" data-testid="admin-users-invites-panel">
      {feedback && (
        <div
          role="status"
          className="rounded-lg border border-emerald-500/40 bg-emerald-950/40 px-4 py-2.5 text-xs text-emerald-200"
        >
          {feedback}
        </div>
      )}

      {errorMessage && (
        <div
          role="alert"
          className="rounded-lg border border-red-500/40 bg-red-950/40 px-4 py-2.5 text-xs text-red-200"
        >
          {errorMessage}
        </div>
      )}

      {/* Create Shareable Signup Invite Link */}
      <section className="rounded-xl border border-white/10 bg-black/30 p-5">
        <div className="mb-4 flex items-center gap-2">
          <UserPlus className="h-4 w-4 text-amber-400" aria-hidden="true" />
          <h4 className="text-sm font-bold text-white">Create Shareable Signup Invite Link</h4>
        </div>

        <form onSubmit={handleCreateInvite} className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-3">
            <div>
              <label htmlFor="invite-role-select" className="mb-1 block text-xs text-slate-300">
                Assigned Role
              </label>
              <select
                id="invite-role-select"
                value={inviteRole}
                onChange={(e) => {
                  const next = e.target.value as 'ADMIN' | 'MEMBER' | 'KID';
                  setInviteRole(next);
                  if (next === 'KID') {
                    setInviteScopes(['KIDS']);
                    setInviteMaxRating('PG');
                  }
                }}
                className="w-full rounded-lg border border-white/10 bg-black/60 px-3 py-2 text-xs text-white"
              >
                <option value="MEMBER">Member</option>
                <option value="KID">Kid</option>
                <option value="ADMIN">Admin</option>
              </select>
            </div>

            <div>
              <label htmlFor="invite-max-rating" className="mb-1 block text-xs text-slate-300">
                Max Age Rating
              </label>
              <select
                id="invite-max-rating"
                value={inviteMaxRating}
                onChange={(e) => setInviteMaxRating(e.target.value)}
                className="w-full rounded-lg border border-white/10 bg-black/60 px-3 py-2 text-xs text-white"
              >
                {AGE_RATING_OPTIONS.map((rating) => (
                  <option key={rating} value={rating}>
                    {rating}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor="invite-max-uses" className="mb-1 block text-xs text-slate-300">
                Max Uses
              </label>
              <input
                id="invite-max-uses"
                type="number"
                min={1}
                max={100}
                value={inviteMaxUses}
                onChange={(e) => setInviteMaxUses(Math.max(1, Number(e.target.value) || 1))}
                className="w-full rounded-lg border border-white/10 bg-black/60 px-3 py-2 text-xs text-white"
              />
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <span className="mb-1.5 block text-xs text-slate-300">Allowed Content Categories</span>
              <div className="flex flex-wrap gap-2">
                {ALL_SCOPES.map((scope) => {
                  const checked = inviteScopes.includes(scope.id);
                  return (
                    <label
                      key={scope.id}
                      className="inline-flex cursor-pointer items-center gap-1.5 rounded-lg border border-white/15 bg-white/5 px-3 py-1.5 text-xs text-slate-100"
                    >
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={() => toggleInviteScope(scope.id)}
                        data-testid={`invite-scope-${scope.id.toLowerCase()}`}
                      />
                      {scope.label}
                    </label>
                  );
                })}
              </div>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label htmlFor="invite-expires-hours" className="mb-1 block text-xs text-slate-300">
                  Expires (Hours)
                </label>
                <input
                  id="invite-expires-hours"
                  type="number"
                  min={1}
                  max={720}
                  value={inviteExpiresHours}
                  onChange={(e) => setInviteExpiresHours(Math.max(1, Number(e.target.value) || 24))}
                  className="w-full rounded-lg border border-white/10 bg-black/60 px-3 py-2 text-xs text-white"
                />
              </div>
              <div>
                <label htmlFor="invite-note-input" className="mb-1 block text-xs text-slate-300">
                  Note (optional)
                </label>
                <input
                  id="invite-note-input"
                  type="text"
                  value={inviteNote}
                  onChange={(e) => setInviteNote(e.target.value)}
                  placeholder="Kids bedroom"
                  className="w-full rounded-lg border border-white/10 bg-black/60 px-3 py-2 text-xs text-white"
                />
              </div>
            </div>
          </div>

          <button
            type="submit"
            disabled={createInviteMutation.isPending}
            data-testid="create-invite-btn"
            className="inline-flex items-center gap-2 rounded-lg bg-red-600 px-4 py-2 text-xs font-semibold text-white hover:bg-red-500 disabled:opacity-60"
          >
            {createInviteMutation.isPending ? (
              <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
            ) : (
              <Link2 className="h-3.5 w-3.5" aria-hidden="true" />
            )}
            Generate Invite Link
          </button>
        </form>

        {generatedShareUrl && (
          <div
            data-testid="generated-invite-box"
            className="mt-4 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-emerald-500/40 bg-emerald-950/30 p-3"
          >
            <code
              data-testid="generated-invite-url"
              className="break-all text-xs text-emerald-200"
            >
              {generatedShareUrl}
            </code>
            <button
              type="button"
              onClick={() => void handleCopyShareUrl()}
              data-testid="copy-invite-url-btn"
              className="inline-flex items-center gap-1.5 rounded-md bg-emerald-600/80 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-500"
            >
              {copiedLink ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />}
              {copiedLink ? 'Copied' : 'Copy Link'}
            </button>
          </div>
        )}

        {/* Active / Past Invite Links Table */}
        {invitesQuery.data && invitesQuery.data.length > 0 && (
          <div className="mt-5 space-y-2">
            <h5 className="text-xs font-semibold uppercase tracking-wider text-slate-400">
              Issued Invite Links
            </h5>
            {invitesQuery.data.map((inv) => (
              <div
                key={inv.id}
                data-testid={`invite-row-${inv.id}`}
                className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-white/10 bg-black/40 px-3.5 py-2.5 text-xs"
              >
                <div>
                  <span className="font-semibold text-white">{inv.assignedRole}</span>
                  <span className="ml-2 text-slate-300">
                    ({inv.allowedContentScopes.join(', ')})
                  </span>
                  <span className="ml-2 text-slate-400">
                    Uses: {inv.usesCount}/{inv.maxUses} • {inv.status}
                  </span>
                  {inv.note && <span className="ml-2 text-amber-300">— {inv.note}</span>}
                </div>
                {inv.status === 'ACTIVE' && (
                  <button
                    type="button"
                    data-testid={`revoke-invite-${inv.id}`}
                    onClick={() => void revokeInviteMutation.mutateAsync(inv.id)}
                    className="rounded-md border border-red-500/40 px-2.5 py-1 text-xs font-medium text-red-300 hover:bg-red-950/60"
                  >
                    Revoke
                  </button>
                )}
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Household & Guest Users Management */}
      <section className="rounded-xl border border-white/10 bg-black/30 p-5">
        <div className="mb-4 flex items-center gap-2">
          <Users className="h-4 w-4 text-sky-400" aria-hidden="true" />
          <h4 className="text-sm font-bold text-white">Users, Roles &amp; Content Access</h4>
        </div>

        {usersQuery.isLoading && (
          <div className="flex items-center gap-2 py-6 text-xs text-slate-400">
            <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
            Loading users…
          </div>
        )}

        <div className="space-y-3">
          {(usersQuery.data ?? []).map((u) => {
            const draft = getUserDraft(u);
            return (
              <div
                key={u.id}
                data-testid={`admin-user-row-${u.username}`}
                className="space-y-3 rounded-xl border border-white/10 bg-black/40 p-4"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-bold text-white">{u.displayName}</span>
                      <span className="text-xs text-slate-400">@{u.username}</span>
                      <span
                        className={
                          u.status === 'ACTIVE'
                            ? 'rounded-full bg-emerald-500/20 px-2 py-0.5 text-[10px] font-semibold text-emerald-300'
                            : 'rounded-full bg-red-500/20 px-2 py-0.5 text-[10px] font-semibold text-red-300'
                        }
                      >
                        {u.status}
                      </span>
                    </div>
                    {u.linkedIdentities.length > 0 && (
                      <div className="mt-1 flex flex-wrap gap-1.5">
                        {u.linkedIdentities.map((id) => (
                          <span
                            key={`${id.provider}-${id.linkedAt}`}
                            className="rounded bg-white/10 px-2 py-0.5 text-[10px] text-slate-200"
                          >
                            SSO: {id.provider}
                          </span>
                        ))}
                      </div>
                    )}
                  </div>

                  <div className="flex items-center gap-2">
                    {u.status === 'ACTIVE' ? (
                      <button
                        type="button"
                        data-testid={`suspend-user-${u.username}`}
                        onClick={() => void suspendMutation.mutateAsync(u.id)}
                        className="inline-flex items-center gap-1 rounded-md border border-amber-500/40 px-2.5 py-1 text-xs text-amber-200 hover:bg-amber-950/50"
                      >
                        <UserX className="h-3.5 w-3.5" />
                        Suspend
                      </button>
                    ) : (
                      <button
                        type="button"
                        data-testid={`activate-user-${u.username}`}
                        onClick={() => void activateMutation.mutateAsync(u.id)}
                        className="inline-flex items-center gap-1 rounded-md border border-emerald-500/40 px-2.5 py-1 text-xs text-emerald-200 hover:bg-emerald-950/50"
                      >
                        <UserCheck className="h-3.5 w-3.5" />
                        Activate
                      </button>
                    )}

                    <button
                      type="button"
                      data-testid={`delete-user-${u.username}`}
                      onClick={() => void deleteUserMutation.mutateAsync(u.id)}
                      className="inline-flex items-center gap-1 rounded-md border border-red-500/40 px-2.5 py-1 text-xs text-red-300 hover:bg-red-950/60"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                      Delete
                    </button>
                  </div>
                </div>

                <div className="flex flex-wrap items-center gap-4 border-t border-white/10 pt-3">
                  <select
                    aria-label={`Role for ${u.username}`}
                    data-testid={`user-role-select-${u.username}`}
                    value={draft.role}
                    onChange={(e) =>
                      updateUserDraft(u, { role: e.target.value as 'ADMIN' | 'MEMBER' | 'KID' })
                    }
                    className="rounded-lg border border-white/15 bg-black/60 px-2.5 py-1.5 text-xs text-white"
                  >
                    <option value="ADMIN">ADMIN</option>
                    <option value="MEMBER">MEMBER</option>
                    <option value="KID">KID</option>
                  </select>

                  <div className="flex flex-wrap gap-2">
                    {ALL_SCOPES.map((scope) => (
                      <label
                        key={scope.id}
                        className="inline-flex cursor-pointer items-center gap-1 text-xs text-slate-200"
                      >
                        <input
                          type="checkbox"
                          checked={draft.scopes.includes(scope.id)}
                          onChange={() => toggleUserScope(u, scope.id)}
                          data-testid={`user-scope-${u.username}-${scope.id.toLowerCase()}`}
                        />
                        {scope.label}
                      </label>
                    ))}
                  </div>

                  <button
                    type="button"
                    data-testid={`save-user-access-${u.username}`}
                    onClick={() => void handleSaveUserAccess(u)}
                    className="ml-auto inline-flex items-center gap-1.5 rounded-lg bg-sky-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-sky-500"
                  >
                    <ShieldCheck className="h-3.5 w-3.5" />
                    Save Access
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </section>
    </div>
  );
}
