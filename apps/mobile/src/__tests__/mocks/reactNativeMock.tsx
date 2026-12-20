import type { CSSProperties, ReactElement } from 'react';
import type {
  ActivityIndicatorProps,
  AppStateStatus,
  FlatListProps,
  ImageProps,
  ModalProps,
  NativeEventSubscription,
  PressableProps,
  RefreshControlProps,
  ScrollViewProps,
  SwitchProps,
  TextInputProps,
  TextProps,
  ViewProps,
} from 'react-native';

function mapRole(role?: string): string | undefined {
  if (!role || role === 'none' || role === 'text' || role === 'header') {
    return undefined;
  }
  if (role === 'search') {
    return 'searchbox';
  }
  return role;
}

export function View({
  children,
  testID,
  accessibilityLabel,
  accessibilityRole,
}: ViewProps): ReactElement {
  return (
    <div
      data-testid={testID}
      aria-label={accessibilityLabel}
      role={mapRole(accessibilityRole)}
    >
      {children}
    </div>
  );
}

export function SafeAreaView(props: ViewProps): ReactElement {
  return <View {...props} />;
}

export function Text({
  children,
  testID,
  accessibilityLabel,
  accessibilityRole,
}: TextProps): ReactElement {
  return (
    <span
      data-testid={testID}
      aria-label={accessibilityLabel}
      role={mapRole(accessibilityRole)}
    >
      {children}
    </span>
  );
}

export function Pressable({
  children,
  onPress,
  disabled,
  testID,
  accessibilityLabel,
  accessibilityRole = 'button',
  accessibilityState,
}: PressableProps): ReactElement {
  return (
    <button
      type="button"
      data-testid={testID}
      aria-label={accessibilityLabel}
      role={mapRole(accessibilityRole)}
      aria-selected={accessibilityState?.selected}
      aria-checked={accessibilityState?.checked}
      disabled={disabled}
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

export function TextInput({
  value,
  defaultValue,
  placeholder,
  secureTextEntry,
  editable = true,
  maxLength,
  testID,
  accessibilityLabel,
  onChangeText,
  onSubmitEditing,
}: TextInputProps): ReactElement {
  return (
    <input
      type={secureTextEntry ? 'password' : 'text'}
      data-testid={testID}
      aria-label={accessibilityLabel}
      value={value}
      defaultValue={defaultValue}
      placeholder={placeholder}
      disabled={!editable}
      maxLength={maxLength}
      onChange={(e) => onChangeText?.(e.target.value)}
      onKeyDown={(e) => {
        if (e.key === 'Enter') {
          onSubmitEditing?.();
        }
      }}
    />
  );
}

export function Image({ source, testID, accessibilityLabel }: ImageProps): ReactElement {
  return (
    <img
      src={source.uri ?? ''}
      alt={accessibilityLabel ?? ''}
      data-testid={testID}
    />
  );
}

export function RefreshControl({
  refreshing,
  onRefresh,
  testID,
  accessibilityLabel = 'Pull to refresh',
}: RefreshControlProps): ReactElement {
  return (
    <button
      type="button"
      data-testid={testID ?? 'refresh-control'}
      aria-label={accessibilityLabel}
      data-refreshing={refreshing ? 'true' : 'false'}
      onClick={onRefresh}
    >
      {refreshing ? 'Refreshing…' : 'Refresh'}
    </button>
  );
}

export function ScrollView({
  children,
  refreshControl,
  testID,
  accessibilityLabel,
}: ScrollViewProps): ReactElement {
  return (
    <div data-testid={testID} aria-label={accessibilityLabel}>
      {refreshControl}
      {children}
    </div>
  );
}

export function FlatList<ItemT>({
  data,
  renderItem,
  keyExtractor,
  ListEmptyComponent,
  testID,
  accessibilityLabel,
}: FlatListProps<ItemT>): ReactElement {
  return (
    <div data-testid={testID} aria-label={accessibilityLabel}>
      {data.length === 0
        ? (ListEmptyComponent ?? null)
        : data.map((item, index) => (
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

export function Switch({ value, onValueChange, testID, accessibilityLabel }: SwitchProps): ReactElement {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={value}
      aria-label={accessibilityLabel}
      data-testid={testID}
      onClick={() => onValueChange(!value)}
    >
      {value ? 'On' : 'Off'}
    </button>
  );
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
  OS: 'ios' as 'ios' | 'android' | 'web' | 'windows' | 'macos',
  select<T>(specifics: { ios?: T; android?: T; default?: T }): T {
    if (Platform.OS === 'ios' && specifics.ios !== undefined) {
      return specifics.ios;
    }
    if (Platform.OS === 'android' && specifics.android !== undefined) {
      return specifics.android;
    }
    return specifics.default as T;
  },
};

const appStateListeners = new Set<(state: AppStateStatus) => void>();

export const AppState = {
  currentState: 'active' as AppStateStatus,
  addEventListener(_type: 'change', listener: (state: AppStateStatus) => void): NativeEventSubscription {
    appStateListeners.add(listener);
    return {
      remove(): void {
        appStateListeners.delete(listener);
      },
    };
  },
};

export function emitMockAppStateChange(nextState: AppStateStatus): void {
  AppState.currentState = nextState;
  for (const listener of appStateListeners) {
    listener(nextState);
  }
}

export function resetMockAppState(): void {
  AppState.currentState = 'active';
  appStateListeners.clear();
}

export const AppRegistry = {
  registerComponent: (): void => {},
};
