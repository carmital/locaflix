export type TvRemoteAction =
  | { type: 'TOGGLE_PLAY_PAUSE' }
  | { type: 'SEEK_RELATIVE'; deltaSeconds: number }
  | { type: 'TOGGLE_SUBTITLE_OVERLAY' }
  | { type: 'SHOW_CONTROLS' }
  | { type: 'EXIT_PLAYER' }
  | { type: 'NONE' };

export const TV_STEP_SEEK_SECONDS = 10;
export const TV_FAST_SEEK_SECONDS = 30;

export function mapTvRemoteEvent(eventType: string): TvRemoteAction {
  switch (eventType) {
    case 'playPause':
    case 'select':
      return { type: 'TOGGLE_PLAY_PAUSE' };
    case 'left':
      return { type: 'SEEK_RELATIVE', deltaSeconds: -TV_STEP_SEEK_SECONDS };
    case 'right':
      return { type: 'SEEK_RELATIVE', deltaSeconds: TV_STEP_SEEK_SECONDS };
    case 'rewind':
      return { type: 'SEEK_RELATIVE', deltaSeconds: -TV_FAST_SEEK_SECONDS };
    case 'fastForward':
      return { type: 'SEEK_RELATIVE', deltaSeconds: TV_FAST_SEEK_SECONDS };
    case 'up':
    case 'down':
      return { type: 'TOGGLE_SUBTITLE_OVERLAY' };
    case 'menu':
    case 'back':
      return { type: 'EXIT_PLAYER' };
    default:
      return { type: 'NONE' };
  }
}
