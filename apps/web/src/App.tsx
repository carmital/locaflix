import { useEffect, useMemo, useState, type ReactElement } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import {
  useAuthStore,
  useCatalogSections,
  useConnectionStore,
  usePreferencesStore,
  useTriggerLibraryScan,
  type LocaflixApiClient,
  type MediaItem,
} from '@locaflix/core-sdk';
import { AdminConfigPortal } from './components/AdminConfigPortal.js';
import { HeroBanner } from './components/HeroBanner.js';
import { InviteSignupView } from './components/InviteSignupView.js';
import { LoginView } from './components/LoginView.js';
import { MediaCarousel } from './components/MediaCarousel.js';
import { MediaDetailModal } from './components/MediaDetailModal.js';
import { Navbar, type LibraryCategory } from './components/Navbar.js';
import { PairTvModal } from './components/PairTvModal.js';
import { SettingsAndAboutModal, type SettingsTab } from './components/SettingsAndAboutModal.js';
import { VideoPlayerModal } from './components/VideoPlayerModal.js';
import { getDefaultServerEndpoints, webApiClient } from './lib/apiClient.js';
import { webStorageAdapter } from './lib/webStorage.js';

export interface LocaflixWebAppProps {
  apiClient?: LocaflixApiClient;
  queryClient?: QueryClient;
}

