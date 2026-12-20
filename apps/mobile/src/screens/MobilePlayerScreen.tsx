import { useCallback, useEffect, useMemo, useRef, useState, type ReactElement } from 'react';
import {
  ActivityIndicator,
  AppState,
  Platform,
  SafeAreaView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import Video, {
  type OnLoadData,
  type OnProgressData,
  type SelectedTrack,
  type VideoRef,
} from 'react-native-video';
import {
  usePlaybackHeartbeat,
  usePlayerStore,
  usePreferencesStore,
  useStreamSession,
  type LocaflixApiClient,
  type MediaItem,
} from '@locaflix/core-sdk';
import { TouchPlayerOverlay } from '../components/TouchPlayerOverlay.js';
import { CINEMA_COLORS } from '../theme/cinemaTheme.js';

export interface MobilePlayerScreenProps {
  item: MediaItem;
  apiClient: LocaflixApiClient;
  startFromBeginning?: boolean;
  onClose: () => void;
}

export function MobilePlayerScreen({
  item,
  apiClient,
  startFromBeginning = false,
  onClose,
}: MobilePlayerScreenProps): ReactElement {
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
  const toggleMute = usePlayerStore((s) => s.toggleMute);
  const setActiveSubtitleTrack = usePlayerStore((s) => s.setActiveSubtitleTrack);
  const setError = usePlayerStore((s) => s.setError);

  const isPlaying = usePlayerStore((s) => s.isPlaying);
  const isMuted = usePlayerStore((s) => s.isMuted);
  const currentTimeSeconds = usePlayerStore((s) => s.currentTimeSeconds);
  const durationSeconds = usePlayerStore((s) => s.durationSeconds);
  const activeSubtitleTrackIndex = usePlayerStore((s) => s.activeSubtitleTrackIndex);
  const errorMessage = usePlayerStore((s) => s.errorMessage);
  const preferredAutoPlay = usePreferencesStore((s) => s.autoPlay);
  const preferredSubtitleLanguage = usePreferencesStore((s) => s.preferredSubtitleLanguage);

  const [isPiPActive, setIsPiPActive] = useState(false);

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
    setPlaying(preferredAutoPlay);

    if (preferredSubtitleLanguage !== null) {
      const match = item.subtitles.find(
        (t) => t.languageCode.toLowerCase() === preferredSubtitleLanguage.toLowerCase(),
      );
      if (match) {
        setActiveSubtitleTrack(match.streamIndex);
      }
    }

    return () => {
      closePlayer();
    };
  }, [
    closePlayer,
    item,
    openMedia,
    preferredAutoPlay,
    preferredSubtitleLanguage,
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

  // Pause & flush heartbeat when mobile app moves to background (unless PiP is active)
  useEffect(() => {
    const subscription = AppState.addEventListener('change', (nextState) => {
      if ((nextState === 'background' || nextState === 'inactive') && !isPiPActive) {
        setPlaying(false);
        void flushHeartbeat(lastPositionRef.current, durationRef.current);
      }
    });
    return () => {
      subscription.remove();
    };
  }, [flushHeartbeat, isPiPActive, setPlaying]);

  const handleClose = useCallback((): void => {
    if (!flushedOnCloseRef.current) {
      flushedOnCloseRef.current = true;
      setPlaying(false);
      void flushHeartbeat(lastPositionRef.current, durationRef.current);
    }
    onClose();
  }, [flushHeartbeat, onClose, setPlaying]);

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
      if (Number.isFinite(data.currentTime) && data.currentTime >= 0) {
        lastPositionRef.current = data.currentTime;
        setProgress(data.currentTime, durationRef.current);
      }
    },
    [setProgress],
  );

  const handleSeekTo = useCallback(
    (targetSeconds: number): void => {
      const total = durationRef.current;
      const clamped = Math.min(total > 0 ? total : targetSeconds, Math.max(0, targetSeconds));
      lastPositionRef.current = clamped;
      videoRef.current?.seek(clamped);
      setProgress(clamped, total);
      void flushHeartbeat(clamped, total);
    },
    [flushHeartbeat, setProgress],
  );

  const handleSeekBy = useCallback(
    (deltaSeconds: number): void => {
      handleSeekTo(lastPositionRef.current + deltaSeconds);
    },
    [handleSeekTo],
  );

  const handleRestart = useCallback((): void => {
    handleSeekTo(0);
    setPlaying(true);
  }, [handleSeekTo, setPlaying]);

  const handleTogglePlayPause = useCallback((): void => {
    const nextPlaying = !isPlaying;
    setPlaying(nextPlaying);
    if (!nextPlaying) {
      void flushHeartbeat(lastPositionRef.current, durationRef.current);
    }
  }, [flushHeartbeat, isPlaying, setPlaying]);

  const handleTogglePiP = useCallback((): void => {
    if (isPiPActive) {
      videoRef.current?.exitPictureInPicture?.();
      setIsPiPActive(false);
    } else {
      videoRef.current?.enterPictureInPicture?.();
      setIsPiPActive(true);
    }
  }, [isPiPActive]);

  const videoSource = useMemo(() => {
    if (!streamToken) {
      return null;
    }
    const uri = apiClient.buildAuthenticatedMediaUrl(item.streamUrl, streamToken);
    const isHls =
      item.streamingMode !== 'DIRECT_PLAY' || item.streamUrl.includes('.m3u8');

    return {
      uri,
      type: isHls ? 'm3u8' : undefined,
      textTracks: item.subtitles.map((track) => ({
        title: track.label,
        language: track.languageCode,
        type: 'text/vtt' as const,
        uri: apiClient.buildSubtitleUrl(item.id, track.streamIndex, streamToken),
      })),
    };
  }, [apiClient, item.id, item.streamUrl, item.streamingMode, item.subtitles, streamToken]);

  const selectedTextTrack: SelectedTrack = useMemo(() => {
    if (activeSubtitleTrackIndex === null) {
      return { type: 'disabled' };
    }
    const trackIdx = item.subtitles.findIndex((t) => t.streamIndex === activeSubtitleTrackIndex);
    return trackIdx >= 0 ? { type: 'index', value: trackIdx } : { type: 'disabled' };
  }, [activeSubtitleTrackIndex, item.subtitles]);

  const isIos = Platform.OS === 'ios';

  return (
    <SafeAreaView style={styles.container}>
      {streamSessionQuery.isLoading && (
        <View style={styles.centerBox}>
          <ActivityIndicator size="large" color={CINEMA_COLORS.accent} />
          <Text style={styles.statusText}>Authorizing stream session…</Text>
        </View>
      )}

      {errorMessage && (
        <View accessibilityRole="alert" testID="mobile-player-error" style={styles.errorBanner}>
          <Text style={styles.errorText}>{errorMessage}</Text>
        </View>
      )}

      {videoSource && (
        <Video
          ref={videoRef}
          testID="mobile-rn-video"
          source={videoSource}
          paused={!isPlaying}
          muted={isMuted}
          resizeMode="contain"
          pictureInPicture={isPiPActive}
          playInBackground={isPiPActive}
          playWhenInactive={isPiPActive}
          allowsExternalPlayback={isIos}
          selectedTextTrack={selectedTextTrack}
          progressUpdateInterval={500}
          style={styles.videoSurface}
          onLoad={handleLoad}
          onProgress={handleProgress}
          onEnd={() => {
            setPlaying(false);
            void flushHeartbeat(durationRef.current, durationRef.current);
          }}
          onError={(err) => {
            setError(err.error.errorString ?? 'Playback error occurred.');
          }}
          onPictureInPictureStatusChanged={({ isActive }) => {
            setIsPiPActive(isActive);
          }}
        />
      )}

      <TouchPlayerOverlay
        title={item.title}
        streamingMode={item.streamingMode}
        isPlaying={isPlaying}
        isMuted={isMuted}
        isPiPActive={isPiPActive}
        currentTimeSeconds={currentTimeSeconds}
        durationSeconds={durationSeconds}
        subtitles={item.subtitles}
        activeSubtitleIndex={activeSubtitleTrackIndex}
        onTogglePlayPause={handleTogglePlayPause}
        onSeekBy={handleSeekBy}
        onSeekTo={handleSeekTo}
        onRestart={handleRestart}
        onToggleMute={toggleMute}
        onTogglePiP={handleTogglePiP}
        onSelectSubtitle={setActiveSubtitleTrack}
        onClose={handleClose}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: '#000000',
  },
  videoSurface: {
    flex: 1,
  },
  centerBox: {
    ...StyleSheet.absoluteFillObject,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 10,
  },
  statusText: {
    color: CINEMA_COLORS.textSecondary,
    fontSize: 13,
  },
  errorBanner: {
    position: 'absolute',
    top: 72,
    left: 16,
    right: 16,
    zIndex: 30,
    backgroundColor: CINEMA_COLORS.dangerSurface,
    borderColor: CINEMA_COLORS.danger,
    borderWidth: 1,
    borderRadius: 10,
    padding: 12,
  },
  errorText: {
    color: '#fecaca',
    fontSize: 13,
  },
});
