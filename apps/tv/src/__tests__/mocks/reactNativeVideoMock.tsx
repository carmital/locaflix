import { useImperativeHandle, type ReactElement } from 'react';
import type { ReactVideoProps } from 'react-native-video';

export const mockTvVideoRecorder: {
  lastSeekTime: number | null;
  lastProps: ReactVideoProps | null;
} = {
  lastSeekTime: null,
  lastProps: null,
};

export function resetMockTvVideoRecorder(): void {
  mockTvVideoRecorder.lastSeekTime = null;
  mockTvVideoRecorder.lastProps = null;
}

export default function MockTvVideo(props: ReactVideoProps): ReactElement {
  mockTvVideoRecorder.lastProps = props;
  useImperativeHandle(
    props.ref,
    () => ({
      seek(time: number): void {
        mockTvVideoRecorder.lastSeekTime = time;
      },
    }),
    [],
  );

  return (
    <div
      data-testid={props.testID ?? 'tv-rn-video'}
      data-source-uri={props.source.uri}
      data-source-type={props.source.type ?? ''}
      data-paused={props.paused ? 'true' : 'false'}
      data-selected-text-track={
        props.selectedTextTrack
          ? `${props.selectedTextTrack.type}:${String(props.selectedTextTrack.value ?? '')}`
          : 'disabled:'
      }
    />
  );
}
