import { useState, type ReactElement } from 'react';
import {
  FlatList,
  Pressable,
  SafeAreaView,
  ScrollView,
  StyleSheet,
  TVFocusGuideView,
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
import { TV_THEME } from '../theme/tvTheme.js';

export interface TvDetailScreenProps {
  item: MediaItem;
  apiClient: LocaflixApiClient;
  onPlay: (target: MediaItem, startFromBeginning: boolean, subtitleTrackIndex: number | null) => void;
  onBack: () => void;
}

export function TvDetailScreen({
  item,
  apiClient,
  onPlay,
  onBack,
}: TvDetailScreenProps): ReactElement {
  const [selectedSubtitleIndex, setSelectedSubtitleIndex] = useState<number | null>(
    item.subtitles[0]?.streamIndex ?? null,
  );
  const [selectedSeasonNumber, setSelectedSeasonNumber] = useState<number>(
    item.seasonNumber ?? 1,
  );

  const seriesQuery = useSeriesDetail(apiClient, item.seriesId);
  const activeSeason = seriesQuery.data?.seasons.find(
    (s) => s.seasonNumber === selectedSeasonNumber,
  ) ?? seriesQuery.data?.seasons[0];

  const hasResume = item.resumePositionSeconds !== null && item.resumePositionSeconds > 10;

  return (
    <SafeAreaView style={styles.safeArea}>
      <ScrollView contentContainerStyle={styles.overscanFrame}>
        <View style={styles.topRow}>
          <Pressable
            testID="tv-detail-back"
            accessibilityRole="button"
            accessibilityLabel="Back to catalog"
            onPress={onBack}
            style={({ focused }) => [styles.actionBtn, focused && styles.focusedBtn]}
          >
            <Text style={styles.actionBtnText}>← Back</Text>
          </Pressable>
          <Text testID="tv-detail-mode" style={styles.modeBadge}>
            {formatStreamingModeBadge(item.streamingMode)} • {item.resolutionBadge}
          </Text>
        </View>

        <View style={styles.infoBlock}>
          <Text testID="tv-detail-title" style={styles.title}>
            {item.title}
          </Text>
          <Text style={styles.techSpecs}>
            {item.releaseYear !== null ? `${item.releaseYear} • ` : ''}
            {formatRuntime(item.durationSeconds)} • {item.videoCodec.toUpperCase()} ({item.hdrFormat}) •{' '}
            {item.audioCodec.toUpperCase()} {formatAudioChannels(item.audioChannels)}
          </Text>
          {item.overview && <Text style={styles.overview}>{item.overview}</Text>}
        </View>

        <TVFocusGuideView autoFocus style={styles.actionRow}>
          <Pressable
            testID="tv-detail-play"
            hasTVPreferredFocus
            accessibilityRole="button"
            accessibilityLabel={hasResume ? 'Resume playback' : 'Play now'}
            onPress={() => onPlay(item, false, selectedSubtitleIndex)}
            style={({ focused }) => [styles.primaryBtn, focused && styles.focusedBtn]}
          >
            <Text style={styles.primaryBtnText}>
              {hasResume && item.resumePositionSeconds !== null
                ? `Resume (${formatTimecode(item.resumePositionSeconds)})`
                : 'Play'}
            </Text>
          </Pressable>

          {hasResume && (
            <Pressable
              testID="tv-detail-start-over"
              accessibilityRole="button"
              accessibilityLabel="Start from beginning"
              onPress={() => onPlay(item, true, selectedSubtitleIndex)}
              style={({ focused }) => [styles.actionBtn, focused && styles.focusedBtn]}
            >
              <Text style={styles.actionBtnText}>Start Over</Text>
            </Pressable>
          )}
        </TVFocusGuideView>

        {/* Subtitle Selector */}
        <View style={styles.section}>
          <Text style={styles.sectionTitle}>Subtitles</Text>
          <TVFocusGuideView autoFocus style={styles.pillRow}>
            <Pressable
              testID="tv-detail-sub-off"
              accessibilityRole="button"
              accessibilityState={{ selected: selectedSubtitleIndex === null }}
              onPress={() => setSelectedSubtitleIndex(null)}
              style={({ focused }) => [
                styles.pillBtn,
                selectedSubtitleIndex === null && styles.pillActive,
                focused && styles.focusedBtn,
              ]}
            >
              <Text style={styles.pillText}>Off</Text>
            </Pressable>
            {item.subtitles.map((track) => (
              <Pressable
                key={track.id}
                testID={`tv-detail-sub-${track.streamIndex}`}
                accessibilityRole="button"
                accessibilityState={{ selected: selectedSubtitleIndex === track.streamIndex }}
                onPress={() => setSelectedSubtitleIndex(track.streamIndex)}
                style={({ focused }) => [
                  styles.pillBtn,
                  selectedSubtitleIndex === track.streamIndex && styles.pillActive,
                  focused && styles.focusedBtn,
                ]}
              >
                <Text style={styles.pillText}>{track.label}</Text>
              </Pressable>
            ))}
          </TVFocusGuideView>
        </View>

        {/* Series Seasons & Episodes Rail */}
        {seriesQuery.data && seriesQuery.data.seasons.length > 0 && (
          <View style={styles.section}>
            <Text style={styles.sectionTitle}>Episodes</Text>
            <TVFocusGuideView autoFocus style={styles.pillRow}>
              {seriesQuery.data.seasons.map((season) => (
                <Pressable
                  key={season.id}
                  testID={`tv-detail-season-${season.seasonNumber}`}
                  accessibilityRole="tab"
                  accessibilityState={{ selected: activeSeason?.seasonNumber === season.seasonNumber }}
                  onPress={() => setSelectedSeasonNumber(season.seasonNumber)}
                  style={({ focused }) => [
                    styles.pillBtn,
                    activeSeason?.seasonNumber === season.seasonNumber && styles.pillActive,
                    focused && styles.focusedBtn,
                  ]}
                >
                  <Text style={styles.pillText}>Season {season.seasonNumber}</Text>
                </Pressable>
              ))}
            </TVFocusGuideView>

            {activeSeason && (
              <FlatList
                testID="tv-detail-episodes-rail"
                horizontal
                data={activeSeason.episodes}
                keyExtractor={(ep) => `tv-ep-${ep.id}`}
                contentContainerStyle={styles.episodeRail}
                renderItem={({ item: ep }) => (
                  <Pressable
                    testID={`tv-detail-episode-${ep.id}`}
                    accessibilityRole="button"
                    accessibilityLabel={`Play ${ep.title}`}
                    onPress={() => onPlay(ep, false, selectedSubtitleIndex)}
                    style={({ focused }) => [styles.episodeCard, focused && styles.focusedBtn]}
                  >
                    <Text style={styles.episodeNum}>
                      S{ep.seasonNumber ?? activeSeason.seasonNumber}E{ep.episodeNumber ?? 1}
                    </Text>
                    <Text style={styles.episodeTitle} numberOfLines={2}>
                      {ep.title}
                    </Text>
                    <Text style={styles.episodeMeta}>{formatRuntime(ep.durationSeconds)}</Text>
                  </Pressable>
                )}
              />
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
    backgroundColor: TV_THEME.background,
  },
  overscanFrame: {
    paddingHorizontal: TV_THEME.overscanPaddingPercent,
    paddingVertical: TV_THEME.overscanPaddingPercent,
    gap: 28,
  },
  topRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  modeBadge: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '800',
    color: TV_THEME.directPlay,
  },
  infoBlock: {
    gap: 12,
  },
  title: {
    fontSize: 48,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
  },
  techSpecs: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.textSecondary,
    fontWeight: '600',
  },
  overview: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.textSecondary,
    lineHeight: 34,
  },
  actionRow: {
    flexDirection: 'row',
    gap: 20,
  },
  primaryBtn: {
    paddingHorizontal: 36,
    paddingVertical: 18,
    borderRadius: 14,
    backgroundColor: TV_THEME.accent,
    borderWidth: 2,
    borderColor: 'transparent',
  },
  primaryBtnText: {
    fontSize: 28,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
  },
  actionBtn: {
    paddingHorizontal: 28,
    paddingVertical: 18,
    borderRadius: 14,
    backgroundColor: TV_THEME.surface,
    borderWidth: 2,
    borderColor: TV_THEME.border,
  },
  actionBtnText: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '700',
    color: TV_THEME.textPrimary,
  },
  focusedBtn: {
    borderColor: TV_THEME.textPrimary,
    backgroundColor: TV_THEME.accent,
    transform: [{ scale: TV_THEME.focusScale }],
  },
  section: {
    gap: 14,
  },
  sectionTitle: {
    fontSize: 28,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
  },
  pillRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 14,
  },
  pillBtn: {
    paddingHorizontal: 22,
    paddingVertical: 12,
    borderRadius: 999,
    backgroundColor: TV_THEME.surface,
    borderWidth: 2,
    borderColor: TV_THEME.border,
  },
  pillActive: {
    borderColor: TV_THEME.accent,
    backgroundColor: 'rgba(229, 9, 20, 0.25)',
  },
  pillText: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '700',
    color: TV_THEME.textPrimary,
  },
  episodeRail: {
    gap: 18,
    paddingVertical: 10,
  },
  episodeCard: {
    width: 280,
    padding: 20,
    borderRadius: 16,
    backgroundColor: TV_THEME.surface,
    borderWidth: 2,
    borderColor: TV_THEME.border,
    gap: 8,
  },
  episodeNum: {
    fontSize: 20,
    fontWeight: '800',
    color: TV_THEME.accent,
  },
  episodeTitle: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '700',
    color: TV_THEME.textPrimary,
  },
  episodeMeta: {
    fontSize: 20,
    color: TV_THEME.textMuted,
  },
});
