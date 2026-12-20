import { useState, type ReactElement } from 'react';
import { Image, Pressable, StyleSheet, Text, View } from 'react-native';
import {
  calculateProgressPercent,
  formatStreamingModeBadge,
  normalizeBaseUrl,
  type MediaItem,
} from '@locaflix/core-sdk';
import { TV_THEME } from '../theme/tvTheme.js';

export interface TvFocusableCardProps {
  item: MediaItem;
  activeBaseUrl: string;
  accessToken: string | null;
  hasPreferredFocus?: boolean;
  showProgress?: boolean;
  onFocusItem: (item: MediaItem) => void;
  onPressItem: (item: MediaItem) => void;
}

function resolvePosterUri(
  posterUrl: string | null,
  activeBaseUrl: string,
): string | null {
  if (!posterUrl) {
    return null;
  }
  if (posterUrl.startsWith('http://') || posterUrl.startsWith('https://')) {
    return posterUrl;
  }
  return `${normalizeBaseUrl(activeBaseUrl)}${posterUrl.startsWith('/') ? posterUrl : `/${posterUrl}`}`;
}

export function TvFocusableCard({
  item,
  activeBaseUrl,
  accessToken,
  hasPreferredFocus = false,
  showProgress = false,
  onFocusItem,
  onPressItem,
}: TvFocusableCardProps): ReactElement {
  const [isFocused, setIsFocused] = useState(hasPreferredFocus);
  const posterUri = resolvePosterUri(item.posterUrl, activeBaseUrl);
  const progressPercent =
    item.resumePositionSeconds !== null
      ? calculateProgressPercent(item.resumePositionSeconds, item.durationSeconds)
      : 0;
  const hasProgress = showProgress && progressPercent > 0;

  return (
    <Pressable
      testID={`tv-card-${item.id}`}
      hasTVPreferredFocus={hasPreferredFocus}
      accessibilityRole="button"
      accessibilityLabel={`${item.title}, ${item.resolutionBadge}`}
      onFocus={() => {
        setIsFocused(true);
        onFocusItem(item);
      }}
      onBlur={() => {
        setIsFocused(false);
      }}
      onPress={() => onPressItem(item)}
      style={[
        styles.card,
        isFocused && styles.cardFocused,
      ]}
    >
      <View style={styles.posterBox}>
        {posterUri ? (
          <Image
            source={
              accessToken
                ? { uri: posterUri, headers: { Authorization: `Bearer ${accessToken}` } }
                : { uri: posterUri }
            }
            accessibilityLabel={`${item.title} poster`}
            resizeMode="cover"
            style={styles.posterImage}
          />
        ) : (
          <View style={styles.posterFallback}>
            <Text style={styles.posterFallbackText} numberOfLines={2}>
              {item.title}
            </Text>
          </View>
        )}

        <View style={styles.badgeRow}>
          <Text style={styles.badge}>{item.resolutionBadge}</Text>
          <Text style={styles.badge}>{formatStreamingModeBadge(item.streamingMode)}</Text>
        </View>

        {hasProgress && (
          <View testID={`tv-card-progress-track-${item.id}`} style={styles.progressTrack}>
            <View
              testID={`tv-card-progress-fill-${item.id}`}
              style={[styles.progressFill, { width: `${Math.round(progressPercent)}%` }]}
            />
          </View>
        )}
      </View>

      <View style={styles.body}>
        <Text style={styles.title} numberOfLines={1}>
          {item.title}
        </Text>
      </View>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  card: {
    width: 240,
    backgroundColor: TV_THEME.surface,
    borderRadius: 16,
    borderWidth: 3,
    borderColor: TV_THEME.border,
    overflow: 'hidden',
  },
  cardFocused: {
    borderColor: TV_THEME.focusRing,
    backgroundColor: TV_THEME.surfaceFocused,
    transform: [{ scale: TV_THEME.focusScale }],
  },
  posterBox: {
    aspectRatio: 16 / 9,
    backgroundColor: '#171726',
    position: 'relative',
  },
  posterImage: {
    width: '100%',
    height: '100%',
  },
  posterFallback: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    padding: 12,
  },
  posterFallbackText: {
    fontSize: 20,
    fontWeight: '700',
    color: TV_THEME.textSecondary,
    textAlign: 'center',
  },
  badgeRow: {
    position: 'absolute',
    top: 8,
    left: 8,
    flexDirection: 'row',
    gap: 6,
  },
  badge: {
    fontSize: 16,
    fontWeight: '700',
    color: TV_THEME.textPrimary,
    backgroundColor: 'rgba(0, 0, 0, 0.78)',
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 6,
  },
  progressTrack: {
    position: 'absolute',
    bottom: 0,
    left: 0,
    right: 0,
    height: 6,
    backgroundColor: 'rgba(0, 0, 0, 0.7)',
  },
  progressFill: {
    height: '100%',
    backgroundColor: TV_THEME.accent,
  },
  body: {
    padding: 14,
  },
  title: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '700',
    color: TV_THEME.textPrimary,
  },
});
