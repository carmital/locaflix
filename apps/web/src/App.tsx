import { useEffect, useMemo, useState, type ReactElement } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import {
  useAuthStore,
  useCatalogSections,
  useConnectionStore,
  useTriggerLibraryScan,
  type LocaflixApiClient,
} from '@locaflix/core-sdk';
import { LoginView } from './components/LoginView.js';
import { Navbar, type LibraryCategory } from './components/Navbar.js';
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

      <main className="mx-auto max-w-[1600px] px-4 py-8 sm:px-6 lg:px-8">
        {catalogQuery.isLoading && (
          <p className="text-sm text-slate-400">Loading your media library…</p>
        )}
        {catalogQuery.isSuccess && (
          <p className="text-sm text-slate-300">
            Library ready ({catalogQuery.data.rows.length} rows)
            {pairTvOpen ? ' — TV Pairing Open' : ''}
          </p>
        )}
      </main>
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
