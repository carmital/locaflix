import { useEffect, useMemo, useState, type ReactElement } from 'react';
import { ActivityIndicator, SafeAreaView, StyleSheet, Text, View } from 'react-native';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import {
  useAuthStore,
  useConnectionStore,
  usePreferencesStore,
  type LocaflixApiClient,
  type MdnsDiscoveryAdapter,
  type MediaItem,
} from '@locaflix/core-sdk';
import { mobileMdnsAdapter } from './discovery/ZeroconfDiscoveryBridge.js';
import { mobileApiClient } from './lib/mobileApiClient.js';
import { mobileStorageAdapter } from './platform/mobilePlatform.js';
import { MobileDetailScreen } from './screens/MobileDetailScreen.js';
import { MobileHomeScreen } from './screens/MobileHomeScreen.js';
import { MobileLoginScreen } from './screens/MobileLoginScreen.js';
import { MobilePlayerScreen } from './screens/MobilePlayerScreen.js';
import { QrPairScannerScreen } from './screens/QrPairScannerScreen.js';
import { CINEMA_COLORS } from './theme/cinemaTheme.js';

export interface MobileAppProps {
  apiClient?: LocaflixApiClient;
  mdnsAdapter?: MdnsDiscoveryAdapter;
  queryClient?: QueryClient;
}

type MobileRoute =
  | { screen: 'home' }
  | { screen: 'detail'; item: MediaItem }
  | { screen: 'player'; item: MediaItem; startFromBeginning: boolean }
  | { screen: 'pair-tv' };

function MobileShell({
  apiClient,
  mdnsAdapter,
}: {
  apiClient: LocaflixApiClient;
  mdnsAdapter: MdnsDiscoveryAdapter;
}): ReactElement {
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const isHydrated = useAuthStore((s) => s.isHydrated);
  const hydrateAuth = useAuthStore((s) => s.hydrate);
  const clearSession = useAuthStore((s) => s.clearSession);

  const hydrateConnection = useConnectionStore((s) => s.hydrate);
  const probeAndConnect = useConnectionStore((s) => s.probeAndConnect);
  const hydratePreferences = usePreferencesStore((s) => s.hydrate);

  const [route, setRoute] = useState<MobileRoute>({ screen: 'home' });

  useEffect(() => {
    let active = true;
    async function bootstrap(): Promise<void> {
      await hydrateConnection(mobileStorageAdapter);
      await hydratePreferences(mobileStorageAdapter);
      await hydrateAuth(mobileStorageAdapter);
      if (active) {
        await probeAndConnect({ mdnsAdapter });
      }
    }
    void bootstrap();
    return () => {
      active = false;
    };
  }, [hydrateAuth, hydrateConnection, hydratePreferences, mdnsAdapter, probeAndConnect]);

  if (!isHydrated) {
    return (
      <SafeAreaView style={styles.splash}>
        <View style={styles.splashBox}>
          <ActivityIndicator size="large" color={CINEMA_COLORS.accent} />
          <Text style={styles.splashText}>Initializing Locaflix…</Text>
        </View>
      </SafeAreaView>
    );
  }

  if (!isAuthenticated) {
    return <MobileLoginScreen apiClient={apiClient} mdnsAdapter={mdnsAdapter} />;
  }

  switch (route.screen) {
    case 'home':
      return (
        <MobileHomeScreen
          apiClient={apiClient}
          onSelectMedia={(item) => setRoute({ screen: 'detail', item })}
          onPlayMedia={(item, startFromBeginning = false) =>
            setRoute({ screen: 'player', item, startFromBeginning })
          }
          onOpenPairTv={() => setRoute({ screen: 'pair-tv' })}
          onLogout={() => {
            setRoute({ screen: 'home' });
            void clearSession(mobileStorageAdapter);
          }}
        />
      );
    case 'detail':
      return (
        <MobileDetailScreen
          item={route.item}
          apiClient={apiClient}
          onBack={() => setRoute({ screen: 'home' })}
          onPlay={(item, startFromBeginning = false) =>
            setRoute({ screen: 'player', item, startFromBeginning })
          }
        />
      );
    case 'player':
      return (
        <MobilePlayerScreen
          item={route.item}
          apiClient={apiClient}
          startFromBeginning={route.startFromBeginning}
          onClose={() => setRoute({ screen: 'home' })}
        />
      );
    case 'pair-tv':
      return (
        <QrPairScannerScreen
          apiClient={apiClient}
          onBack={() => setRoute({ screen: 'home' })}
        />
      );
  }
}

export function App({
  apiClient = mobileApiClient,
  mdnsAdapter = mobileMdnsAdapter,
  queryClient,
}: MobileAppProps): ReactElement {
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
      <MobileShell apiClient={apiClient} mdnsAdapter={mdnsAdapter} />
    </QueryClientProvider>
  );
}

const styles = StyleSheet.create({
  splash: {
    flex: 1,
    backgroundColor: CINEMA_COLORS.background,
    alignItems: 'center',
    justifyContent: 'center',
  },
  splashBox: {
    alignItems: 'center',
    gap: 12,
  },
  splashText: {
    color: CINEMA_COLORS.textSecondary,
    fontSize: 14,
  },
});
