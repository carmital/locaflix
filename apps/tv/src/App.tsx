import { useEffect, useState, type ReactElement } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import {
  useAuthStore,
  useConnectionStore,
  type MediaItem,
} from '@locaflix/core-sdk';
import { tvApiClient, tvStorageAdapter } from './platform/tvPlatform.js';
import { TvBrowseScreen } from './screens/TvBrowseScreen.js';
import { TvDetailScreen } from './screens/TvDetailScreen.js';
import { TvPairingScreen } from './screens/TvPairingScreen.js';
import { TvPlayerScreen } from './screens/TvPlayerScreen.js';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      staleTime: 30_000,
    },
  },
});

type TvRoute =
  | { screen: 'browse' }
  | { screen: 'detail'; item: MediaItem }
  | {
      screen: 'player';
      item: MediaItem;
      startFromBeginning: boolean;
      subtitleTrackIndex: number | null;
    };

function TvRouter(): ReactElement {
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const hydrateAuth = useAuthStore((s) => s.hydrate);
  const clearSession = useAuthStore((s) => s.clearSession);
  const hydrateConnection = useConnectionStore((s) => s.hydrate);

  const [route, setRoute] = useState<TvRoute>({ screen: 'browse' });

  useEffect(() => {
    void hydrateConnection(tvStorageAdapter);
    void hydrateAuth(tvStorageAdapter);
  }, [hydrateAuth, hydrateConnection]);

  if (!isAuthenticated) {
    return (
      <TvPairingScreen
        apiClient={tvApiClient}
        onPaired={() => setRoute({ screen: 'browse' })}
      />
    );
  }

  switch (route.screen) {
    case 'player':
      return (
        <TvPlayerScreen
          item={route.item}
          apiClient={tvApiClient}
          startFromBeginning={route.startFromBeginning}
          initialSubtitleTrackIndex={route.subtitleTrackIndex}
          onClose={() => setRoute({ screen: 'detail', item: route.item })}
        />
      );

    case 'detail':
      return (
        <TvDetailScreen
          item={route.item}
          apiClient={tvApiClient}
          onBack={() => setRoute({ screen: 'browse' })}
          onPlay={(target, startFromBeginning, subtitleTrackIndex) =>
            setRoute({
              screen: 'player',
              item: target,
              startFromBeginning,
              subtitleTrackIndex,
            })
          }
        />
      );

    case 'browse':
      return (
        <TvBrowseScreen
          apiClient={tvApiClient}
          onSelectMedia={(item) => setRoute({ screen: 'detail', item })}
          onSignOut={() => {
            void clearSession(tvStorageAdapter);
            setRoute({ screen: 'browse' });
          }}
        />
      );
  }
}

export function App(): ReactElement {
  return (
    <QueryClientProvider client={queryClient}>
      <TvRouter />
    </QueryClientProvider>
  );
}
