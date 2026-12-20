declare module 'react-native' {
  import type { ReactElement, ReactNode } from 'react';

  export type StyleProp<T> = T | ReadonlyArray<StyleProp<T>> | null | undefined | false;

  export interface ViewStyle {
    flex?: number;
    flexDirection?: 'row' | 'column';
    flexWrap?: 'wrap' | 'nowrap';
    alignItems?: 'flex-start' | 'flex-end' | 'center' | 'stretch';
    justifyContent?:
      | 'flex-start'
      | 'flex-end'
      | 'center'
      | 'space-between'
      | 'space-around'
      | 'space-evenly';
    alignSelf?: 'auto' | 'flex-start' | 'flex-end' | 'center' | 'stretch';
    position?: 'relative' | 'absolute';
    top?: number;
    right?: number;
    bottom?: number;
    left?: number;
    width?: number | `${number}%`;
    height?: number | `${number}%`;
    minWidth?: number;
    minHeight?: number;
    maxWidth?: number | `${number}%`;
    aspectRatio?: number;
    padding?: number;
    paddingHorizontal?: number | `${number}%`;
    paddingVertical?: number | `${number}%`;
    paddingTop?: number;
    paddingBottom?: number;
    margin?: number;
    marginTop?: number;
    marginBottom?: number;
    marginLeft?: number;
    marginRight?: number;
    gap?: number;
    backgroundColor?: string;
    borderColor?: string;
    borderWidth?: number;
    borderBottomWidth?: number;
    borderRightWidth?: number;
    borderRadius?: number;
    overflow?: 'visible' | 'hidden' | 'scroll';
    opacity?: number;
    zIndex?: number;
    transform?: ReadonlyArray<{ scale?: number }>;
  }

  export interface TextStyle extends ViewStyle {
    color?: string;
    fontSize?: number;
    fontWeight?: '400' | '500' | '600' | '700' | '800' | 'normal' | 'bold';
    letterSpacing?: number;
    lineHeight?: number;
    textAlign?: 'auto' | 'left' | 'right' | 'center';
    textTransform?: 'none' | 'uppercase';
  }

  export interface ImageStyle extends ViewStyle {
    resizeMode?: 'cover' | 'contain';
  }

  export type NamedStyles<T> = { [P in keyof T]: ViewStyle | TextStyle | ImageStyle };

  export interface AccessibilityProps {
    accessible?: boolean;
    accessibilityLabel?: string;
    accessibilityRole?: 'none' | 'button' | 'text' | 'header' | 'alert' | 'tab' | 'progressbar';
    accessibilityState?: {
      disabled?: boolean;
      selected?: boolean;
      checked?: boolean;
    };
    testID?: string;
  }

  export interface ViewProps extends AccessibilityProps {
    style?: StyleProp<ViewStyle>;
    children?: ReactNode;
  }

  export interface TVFocusGuideViewProps extends ViewProps {
    autoFocus?: boolean;
    trapFocusLeft?: boolean;
    trapFocusRight?: boolean;
    trapFocusUp?: boolean;
    trapFocusDown?: boolean;
  }

  export interface TextProps extends AccessibilityProps {
    style?: StyleProp<TextStyle>;
    numberOfLines?: number;
    children?: ReactNode;
  }

  export interface PressableProps extends AccessibilityProps {
    style?:
      | StyleProp<ViewStyle>
      | ((state: { pressed: boolean; focused: boolean }) => StyleProp<ViewStyle>);
    onPress?: () => void;
    onFocus?: () => void;
    onBlur?: () => void;
    hasTVPreferredFocus?: boolean;
    disabled?: boolean;
    children?: ReactNode;
  }

  export interface ImageProps extends AccessibilityProps {
    source: { uri?: string; headers?: Record<string, string> };
    style?: StyleProp<ImageStyle>;
    resizeMode?: 'cover' | 'contain';
  }

  export interface ScrollViewProps extends ViewProps {
    horizontal?: boolean;
    showsHorizontalScrollIndicator?: boolean;
    contentContainerStyle?: StyleProp<ViewStyle>;
  }

  export interface FlatListProps<ItemT> extends AccessibilityProps {
    data: ReadonlyArray<ItemT>;
    renderItem: (info: { item: ItemT; index: number }) => ReactElement | null;
    keyExtractor: (item: ItemT, index: number) => string;
    horizontal?: boolean;
    showsHorizontalScrollIndicator?: boolean;
    contentContainerStyle?: StyleProp<ViewStyle>;
    style?: StyleProp<ViewStyle>;
  }

  export interface ModalProps extends AccessibilityProps {
    visible: boolean;
    transparent?: boolean;
    onRequestClose?: () => void;
    children?: ReactNode;
  }

  export interface ActivityIndicatorProps extends AccessibilityProps {
    size?: 'small' | 'large' | number;
    color?: string;
  }

  export type TVRemoteEventType =
    | 'playPause'
    | 'select'
    | 'left'
    | 'right'
    | 'up'
    | 'down'
    | 'fastForward'
    | 'rewind'
    | 'menu';

  export interface HWEvent {
    eventType: TVRemoteEventType | string;
    eventKeyAction?: number;
  }

  export const View: (props: ViewProps) => ReactElement;
  export const SafeAreaView: (props: ViewProps) => ReactElement;
  export const TVFocusGuideView: (props: TVFocusGuideViewProps) => ReactElement;
  export const Text: (props: TextProps) => ReactElement;
  export const Pressable: (props: PressableProps) => ReactElement;
  export const Image: (props: ImageProps) => ReactElement;
  export const ScrollView: (props: ScrollViewProps) => ReactElement;
  export function FlatList<ItemT>(props: FlatListProps<ItemT>): ReactElement;
  export const Modal: (props: ModalProps) => ReactElement;
  export const ActivityIndicator: (props: ActivityIndicatorProps) => ReactElement;
  export function useTVEventHandler(handler: (evt: HWEvent) => void): void;

  export const StyleSheet: {
    create<T extends NamedStyles<T>>(styles: T): T;
    absoluteFillObject: ViewStyle;
  };

  export const Platform: {
    OS: 'ios' | 'android' | 'web';
    isTV: boolean;
  };

  export const AppRegistry: {
    registerComponent(appKey: string, componentProvider: () => () => ReactElement): void;
  };
}

