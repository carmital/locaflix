import { useCallback, useEffect, useRef, useState, type ReactElement } from 'react';
import { Modal, Pressable, StyleSheet, Text, View } from 'react-native';
import {
  formatStreamingModeBadge,
  formatTimecode,
  type StreamingMode,
  type SubtitleTrack,
} from '@locaflix/core-sdk';
import { CINEMA_COLORS, TOUCH_TARGET_MIN_PT } from '../theme/cinemaTheme.js';

export const DOUBLE_TAP_WINDOW_MS = 300;
export const OVERLAY_AUTO_HIDE_MS = 5_000;
export const SEEK_DELTA_SECONDS = 10;

export interface TouchPlayerOverlayProps {
  title: string;
  streamingMode: StreamingMode;
  isPlaying: boolean;
  isMuted: boolean;
  isPiPActive: boolean;
  currentTimeSeconds: number;
  durationSeconds: number;
  subtitles: ReadonlyArray<SubtitleTrack>;
  activeSubtitleIndex: number | null;
  onTogglePlayPause: () => void;
  onSeekBy: (deltaSeconds: number) => void;
  onSeekTo: (targetSeconds: number) => void;
  onRestart: () => void;
  onToggleMute: () => void;
  onTogglePiP: () => void;
  onSelectSubtitle: (streamIndex: number | null) => void;
  onClose: () => void;
}

