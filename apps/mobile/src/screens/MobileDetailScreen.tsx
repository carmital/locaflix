import { useEffect, useState, type ReactElement } from 'react';
import {
  ActivityIndicator,
  Pressable,
  SafeAreaView,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import {
  formatAudioChannels,
  formatRuntime,
  formatStreamingModeBadge,
  formatTimecode,
  useSeriesDetail,
  type LocaflixApiClient,
  type MediaItem,
} from '@locaflix/core-sdk';
import { CINEMA_COLORS, TOUCH_TARGET_MIN_PT } from '../theme/cinemaTheme.js';

export interface MobileDetailScreenProps {
  item: MediaItem;
  apiClient: LocaflixApiClient;
  onBack: () => void;
  onPlay: (item: MediaItem, startFromBeginning?: boolean) => void;
}

export function MobileDetailScreen({
  item,
  apiClient,
  onBack,
  onPlay,
}: MobileDetailScreenProps): ReactElement {
  const seriesQuery = useSeriesDetail(apiClient, item.seriesId);
  const [selectedSeasonNumber, setSelectedSeasonNumber] = useState<number>(
    item.seasonNumber ?? 1,
  );

  useEffect(() => {
    setSelectedSeasonNumber(item.seasonNumber ?? 1);
  }, [item.id, item.seasonNumber]);

  const hasResume = item.resumePositionSeconds !== null && item.resumePositionSeconds > 10;
  const activeSeason =
    seriesQuery.data?.seasons.find((s) => s.seasonNumber === selectedSeasonNumber) ??
    seriesQuery.data?.seasons[0] ??
    null;

  return (
    <SafeAreaView style={styles.safeArea}>
      <View style={styles.topBar}>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel="Go back"
          testID="mobile-detail-back"
          onPress={onBack}
          style={styles.backBtn}
        >
          <Text style={styles.backBtnText}>← Back</Text>
        </Pressable>
        <Text style={styles.topBarTitle} numberOfLines={1}>
          {item.title}
        </Text>
      </View>

      <ScrollView contentContainerStyle={styles.content}>
        {/* Title & Streaming Badges */}
        <View style={styles.badgeRow}>
          <Text style={styles.badge}>{item.resolutionBadge}</Text>
          {item.hdrFormat !== 'SDR' && (
            <Text style={styles.hdrBadge}>
              {item.hdrFormat === 'DOLBY_VISION' ? 'Dolby Vision' : 'HDR10'}
            </Text>
          )}
          <Text style={styles.badge}>
            {formatAudioChannels(item.audioChannels, item.audioCodec)}
          </Text>
          <Text testID="mobile-detail-mode-badge" style={styles.modeBadge}>
            {formatStreamingModeBadge(item.streamingMode)}
          </Text>
        </View>

        <Text style={styles.title}>{item.title}</Text>
        <Text style={styles.subtitle}>
          {item.releaseYear !== null ? `${item.releaseYear} • ` : ''}
          {item.ageRating ? `${item.ageRating} • ` : ''}
          {formatRuntime(item.durationSeconds)}
        </Text>

        {item.overview && <Text style={styles.overview}>{item.overview}</Text>}

        {/* Primary Playback CTAs */}
        <View style={styles.ctaRow}>
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={
              hasResume
                ? `Resume ${item.title} from ${formatTimecode(item.resumePositionSeconds ?? 0)}`
                : `Play ${item.title}`
            }
            testID="mobile-detail-play"
            onPress={() => onPlay(item, false)}
            style={styles.playBtn}
          >
            <Text style={styles.playBtnText}>
              {hasResume
                ? `Resume ${formatTimecode(item.resumePositionSeconds ?? 0)}`
                : 'Play Now'}
            </Text>
          </Pressable>

          {hasResume && (
            <Pressable
              accessibilityRole="button"
              accessibilityLabel={`Start ${item.title} over`}
              testID="mobile-detail-start-over"
              onPress={() => onPlay(item, true)}
              style={styles.secondaryBtn}
            >
              <Text style={styles.secondaryBtnText}>Start Over</Text>
            </Pressable>
          )}
        </View>

        {/* Technical Stream Diagnostics */}
        <View style={styles.sectionCard}>
          <Text style={styles.sectionTitle}>Stream Diagnostics</Text>
          <View style={styles.specRow}>
            <Text style={styles.specLabel}>Delivery Tier</Text>
            <Text style={styles.specValue}>{formatStreamingModeBadge(item.streamingMode)}</Text>
          </View>
          <View style={styles.specRow}>
            <Text style={styles.specLabel}>Container / Video</Text>
            <Text style={styles.specValue}>
              {item.containerFormat.toUpperCase()} • {item.videoCodec.toUpperCase()} ({item.width}×
              {item.height})
            </Text>
          </View>
          <View style={styles.specRow}>
            <Text style={styles.specLabel}>Audio</Text>
            <Text style={styles.specValue}>
              {formatAudioChannels(item.audioChannels, item.audioCodec)}
            </Text>
          </View>
          <View style={styles.specRow}>
            <Text style={styles.specLabel}>Subtitles</Text>
            <Text style={styles.specValue}>
              {item.subtitles.length > 0
                ? item.subtitles.map((t) => t.label).join(', ')
                : 'None'}
            </Text>
          </View>
        </View>

        {/* Series Season & Episode Picker */}
        {item.seriesId !== null && (
          <View style={styles.sectionCard}>
            <Text style={styles.sectionTitle}>
              {seriesQuery.data?.title ?? 'Episodes'}
            </Text>

            {seriesQuery.isLoading && (
              <ActivityIndicator size="small" color={CINEMA_COLORS.accent} />
            )}

            {seriesQuery.data && (
              <>
                <ScrollView
                  horizontal
                  showsHorizontalScrollIndicator={false}
                  contentContainerStyle={styles.seasonTabs}
                >
                  {seriesQuery.data.seasons.map((season) => (
                    <Pressable
                      key={season.id}
                      accessibilityRole="tab"
                      accessibilityLabel={`Season ${season.seasonNumber}`}
                      accessibilityState={{ selected: activeSeason?.id === season.id }}
                      onPress={() => setSelectedSeasonNumber(season.seasonNumber)}
                      style={[
                        styles.seasonPill,
                        activeSeason?.id === season.id && styles.seasonPillActive,
                      ]}
                    >
                      <Text style={styles.seasonPillText}>Season {season.seasonNumber}</Text>
                    </Pressable>
                  ))}
                </ScrollView>

                <View style={styles.episodeList}>
                  {(activeSeason?.episodes ?? []).map((episode) => (
                    <Pressable
                      key={episode.id}
                      testID={`mobile-episode-${episode.id}`}
                      accessibilityRole="button"
                      accessibilityLabel={`Play episode ${episode.title}`}
                      onPress={() => onPlay(episode, false)}
                      style={styles.episodeRow}
                    >
                      <View style={styles.episodeInfo}>
                        <Text style={styles.episodeTitle}>
                          E{String(episode.episodeNumber ?? 1).padStart(2, '0')} • {episode.title}
                        </Text>
                        <Text style={styles.episodeMeta}>
                          {formatRuntime(episode.durationSeconds)} •{' '}
                          {formatStreamingModeBadge(episode.streamingMode)}
                        </Text>
                      </View>
                      <Text style={styles.episodePlayLabel}>Play</Text>
                    </Pressable>
                  ))}
                </View>
              </>
            )}
          </View>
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
  topBar: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 14,
    paddingVertical: 10,
    borderBottomWidth: 1,
    borderColor: CINEMA_COLORS.border,
    gap: 12,
  },
  backBtn: {
    minHeight: TOUCH_TARGET_MIN_PT,
    justifyContent: 'center',
    paddingHorizontal: 6,
  },
  backBtnText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 15,
    fontWeight: '600',
  },
  topBarTitle: {
    flex: 1,
    color: CINEMA_COLORS.textPrimary,
    fontSize: 16,
    fontWeight: '700',
  },
  content: {
    padding: 18,
    gap: 14,
  },
  badgeRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 8,
  },
  badge: {
    backgroundColor: CINEMA_COLORS.surfaceElevated,
    color: CINEMA_COLORS.textPrimary,
    fontSize: 11,
    fontWeight: '700',
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 6,
  },
  hdrBadge: {
    backgroundColor: 'rgba(245, 158, 11, 0.2)',
    color: CINEMA_COLORS.transcode,
    fontSize: 11,
    fontWeight: '700',
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 6,
  },
  modeBadge: {
    backgroundColor: 'rgba(16, 185, 129, 0.2)',
    color: CINEMA_COLORS.directPlay,
    fontSize: 11,
    fontWeight: '700',
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 6,
  },
  title: {
    fontSize: 26,
    fontWeight: '800',
    color: CINEMA_COLORS.textPrimary,
  },
  subtitle: {
    fontSize: 13,
    color: CINEMA_COLORS.textSecondary,
  },
  overview: {
    fontSize: 14,
    lineHeight: 20,
    color: CINEMA_COLORS.textSecondary,
  },
  ctaRow: {
    flexDirection: 'row',
    gap: 10,
    marginTop: 4,
  },
  playBtn: {
    flex: 1,
    minHeight: 48,
    backgroundColor: CINEMA_COLORS.accent,
    borderRadius: 12,
    alignItems: 'center',
    justifyContent: 'center',
  },
  playBtnText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 15,
    fontWeight: '700',
  },
  secondaryBtn: {
    minHeight: 48,
    paddingHorizontal: 16,
    backgroundColor: CINEMA_COLORS.surface,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 12,
    alignItems: 'center',
    justifyContent: 'center',
  },
  secondaryBtnText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 14,
    fontWeight: '600',
  },
  sectionCard: {
    backgroundColor: CINEMA_COLORS.surface,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 14,
    padding: 14,
    gap: 10,
  },
  sectionTitle: {
    fontSize: 14,
    fontWeight: '700',
    color: CINEMA_COLORS.textPrimary,
    textTransform: 'uppercase',
  },
  specRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    gap: 10,
  },
  specLabel: {
    fontSize: 13,
    color: CINEMA_COLORS.textSecondary,
  },
  specValue: {
    fontSize: 13,
    fontWeight: '600',
    color: CINEMA_COLORS.textPrimary,
  },
  seasonTabs: {
    gap: 8,
  },
  seasonPill: {
    minHeight: TOUCH_TARGET_MIN_PT,
    paddingHorizontal: 14,
    borderRadius: 999,
    backgroundColor: CINEMA_COLORS.surfaceElevated,
    justifyContent: 'center',
  },
  seasonPillActive: {
    backgroundColor: CINEMA_COLORS.accent,
  },
  seasonPillText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 13,
    fontWeight: '600',
  },
  episodeList: {
    gap: 8,
  },
  episodeRow: {
    minHeight: 52,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    backgroundColor: CINEMA_COLORS.background,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 10,
    paddingHorizontal: 12,
    paddingVertical: 8,
  },
  episodeInfo: {
    flex: 1,
    gap: 2,
  },
  episodeTitle: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 14,
    fontWeight: '600',
  },
  episodeMeta: {
    color: CINEMA_COLORS.textSecondary,
    fontSize: 12,
  },
  episodePlayLabel: {
    color: CINEMA_COLORS.accent,
    fontSize: 13,
    fontWeight: '700',
    marginLeft: 10,
  },
});
