import type { ReactElement } from 'react';
import { Pressable, StyleSheet, TVFocusGuideView, Text, View } from 'react-native';
import type { TvNavSection } from '../navigation/focusNavigation.js';
import { TV_THEME } from '../theme/tvTheme.js';

export interface TvSidebarProps {
  activeSection: TvNavSection;
  onSelectSection: (section: TvNavSection) => void;
  onSignOut: () => void;
  preferFocus?: boolean;
}

const SIDEBAR_ITEMS: readonly { id: TvNavSection; label: string }[] = [
  { id: 'search', label: 'Search' },
  { id: 'home', label: 'Home' },
  { id: 'movies', label: 'Movies' },
  { id: 'series', label: 'Series' },
  { id: 'settings', label: 'Settings' },
];

export function TvSidebar({
  activeSection,
  onSelectSection,
  onSignOut,
  preferFocus = false,
}: TvSidebarProps): ReactElement {
  return (
    <TVFocusGuideView
      autoFocus
      testID="tv-sidebar-guide"
      accessibilityLabel="TV Navigation Sidebar"
      style={styles.sidebar}
    >
      <Text style={styles.brand}>LOCAFLIX</Text>

      <View style={styles.navList}>
        {SIDEBAR_ITEMS.map((item) => {
          const isActive = activeSection === item.id;
          return (
            <Pressable
              key={item.id}
              testID={`tv-nav-${item.id}`}
              hasTVPreferredFocus={preferFocus && isActive}
              accessibilityRole="tab"
              accessibilityLabel={item.label}
              accessibilityState={{ selected: isActive }}
              onPress={() => onSelectSection(item.id)}
              style={({ focused }) => [
                styles.navItem,
                isActive && styles.navItemActive,
                focused && styles.navItemFocused,
              ]}
            >
              <Text
                style={[
                  styles.navItemText,
                  isActive && styles.navItemTextActive,
                ]}
              >
                {item.label}
              </Text>
            </Pressable>
          );
        })}
      </View>

      <Pressable
        testID="tv-nav-signout"
        accessibilityRole="button"
        accessibilityLabel="Sign Out"
        onPress={onSignOut}
        style={({ focused }) => [
          styles.signOutBtn,
          focused && styles.navItemFocused,
        ]}
      >
        <Text style={styles.signOutText}>Sign Out</Text>
      </Pressable>
    </TVFocusGuideView>
  );
}

const styles = StyleSheet.create({
  sidebar: {
    width: 240,
    backgroundColor: TV_THEME.surface,
    borderRightWidth: 1,
    borderColor: TV_THEME.border,
    borderRadius: 20,
    padding: 24,
    justifyContent: 'space-between',
    gap: 24,
  },
  brand: {
    fontSize: 30,
    fontWeight: '800',
    color: TV_THEME.accent,
    letterSpacing: 2,
  },
  navList: {
    gap: 12,
    flex: 1,
  },
  navItem: {
    paddingHorizontal: 20,
    paddingVertical: 14,
    borderRadius: 12,
    borderWidth: 2,
    borderColor: 'transparent',
  },
  navItemActive: {
    backgroundColor: 'rgba(229, 9, 20, 0.22)',
  },
  navItemFocused: {
    backgroundColor: TV_THEME.accent,
    borderColor: TV_THEME.textPrimary,
    transform: [{ scale: TV_THEME.focusScale }],
  },
  navItemText: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '600',
    color: TV_THEME.textSecondary,
  },
  navItemTextActive: {
    color: TV_THEME.textPrimary,
    fontWeight: '800',
  },
  signOutBtn: {
    paddingHorizontal: 20,
    paddingVertical: 14,
    borderRadius: 12,
    borderWidth: 2,
    borderColor: TV_THEME.border,
  },
  signOutText: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '600',
    color: TV_THEME.textMuted,
  },
});