export function TouchPlayerOverlay({
  title,
  streamingMode,
  isPlaying,
  isMuted,
  isPiPActive,
  currentTimeSeconds,
  durationSeconds,
  subtitles,
  activeSubtitleIndex,
  onTogglePlayPause,
  onSeekBy,
  onSeekTo,
  onRestart,
  onToggleMute,
  onTogglePiP,
  onSelectSubtitle,
  onClose,
}: TouchPlayerOverlayProps): ReactElement {
  const [controlsVisible, setControlsVisible] = useState(true);
  const [subtitleSheetOpen, setSubtitleSheetOpen] = useState(false);
  const [gestureFeedback, setGestureFeedback] = useState<string | null>(null);

  const lastLeftTapRef = useRef<number>(0);
  const lastRightTapRef = useRef<number>(0);
  const hideTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const feedbackTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const clearHideTimer = useCallback((): void => {
    if (hideTimerRef.current !== null) {
      clearTimeout(hideTimerRef.current);
      hideTimerRef.current = null;
    }
  }, []);

  const scheduleHide = useCallback((): void => {
    clearHideTimer();
    if (!isPlaying || subtitleSheetOpen) {
      return;
    }
    hideTimerRef.current = setTimeout(() => {
      setControlsVisible(false);
    }, OVERLAY_AUTO_HIDE_MS);
  }, [clearHideTimer, isPlaying, subtitleSheetOpen]);

  useEffect(() => {
    if (!isPlaying || subtitleSheetOpen) {
      clearHideTimer();
      setControlsVisible(true);
      return;
    }
    scheduleHide();
    return () => {
      clearHideTimer();
    };
  }, [clearHideTimer, isPlaying, scheduleHide, subtitleSheetOpen]);

  useEffect(() => {
    return () => {
      clearHideTimer();
      if (feedbackTimerRef.current !== null) {
        clearTimeout(feedbackTimerRef.current);
      }
    };
  }, [clearHideTimer]);

  function flashFeedback(label: string): void {
    setGestureFeedback(label);
    if (feedbackTimerRef.current !== null) {
      clearTimeout(feedbackTimerRef.current);
    }
    feedbackTimerRef.current = setTimeout(() => {
      setGestureFeedback(null);
    }, 900);
  }

  function handleZonePress(side: 'left' | 'right'): void {
    const now = Date.now();
    const ref = side === 'left' ? lastLeftTapRef : lastRightTapRef;
    if (now - ref.current <= DOUBLE_TAP_WINDOW_MS) {
      ref.current = 0;
      const delta = side === 'left' ? -SEEK_DELTA_SECONDS : SEEK_DELTA_SECONDS;
      onSeekBy(delta);
      flashFeedback(side === 'left' ? '-10s' : '+10s');
      setControlsVisible(true);
      scheduleHide();
      return;
    }
    ref.current = now;
    setControlsVisible((prev) => {
      const next = !prev;
      if (next) {
        scheduleHide();
      }
      return next;
    });
  }

  const progressPercent =
    durationSeconds > 0
      ? Math.min(100, Math.max(0, (currentTimeSeconds / durationSeconds) * 100))
      : 0;

  return (
    <View style={styles.overlayRoot}>
      {/* Double-tap seek zones (Left = -10s, Right = +10s) */}
      <View style={styles.gestureRow}>
        <Pressable
          testID="mobile-player-double-tap-left"
          accessibilityRole="button"
          accessibilityLabel="Double tap left to rewind 10 seconds"
          onPress={() => handleZonePress('left')}
          style={styles.gestureZone}
        />
        <Pressable
          testID="mobile-player-double-tap-right"
          accessibilityRole="button"
          accessibilityLabel="Double tap right to forward 10 seconds"
          onPress={() => handleZonePress('right')}
          style={styles.gestureZone}
        />
      </View>

      {gestureFeedback && (
        <View testID="mobile-gesture-feedback" style={styles.feedbackPill}>
          <Text style={styles.feedbackText}>{gestureFeedback}</Text>
        </View>
      )}

      {controlsVisible && (
        <>
          {/* Top Bar */}
          <View testID="mobile-player-top-bar" style={styles.topBar}>
            <Pressable
              testID="mobile-player-close"
              accessibilityRole="button"
              accessibilityLabel="Close player"
              onPress={onClose}
              style={styles.iconBtn}
            >
              <Text style={styles.iconBtnText}>✕</Text>
            </Pressable>

            <View style={styles.titleBlock}>
              <Text style={styles.titleText} numberOfLines={1}>
                {title}
              </Text>
              <Text testID="mobile-player-mode-badge" style={styles.modeText}>
                {formatStreamingModeBadge(streamingMode)}
              </Text>
            </View>

            <Pressable
              testID="mobile-player-pip"
              accessibilityRole="button"
              accessibilityLabel={
                isPiPActive ? 'Exit Picture in Picture' : 'Enter Picture in Picture'
              }
              onPress={onTogglePiP}
              style={styles.pillBtn}
            >
              <Text style={styles.pillBtnText}>{isPiPActive ? 'PiP On' : 'PiP'}</Text>
            </Pressable>
          </View>

          {/* Bottom Controls & Scrub Bar */}
          <View testID="mobile-player-bottom-controls" style={styles.bottomBar}>
            <View style={styles.timeRow}>
              <Text testID="mobile-player-current-time" style={styles.timeText}>
                {formatTimecode(currentTimeSeconds)}
              </Text>
              <View style={styles.scrubTrack}>
                <View
                  testID="mobile-player-scrub-fill"
                  style={[styles.scrubFill, { width: `${Math.round(progressPercent)}%` }]}
                />
              </View>
              <Text style={styles.timeText}>{formatTimecode(durationSeconds)}</Text>
            </View>

            <View style={styles.transportRow}>
              <View style={styles.transportGroup}>
                <Pressable
                  testID="mobile-player-play-pause"
                  accessibilityRole="button"
                  accessibilityLabel={isPlaying ? 'Pause' : 'Play'}
                  onPress={onTogglePlayPause}
                  style={styles.primaryPlayBtn}
                >
                  <Text style={styles.primaryPlayText}>{isPlaying ? '❚❚' : '▶'}</Text>
                </Pressable>

                <Pressable
                  testID="mobile-player-rewind"
                  accessibilityRole="button"
                  accessibilityLabel="Rewind 10 seconds"
                  onPress={() => onSeekBy(-SEEK_DELTA_SECONDS)}
                  style={styles.iconBtn}
                >
                  <Text style={styles.iconBtnText}>-10s</Text>
                </Pressable>

                <Pressable
                  testID="mobile-player-forward"
                  accessibilityRole="button"
                  accessibilityLabel="Forward 10 seconds"
                  onPress={() => onSeekBy(SEEK_DELTA_SECONDS)}
                  style={styles.iconBtn}
                >
                  <Text style={styles.iconBtnText}>+10s</Text>
                </Pressable>

                <Pressable
                  testID="mobile-player-restart"
                  accessibilityRole="button"
                  accessibilityLabel="Start from beginning"
                  onPress={onRestart}
                  style={styles.iconBtn}
                >
                  <Text style={styles.iconBtnText}>⏮</Text>
                </Pressable>

                <Pressable
                  testID="mobile-player-mute"
                  accessibilityRole="button"
                  accessibilityLabel={isMuted ? 'Unmute' : 'Mute'}
                  onPress={onToggleMute}
                  style={styles.iconBtn}
                >
                  <Text style={styles.iconBtnText}>{isMuted ? '🔇' : '🔊'}</Text>
                </Pressable>
              </View>

              <View style={styles.transportGroup}>
                <Pressable
                  testID="mobile-player-seek-half"
                  accessibilityRole="button"
                  accessibilityLabel="Jump to midpoint"
                  onPress={() => onSeekTo(Math.round(durationSeconds * 0.5))}
                  style={styles.pillBtn}
                >
                  <Text style={styles.pillBtnText}>50%</Text>
                </Pressable>

                <Pressable
                  testID="mobile-player-subtitles-btn"
                  accessibilityRole="button"
                  accessibilityLabel="Subtitles"
                  onPress={() => setSubtitleSheetOpen(true)}
                  style={styles.pillBtn}
                >
                  <Text style={styles.pillBtnText}>CC</Text>
                </Pressable>
              </View>
            </View>
          </View>
        </>
      )}

      {/* WebVTT Subtitle Bottom Sheet */}
      <Modal
        visible={subtitleSheetOpen}
        transparent
        animationType="slide"
        testID="mobile-subtitle-sheet"
        accessibilityLabel="Select subtitle track"
        onRequestClose={() => setSubtitleSheetOpen(false)}
      >
        <View style={styles.sheetBackdrop}>
          <View style={styles.sheetCard}>
            <View style={styles.sheetHeader}>
              <Text style={styles.sheetTitle}>Subtitles (WebVTT)</Text>
              <Pressable
                accessibilityRole="button"
                accessibilityLabel="Close subtitles"
                onPress={() => setSubtitleSheetOpen(false)}
                style={styles.iconBtn}
              >
                <Text style={styles.iconBtnText}>✕</Text>
              </Pressable>
            </View>

            <Pressable
              testID="mobile-subtitle-option-off"
              accessibilityRole="button"
              accessibilityLabel="Subtitles Off"
              accessibilityState={{ selected: activeSubtitleIndex === null }}
              onPress={() => {
                onSelectSubtitle(null);
                setSubtitleSheetOpen(false);
              }}
              style={[
                styles.sheetOption,
                activeSubtitleIndex === null && styles.sheetOptionActive,
              ]}
            >
              <Text style={styles.sheetOptionText}>Off</Text>
            </Pressable>

            {subtitles.map((track) => (
              <Pressable
                key={`${track.id}-${track.streamIndex}`}
                testID={`mobile-subtitle-option-${track.streamIndex}`}
                accessibilityRole="button"
                accessibilityLabel={`Subtitle ${track.label}`}
                accessibilityState={{ selected: activeSubtitleIndex === track.streamIndex }}
                onPress={() => {
                  onSelectSubtitle(track.streamIndex);
                  setSubtitleSheetOpen(false);
                }}
                style={[
                  styles.sheetOption,
                  activeSubtitleIndex === track.streamIndex && styles.sheetOptionActive,
                ]}
              >
                <Text style={styles.sheetOptionText}>
                  {track.label} ({track.languageCode.toUpperCase()})
                </Text>
              </Pressable>
            ))}
          </View>
        </View>
      </Modal>
    </View>
  );
}

