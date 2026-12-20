import { useCallback, useEffect, useMemo, useRef, useState, type ReactElement } from 'react';
import {
  ActivityIndicator,
  Platform,
  Pressable,
  SafeAreaView,
  StyleSheet,
  TVFocusGuideView,
  Text,
  View,
  useTVEventHandler,
} from 'react-native';
import Video, {
  type OnLoadData,
  type OnProgressData,
  type SelectedTrack,
  type VideoRef,
} from 'react-native-video';
import {
  calculateProgressPercent,
  formatStreamingModeBadge,
  formatTimecode,
  usePlaybackHeartbeat,
  usePlayerStore,
  useStreamSession,
  type LocaflixApiClient,
  type MediaItem,
} from '@locaflix/core-sdk';
import { mapTvRemoteEvent } from '../player/TvRemoteHandler.js';
import { TV_THEME } from '../theme/tvTheme.js';

export interface TvPlayerScreenProps {
  item: MediaItem;
  apiClient: LocaflixApiClient;
  startFromBeginning?: boolean;
  initialSubtitleTrackIndex?: number | null;
  onClose: () => void;
}

export function TvPlayerScreen({
  item,
  apiClient,
  startFromBeginning = false,
  initialSubtitleTrackIndex = null,
  onClose,
}: TvPlayerScreenProps): ReactElement {
  const videoRef = useRef<VideoRef | null>(null);
  const lastPositionRef = useRef(0);
  const durationRef = useRef(item.durationSeconds);
  const initialSeekDoneRef = useRef(false);
  const flushedOnCloseRef = useRef(false);

  const openMedia = usePlayerStore((s) => s.openMedia);
  const setStreamSession = usePlayerStore((s) => s.setStreamSession);
  const closePlayer = usePlayerStore((s) => s.closePlayer);
  const setPlaying = usePlayerStore((s) => s.setPlaying);
  const setProgress = usePlayerStore((s) => s.setProgress);
  const setActiveSubtitleTrack = usePlayerStore((s) => s.setActiveSubtitleTrack);
  const setError = usePlayerStore((s) => s.setError);

  const isPlaying = usePlayerStore((s) => s.isPlaying);
  const currentTimeSeconds = usePlayerStore((s) => s.currentTimeSeconds);
  const durationSeconds = usePlayerStore((s) => s.durationSeconds);
  const activeSubtitleTrackIndex = usePlayerStore((s) => s.activeSubtitleTrackIndex);
  const errorMessage = usePlayerStore((s) => s.errorMessage);

  const [showSubtitleOverlay, setShowSubtitleOverlay] = useState(false);

  const streamSessionQuery = useStreamSession(apiClient, item.id);
  const streamToken = streamSessionQuery.data?.streamToken ?? null;

  const targetResumeSeconds =
    !startFromBeginning && item.resumePositionSeconds !== null && item.resumePositionSeconds > 10
      ? item.resumePositionSeconds
      : 0;

  useEffect(() => {
    initialSeekDoneRef.current = false;
    flushedOnCloseRef.current = false;
    lastPositionRef.current = targetResumeSeconds;
    durationRef.current = item.durationSeconds;
    openMedia(item, null, null);
    setPlaying(true);
    setActiveSubtitleTrack(initialSubtitleTrackIndex);

    return () => {
      closePlayer();
    };
  }, [
    closePlayer,
    initialSubtitleTrackIndex,
    item,
    openMedia,
    setActiveSubtitleTrack,
    setPlaying,
    targetResumeSeconds,
  ]);

  useEffect(() => {
    if (streamSessionQuery.data) {
      setStreamSession(streamSessionQuery.data.streamToken, streamSessionQuery.data.expiresAt);
    }
  }, [setStreamSession, streamSessionQuery.data]);

  const getPositionSeconds = useCallback((): number => lastPositionRef.current, []);
  const getDurationSeconds = useCallback((): number => durationRef.current, []);

  const { flushHeartbeat } = usePlaybackHeartbeat(apiClient, {
    mediaId: item.id,
    isPlaying,
    getPositionSeconds,
    getDurationSeconds,
  });

  const handleClose = useCallback((): void => {
    if (!flushedOnCloseRef.current) {
      flushedOnCloseRef.current = true;
      setPlaying(false);
      void flushHeartbeat(lastPositionRef.current, durationRef.current);
    }
    onClose();
  }, [flushHeartbeat, onClose, setPlaying]);

  const handleSeekRelative = useCallback(
    (deltaSeconds: number): void => {
      const next = Math.max(
        0,
        Math.min(durationRef.current, lastPositionRef.current + deltaSeconds),
      );
      lastPositionRef.current = next;
      videoRef.current?.seek(next);
      setProgress(next, durationRef.current);
      void flushHeartbeat(next, durationRef.current);
    },
    [flushHeartbeat, setProgress],
  );

  const handleTogglePlayPause = useCallback((): void => {
    const nextPlaying = !isPlaying;
    setPlaying(nextPlaying);
    if (!nextPlaying) {
      void flushHeartbeat(lastPositionRef.current, durationRef.current);
    }
  }, [flushHeartbeat, isPlaying, setPlaying]);

  useTVEventHandler((evt) => {
    const action = mapTvRemoteEvent(evt.eventType);
    switch (action.type) {
      case 'TOGGLE_PLAY_PAUSE':
        handleTogglePlayPause();
        break;
      case 'SEEK_RELATIVE':
        handleSeekRelative(action.deltaSeconds);
        break;
      case 'TOGGLE_SUBTITLE_OVERLAY':
        setShowSubtitleOverlay((prev) => !prev);
        break;
      case 'EXIT_PLAYER':
        handleClose();
        break;
      case 'SHOW_CONTROLS':
      case 'NONE':
        break;
    }
  });

  const handleLoad = useCallback(
    (data: OnLoadData): void => {
      const effectiveDuration =
        Number.isFinite(data.duration) && data.duration > 0 ? data.duration : item.durationSeconds;
      durationRef.current = effectiveDuration;
      if (!initialSeekDoneRef.current && targetResumeSeconds > 0) {
        initialSeekDoneRef.current = true;
        const clamped = Math.min(effectiveDuration, targetResumeSeconds);
        lastPositionRef.current = clamped;
        videoRef.current?.seek(clamped);
        setProgress(clamped, effectiveDuration);
      } else {
        setProgress(lastPositionRef.current, effectiveDuration);
      }
    },
    [item.durationSeconds, setProgress, targetResumeSeconds],
  );

  const handleProgress = useCallback(
    (data: OnProgressData): void => {
      if (!Number.isFinite(data.currentTime) || data.currentTime < 0) {
        return;
      }
      lastPositionRef.current = data.currentTime;
      setProgress(data.currentTime, durationRef.current);
    },
    [setProgress],
  );

  const isHls =
    item.streamingMode !== 'DIRECT_PLAY' || item.streamUrl.includes('.m3u8');

  const videoSource = useMemo(() => {
    if (!streamToken) {
      return null;
    }
    return {
      uri: apiClient.buildAuthenticatedMediaUrl(item.streamUrl, streamToken),
      type: isHls ? 'm3u8' : item.containerFormat,
      textTracks: item.subtitles.map((sub) => ({
        title: sub.label,
        language: sub.languageCode,
        type: 'text/vtt' as const,
        uri: apiClient.buildSubtitleUrl(item.id, sub.streamIndex, streamToken),
      })),
    };
  }, [apiClient, isHls, item.containerFormat, item.id, item.streamUrl, item.subtitles, streamToken]);

  const selectedTextTrack = useMemo<SelectedTrack>(() => {
    if (activeSubtitleTrackIndex === null) {
      return { type: 'disabled' };
    }
    const idx = item.subtitles.findIndex((s) => s.streamIndex === activeSubtitleTrackIndex);
    if (idx < 0) {
      return { type: 'disabled' };
    }
    return { type: 'index', value: idx };
  }, [activeSubtitleTrackIndex, item.subtitles]);

  const progressPercent = calculateProgressPercent(currentTimeSeconds, durationSeconds);
  const engineLabel = Platform.OS === 'ios' ? 'tvOS AVPlayer' : 'Android TV ExoPlayer';

  return (
    <SafeAreaView style={styles.safeArea}>
      <View style={styles.stage}>
        {streamSessionQuery.isLoading && (
          <View style={styles.centerOverlay}>
            <ActivityIndicator size="large" color={TV_THEME.accent} />
            <Text style={styles.loadingText}>Preparing 4K stream…</Text>
          </View>
        )}

        {errorMessage && (
          <View accessibilityRole="alert" testID="tv-player-error" style={styles.errorBox}>
            <Text style={styles.errorText}>{errorMessage}</Text>
          </View>
        )}

        {videoSource && (
          <Video
            ref={videoRef}
            testID="tv-video-engine"
            source={videoSource}
            paused={!isPlaying}
            resizeMode="contain"
            selectedTextTrack={selectedTextTrack}
            onLoad={handleLoad}
            onProgress={handleProgress}
            onEnd={() => {
              setPlaying(false);
              void flushHeartbeat(durationRef.current, durationRef.current);
            }}
            onError={(err) => {
              setError(err.error.errorString ?? 'Playback error on TV player.');
            }}
            style={StyleSheet.absoluteFillObject}
          />
        )}

        {/* 10-foot Living Room HUD */}
        <View style={styles.hud}>
          <View style={styles.hudTop}>
            <View>
              <Text testID="tv-player-title" style={styles.hudTitle}>
                {item.title}
              </Text>
              <Text testID="tv-player-engine" style={styles.hudMeta}>
                {engineLabel} • {formatStreamingModeBadge(item.streamingMode)} • {item.resolutionBadge}
              </Text>
            </View>

            <Pressable
              testID="tv-player-exit"
              accessibilityRole="button"
              accessibilityLabel="Exit player"
              onPress={handleClose}
              style={({ focused }) => [styles.hudBtn, focused && styles.focusedBtn]}
            >
              <Text style={styles.hudBtnText}>Exit (Menu)</Text>
            </Pressable>
          </View>

          {showSubtitleOverlay && (
            <View testID="tv-player-subtitle-overlay" style={styles.subtitleSheet}>
              <Text style={styles.subtitleHeading}>Subtitles</Text>
              <TVFocusGuideView autoFocus style={styles.subtitleOptions}>
                <Pressable
                  testID="tv-player-sub-off"
                  accessibilityRole="button"
                  onPress={() => {
                    setActiveSubtitleTrack(null);
                    setShowSubtitleOverlay(false);
                  }}
                  style={({ focused }) => [styles.hudBtn, focused && styles.focusedBtn]}
                >
                  <Text style={styles.hudBtnText}>Off</Text>
                </Pressable>
                {item.subtitles.map((sub) => (
                  <Pressable
                    key={sub.id}
                    testID={`tv-player-sub-${sub.streamIndex}`}
                    accessibilityRole="button"
                    onPress={() => {
                      setActiveSubtitleTrack(sub.streamIndex);
                      setShowSubtitleOverlay(false);
                    }}
                    style={({ focused }) => [styles.hudBtn, focused && styles.focusedBtn]}
                  >
                    <Text style={styles.hudBtnText}>{sub.label}</Text>
                  </Pressable>
                ))}
              </TVFocusGuideView>
            </View>
          )}

          <View style={styles.hudBottom}>
            <View style={styles.timeRow}>
              <Text testID="tv-player-time-current" style={styles.timeText}>
                {formatTimecode(currentTimeSeconds)}
              </Text>
              <Text testID="tv-player-state" style={styles.stateText}>
                {isPlaying ? 'Playing' : 'Paused'}
              </Text>
              <Text testID="tv-player-time-duration" style={styles.timeText}>
                {formatTimecode(durationSeconds)}
              </Text>
            </View>

            <View testID="tv-player-scrub-track" style={styles.scrubTrack}>
              <View
                testID="tv-player-scrub-fill"
                style={[styles.scrubFill, { width: `${Math.round(progressPercent)}%` }]}
              />
            </View>

            <TVFocusGuideView autoFocus style={styles.transportRow}>
              <Pressable
                testID="tv-player-rewind"
                accessibilityRole="button"
                accessibilityLabel="Rewind 10 seconds"
                onPress={() => handleSeekRelative(-10)}
                style={({ focused }) => [styles.hudBtn, focused && styles.focusedBtn]}
              >
                <Text style={styles.hudBtnText}>⏪ -10s</Text>
              </Pressable>

              <Pressable
                testID="tv-player-playpause"
                hasTVPreferredFocus
                accessibilityRole="button"
                accessibilityLabel={isPlaying ? 'Pause' : 'Play'}
                onPress={handleTogglePlayPause}
                style={({ focused }) => [styles.hudBtnPrimary, focused && styles.focusedBtn]}
              >
                <Text style={styles.hudBtnText}>{isPlaying ? 'Pause' : 'Play'}</Text>
              </Pressable>

              <Pressable
                testID="tv-player-forward"
                accessibilityRole="button"
                accessibilityLabel="Forward 10 seconds"
                onPress={() => handleSeekRelative(10)}
                style={({ focused }) => [styles.hudBtn, focused && styles.focusedBtn]}
              >
                <Text style={styles.hudBtnText}>+10s ⏩</Text>
              </Pressable>

              <Pressable
                testID="tv-player-cc-btn"
                accessibilityRole="button"
                accessibilityLabel="Subtitles"
                onPress={() => setShowSubtitleOverlay((prev) => !prev)}
                style={({ focused }) => [styles.hudBtn, focused && styles.focusedBtn]}
              >
                <Text style={styles.hudBtnText}>CC</Text>
              </Pressable>
            </TVFocusGuideView>
          </View>
        </View>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: '#000000',
  },
  stage: {
    flex: 1,
    position: 'relative',
  },
  centerOverlay: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 16,
  },
  loadingText: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.textSecondary,
  },
  errorBox: {
    position: 'absolute',
    top: 40,
    alignSelf: 'center',
    padding: 20,
    borderRadius: 12,
    backgroundColor: 'rgba(127, 29, 29, 0.85)',
  },
  errorText: {
    fontSize: TV_THEME.minReadableFontSp,
    color: '#fecaca',
  },
  hud: {
    flex: 1,
    justifyContent: 'space-between',
    paddingHorizontal: TV_THEME.overscanPaddingPercent,
    paddingVertical: TV_THEME.overscanPaddingPercent,
  },
  hudTop: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'flex-start',
  },
  hudTitle: {
    fontSize: 36,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
  },
  hudMeta: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.textSecondary,
  },
  subtitleSheet: {
    alignSelf: 'center',
    backgroundColor: 'rgba(18, 18, 30, 0.94)',
    borderRadius: 20,
    borderWidth: 2,
    borderColor: TV_THEME.border,
    padding: 24,
    gap: 16,
  },
  subtitleHeading: {
    fontSize: 28,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
  },
  subtitleOptions: {
    flexDirection: 'row',
    gap: 14,
  },
  hudBottom: {
    gap: 16,
    backgroundColor: 'rgba(10, 10, 15, 0.78)',
    borderRadius: 20,
    padding: 24,
  },
  timeRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  timeText: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '700',
    color: TV_THEME.textPrimary,
  },
  stateText: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '700',
    color: TV_THEME.directPlay,
  },
  scrubTrack: {
    height: 10,
    borderRadius: 999,
    backgroundColor: 'rgba(255, 255, 255, 0.2)',
    overflow: 'hidden',
  },
  scrubFill: {
    height: '100%',
    backgroundColor: TV_THEME.accent,
  },
  transportRow: {
    flexDirection: 'row',
    justifyContent: 'center',
    gap: 20,
  },
  hudBtn: {
    paddingHorizontal: 24,
    paddingVertical: 14,
    borderRadius: 12,
    backgroundColor: TV_THEME.surface,
    borderWidth: 2,
    borderColor: TV_THEME.border,
  },
  hudBtnPrimary: {
    paddingHorizontal: 32,
    paddingVertical: 14,
    borderRadius: 12,
    backgroundColor: TV_THEME.accent,
    borderWidth: 2,
    borderColor: 'transparent',
  },
  hudBtnText: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '700',
    color: TV_THEME.textPrimary,
  },
  focusedBtn: {
    borderColor: TV_THEME.textPrimary,
    transform: [{ scale: TV_THEME.focusScale }],
  },
});
