import { describe, expect, it } from 'vitest';
import {
  TV_FAST_SEEK_SECONDS,
  TV_STEP_SEEK_SECONDS,
  mapTvRemoteEvent,
} from '../player/TvRemoteHandler.js';

describe('TvRemoteHandler', () => {
  it('should map D-pad and Siri Remote hardware media keys to player actions', () => {
    // Arrange & Act & Assert
    expect(mapTvRemoteEvent('playPause')).toEqual({ type: 'TOGGLE_PLAY_PAUSE' });
    expect(mapTvRemoteEvent('select')).toEqual({ type: 'TOGGLE_PLAY_PAUSE' });
    expect(mapTvRemoteEvent('right')).toEqual({
      type: 'SEEK_RELATIVE',
      deltaSeconds: TV_STEP_SEEK_SECONDS,
    });
    expect(mapTvRemoteEvent('left')).toEqual({
      type: 'SEEK_RELATIVE',
      deltaSeconds: -TV_STEP_SEEK_SECONDS,
    });
    expect(mapTvRemoteEvent('fastForward')).toEqual({
      type: 'SEEK_RELATIVE',
      deltaSeconds: TV_FAST_SEEK_SECONDS,
    });
    expect(mapTvRemoteEvent('rewind')).toEqual({
      type: 'SEEK_RELATIVE',
      deltaSeconds: -TV_FAST_SEEK_SECONDS,
    });
    expect(mapTvRemoteEvent('up')).toEqual({ type: 'TOGGLE_SUBTITLE_OVERLAY' });
    expect(mapTvRemoteEvent('menu')).toEqual({ type: 'EXIT_PLAYER' });
    expect(mapTvRemoteEvent('unknown')).toEqual({ type: 'NONE' });
  });
});
