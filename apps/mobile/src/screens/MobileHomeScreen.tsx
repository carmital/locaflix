import { useMemo, useState, type ReactElement } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Image,
  Pressable,
  RefreshControl,
  SafeAreaView,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import {
  calculateProgressPercent,
  formatRuntime,
  formatStreamingModeBadge,
  formatTimecode,
  normalizeBaseUrl,
  useAuthStore,
  useCatalogSections,
  useConnectionStore,
  type LocaflixApiClient,
  type MediaItem,
} from '@locaflix/core-sdk';
import { CINEMA_COLORS, TOUCH_TARGET_MIN_PT } from '../theme/cinemaTheme.js';

export type MobileCategory = 'all' | 'movies' | 'series';

export interface MobileHomeScreenProps {
  apiClient: LocaflixApiClient;
  onSelectMedia: (item: MediaItem) => void;
  onPlayMedia: (item: MediaItem, startFromBeginning?: boolean) => void;
  onOpenPairTv: () => void;
  onLogout: () => void;
}

function resolveArtworkSource(
  relativeOrAbsoluteUrl: string | null,
  activeBaseUrl: string,
  accessToken: string | null,
): { uri: string; headers?: Record<string, string> } | null {
  if (!relativeOrAbsoluteUrl) {
    return null;
  }
  const uri =
    relativeOrAbsoluteUrl.startsWith('http://') || relativeOrAbsoluteUrl.startsWith('https://')
      ? relativeOrAbsoluteUrl
      : `${normalizeBaseUrl(activeBaseUrl)}${
          relativeOrAbsoluteUrl.startsWith('/') ? relativeOrAbsoluteUrl : `/${relativeOrAbsoluteUrl}`
        }`;
  return accessToken
    ? { uri, headers: { Authorization: `Bearer ${accessToken}` } }
    : { uri };
}

