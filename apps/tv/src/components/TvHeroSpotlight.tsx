import type { ReactElement } from 'react';
import { Image, StyleSheet, Text, View } from 'react-native';
import {
  formatRuntime,
  formatStreamingModeBadge,
  formatTimecode,
  normalizeBaseUrl,
  type MediaItem,
} from '@locaflix/core-sdk';
import { TV_THEME } from '../theme/tvTheme.js';

export interface TvHeroSpotlightProps {
  item: MediaItem | null;
  activeBaseUrl: string;
  accessToken: string | null;
}

function resolveBackdropUri(
  url: string | null,
  activeBaseUrl: string,
): string | null {
  if (!url) {
    return null;
  }
  if (url.startsWith('http://') || url.startsWith('https://')) {
    return url;
  }
  return `${normalizeBaseUrl(activeBaseUrl)}${url.startsWith('/') ? url : `/${url}`}`;
}

export function TvHeroSpotlight({
  item,
  activeBaseUrl,
  accessToken,
}: TvHeroSpotlightProps): ReactElement {
  if (!item) {
    return (
      <View testID="tv-hero-spotlight" style={styles.heroContainer}>
        <Text style={styles.emptyTitle}>Browse Your Locaflix Library</Text>
      </View>
    );
  }

  const backdropUri = resolveBackdropUri(item.backdropUrl ?? item.posterUrl, activeBaseUrl);
  const hasResume = item.resumePositionSeconds !== null && item.resumePositionSeconds > 10;

  return (
    <View testID="tv-hero-spotlight" style={styles.heroContainer}>
      {backdropUri && (
        <Image
          testID="tv-hero-backdrop"
          source={
            accessToken
              ? { uri: backdropUri, headers: { Authorization: `Bearer ${accessToken}` } }
              : { uri: backdropUri }
          }
          accessibilityLabel={`${item.title} backdrop`}
          resizeMode="cover"
          style={styles.backdrop}
        />
      )}

      <View style={styles.scrim}>
        <View style={styles.badges}>
          <Text testID="tv-hero-resolution" style={styles.badge}>
            {item.resolutionBadge}
          </Text>
          <Text testID="tv-hero-stream-mode" style={styles.modeBadge}>
            {formatStreamingModeBadge(item.streamingMode)}
          </Text>
          {item.releaseYear !== null && (
            <Text style={styles.metaText}>{item.releaseYear}</Text>
          )}
          <Text style={styles.metaText}>{formatRuntime(item.durationSeconds)}</Text>
        </View>

        <Text testID="tv-hero-title" style={styles.title} numberOfLines={1}>
          {item.title}
        </Text>

        {item.overview && (
          <Text testID="tv-hero-overview" style={styles.overview} numberOfLines={2}>
            {item.overview}
          </Text>
        )}

        {hasResume && item.resumePositionSeconds !== null && (
          <Text testID="tv-hero-resume" style={styles.resumeLabel}>
            Resume at {formatTimecode(item.resumePositionSeconds)}
          </Text>
        )}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  heroContainer: {
    minHeight: 240,
    borderRadius: 24,
    overflow: 'hidden',
    backgroundColor: TV_THEME.surface,
    borderWidth: 1,
    borderColor: TV_THEME.border,
    position: 'relative',
    justifyContent: 'flex-end',
  },
  backdrop: {
    position: 'absolute',
    top: 0,
    left: 0,
    right: 0,
    bottom: 0,
    opacity: 0.45,
  },
  scrim: {
    padding: 32,
    gap: 12,
    backgroundColor: 'rgba(10, 10, 15, 0.72)',
  },
  badges: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 14,
  },
  badge: {
    fontSize: 20,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
    backgroundColor: 'rgba(255,255,255,0.14)',
    paddingHorizontal: 12,
    paddingVertical: 4,
    borderRadius: 8,
  },
  modeBadge: {
    fontSize: 20,
    fontWeight: '800',
    color: '#000000',
    backgroundColor: TV_THEME.directPlay,
    paddingHorizontal: 12,
    paddingVertical: 4,
    borderRadius: 8,
  },
  metaText: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.textSecondary,
    fontWeight: '600',
  },
  title: {
    fontSize: 44,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
  },
  overview: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.textSecondary,
    lineHeight: 32,
  },
  resumeLabel: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '700',
    color: TV_THEME.transcode,
  },
  emptyTitle: {
    fontSize: 32,
    fontWeight: '700',
    color: TV_THEME.textSecondary,
    padding: 32,
  },
});
