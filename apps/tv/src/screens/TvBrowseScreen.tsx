import { useMemo, useState, type ReactElement } from 'react';
import { ActivityIndicator, SafeAreaView, ScrollView, StyleSheet, Text, View } from 'react-native';
import {
  useAuthStore,
  useCatalogSections,
  useConnectionStore,
  type LocaflixApiClient,
  type MediaItem,
} from '@locaflix/core-sdk';
import { TvFocusRail } from '../components/TvFocusRail.js';
import { TvHeroSpotlight } from '../components/TvHeroSpotlight.js';
import { TvSidebar } from '../components/TvSidebar.js';
import type { TvNavSection } from '../navigation/focusNavigation.js';
import { TV_THEME } from '../theme/tvTheme.js';

export interface TvBrowseScreenProps {
  apiClient: LocaflixApiClient;
  onSelectMedia: (item: MediaItem) => void;
  onSignOut: () => void;
}

interface BuiltRail {
  id: string;
  title: string;
  items: MediaItem[];
  showProgress: boolean;
}

export function TvBrowseScreen({
  apiClient,
  onSelectMedia,
  onSignOut,
}: TvBrowseScreenProps): ReactElement {
  const activeBaseUrl = useConnectionStore((s) => s.activeBaseUrl);
  const connectionMode = useConnectionStore((s) => s.mode);
  const accessToken = useAuthStore((s) => s.accessToken);
  const user = useAuthStore((s) => s.user);

  const [activeSection, setActiveSection] = useState<TvNavSection>('home');
  const [focusedItem, setFocusedItem] = useState<MediaItem | null>(null);
  const [railMemory, setRailMemory] = useState<Record<string, number>>({});

  const catalogQuery = useCatalogSections(apiClient, undefined, true);

  const rails = useMemo<BuiltRail[]>(() => {
    if (!catalogQuery.data) {
      return [];
    }
    const matchesSection = (item: MediaItem): boolean => {
      if (activeSection === 'movies') {
        return item.mediaType === 'MOVIE';
      }
      if (activeSection === 'series') {
        return item.mediaType === 'EPISODE';
      }
      return true;
    };

    const built: BuiltRail[] = [];
    const continueWatching = catalogQuery.data.continueWatching.filter(matchesSection);
    if (continueWatching.length > 0) {
      built.push({
        id: 'continue-watching',
        title: 'Continue Watching',
        items: continueWatching,
        showProgress: true,
      });
    }
    for (const row of catalogQuery.data.rows) {
      const items = row.items.filter(matchesSection);
      if (items.length > 0) {
        built.push({
          id: row.id,
          title: row.title,
          items,
          showProgress: false,
        });
      }
    }
    return built;
  }, [activeSection, catalogQuery.data]);

  const spotlightItem =
    focusedItem ??
    rails[0]?.items[0] ??
    catalogQuery.data?.featuredHero ??
    null;

  return (
    <SafeAreaView style={styles.safeArea}>
      <View style={styles.overscanFrame}>
        <TvSidebar
          activeSection={activeSection}
          onSelectSection={(section) => {
            setActiveSection(section);
            setFocusedItem(null);
          }}
          onSignOut={onSignOut}
          preferFocus={rails.length === 0}
        />

        <View style={styles.mainStage}>
          <View style={styles.topStatusBar}>
            <Text style={styles.sectionHeading}>
              {activeSection === 'home'
                ? 'Home'
                : activeSection === 'movies'
                  ? 'Movies'
                  : activeSection === 'series'
                    ? 'TV Series'
                    : activeSection === 'search'
                      ? 'Search Library'
                      : 'TV Settings'}
            </Text>
            <Text testID="tv-browse-connection-badge" style={styles.connectionBadge}>
              {connectionMode === 'LAN' ? 'LAN Direct' : 'WAN Tunnel'}
              {user ? ` • ${user.displayName}` : ''}
            </Text>
          </View>

          {activeSection === 'settings' ? (
            <View testID="tv-settings-panel" style={styles.infoPanel}>
              <Text style={styles.infoTitle}>Locaflix TV Connection</Text>
              <Text style={styles.infoText}>Server: {activeBaseUrl}</Text>
              <Text style={styles.infoText}>Mode: {connectionMode}</Text>
              <Text style={styles.infoText}>Account: {user?.username ?? 'Not signed in'}</Text>
            </View>
          ) : (
            <ScrollView contentContainerStyle={styles.scrollContent}>
              {catalogQuery.isLoading && (
                <View style={styles.centerBox}>
                  <ActivityIndicator size="large" color={TV_THEME.accent} />
                  <Text style={styles.statusText}>Loading living-room catalog…</Text>
                </View>
              )}

              {catalogQuery.isError && (
                <View accessibilityRole="alert" style={styles.errorBox}>
                  <Text style={styles.errorText}>
                    Unable to load library from Locaflix server.
                  </Text>
                </View>
              )}

              {catalogQuery.isSuccess && (
                <>
                  <TvHeroSpotlight
                    item={spotlightItem}
                    activeBaseUrl={activeBaseUrl}
                    accessToken={accessToken}
                  />

                  {rails.map((rail, railIdx) => (
                    <TvFocusRail
                      key={rail.id}
                      railId={rail.id}
                      title={rail.title}
                      items={rail.items}
                      activeBaseUrl={activeBaseUrl}
                      accessToken={accessToken}
                      preferredItemIndex={railIdx === 0 ? (railMemory[rail.id] ?? 0) : undefined}
                      showProgress={rail.showProgress}
                      onFocusItem={(item, itemIndex) => {
                        setFocusedItem(item);
                        setRailMemory((prev) => ({ ...prev, [rail.id]: itemIndex }));
                      }}
                      onPressItem={onSelectMedia}
                    />
                  ))}
                </>
              )}
            </ScrollView>
          )}
        </View>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: TV_THEME.background,
  },
  overscanFrame: {
    flex: 1,
    flexDirection: 'row',
    paddingHorizontal: TV_THEME.overscanPaddingPercent,
    paddingVertical: TV_THEME.overscanPaddingPercent,
    gap: 32,
  },
  mainStage: {
    flex: 1,
    gap: 20,
  },
  topStatusBar: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  sectionHeading: {
    fontSize: 32,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
  },
  connectionBadge: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '700',
    color: TV_THEME.directPlay,
  },
  scrollContent: {
    gap: 28,
    paddingBottom: 40,
  },
  centerBox: {
    padding: 48,
    alignItems: 'center',
    gap: 16,
  },
  statusText: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.textSecondary,
  },
  errorBox: {
    padding: 24,
    borderRadius: 16,
    backgroundColor: 'rgba(127, 29, 29, 0.5)',
    borderWidth: 1,
    borderColor: '#ef4444',
  },
  errorText: {
    fontSize: TV_THEME.minReadableFontSp,
    color: '#fecaca',
  },
  infoPanel: {
    backgroundColor: TV_THEME.surface,
    borderWidth: 1,
    borderColor: TV_THEME.border,
    borderRadius: 20,
    padding: 32,
    gap: 16,
  },
  infoTitle: {
    fontSize: 32,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
  },
  infoText: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.textSecondary,
  },
});