declare module 'react-native-video' {
  import type { ReactElement, Ref } from 'react';
  import type { AccessibilityProps, StyleProp, ViewStyle } from 'react-native';

  export interface VideoSource {
    uri: string;
    type?: string;
    textTracks?: ReadonlyArray<{
      title: string;
      language: string;
      type: 'text/vtt';
      uri: string;
    }>;
  }

  export interface SelectedTrack {
    type: 'disabled' | 'index' | 'language' | 'title';
    value?: number | string;
  }

  export interface OnLoadData {
    duration: number;
    currentTime: number;
  }

  export interface OnProgressData {
    currentTime: number;
    playableDuration: number;
    seekableDuration: number;
  }

  export interface OnErrorData {
    error: { errorString?: string };
  }

  export interface VideoRef {
    seek: (time: number) => void;
  }

  export interface ReactVideoProps extends AccessibilityProps {
    ref?: Ref<VideoRef>;
    source: VideoSource;
    paused?: boolean;
    muted?: boolean;
    resizeMode?: 'contain' | 'cover';
    selectedTextTrack?: SelectedTrack;
    progressUpdateInterval?: number;
    style?: StyleProp<ViewStyle>;
    onLoad?: (data: OnLoadData) => void;
    onProgress?: (data: OnProgressData) => void;
    onEnd?: () => void;
    onError?: (error: OnErrorData) => void;
  }

  export default function Video(props: ReactVideoProps): ReactElement;
}

declare module '@react-native-async-storage/async-storage' {
  export interface AsyncStorageStatic {
    getItem(key: string): Promise<string | null>;
    setItem(key: string, value: string): Promise<void>;
    removeItem(key: string): Promise<void>;
  }
  const AsyncStorage: AsyncStorageStatic;
  export default AsyncStorage;
}

declare module 'react-native-zeroconf' {
  export interface ZeroconfService {
    name: string;
    host: string;
    port: number;
    addresses?: string[];
  }
  export default class Zeroconf {
    public scan(type?: string, protocol?: string, domain?: string): void;
    public stop(): void;
    public on(event: 'resolved', listener: (service: ZeroconfService) => void): void;
    public on(event: 'error', listener: (error: Error) => void): void;
    public removeAllListeners(): void;
  }
}
