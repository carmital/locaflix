import { useEffect, useMemo, useState, type ReactElement } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import {
  useAuthStore,
  useCatalogSections,
  useConnectionStore,
  useTriggerLibraryScan,
  type LocaflixApiClient,
  type MediaItem,
} from '@locaflix/core-sdk';
import { HeroBanner } from './components/HeroBanner.js';
import { LoginView } from './components/LoginView.js';
import { MediaCarousel } from './components/MediaCarousel.js';
import { MediaDetailModal } from './components/MediaDetailModal.js';
import { Navbar, type LibraryCategory } from './components/Navbar.js';
import { PairTvModal } from './components/PairTvModal.js';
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

  const [category, setCategory] = useState<LibraryCategory>('all');
  const [searchQuery, setSearchQuery] = useState('');
  const [pairTvOpen, setPairTvOpen] = useState(false);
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
      await hydrateAuth(webStorageAdapter);
      if (active) {
        await probeAndConnect();
      }
    }
    void bootstrap();
    return () => {
      active = false;
    };
  }, [hydrateAuth, hydrateConnection, probeAndConnect, setEndpoints]);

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
    return <LoginView apiClient={apiClient} />;
  }

  return (
    <div className="min-h-screen bg-[#0a0a0f] text-slate-100">
      <Navbar
        activeCategory={category}
        onCategoryChange={setCategory}
        searchQuery={searchQuery}
        onSearchChange={setSearchQuery}
        onOpenPairTv={() => setPairTvOpen(true)}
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

        {catalogQuery.isSuccess && (
          <>
            {catalogQuery.data.featuredHero && searchQuery.trim().length === 0 && (
              <HeroBanner
                item={catalogQuery.data.featuredHero}
                onPlay={(item) => setPlayingSession({ item, startFromBeginning: false })}
                onMoreInfo={setSelectedMedia}
              />
            )}

            {catalogQuery.data.continueWatching.length > 0 && searchQuery.trim().length === 0 && (
              <MediaCarousel
                id="continue-watching"
                title="Continue Watching"
                items={catalogQuery.data.continueWatching}
                showProgress
                onSelectItem={setSelectedMedia}
                onPlayItem={(item) => setPlayingSession({ item, startFromBeginning: false })}
              />
            )}

            {catalogQuery.data.rows
              .filter((row) => {
                if (category === 'movies') {
                  return row.items.some((item) => item.mediaType === 'MOVIE');
                }
                if (category === 'series') {
                  return row.items.some((item) => item.mediaType === 'EPISODE');
                }
                return true;
              })
              .map((row) => {
                const filteredItems =
                  category === 'movies'
                    ? row.items.filter((item) => item.mediaType === 'MOVIE')
                    : category === 'series'
                      ? row.items.filter((item) => item.mediaType === 'EPISODE')
                      : row.items;
                return (
                  <MediaCarousel
                    key={row.id}
                    id={row.id}
                    title={row.title}
                    items={filteredItems}
                    onSelectItem={setSelectedMedia}
                    onPlayItem={(item) => setPlayingSession({ item, startFromBeginning: false })}
                  />
                );
              })}

            {catalogQuery.data.rows.length === 0 && (
              <div className="rounded-2xl border border-white/10 bg-[#12121c] p-12 text-center">
                <p className="text-base font-semibold text-white">No media found</p>
                <p className="mt-1 text-sm text-slate-400">
                  {searchQuery.trim().length > 0
                    ? `No results matched "${searchQuery}".`
                    : 'Add videos to your library folders and trigger a scan.'}
                </p>
              </div>
            )}
          </>
        )}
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