export function MobileHomeScreen({
  apiClient,
  onSelectMedia,
  onPlayMedia,
  onOpenPairTv,
  onLogout,
}: MobileHomeScreenProps): ReactElement {
  const connectionMode = useConnectionStore((s) => s.mode);
  const activeBaseUrl = useConnectionStore((s) => s.activeBaseUrl);
  const accessToken = useAuthStore((s) => s.accessToken);

  const [category, setCategory] = useState<MobileCategory>('all');
  const [searchQuery, setSearchQuery] = useState('');

  const catalogQuery = useCatalogSections(
    apiClient,
    searchQuery.trim().length > 0 ? { search: searchQuery.trim() } : undefined,
    true,
  );

  const isSearching = searchQuery.trim().length > 0;

  const { filteredContinueWatching, filteredRows } = useMemo(() => {
    if (!catalogQuery.data) {
      return { filteredContinueWatching: [] as MediaItem[], filteredRows: [] };
    }
    const matchesCategory = (item: MediaItem): boolean => {
      if (category === 'movies') {
        return item.mediaType === 'MOVIE';
      }
      if (category === 'series') {
        return item.mediaType === 'EPISODE';
      }
      return true;
    };
    return {
      filteredContinueWatching: catalogQuery.data.continueWatching.filter(matchesCategory),
      filteredRows: catalogQuery.data.rows
        .map((row) => ({ ...row, items: row.items.filter(matchesCategory) }))
        .filter((row) => row.items.length > 0),
    };
  }, [catalogQuery.data, category]);

  const featuredHero = catalogQuery.data?.featuredHero ?? null;

  function renderPosterCard(item: MediaItem, showProgress: boolean): ReactElement {
    const posterSource = resolveArtworkSource(item.posterUrl, activeBaseUrl, accessToken);
    const progressPercent =
      item.resumePositionSeconds !== null
        ? calculateProgressPercent(item.resumePositionSeconds, item.durationSeconds)
        : 0;
    const hasProgress = showProgress && progressPercent > 0;

    return (
      <Pressable
        testID={`mobile-card-${item.id}`}
        accessibilityRole="button"
        accessibilityLabel={`Open ${item.title}`}
        onPress={() => onSelectMedia(item)}
        style={styles.card}
      >
        <View style={styles.cardPosterBox}>
          {posterSource ? (
            <Image
              source={posterSource}
              accessibilityLabel={`${item.title} poster`}
              resizeMode="cover"
              style={styles.cardPosterImage}
            />
          ) : (
            <View style={styles.cardPosterFallback}>
              <Text style={styles.cardPosterFallbackText} numberOfLines={2}>
                {item.title}
              </Text>
            </View>
          )}

          <View style={styles.cardBadgeRow}>
            <Text style={styles.resolutionBadge}>{item.resolutionBadge}</Text>
            <Text
              style={[
                styles.modeBadge,
                item.streamingMode === 'DIRECT_PLAY' && styles.modeDirectPlay,
                item.streamingMode === 'DIRECT_STREAM_REMUX' && styles.modeDirectStream,
                item.streamingMode === 'HLS_TRANSCODE' && styles.modeTranscode,
              ]}
            >
              {formatStreamingModeBadge(item.streamingMode)}
            </Text>
          </View>

          {hasProgress && (
            <View testID={`mobile-card-progress-track-${item.id}`} style={styles.progressTrack}>
              <View
                testID={`mobile-card-progress-${item.id}`}
                style={[styles.progressFill, { width: `${Math.round(progressPercent)}%` }]}
              />
            </View>
          )}
        </View>

        <View style={styles.cardBody}>
          <Text style={styles.cardTitle} numberOfLines={1}>
            {item.title}
          </Text>
          <Text style={styles.cardMeta} numberOfLines={1}>
            {item.releaseYear !== null ? `${item.releaseYear} • ` : ''}
            {formatRuntime(item.durationSeconds)}
          </Text>
          {hasProgress && item.resumePositionSeconds !== null && (
            <Text style={styles.resumeText}>
              Resume {formatTimecode(item.resumePositionSeconds)}
            </Text>
          )}
        </View>
      </Pressable>
    );
  }

  return (
    <SafeAreaView style={styles.safeArea}>
      {/* Top Bar */}
      <View style={styles.header}>
        <Text style={styles.logo}>LOCAFLIX</Text>
        <View style={styles.headerActions}>
          <View testID="mobile-network-badge" style={styles.networkBadge}>
            <Text style={styles.networkBadgeText}>
              {connectionMode === 'LAN'
                ? 'LAN Direct'
                : connectionMode === 'WAN'
                  ? 'WAN Tunnel'
                  : 'Probing…'}
            </Text>
          </View>

          <Pressable
            accessibilityRole="button"
            accessibilityLabel="Pair TV"
            testID="mobile-open-pair-tv"
            onPress={onOpenPairTv}
            style={styles.headerBtn}
          >
            <Text style={styles.headerBtnText}>Pair TV</Text>
          </Pressable>

          <Pressable
            accessibilityRole="button"
            accessibilityLabel="Sign out"
            testID="mobile-sign-out"
            onPress={onLogout}
            style={styles.headerBtn}
          >
            <Text style={styles.headerBtnText}>Sign Out</Text>
          </Pressable>
        </View>
      </View>

      {/* Search & Category Tabs */}
      <View style={styles.controlsBar}>
        <TextInput
          accessibilityRole="search"
          accessibilityLabel="Search library"
          testID="mobile-search-input"
          value={searchQuery}
          onChangeText={setSearchQuery}
          placeholder="Search movies, shows, genres…"
          placeholderTextColor={CINEMA_COLORS.textMuted}
          style={styles.searchInput}
        />

        <View style={styles.tabRow}>
          {(
            [
              { id: 'all', label: 'Home' },
              { id: 'movies', label: 'Movies' },
              { id: 'series', label: 'TV Shows' },
            ] as const
          ).map((tab) => (
            <Pressable
              key={tab.id}
              accessibilityRole="tab"
              accessibilityLabel={tab.label}
              accessibilityState={{ selected: category === tab.id }}
              onPress={() => setCategory(tab.id)}
              style={[styles.tabPill, category === tab.id && styles.tabPillActive]}
            >
              <Text style={[styles.tabText, category === tab.id && styles.tabTextActive]}>
                {tab.label}
              </Text>
            </Pressable>
          ))}
        </View>
      </View>

      {/* Main Content with Pull-to-Refresh */}
      <ScrollView
        contentContainerStyle={styles.scrollContent}
        refreshControl={
          <RefreshControl
            testID="mobile-home-refresh"
            accessibilityLabel="Pull to refresh library"
            refreshing={catalogQuery.isRefetching}
            onRefresh={() => {
              void catalogQuery.refetch();
            }}
            tintColor={CINEMA_COLORS.accent}
          />
        }
      >
        {catalogQuery.isLoading && (
          <View style={styles.centerBox}>
            <ActivityIndicator size="large" color={CINEMA_COLORS.accent} />
            <Text style={styles.statusText}>Loading your cinema library…</Text>
          </View>
        )}

        {catalogQuery.isError && (
          <View accessibilityRole="alert" style={styles.errorBox}>
            <Text style={styles.errorText}>
              Unable to reach Locaflix server. Pull down to retry.
            </Text>
          </View>
        )}

        {catalogQuery.isSuccess && (
          <>
            {/* Featured Hero Card */}
            {category === 'all' && featuredHero && !isSearching && (
              <View testID="mobile-hero-card" style={styles.heroCard}>
                <View style={styles.heroMetaRow}>
                  <Text style={styles.featuredPill}>FEATURED</Text>
                  <Text style={styles.resolutionBadge}>{featuredHero.resolutionBadge}</Text>
                  <Text style={styles.modeBadge}>
                    {formatStreamingModeBadge(featuredHero.streamingMode)}
                  </Text>
                </View>

                <Text style={styles.heroTitle}>{featuredHero.title}</Text>
                {featuredHero.overview && (
                  <Text style={styles.heroOverview} numberOfLines={3}>
                    {featuredHero.overview}
                  </Text>
                )}

                <View style={styles.heroButtons}>
                  <Pressable
                    accessibilityRole="button"
                    accessibilityLabel={`Play ${featuredHero.title}`}
                    testID="mobile-hero-play"
                    onPress={() => onPlayMedia(featuredHero, false)}
                    style={styles.heroPlayBtn}
                  >
                    <Text style={styles.heroPlayBtnText}>
                      {featuredHero.resumePositionSeconds !== null &&
                      featuredHero.resumePositionSeconds > 10
                        ? `Resume ${formatTimecode(featuredHero.resumePositionSeconds)}`
                        : 'Play'}
                    </Text>
                  </Pressable>

                  <Pressable
                    accessibilityRole="button"
                    accessibilityLabel={`Details for ${featuredHero.title}`}
                    testID="mobile-hero-details"
                    onPress={() => onSelectMedia(featuredHero)}
                    style={styles.heroDetailsBtn}
                  >
                    <Text style={styles.heroDetailsBtnText}>Details</Text>
                  </Pressable>
                </View>
              </View>
            )}

            {/* Continue Watching Horizontal FlatList Rail */}
            {filteredContinueWatching.length > 0 && !isSearching && (
              <View style={styles.railSection}>
                <Text style={styles.railTitle}>Continue Watching</Text>
                <FlatList
                  testID="mobile-rail-continue-watching"
                  horizontal
                  showsHorizontalScrollIndicator={false}
                  data={filteredContinueWatching}
                  keyExtractor={(item) => `cw-${item.id}`}
                  renderItem={({ item }) => renderPosterCard(item, true)}
                  contentContainerStyle={styles.railList}
                />
              </View>
            )}

            {/* Catalog Horizontal FlatList Rails */}
            {filteredRows.map((row) => (
              <View key={row.id} style={styles.railSection}>
                <Text style={styles.railTitle}>{row.title}</Text>
                <FlatList
                  testID={`mobile-rail-${row.id}`}
                  horizontal
                  showsHorizontalScrollIndicator={false}
                  data={row.items}
                  keyExtractor={(item) => `${row.id}-${item.id}`}
                  renderItem={({ item }) => renderPosterCard(item, false)}
                  contentContainerStyle={styles.railList}
                />
              </View>
            ))}

            {filteredRows.length === 0 && (
              <View style={styles.centerBox}>
                <Text style={styles.emptyTitle}>No matching titles</Text>
                <Text style={styles.statusText}>
                  {isSearching
                    ? `No results found for "${searchQuery}".`
                    : 'Add videos to your Locaflix library folders and pull to refresh.'}
                </Text>
              </View>
            )}
          </>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: CINEMA_COLORS.background,
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 16,
    paddingVertical: 10,
    borderBottomWidth: 1,
    borderColor: CINEMA_COLORS.border,
  },
  logo: {
    fontSize: 20,
    fontWeight: '800',
    color: CINEMA_COLORS.accent,
    letterSpacing: 1.2,
  },
  headerActions: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  networkBadge: {
    backgroundColor: 'rgba(16, 185, 129, 0.16)',
    borderColor: 'rgba(16, 185, 129, 0.45)',
    borderWidth: 1,
    borderRadius: 999,
    paddingHorizontal: 10,
    paddingVertical: 4,
  },
  networkBadgeText: {
    fontSize: 11,
    fontWeight: '700',
    color: CINEMA_COLORS.directPlay,
  },
  headerBtn: {
    minHeight: TOUCH_TARGET_MIN_PT,
    paddingHorizontal: 10,
    justifyContent: 'center',
  },
  headerBtnText: {
    fontSize: 12,
    fontWeight: '600',
    color: CINEMA_COLORS.textPrimary,
  },
  controlsBar: {
    paddingHorizontal: 16,
    paddingVertical: 10,
    gap: 10,
  },
  searchInput: {
    minHeight: TOUCH_TARGET_MIN_PT,
    backgroundColor: CINEMA_COLORS.surface,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 12,
    paddingHorizontal: 14,
    color: CINEMA_COLORS.textPrimary,
    fontSize: 14,
  },
  tabRow: {
    flexDirection: 'row',
    gap: 8,
  },
  tabPill: {
    minHeight: TOUCH_TARGET_MIN_PT,
    paddingHorizontal: 14,
    borderRadius: 999,
    backgroundColor: CINEMA_COLORS.surface,
    justifyContent: 'center',
  },
  tabPillActive: {
    backgroundColor: CINEMA_COLORS.accent,
  },
  tabText: {
    fontSize: 13,
    fontWeight: '600',
    color: CINEMA_COLORS.textSecondary,
  },
  tabTextActive: {
    color: CINEMA_COLORS.textPrimary,
  },
  scrollContent: {
    padding: 16,
    gap: 20,
  },
  heroCard: {
    backgroundColor: CINEMA_COLORS.surfaceElevated,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 16,
    padding: 18,
    gap: 10,
  },
  heroMetaRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 6,
  },
  featuredPill: {
    backgroundColor: CINEMA_COLORS.accentMuted,
    color: '#fca5a5',
    fontSize: 10,
    fontWeight: '800',
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 6,
  },
  heroTitle: {
    fontSize: 24,
    fontWeight: '800',
    color: CINEMA_COLORS.textPrimary,
  },
  heroOverview: {
    fontSize: 13,
    color: CINEMA_COLORS.textSecondary,
    lineHeight: 18,
  },
  heroButtons: {
    flexDirection: 'row',
    gap: 10,
    marginTop: 6,
  },
  heroPlayBtn: {
    flex: 1,
    minHeight: TOUCH_TARGET_MIN_PT,
    backgroundColor: CINEMA_COLORS.accent,
    borderRadius: 10,
    alignItems: 'center',
    justifyContent: 'center',
  },
  heroPlayBtnText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 14,
    fontWeight: '700',
  },
  heroDetailsBtn: {
    minHeight: TOUCH_TARGET_MIN_PT,
    paddingHorizontal: 18,
    backgroundColor: CINEMA_COLORS.surface,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 10,
    alignItems: 'center',
    justifyContent: 'center',
  },
  heroDetailsBtnText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 14,
    fontWeight: '600',
  },
  railSection: {
    gap: 10,
  },
  railTitle: {
    fontSize: 17,
    fontWeight: '700',
    color: CINEMA_COLORS.textPrimary,
  },
  railList: {
    gap: 12,
  },
  card: {
    width: 144,
    backgroundColor: CINEMA_COLORS.surface,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 12,
    overflow: 'hidden',
  },
  cardPosterBox: {
    aspectRatio: 2 / 3,
    backgroundColor: CINEMA_COLORS.surfaceElevated,
    position: 'relative',
  },
  cardPosterImage: {
    width: '100%',
    height: '100%',
  },
  cardPosterFallback: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    padding: 10,
  },
  cardPosterFallbackText: {
    color: CINEMA_COLORS.textSecondary,
    fontSize: 12,
    fontWeight: '600',
    textAlign: 'center',
  },
  cardBadgeRow: {
    position: 'absolute',
    top: 6,
    left: 6,
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 4,
  },
  resolutionBadge: {
    backgroundColor: 'rgba(0,0,0,0.75)',
    color: CINEMA_COLORS.textPrimary,
    fontSize: 10,
    fontWeight: '700',
    paddingHorizontal: 6,
    paddingVertical: 2,
    borderRadius: 4,
  },
  modeBadge: {
    backgroundColor: 'rgba(255,255,255,0.14)',
    color: CINEMA_COLORS.textPrimary,
    fontSize: 10,
    fontWeight: '700',
    paddingHorizontal: 6,
    paddingVertical: 2,
    borderRadius: 4,
  },
  modeDirectPlay: {
    backgroundColor: CINEMA_COLORS.directPlay,
    color: '#000000',
  },
  modeDirectStream: {
    backgroundColor: CINEMA_COLORS.directStream,
    color: '#000000',
  },
  modeTranscode: {
    backgroundColor: CINEMA_COLORS.transcode,
    color: '#000000',
  },
  progressTrack: {
    position: 'absolute',
    bottom: 0,
    left: 0,
    right: 0,
    height: 4,
    backgroundColor: 'rgba(0,0,0,0.7)',
  },
  progressFill: {
    height: '100%',
    backgroundColor: CINEMA_COLORS.accent,
  },
  cardBody: {
    padding: 10,
    gap: 3,
  },
  cardTitle: {
    fontSize: 13,
    fontWeight: '600',
    color: CINEMA_COLORS.textPrimary,
  },
  cardMeta: {
    fontSize: 11,
    color: CINEMA_COLORS.textSecondary,
  },
  resumeText: {
    fontSize: 11,
    fontWeight: '600',
    color: CINEMA_COLORS.transcode,
  },
  centerBox: {
    padding: 32,
    alignItems: 'center',
    gap: 10,
  },
  emptyTitle: {
    fontSize: 16,
    fontWeight: '700',
    color: CINEMA_COLORS.textPrimary,
  },
  statusText: {
    fontSize: 13,
    color: CINEMA_COLORS.textSecondary,
    textAlign: 'center',
  },
  errorBox: {
    backgroundColor: CINEMA_COLORS.dangerSurface,
    borderColor: CINEMA_COLORS.danger,
    borderWidth: 1,
    borderRadius: 12,
    padding: 14,
  },
  errorText: {
    color: '#fecaca',
    fontSize: 13,
  },
});