const styles = StyleSheet.create({
  overlayRoot: {
    ...StyleSheet.absoluteFillObject,
    justifyContent: 'space-between',
  },
  gestureRow: {
    ...StyleSheet.absoluteFillObject,
    flexDirection: 'row',
  },
  gestureZone: {
    flex: 1,
  },
  feedbackPill: {
    alignSelf: 'center',
    marginTop: 120,
    backgroundColor: 'rgba(0, 0, 0, 0.8)',
    borderRadius: 999,
    paddingHorizontal: 18,
    paddingVertical: 8,
  },
  feedbackText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 16,
    fontWeight: '800',
  },
  topBar: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 16,
    paddingTop: 12,
    paddingBottom: 16,
    backgroundColor: 'rgba(0, 0, 0, 0.65)',
    gap: 10,
  },
  titleBlock: {
    flex: 1,
  },
  titleText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 16,
    fontWeight: '700',
  },
  modeText: {
    color: CINEMA_COLORS.directPlay,
    fontSize: 11,
    fontWeight: '600',
  },
  bottomBar: {
    paddingHorizontal: 16,
    paddingTop: 14,
    paddingBottom: 20,
    backgroundColor: 'rgba(0, 0, 0, 0.78)',
    gap: 12,
  },
  timeRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
  },
  timeText: {
    color: CINEMA_COLORS.textSecondary,
    fontSize: 12,
    fontWeight: '600',
  },
  scrubTrack: {
    flex: 1,
    height: 6,
    backgroundColor: 'rgba(255, 255, 255, 0.25)',
    borderRadius: 999,
    overflow: 'hidden',
  },
  scrubFill: {
    height: '100%',
    backgroundColor: CINEMA_COLORS.accent,
  },
  transportRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  transportGroup: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  primaryPlayBtn: {
    minWidth: TOUCH_TARGET_MIN_PT,
    minHeight: TOUCH_TARGET_MIN_PT,
    borderRadius: 22,
    backgroundColor: CINEMA_COLORS.textPrimary,
    alignItems: 'center',
    justifyContent: 'center',
  },
  primaryPlayText: {
    color: '#000000',
    fontSize: 16,
    fontWeight: '800',
  },
  iconBtn: {
    minWidth: TOUCH_TARGET_MIN_PT,
    minHeight: TOUCH_TARGET_MIN_PT,
    borderRadius: 22,
    backgroundColor: 'rgba(255, 255, 255, 0.12)',
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 8,
  },
  iconBtnText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 13,
    fontWeight: '700',
  },
  pillBtn: {
    minHeight: TOUCH_TARGET_MIN_PT,
    borderRadius: 10,
    backgroundColor: 'rgba(255, 255, 255, 0.14)',
    paddingHorizontal: 12,
    alignItems: 'center',
    justifyContent: 'center',
  },
  pillBtnText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 12,
    fontWeight: '700',
  },
  sheetBackdrop: {
    flex: 1,
    justifyContent: 'flex-end',
    backgroundColor: 'rgba(0, 0, 0, 0.65)',
  },
  sheetCard: {
    backgroundColor: CINEMA_COLORS.surface,
    borderTopWidth: 1,
    borderColor: CINEMA_COLORS.border,
    padding: 16,
    gap: 8,
  },
  sheetHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginBottom: 4,
  },
  sheetTitle: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 16,
    fontWeight: '700',
  },
  sheetOption: {
    minHeight: TOUCH_TARGET_MIN_PT,
    borderRadius: 10,
    backgroundColor: CINEMA_COLORS.background,
    paddingHorizontal: 14,
    justifyContent: 'center',
  },
  sheetOptionActive: {
    backgroundColor: CINEMA_COLORS.accent,
  },
  sheetOptionText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 14,
    fontWeight: '600',
  },
});
