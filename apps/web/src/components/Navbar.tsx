import { useEffect, useState, type ReactElement } from 'react';
import { useAuthStore, useConnectionStore } from '@locaflix/core-sdk';
import { Film, Globe, LogOut, RefreshCw, Search, Settings, ShieldCheck, Tv, X, Zap } from 'lucide-react';
import { cn } from '../lib/cn.js';

export type LibraryCategory = 'all' | 'movies' | 'series' | 'kids';

export interface NavbarProps {
  activeCategory: LibraryCategory;
  onCategoryChange: (category: LibraryCategory) => void;
  searchQuery: string;
  onSearchChange: (query: string) => void;
  onOpenPairTv: () => void;
  onOpenSettings?: () => void;
  onOpenAdminPortal?: () => void;
  onTriggerScan?: () => void;
  isScanning?: boolean;
  onLogout: () => void;
}

const SEARCH_DEBOUNCE_MS = 250;

export function Navbar({
  activeCategory,
  onCategoryChange,
  searchQuery,
  onSearchChange,
  onOpenPairTv,
  onOpenSettings,
  onOpenAdminPortal,
  onTriggerScan,
  isScanning = false,
  onLogout,
}: NavbarProps): ReactElement {
  const user = useAuthStore((s) => s.user);
  const connectionMode = useConnectionStore((s) => s.mode);
  const serverName = useConnectionStore((s) => s.serverName);

  const [draftSearch, setDraftSearch] = useState(searchQuery);

  useEffect(() => {
    setDraftSearch(searchQuery);
  }, [searchQuery]);

  useEffect(() => {
    if (draftSearch === searchQuery) {
      return;
    }
    const timer = setTimeout(() => {
      onSearchChange(draftSearch);
    }, SEARCH_DEBOUNCE_MS);
    return () => {
      clearTimeout(timer);
    };
  }, [draftSearch, searchQuery, onSearchChange]);

  const isAdmin = user?.role === 'ADMIN';
  const scopes = user?.allowedContentScopes;
  const hasScope = (scope: 'MOVIES' | 'TV_SHOWS' | 'KIDS'): boolean => {
    if (isAdmin || !scopes || scopes.length === 0) {
      return true;
    }
    return scopes.includes(scope);
  };

  const categories: Array<{ id: LibraryCategory; label: string }> = [
    { id: 'all', label: 'Home' },
  ];
  if (hasScope('MOVIES')) {
    categories.push({ id: 'movies', label: 'Movies' });
  }
  if (hasScope('TV_SHOWS')) {
    categories.push({ id: 'series', label: 'TV Shows' });
  }
  if (hasScope('KIDS')) {
    categories.push({ id: 'kids', label: 'Kids' });
  }

  return (
    <header className="sticky top-0 z-40 border-b border-white/10 bg-[#0a0a0f]/85 backdrop-blur-xl">
      <div className="mx-auto flex max-w-[1600px] flex-wrap items-center justify-between gap-4 px-4 py-3 sm:px-6 lg:px-8">
        <div className="flex items-center gap-6">
          <button
            type="button"
            onClick={() => {
              onCategoryChange('all');
              if (searchQuery.length > 0) {
                setDraftSearch('');
                onSearchChange('');
              }
            }}
            className="flex items-center gap-2 focus:outline-none"
            aria-label="Locaflix Home"
          >
            <Film className="h-6 w-6 text-red-500" aria-hidden="true" />
            <span className="text-xl font-extrabold tracking-tight text-white">
              LOCA<span className="text-red-500">FLIX</span>
            </span>
          </button>

          <nav aria-label="Primary categories" className="flex items-center gap-1">
            {categories.map((cat) => (
              <button
                key={cat.id}
                type="button"
                onClick={() => onCategoryChange(cat.id)}
                aria-current={activeCategory === cat.id ? 'page' : undefined}
                className={cn(
                  'rounded-md px-3 py-1.5 text-sm font-medium transition',
                  activeCategory === cat.id
                    ? 'bg-white/10 text-white'
                    : 'text-slate-400 hover:bg-white/5 hover:text-slate-100',
                )}
              >
                {cat.label}
              </button>
            ))}
          </nav>
        </div>

        <div className="flex flex-1 items-center justify-end gap-3">
          <div className="relative w-full max-w-xs">
            <Search
              className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400"
              aria-hidden="true"
            />
            <input
              type="search"
              role="searchbox"
              aria-label="Search library"
              value={draftSearch}
              onChange={(e) => setDraftSearch(e.target.value)}
              placeholder="Search titles, genres…"
              className="w-full rounded-full border border-white/10 bg-white/5 py-1.5 pl-9 pr-8 text-sm text-white placeholder-slate-400 focus:border-red-500 focus:bg-black/60 focus:outline-none"
            />
            {draftSearch.length > 0 && (
              <button
                type="button"
                aria-label="Clear search"
                onClick={() => {
                  setDraftSearch('');
                  onSearchChange('');
                }}
                className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-white"
              >
                <X className="h-3.5 w-3.5" aria-hidden="true" />
              </button>
            )}
          </div>

          <span
            data-testid="network-mode-badge"
            title={serverName ? `Connected to ${serverName}` : 'Connection status'}
            className={cn(
              'inline-flex shrink-0 items-center gap-1.5 rounded-full border px-2.5 py-1 text-xs font-semibold',
              connectionMode === 'LAN' &&
                'border-emerald-500/40 bg-emerald-500/15 text-emerald-300',
              connectionMode === 'WAN' &&
                'border-amber-500/40 bg-amber-500/15 text-amber-300',
              connectionMode === 'PROBING' &&
                'border-slate-500/40 bg-slate-500/15 text-slate-300',
            )}
          >
            {connectionMode === 'LAN' && (
              <>
                <Zap className="h-3.5 w-3.5" aria-hidden="true" />
                <span>LAN Direct</span>
              </>
            )}
            {connectionMode === 'WAN' && (
              <>
                <Globe className="h-3.5 w-3.5" aria-hidden="true" />
                <span>WAN Tunnel</span>
              </>
            )}
            {connectionMode === 'PROBING' && <span>Probing…</span>}
          </span>

          <button
            type="button"
            onClick={onOpenPairTv}
            className="inline-flex shrink-0 items-center gap-1.5 rounded-lg border border-white/15 bg-white/5 px-3 py-1.5 text-xs font-semibold text-slate-100 transition hover:border-red-500/50 hover:bg-red-600/20"
          >
            <Tv className="h-3.5 w-3.5 text-red-400" aria-hidden="true" />
            <span>Pair TV</span>
          </button>

          {onTriggerScan && (
            <button
              type="button"
              onClick={onTriggerScan}
              disabled={isScanning}
              aria-label="Scan library"
              title="Scan media library"
              className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-white/10 bg-white/5 text-slate-300 transition hover:bg-white/10 hover:text-white disabled:opacity-50"
            >
              <RefreshCw className={cn('h-4 w-4', isScanning && 'animate-spin')} aria-hidden="true" />
            </button>
          )}

          {onOpenAdminPortal && user?.role === 'ADMIN' && (
            <button
              type="button"
              onClick={onOpenAdminPortal}
              aria-label="Server Admin Portal"
              title="Server Admin Configuration Portal"
              className="inline-flex shrink-0 items-center gap-1.5 rounded-lg border border-amber-500/35 bg-amber-500/10 px-2.5 py-1.5 text-xs font-semibold text-amber-200 transition hover:bg-amber-500/20"
            >
              <ShieldCheck className="h-3.5 w-3.5 text-amber-400" aria-hidden="true" />
              <span className="hidden md:inline">Admin</span>
            </button>
          )}

          {onOpenSettings && (
            <button
              type="button"
              onClick={onOpenSettings}
              aria-label="Settings and About"
              title="Settings & About"
              className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-white/10 bg-white/5 text-slate-300 transition hover:bg-white/10 hover:text-white"
            >
              <Settings className="h-4 w-4" aria-hidden="true" />
            </button>
          )}

          <div className="flex items-center gap-2 border-l border-white/10 pl-3">
            <span className="hidden text-xs font-medium text-slate-300 sm:inline">
              {user?.displayName ?? user?.username ?? 'Account'}
            </span>
            <button
              type="button"
              onClick={onLogout}
              aria-label="Sign out"
              title="Sign out"
              className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-white/10 bg-white/5 text-slate-300 transition hover:border-red-500/40 hover:bg-red-600/20 hover:text-white"
            >
              <LogOut className="h-4 w-4" aria-hidden="true" />
            </button>
          </div>
        </div>
      </div>
    </header>
  );
}
