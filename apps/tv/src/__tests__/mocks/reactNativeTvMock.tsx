import { useEffect, useState, type CSSProperties, type ReactElement } from 'react';
import type {
  ActivityIndicatorProps,
  FlatListProps,
  HWEvent,
  ImageProps,
  ModalProps,
  PressableProps,
  ScrollViewProps,
  TVFocusGuideViewProps,
  TextProps,
  ViewProps,
} from 'react-native';

function mapRole(role?: string): string | undefined {
  if (!role || role === 'none' || role === 'text' || role === 'header') {
    return undefined;
  }
  return role;
}

export function View({ children, testID, accessibilityLabel, accessibilityRole }: ViewProps): ReactElement {
  return (
    <div data-testid={testID} aria-label={accessibilityLabel} role={mapRole(accessibilityRole)}>
      {children}
    </div>
  );
}

export function SafeAreaView(props: ViewProps): ReactElement {
  return <View {...props} />;
}

export function TVFocusGuideView({
  children,
  testID,
  accessibilityLabel,
  autoFocus,
}: TVFocusGuideViewProps): ReactElement {
  return (
    <div
      data-testid={testID}
      aria-label={accessibilityLabel}
      data-tv-focus-guide="true"
      data-auto-focus={autoFocus ? 'true' : 'false'}
    >
      {children}
    </div>
  );
}

export function Text({ children, testID, accessibilityLabel, accessibilityRole }: TextProps): ReactElement {
  return (
    <span data-testid={testID} aria-label={accessibilityLabel} role={mapRole(accessibilityRole)}>
      {children}
    </span>
  );
}

export function Pressable({
  children,
  onPress,
  onFocus,
  onBlur,
  hasTVPreferredFocus,
  disabled,
  testID,
  accessibilityLabel,
  accessibilityRole = 'button',
  accessibilityState,
}: PressableProps): ReactElement {
  const [focused, setFocused] = useState(Boolean(hasTVPreferredFocus));
  return (
    <button
      type="button"
      data-testid={testID}
      aria-label={accessibilityLabel}
      role={mapRole(accessibilityRole)}
      aria-selected={accessibilityState?.selected}
      data-focused={focused ? 'true' : 'false'}
      data-preferred-focus={hasTVPreferredFocus ? 'true' : 'false'}
      disabled={disabled}
      onFocus={() => {
        setFocused(true);
        onFocus?.();
      }}
      onBlur={() => {
        setFocused(false);
        onBlur?.();
      }}
      onClick={() => {
        if (!disabled) {
          onPress?.();
        }
      }}
    >
      {children}
    </button>
  );
}

export function Image({ source, testID, accessibilityLabel }: ImageProps): ReactElement {
  return <img src={source.uri ?? ''} alt={accessibilityLabel ?? ''} data-testid={testID} />;
}

export function ScrollView({ children, testID, accessibilityLabel }: ScrollViewProps): ReactElement {
  return (
    <div data-testid={testID} aria-label={accessibilityLabel}>
      {children}
    </div>
  );
}

export function FlatList<ItemT>({
  data,
  renderItem,
  keyExtractor,
  testID,
  accessibilityLabel,
}: FlatListProps<ItemT>): ReactElement {
  return (
    <div data-testid={testID} aria-label={accessibilityLabel}>
      {data.map((item, index) => (
        <div key={keyExtractor(item, index)}>{renderItem({ item, index })}</div>
      ))}
    </div>
  );
}

export function Modal({ visible, children, testID, accessibilityLabel }: ModalProps): ReactElement | null {
  if (!visible) {
    return null;
  }
  return (
    <div role="dialog" aria-modal="true" data-testid={testID} aria-label={accessibilityLabel}>
      {children}
    </div>
  );
}

export function ActivityIndicator({ testID, accessibilityLabel }: ActivityIndicatorProps): ReactElement {
  return (
    <span role="progressbar" data-testid={testID} aria-label={accessibilityLabel ?? 'Loading'}>
      Loading…
    </span>
  );
}

const tvEventHandlers = new Set<(evt: HWEvent) => void>();

export function useTVEventHandler(handler: (evt: HWEvent) => void): void {
  useEffect(() => {
    tvEventHandlers.add(handler);
    return () => {
      tvEventHandlers.delete(handler);
    };
  }, [handler]);
}

export function emitMockTvRemoteEvent(eventType: string): void {
  for (const handler of tvEventHandlers) {
    handler({ eventType });
  }
}

export function resetMockTvEventHandlers(): void {
  tvEventHandlers.clear();
}

export const StyleSheet = {
  create<T extends Record<string, CSSProperties | Record<string, unknown>>>(styles: T): T {
    return styles;
  },
  absoluteFillObject: {
    position: 'absolute' as const,
    top: 0,
    right: 0,
    bottom: 0,
    left: 0,
  },
};

export const Platform = {
  OS: 'ios' as 'ios' | 'android' | 'web',
  isTV: true,
};

export const AppRegistry = {
  registerComponent: (): void => {},
};
