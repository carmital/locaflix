import { useImperativeHandle, type ReactElement } from 'react';
import type { ReactVideoProps } from 'react-native-video';

export interface MockVideoRecorder {
  lastSeekTime: number | null;
  lastProps: ReactVideoProps | null;
  enterPiPCalls: number;
  exitPiPCalls: number;
}

export const mockVideoRecorder: MockVideoRecorder = {
  lastSeekTime: null,
  lastProps: null,
  enterPiPCalls: 0,
  exitPiPCalls: 0,
};

export function resetMockVideoRecorder(): void {
  mockVideoRecorder.lastSeekTime = null;
  mockVideoRecorder.lastProps = null;
  mockVideoRecorder.enterPiPCalls = 0;
  mockVideoRecorder.exitPiPCalls = 0;
}

export default function MockVideo(props: ReactVideoProps): ReactElement {
  mockVideoRecorder.lastProps = props;

  useImperativeHandle(
    props.ref,
    () => ({
      seek(time: number): void {
        mockVideoRecorder.lastSeekTime = time;
      },
      enterPictureInPicture(): void {
        mockVideoRecorder.enterPiPCalls += 1;
        props.onPictureInPictureStatusChanged?.({ isActive: true });
      },
      exitPictureInPicture(): void {
        mockVideoRecorder.exitPiPCalls += 1;
        props.onPictureInPictureStatusChanged?.({ isActive: false });
      },
    }),
    [props],
  );

  return (
    <div
      data-testid={props.testID ?? 'rn-video'}
      data-source-uri={props.source.uri}
      data-source-type={props.source.type ?? ''}
      data-paused={props.paused ? 'true' : 'false'}
      data-muted={props.muted ? 'true' : 'false'}
      data-pip={props.pictureInPicture ? 'true' : 'false'}
      data-airplay={props.allowsExternalPlayback ? 'true' : 'false'}
      data-selected-text-track={
        props.selectedTextTrack
          ? `${props.selectedTextTrack.type}:${String(props.selectedTextTrack.value ?? '')}`
          : 'disabled:'
      }
      data-text-track-count={String(props.source.textTracks?.length ?? 0)}
    />
  );
}
