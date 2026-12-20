import type { ReactElement } from 'react';
import { FlatList, StyleSheet, TVFocusGuideView, Text, View } from 'react-native';
import type { MediaItem } from '@locaflix/core-sdk';
import { TV_THEME } from '../theme/tvTheme.js';
import { TvFocusableCard } from './TvFocusableCard.js';

export interface TvFocusRailProps {
  railId: string;
  title: string;
  items: readonly MediaItem[];
  activeBaseUrl: string;
  accessToken: string | null;
  preferredItemIndex?: number;
  showProgress?: boolean;
  onFocusItem: (item: MediaItem, itemIndex: number) => void;
  onPressItem: (item: MediaItem) => void;
}

export function TvFocusRail({
  railId,
  title,
  items,
  activeBaseUrl,
  accessToken,
  preferredItemIndex,
  showProgress = false,
  onFocusItem,
  onPressItem,
}: TvFocusRailProps): ReactElement {
  return (
    <View style={styles.section}>
      <Text style={styles.railTitle}>{title}</Text>
      <TVFocusGuideView
        autoFocus
        testID={`tv-rail-guide-${railId}`}
        accessibilityLabel={`${title} rail`}
      >
        <FlatList
          testID={`tv-rail-${railId}`}
          horizontal
          showsHorizontalScrollIndicator={false}
          data={items}
          keyExtractor={(item) => `${railId}-${item.id}`}
          contentContainerStyle={styles.railContent}
          renderItem={({ item, index }) => (
            <TvFocusableCard
              item={item}
              activeBaseUrl={activeBaseUrl}
              accessToken={accessToken}
              hasPreferredFocus={preferredItemIndex === index}
              showProgress={showProgress}
              onFocusItem={(focusedItem) => onFocusItem(focusedItem, index)}
              onPressItem={onPressItem}
            />
          )}
        />
      </TVFocusGuideView>
    </View>
  );
}

const styles = StyleSheet.create({
  section: {
    gap: 14,
  },
  railTitle: {
    fontSize: 28,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
  },
  railContent: {
    gap: 20,
    paddingVertical: 12,
  },
});
