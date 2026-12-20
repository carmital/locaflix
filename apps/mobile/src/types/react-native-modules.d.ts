declare module 'react-native' {
  import type { ReactElement, ReactNode, Ref } from 'react';

  export type StyleProp<T> = T | ReadonlyArray<StyleProp<T>> | null | undefined | false;

  export interface ViewStyle {
    flex?: number;
    flexDirection?: 'row' | 'column' | 'row-reverse' | 'column-reverse';
    flexWrap?: 'wrap' | 'nowrap';
    alignItems?: 'flex-start' | 'flex-end' | 'center' | 'stretch' | 'baseline';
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
    maxHeight?: number | `${number}%`;
    aspectRatio?: number;
    padding?: number;
    paddingHorizontal?: number;
    paddingVertical?: number;
    paddingTop?: number;
    paddingBottom?: number;
    paddingLeft?: number;
    paddingRight?: number;
    margin?: number;
    marginHorizontal?: number;
    marginVertical?: number;
    marginTop?: number;
    marginBottom?: number;
    marginLeft?: number;
    marginRight?: number;
    gap?: number;
    backgroundColor?: string;
    borderColor?: string;
    borderWidth?: number;
    borderBottomWidth?: number;
    borderTopWidth?: number;
    borderRadius?: number;
    overflow?: 'visible' | 'hidden' | 'scroll';
    opacity?: number;
    zIndex?: number;
  }

  export interface TextStyle extends ViewStyle {
    color?: string;
    fontSize?: number;
    fontWeight?: '400' | '500' | '600' | '700' | '800' | 'normal' | 'bold';
    letterSpacing?: number;
    lineHeight?: number;
    textAlign?: 'auto' | 'left' | 'right' | 'center' | 'justify';
    fontFamily?: string;
    textTransform?: 'none' | 'uppercase' | 'lowercase' | 'capitalize';
  }

  export interface ImageStyle extends ViewStyle {
    resizeMode?: 'cover' | 'contain' | 'stretch' | 'repeat' | 'center';
  }

  export type NamedStyles<T> = { [P in keyof T]: ViewStyle | TextStyle | ImageStyle };

  export interface AccessibilityProps {
    accessible?: boolean;
    accessibilityLabel?: string;
    accessibilityHint?: string;
    accessibilityRole?:
      | 'none'
      | 'button'
      | 'link'
      | 'search'
      | 'image'
      | 'text'
      | 'adjustable'
      | 'header'
      | 'summary'
      | 'alert'
      | 'checkbox'
      | 'switch'
      | 'tab'
      | 'tablist'
      | 'progressbar';
    accessibilityState?: {
      disabled?: boolean;
      selected?: boolean;
      checked?: boolean | 'mixed';
      busy?: boolean;
      expanded?: boolean;
    };
    testID?: string;
  }

  export interface ViewProps extends AccessibilityProps {
    style?: StyleProp<ViewStyle>;
    children?: ReactNode;
  }

  export interface TextProps extends AccessibilityProps {
    style?: StyleProp<TextStyle>;
    numberOfLines?: number;
    children?: ReactNode;
  }

  export interface PressableProps extends AccessibilityProps {
    style?: StyleProp<ViewStyle> | ((state: { pressed: boolean }) => StyleProp<ViewStyle>);
    onPress?: () => void;
    disabled?: boolean;
    hitSlop?: number;
    children?: ReactNode;
  }

  export interface TextInputProps extends AccessibilityProps {
    style?: StyleProp<TextStyle>;
    value?: string;
    defaultValue?: string;
    placeholder?: string;
    placeholderTextColor?: string;
    secureTextEntry?: boolean;
    autoCapitalize?: 'none' | 'sentences' | 'words' | 'characters';
    autoCorrect?: boolean;
    keyboardType?: 'default' | 'url' | 'numeric' | 'email-address';
    returnKeyType?: 'done' | 'go' | 'next' | 'search' | 'send';
    maxLength?: number;
    editable?: boolean;
    onChangeText?: (text: string) => void;
    onSubmitEditing?: () => void;
  }

  export interface ImageSourcePropType {
    uri?: string;
    headers?: Record<string, string>;
  }

  export interface ImageProps extends AccessibilityProps {
    source: ImageSourcePropType;
    style?: StyleProp<ImageStyle>;
    resizeMode?: 'cover' | 'contain' | 'stretch' | 'repeat' | 'center';
  }

  export interface RefreshControlProps extends AccessibilityProps {
    refreshing: boolean;
    onRefresh: () => void;
    tintColor?: string;
    colors?: string[];
  }

  export interface ScrollViewProps extends ViewProps {
    horizontal?: boolean;
    showsHorizontalScrollIndicator?: boolean;
    showsVerticalScrollIndicator?: boolean;
    contentContainerStyle?: StyleProp<ViewStyle>;
    refreshControl?: ReactElement<RefreshControlProps>;
  }

  export interface FlatListProps<ItemT> extends AccessibilityProps {
    data: ReadonlyArray<ItemT>;
    renderItem: (info: { item: ItemT; index: number }) => ReactElement | null;
    keyExtractor: (item: ItemT, index: number) => string;
    horizontal?: boolean;
    showsHorizontalScrollIndicator?: boolean;
    contentContainerStyle?: StyleProp<ViewStyle>;
    style?: StyleProp<ViewStyle>;
    ListEmptyComponent?: ReactElement | null;
  }

  export interface ModalProps extends AccessibilityProps {
    visible: boolean;
    transparent?: boolean;
    animationType?: 'none' | 'slide' | 'fade';
    onRequestClose?: () => void;
    children?: ReactNode;
  }

  export interface ActivityIndicatorProps extends AccessibilityProps {
    size?: 'small' | 'large' | number;
    color?: string;
  }

  export interface SwitchProps extends AccessibilityProps {
    value: boolean;
    onValueChange: (value: boolean) => void;
    trackColor?: { false?: string; true?: string };
    thumbColor?: string;
  }

  export type AppStateStatus = 'active' | 'background' | 'inactive' | 'unknown' | 'extension';

  export interface NativeEventSubscription {
    remove: () => void;
  }

  export const View: (props: ViewProps) => ReactElement;
  export const SafeAreaView: (props: ViewProps) => ReactElement;
  export const Text: (props: TextProps) => ReactElement;
  export const Pressable: (props: PressableProps) => ReactElement;
  export const TextInput: (props: TextInputProps) => ReactElement;
  export const Image: (props: ImageProps) => ReactElement;
  export const ScrollView: (props: ScrollViewProps) => ReactElement;
  export const RefreshControl: (props: RefreshControlProps) => ReactElement;
  export function FlatList<ItemT>(props: FlatListProps<ItemT>): ReactElement;
  export const Modal: (props: ModalProps) => ReactElement;
  export const ActivityIndicator: (props: ActivityIndicatorProps) => ReactElement;
  export const Switch: (props: SwitchProps) => ReactElement;

  export const StyleSheet: {
    create<T extends NamedStyles<T>>(styles: T): T;
    absoluteFillObject: ViewStyle;
  };

  export const Platform: {
    OS: 'ios' | 'android' | 'web' | 'windows' | 'macos';
    select<T>(specifics: { ios?: T; android?: T; default?: T }): T;
  };

  export const AppState: {
    currentState: AppStateStatus;
    addEventListener(
      type: 'change',
      listener: (nextState: AppStateStatus) => void,
    ): NativeEventSubscription;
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
    headers?: Record<string, string>;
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
    error: {
      errorString?: string;
      code?: number;
    };
  }

  export interface VideoRef {
    seek: (time: number, tolerance?: number) => void;
    enterPictureInPicture?: () => void;
    exitPictureInPicture?: () => void;
  }

  export interface ReactVideoProps extends AccessibilityProps {
    ref?: Ref<VideoRef>;
    source: VideoSource;
    paused?: boolean;
    muted?: boolean;
    volume?: number;
    resizeMode?: 'contain' | 'cover' | 'stretch' | 'none';
    pictureInPicture?: boolean;
    playInBackground?: boolean;
    playWhenInactive?: boolean;
    allowsExternalPlayback?: boolean;
    selectedTextTrack?: SelectedTrack;
    progressUpdateInterval?: number;
    style?: StyleProp<ViewStyle>;
    onLoad?: (data: OnLoadData) => void;
    onProgress?: (data: OnProgressData) => void;
    onEnd?: () => void;
    onError?: (error: OnErrorData) => void;
    onPictureInPictureStatusChanged?: (data: { isActive: boolean }) => void;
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
    fullName?: string;
    host: string;
    port: number;
    addresses?: string[];
    txt?: Record<string, string>;
  }

  export default class Zeroconf {
    public scan(type?: string, protocol?: string, domain?: string): void;
    public stop(): void;
    public on(event: 'resolved', listener: (service: ZeroconfService) => void): void;
    public on(event: 'error', listener: (error: Error) => void): void;
    public on(event: 'start' | 'stop' | 'found' | 'remove', listener: () => void): void;
    public removeAllListeners(): void;
  }
}