function LocaflixShell({ apiClient }: { apiClient: LocaflixApiClient }): ReactElement {
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const isHydrated = useAuthStore((s) => s.isHydrated);
  const hydrateAuth = useAuthStore((s) => s.hydrate);
  const clearSession = useAuthStore((s) => s.clearSession);

  const hydrateConnection = useConnectionStore((s) => s.hydrate);
  const setEndpoints = useConnectionStore((s) => s.setEndpoints);
  const probeAndConnect = useConnectionStore((s) => s.probeAndConnect);
  const hydratePreferences = usePreferencesStore((s) => s.hydrate);

  const [category, setCategory] = useState<LibraryCategory>('all');
  const [searchQuery, setSearchQuery] = useState('');
  const [inviteToken, setInviteToken] = useState<string | null>(() => {
    if (typeof window === 'undefined') {
      return null;
    }
    const params = new URLSearchParams(window.location.search);
    const raw = params.get('invite');
    return raw && raw.trim().length > 0 ? raw.trim() : null;
  });
  const [pairTvOpen, setPairTvOpen] = useState(false);
  const [settingsTab, setSettingsTab] = useState<SettingsTab | null>(null);
  const [selectedMedia, setSelectedMedia] = useState<MediaItem | null>(null);
  const [playingSession, setPlayingSession] = useState<{
    item: MediaItem;
    startFromBeginning: boolean;
  } | null>(null);

  useEffect(() => {
    let active = true;
    async function bootstrap(): Promise<void> {
      const defaults = getDefaultServerEndpoints();
      await setEndpoints(defaults);
      await hydrateConnection(webStorageAdapter);
      await hydratePreferences(webStorageAdapter);
      await hydrateAuth(webStorageAdapter);
      if (active) {
        await probeAndConnect();
      }
    }
    void bootstrap();
    return () => {
      active = false;
    };
  }, [hydrateAuth, hydrateConnection, hydratePreferences, probeAndConnect, setEndpoints]);

  const catalogQuery = useCatalogSections(
    apiClient,
    searchQuery.trim().length > 0 ? { search: searchQuery.trim() } : undefined,
    isAuthenticated,
  );
  const scanMutation = useTriggerLibraryScan(apiClient);

  if (!isHydrated) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#0a0a0f] text-sm text-slate-400">
        Initializing Locaflix…
      </div>
    );
  }

  if (!isAuthenticated) {
    if (inviteToken) {
      return (
        <InviteSignupView
          apiClient={apiClient}
          inviteToken={inviteToken}
          onSignupComplete={() => {
            setInviteToken(null);
            if (typeof window !== 'undefined' && typeof window.history.replaceState === 'function') {
              window.history.replaceState({}, '', '/');
            }
          }}
          onBackToLogin={() => {
            setInviteToken(null);
            if (typeof window !== 'undefined' && typeof window.history.replaceState === 'function') {
              window.history.replaceState({}, '', '/');
            }
          }}
        />
      );
    }
    return <LoginView apiClient={apiClient} />;
  }

  return (
    <div className="min-h-screen bg-[#0a0a0f] text-slate-100">
      <Navbar
        activeCategory={category}
        onCategoryChange={(nextCategory) => {
          setCategory(nextCategory);
          if (typeof window.scrollTo === 'function') {
            window.scrollTo({ top: 0, behavior: 'smooth' });
          }
        }}
        searchQuery={searchQuery}
        onSearchChange={setSearchQuery}
        onOpenPairTv={() => setPairTvOpen(true)}
        onOpenSettings={() => setSettingsTab('playback')}
        onOpenAdminPortal={() => setSettingsTab('admin')}
        onTriggerScan={() => scanMutation.mutate()}
        isScanning={scanMutation.isPending}
        onLogout={() => {
          void clearSession(webStorageAdapter);
        }}
      />

      <main className="mx-auto max-w-[1600px] space-y-10 px-4 py-8 sm:px-6 lg:px-8">
        {catalogQuery.isLoading && (
          <div className="rounded-2xl border border-white/10 bg-[#12121c] p-12 text-center text-sm text-slate-400">
            Loading your media library…
          </div>
        )}

        {catalogQuery.isError && (
          <div role="alert" className="rounded-xl border border-red-500/40 bg-red-950/40 p-4 text-sm text-red-200">
            Failed to load media catalog. Check your server connection.
          </div>
        )}

        {catalogQuery.isSuccess && (() => {
          const isSearching = searchQuery.trim().length > 0;
          const matchesCategory = (item: MediaItem): boolean => {
            if (category === 'movies') {
              return item.mediaType === 'MOVIE';
            }
            if (category === 'series') {
              return item.mediaType === 'EPISODE';
            }
            if (category === 'kids') {
              const kidRatings = new Set(['G', 'PG', 'U', 'TV-Y', 'TV-Y7', 'TV-G', 'TV-PG']);
              const rating = item.ageRating?.toUpperCase() ?? '';
              if (rating && kidRatings.has(rating)) {
                return true;
              }
              return item.genres.some((g) => /kids|family|animation|children/i.test(g));
            }
            return true;
          };

          const filteredContinueWatching = catalogQuery.data.continueWatching.filter(matchesCategory);
          const filteredRows = catalogQuery.data.rows
            .map((row) => ({
              ...row,
              items: row.items.filter(matchesCategory),
            }))
            .filter((row) => row.items.length > 0);

          const uniqueCategoryCount = new Set(
            filteredRows.flatMap((row) => row.items.map((item) => item.id)),
          ).size;

          return (
            <>
              {category === 'all' && catalogQuery.data.featuredHero && !isSearching && (
                <HeroBanner
                  item={catalogQuery.data.featuredHero}
                  apiClient={apiClient}
                  onPlay={(item) => setPlayingSession({ item, startFromBeginning: false })}
                  onMoreInfo={setSelectedMedia}
                />
              )}

              {category !== 'all' && !isSearching && (
                <section
                  data-testid="category-header"
                  className="flex flex-wrap items-baseline justify-between gap-3 border-b border-white/10 pb-4"
                >
                  <div>
                    <h1 className="text-3xl font-extrabold tracking-tight text-white">
                      {category === 'movies'
                        ? 'Movies'
                        : category === 'series'
                          ? 'TV Shows'
                          : 'Kids & Family'}
                    </h1>
                    <p className="mt-1 text-sm text-slate-400">
                      {category === 'movies'
                        ? `${uniqueCategoryCount} ${uniqueCategoryCount === 1 ? 'movie' : 'movies'} in your library`
                        : category === 'series'
                          ? `${uniqueCategoryCount} ${uniqueCategoryCount === 1 ? 'episode' : 'episodes'} in your library`
                          : `${uniqueCategoryCount} kid-friendly ${uniqueCategoryCount === 1 ? 'title' : 'titles'} in your library`}
                    </p>
                  </div>
                </section>
              )}

              {filteredContinueWatching.length > 0 && !isSearching && (
                <MediaCarousel
                  id="continue-watching"
                  title="Continue Watching"
                  items={filteredContinueWatching}
                  apiClient={apiClient}
                  showProgress
                  onSelectItem={setSelectedMedia}
                  onPlayItem={(item) => setPlayingSession({ item, startFromBeginning: false })}
                />
              )}

              {filteredRows.map((row) => (
                <MediaCarousel
                  key={row.id}
                  id={row.id}
                  title={row.title}
                  items={row.items}
                  apiClient={apiClient}
                  onSelectItem={setSelectedMedia}
                  onPlayItem={(item) => setPlayingSession({ item, startFromBeginning: false })}
                />
              ))}

              {filteredRows.length === 0 && (
                <div className="rounded-2xl border border-white/10 bg-[#12121c] p-12 text-center">
                  <p className="text-base font-semibold text-white">
                    {category === 'movies'
                      ? 'No movies found'
                      : category === 'series'
                        ? 'No TV shows found'
                        : 'No media found'}
                  </p>
                  <p className="mt-1 text-sm text-slate-400">
                    {isSearching
                      ? `No results matched "${searchQuery}".`
                      : 'Add videos to your library folders and trigger a scan.'}
                  </p>
                </div>
              )}
            </>
          );
        })()}
      </main>

      {selectedMedia && (
        <MediaDetailModal
          item={selectedMedia}
          apiClient={apiClient}
          onClose={() => setSelectedMedia(null)}
          onPlay={(mediaItem, startFromBeginning = false) => {
            setSelectedMedia(null);
            setPlayingSession({ item: mediaItem, startFromBeginning });
          }}
        />
      )}

      {playingSession && (
        <VideoPlayerModal
          item={playingSession.item}
          apiClient={apiClient}
          startFromBeginning={playingSession.startFromBeginning}
          onClose={() => setPlayingSession(null)}
        />
      )}

      {pairTvOpen && (
        <PairTvModal
          apiClient={apiClient}
          onClose={() => setPairTvOpen(false)}
        />
      )}

      {settingsTab !== null && (
        <SettingsAndAboutModal
          apiClient={apiClient}
          initialTab={settingsTab}
          adminPanel={<AdminConfigPortal apiClient={apiClient} />}
          onClose={() => setSettingsTab(null)}
        />
      )}
    </div>
  );
}

export function App({ apiClient = webApiClient, queryClient }: LocaflixWebAppProps): ReactElement {
  const resolvedQueryClient = useMemo(
    () =>
      queryClient ??
      new QueryClient({
        defaultOptions: {
          queries: {
            staleTime: 30_000,
            retry: 1,
          },
        },
      }),
    [queryClient],
  );

  return (
    <QueryClientProvider client={resolvedQueryClient}>
      <LocaflixShell apiClient={apiClient} />
    </QueryClientProvider>
  );
}
