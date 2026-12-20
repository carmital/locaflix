import { useCallback, useEffect, useMemo, useRef, useState, type ReactElement } from 'react';
import Hls from 'hls.js';
import {
  formatStreamingModeBadge,
  usePlaybackHeartbeat,
  usePlayerStore,
  usePreferencesStore,
  useStreamSession,
  type LocaflixApiClient,
  type MediaItem,
  type QualityOption,
} from '@locaflix/core-sdk';
import {
  Loader2,
  Maximize,
  Minimize,
  Pause,
  Play,
  RotateCcw,
  RotateCw,
  Settings,
  SkipBack,
  Subtitles,
  Volume2,
  VolumeX,
  X,
} from 'lucide-react';
import { cn } from '../lib/cn.js';
import {
  enterPlayerFullscreen,
  exitPlayerFullscreen,
  isPlayerFullscreen,
} from '../lib/fullscreen.js';
import { StoryboardScrubber } from './StoryboardScrubber.js';

export interface VideoPlayerModalProps {
  item: MediaItem;
  apiClient: LocaflixApiClient;
  startFromBeginning?: boolean;
  onClose: () => void;
}

const SEEK_STEP_SECONDS = 10;
export const CONTROLS_HIDE_DELAY_MS = 5_000;

function stripWebVttTags(raw: string): string {
  return raw.replace(/<[^>]+>/g, '');
}

interface QualityMenuItem {
  id: QualityOption;
  label: string;
}

export function resolvePlaybackUrl(
  apiClient: LocaflixApiClient,
  item: MediaItem,
  quality: QualityOption,
  streamToken: string,
): { url: string; engine: 'direct' | 'hls' } {
  if (quality === 'original' && item.streamingMode === 'DIRECT_PLAY') {
    return {
      url: apiClient.buildAuthenticatedMediaUrl(item.streamUrl, streamToken),
      engine: 'direct',
    };
  }

  if (quality === '1080p' || quality === '720p' || quality === '480p') {
    return {
      url: apiClient.buildAuthenticatedMediaUrl(
        `/api/v1/media/${item.id}/hls/${quality}/index.m3u8?mode=transcode`,
        streamToken,
      ),
      engine: 'hls',
    };
  }

  if (item.streamingMode === 'DIRECT_STREAM_REMUX' || item.streamingMode === 'HLS_TRANSCODE') {
    return {
      url: apiClient.buildAuthenticatedMediaUrl(item.streamUrl, streamToken),
      engine: 'hls',
    };
  }

  return {
    url: apiClient.buildAuthenticatedMediaUrl(
      `/api/v1/media/${item.id}/hls/master.m3u8?mode=transcode`,
      streamToken,
    ),
    engine: 'hls',
  };
}

export function VideoPlayerModal({
  item,
  apiClient,
  startFromBeginning = false,
  onClose,
}: VideoPlayerModalProps): ReactElement {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const hlsRef = useRef<Hls | null>(null);
  const initialSeekDoneRef = useRef(false);
  const lastKnownPositionRef = useRef(0);
  const flushedOnCloseRef = useRef(false);
  const hideControlsTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const openMedia = usePlayerStore((s) => s.openMedia);
  const setStreamSession = usePlayerStore((s) => s.setStreamSession);
  const closePlayer = usePlayerStore((s) => s.closePlayer);
  const setPlaying = usePlayerStore((s) => s.setPlaying);
  const setProgress = usePlayerStore((s) => s.setProgress);
  const setQuality = usePlayerStore((s) => s.setQuality);
  const toggleMute = usePlayerStore((s) => s.toggleMute);
  const setVolume = usePlayerStore((s) => s.setVolume);
  const setActiveSubtitleTrack = usePlayerStore((s) => s.setActiveSubtitleTrack);
  const setError = usePlayerStore((s) => s.setError);

  const isPlaying = usePlayerStore((s) => s.isPlaying);
  const isMuted = usePlayerStore((s) => s.isMuted);
  const volume = usePlayerStore((s) => s.volume);
  const currentTime = usePlayerStore((s) => s.currentTimeSeconds);
  const duration = usePlayerStore((s) => s.durationSeconds);
  const selectedQuality = usePlayerStore((s) => s.selectedQuality);
  const effectiveMode = usePlayerStore((s) => s.effectiveStreamingMode);
  const activeSubtitleTrackIndex = usePlayerStore((s) => s.activeSubtitleTrackIndex);
  const errorMessage = usePlayerStore((s) => s.errorMessage);
  const preferredAutoPlay = usePreferencesStore((s) => s.autoPlay);
  const preferredDefaultQuality = usePreferencesStore((s) => s.defaultQuality);
  const preferredSubtitleLanguage = usePreferencesStore((s) => s.preferredSubtitleLanguage);

  const [controlsVisible, setControlsVisible] = useState(true);
  const [qualityMenuOpen, setQualityMenuOpen] = useState(false);
  const [subtitleMenuOpen, setSubtitleMenuOpen] = useState(false);
  const [isFullscreen, setIsFullscreen] = useState(false);
  const [activeSubtitleLines, setActiveSubtitleLines] = useState<readonly string[]>([]);

  const streamSessionQuery = useStreamSession(apiClient, item.id);
  const streamToken = streamSessionQuery.data?.streamToken ?? null;

  const targetResumeSeconds =
    !startFromBeginning && item.resumePositionSeconds !== null && item.resumePositionSeconds > 10
      ? item.resumePositionSeconds
      : 0;

  useEffect(() => {
    initialSeekDoneRef.current = false;
    flushedOnCloseRef.current = false;
    lastKnownPositionRef.current = targetResumeSeconds;
    openMedia(item, null, null);
    if (preferredDefaultQuality !== 'original') {
      setQuality(preferredDefaultQuality);
    }
    if (preferredSubtitleLanguage !== null) {
      const matchingTrack = item.subtitles.find(
        (track) => track.languageCode.toLowerCase() === preferredSubtitleLanguage.toLowerCase(),
      );
      if (matchingTrack) {
        setActiveSubtitleTrack(matchingTrack.streamIndex);
      }
    }
    return () => {
      closePlayer();
    };
  }, [
    item,
    targetResumeSeconds,
    preferredDefaultQuality,
    preferredSubtitleLanguage,
    openMedia,
    setQuality,
    setActiveSubtitleTrack,
    closePlayer,
  ]);

  useEffect(() => {
    if (streamSessionQuery.data) {
      setStreamSession(streamSessionQuery.data.streamToken, streamSessionQuery.data.expiresAt);
    }
  }, [streamSessionQuery.data, setStreamSession]);

  const getPositionSeconds = useCallback((): number => {
    const video = videoRef.current;
    if (video && video.readyState >= 1) {
      lastKnownPositionRef.current = video.currentTime;
      return video.currentTime;
    }
    return lastKnownPositionRef.current;
  }, []);

  const getDurationSeconds = useCallback((): number => {
    const videoDuration = videoRef.current?.duration;
    if (videoDuration !== undefined && Number.isFinite(videoDuration) && videoDuration > 0) {
      return videoDuration;
    }
    return item.durationSeconds;
  }, [item.durationSeconds]);

  const { flushHeartbeat } = usePlaybackHeartbeat(apiClient, {
    mediaId: item.id,
    isPlaying,
    getPositionSeconds,
    getDurationSeconds,
  });

  const handleClose = useCallback((): void => {
    if (!flushedOnCloseRef.current) {
      flushedOnCloseRef.current = true;
      void flushHeartbeat(getPositionSeconds(), getDurationSeconds());
    }
    onClose();
  }, [flushHeartbeat, getDurationSeconds, getPositionSeconds, onClose]);

  const resolvedSource = useMemo(() => {
    if (!streamToken) {
      return null;
    }
    return resolvePlaybackUrl(apiClient, item, selectedQuality, streamToken);
  }, [apiClient, item, selectedQuality, streamToken]);

  const setMuted = useCallback(
    (muted: boolean): void => {
      if (usePlayerStore.getState().isMuted !== muted) {
        toggleMute();
      }
    },
    [toggleMute],
  );

  const attemptAutoplay = useCallback(
    (video: HTMLVideoElement): void => {
      const playPromise = video.play();
      if (playPromise && typeof playPromise.catch === 'function') {
        playPromise.catch((err: unknown) => {
          // If browser autoplay policy blocks unmuted playback, fall back to muted autoplay
          if (err instanceof DOMException && err.name === 'NotAllowedError' && !video.muted) {
            video.muted = true;
            setMuted(true);
            void video.play().catch(() => {
              // Ignore secondary playback blocks
            });
          }
        });
      }
    },
    [setMuted],
  );

  // Attach Direct Play <video src> or Hls.js instance, auto-play, and clean up deterministically
  useEffect(() => {
    const video = videoRef.current;
    if (!video || !resolvedSource) {
      return;
    }

    setError(null);
    initialSeekDoneRef.current = false;
    if (hlsRef.current) {
      hlsRef.current.destroy();
      hlsRef.current = null;
    }

    if (resolvedSource.engine === 'direct') {
      video.src = resolvedSource.url;
      video.load();
      if (preferredAutoPlay) {
        attemptAutoplay(video);
      }
    } else if (Hls.isSupported()) {
      const hls = new Hls({
        enableWorker: true,
        lowLatencyMode: false,
      });
      hlsRef.current = hls;
      hls.loadSource(resolvedSource.url);
      hls.attachMedia(video);
      hls.on(Hls.Events.MANIFEST_PARSED, () => {
        if (preferredAutoPlay) {
          attemptAutoplay(video);
        }
      });
      hls.on(Hls.Events.ERROR, (_event, data) => {
        if (data.fatal) {
          setError(`Playback error (${data.details})`);
        }
      });
    } else if (video.canPlayType('application/vnd.apple.mpegurl')) {
      video.src = resolvedSource.url;
      video.load();
      if (preferredAutoPlay) {
        attemptAutoplay(video);
      }
    } else {
      setError('HLS playback is not supported in this browser.');
    }

    return () => {
      if (hlsRef.current) {
        hlsRef.current.destroy();
        hlsRef.current = null;
      }
    };
  }, [attemptAutoplay, preferredAutoPlay, resolvedSource, setError]);

  const togglePlayPause = useCallback((): void => {
    const video = videoRef.current;
    if (!video) {
      return;
    }
    if (video.paused) {
      void video.play().catch(() => {
        // Autoplay or jsdom play rejection
      });
      setPlaying(true);
    } else {
      video.pause();
      setPlaying(false);
      void flushHeartbeat();
    }
  }, [flushHeartbeat, setPlaying]);

  const seekBy = useCallback(
    (deltaSeconds: number): void => {
      const video = videoRef.current;
      if (!video) {
        return;
      }
      const total = getDurationSeconds();
      const current = getPositionSeconds();
      const next = Math.min(total > 0 ? total : Number.MAX_SAFE_INTEGER, Math.max(0, current + deltaSeconds));
      lastKnownPositionRef.current = next;
      video.currentTime = next;
      setProgress(next, total);
      void flushHeartbeat(next, total);
    },
    [flushHeartbeat, getDurationSeconds, getPositionSeconds, setProgress],
  );

  const seekTo = useCallback(
    (targetSeconds: number): void => {
      const video = videoRef.current;
      if (!video) {
        return;
      }
      const total = getDurationSeconds();
      const clamped = Math.min(total > 0 ? total : targetSeconds, Math.max(0, targetSeconds));
      lastKnownPositionRef.current = clamped;
      video.currentTime = clamped;
      setProgress(clamped, total);
      void flushHeartbeat(clamped, total);
    },
    [flushHeartbeat, getDurationSeconds, setProgress],
  );

  const restartFromBeginning = useCallback((): void => {
    const video = videoRef.current;
    if (!video) {
      return;
    }
    const total = getDurationSeconds();
    lastKnownPositionRef.current = 0;
    video.currentTime = 0;
    setProgress(0, total);
    void flushHeartbeat(0, total);
    if (video.paused || video.ended) {
      attemptAutoplay(video);
    }
  }, [attemptAutoplay, flushHeartbeat, getDurationSeconds, setProgress]);

  // Keep fullscreen icon & state strictly synchronized with real browser fullscreen events
  // (including iOS Mobile Chrome/Safari native <video> webkitbeginfullscreen / webkitendfullscreen)
  useEffect(() => {
    const video = videoRef.current;

    function syncFullscreenState(): void {
      setIsFullscreen(isPlayerFullscreen(videoRef.current));
    }

    function handleNativeVideoBeginFullscreen(): void {
      setIsFullscreen(true);
      // Inside iOS native AVPlayer fullscreen, enable native <track> rendering so captions remain visible
      const currentVideo = videoRef.current;
      if (currentVideo && activeSubtitleTrackIndex !== null) {
        for (let i = 0; i < currentVideo.textTracks.length; i++) {
          const track = currentVideo.textTracks[i];
          const meta = item.subtitles[i];
          if (track && meta) {
            track.mode = meta.streamIndex === activeSubtitleTrackIndex ? 'showing' : 'disabled';
          }
        }
      }
    }

    function handleNativeVideoEndFullscreen(): void {
      setIsFullscreen(false);
      // Restore hidden track mode so our custom elevated inline overlay renders without duplicates
      const currentVideo = videoRef.current;
      if (currentVideo && activeSubtitleTrackIndex !== null) {
        for (let i = 0; i < currentVideo.textTracks.length; i++) {
          const track = currentVideo.textTracks[i];
          const meta = item.subtitles[i];
          if (track && meta) {
            track.mode = meta.streamIndex === activeSubtitleTrackIndex ? 'hidden' : 'disabled';
          }
        }
      }
    }

    document.addEventListener('fullscreenchange', syncFullscreenState);
    document.addEventListener('webkitfullscreenchange', syncFullscreenState);
    video?.addEventListener('webkitbeginfullscreen', handleNativeVideoBeginFullscreen);
    video?.addEventListener('webkitendfullscreen', handleNativeVideoEndFullscreen);

    return () => {
      document.removeEventListener('fullscreenchange', syncFullscreenState);
      document.removeEventListener('webkitfullscreenchange', syncFullscreenState);
      video?.removeEventListener('webkitbeginfullscreen', handleNativeVideoBeginFullscreen);
      video?.removeEventListener('webkitendfullscreen', handleNativeVideoEndFullscreen);
    };
  }, [activeSubtitleTrackIndex, item.subtitles]);

  const handleToggleFullscreen = useCallback((): void => {
    const container = containerRef.current;
    const video = videoRef.current;
    if (!container && !video) {
      return;
    }

    if (isPlayerFullscreen(video)) {
      void exitPlayerFullscreen(video).then((exited) => {
        if (exited) {
          setIsFullscreen(false);
        }
      });
    } else {
      void enterPlayerFullscreen(container, video).then((entered) => {
        if (entered) {
          setIsFullscreen(true);
        }
      });
    }
  }, []);

  // Cinema keyboard shortcuts
  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent): void {
      if (event.target instanceof HTMLInputElement || event.target instanceof HTMLTextAreaElement) {
        return;
      }
      switch (event.key) {
        case ' ':
        case 'k':
        case 'K':
          event.preventDefault();
          togglePlayPause();
          break;
        case 'j':
        case 'J':
        case 'ArrowLeft':
          event.preventDefault();
          seekBy(-SEEK_STEP_SECONDS);
          break;
        case 'l':
        case 'L':
        case 'ArrowRight':
          event.preventDefault();
          seekBy(SEEK_STEP_SECONDS);
          break;
        case 'm':
        case 'M':
          event.preventDefault();
          toggleMute();
          if (videoRef.current) {
            videoRef.current.muted = !usePlayerStore.getState().isMuted;
          }
          break;
        case 'f':
        case 'F':
          event.preventDefault();
          handleToggleFullscreen();
          break;
        case 'Escape':
          event.preventDefault();
          handleClose();
          break;
        default:
          break;
      }
    }

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [handleClose, handleToggleFullscreen, seekBy, toggleMute, togglePlayPause]);

  const clearHideControlsTimer = useCallback((): void => {
    if (hideControlsTimerRef.current !== null) {
      clearTimeout(hideControlsTimerRef.current);
      hideControlsTimerRef.current = null;
    }
  }, []);

  const scheduleControlsHide = useCallback((): void => {
    clearHideControlsTimer();
    if (qualityMenuOpen || subtitleMenuOpen) {
      return;
    }
    hideControlsTimerRef.current = setTimeout(() => {
      setControlsVisible(false);
    }, CONTROLS_HIDE_DELAY_MS);
  }, [clearHideControlsTimer, qualityMenuOpen, subtitleMenuOpen]);

  const handlePlayerActivity = useCallback((): void => {
    setControlsVisible(true);
    scheduleControlsHide();
  }, [scheduleControlsHide]);

  // Auto-hide controls & time bar after 5 seconds of mouse inactivity (kept visible while menus are open)
  useEffect(() => {
    if (qualityMenuOpen || subtitleMenuOpen) {
      clearHideControlsTimer();
      setControlsVisible(true);
      return;
    }
    scheduleControlsHide();
    return () => {
      clearHideControlsTimer();
    };
  }, [clearHideControlsTimer, qualityMenuOpen, scheduleControlsHide, subtitleMenuOpen]);

  // 60fps smooth timeline updates while playing (HTML5 timeupdate only fires ~4x/sec)
  useEffect(() => {
    if (!isPlaying || typeof window.requestAnimationFrame !== 'function') {
      return;
    }

    let rafId = 0;
    const tick = (): void => {
      const video = videoRef.current;
      if (video && video.readyState >= 1) {
        const nextTime = video.currentTime;
        const nextDuration =
          Number.isFinite(video.duration) && video.duration > 0
            ? video.duration
            : item.durationSeconds;
        lastKnownPositionRef.current = nextTime;
        setProgress(nextTime, nextDuration);
      }
      rafId = window.requestAnimationFrame(tick);
    };

    rafId = window.requestAnimationFrame(tick);
    return () => {
      window.cancelAnimationFrame(rafId);
    };
  }, [isPlaying, item.durationSeconds, setProgress]);

  // Sync volume/mute to DOM <video>
  useEffect(() => {
    const video = videoRef.current;
    if (!video) {
      return;
    }
    video.muted = isMuted;
    video.volume = volume;
  }, [isMuted, volume]);

  const syncActiveSubtitleCues = useCallback((): void => {
    const video = videoRef.current;
    if (!video || !video.textTracks || activeSubtitleTrackIndex === null) {
      setActiveSubtitleLines((prev) => (prev.length === 0 ? prev : []));
      return;
    }

    let selectedTrack: TextTrack | null = null;
    for (let i = 0; i < video.textTracks.length; i++) {
      const domTrack = video.textTracks[i];
      const dtoTrack = item.subtitles[i];
      if (!domTrack || !dtoTrack) {
        continue;
      }
      if (dtoTrack.streamIndex === activeSubtitleTrackIndex) {
        selectedTrack = domTrack;
        break;
      }
    }

    if (!selectedTrack || !selectedTrack.activeCues || selectedTrack.activeCues.length === 0) {
      setActiveSubtitleLines((prev) => (prev.length === 0 ? prev : []));
      return;
    }

    const lines: string[] = [];
    for (let i = 0; i < selectedTrack.activeCues.length; i++) {
      const cue = selectedTrack.activeCues[i];
      if (cue && 'text' in cue && typeof (cue as VTTCue).text === 'string') {
        const text = stripWebVttTags((cue as VTTCue).text).trim();
        if (text.length > 0) {
          lines.push(text);
        }
      }
    }

    setActiveSubtitleLines((prev) => {
      if (prev.length === lines.length && prev.every((line, idx) => line === lines[idx])) {
        return prev;
      }
      return lines;
    });
  }, [activeSubtitleTrackIndex, item.subtitles]);

  // Sync active subtitle track on DOM <video>.textTracks (hidden mode -> custom overlay above time bar)
  useEffect(() => {
    const video = videoRef.current;
    if (!video || !video.textTracks) {
      setActiveSubtitleLines([]);
      return;
    }

    let selectedTrack: TextTrack | null = null;
    for (let i = 0; i < video.textTracks.length; i++) {
      const domTrack = video.textTracks[i];
      const dtoTrack = item.subtitles[i];
      if (!domTrack || !dtoTrack) {
        continue;
      }
      const isSelected =
        activeSubtitleTrackIndex !== null && dtoTrack.streamIndex === activeSubtitleTrackIndex;
      domTrack.mode = isSelected ? 'hidden' : 'disabled';
      if (isSelected) {
        selectedTrack = domTrack;
      }
    }

    if (!selectedTrack) {
      setActiveSubtitleLines([]);
      return;
    }

    syncActiveSubtitleCues();
    selectedTrack.addEventListener('cuechange', syncActiveSubtitleCues);
    return () => {
      selectedTrack?.removeEventListener('cuechange', syncActiveSubtitleCues);
    };
  }, [activeSubtitleTrackIndex, item.subtitles, streamToken, syncActiveSubtitleCues]);

  const qualityOptions: readonly QualityMenuItem[] = useMemo(() => {
    const list: QualityMenuItem[] = [];
    if (item.streamingMode === 'DIRECT_PLAY') {
      list.push({ id: 'original', label: 'Original (Direct Play)' });
    }
    list.push(
      { id: 'auto', label: 'Auto (HLS)' },
      { id: '1080p', label: '1080p' },
      { id: '720p', label: '720p' },
      { id: '480p', label: '480p' },
    );
    return list;
  }, [item.streamingMode]);

  return (
    <div
      ref={containerRef}
      role="dialog"
      aria-modal="true"
      aria-label={`Playing ${item.title}`}
      onMouseMove={handlePlayerActivity}
      onTouchStart={handlePlayerActivity}
      className={cn(
        'fixed inset-0 z-50 flex flex-col bg-black',
        !controlsVisible && 'cursor-none',
      )}
    >
      {/* Top Bar */}
      <div
        data-testid="player-top-bar"
        data-visible={controlsVisible ? 'true' : 'false'}
        className={cn(
          'absolute inset-x-0 top-0 z-20 flex items-center justify-between bg-gradient-to-b from-black/90 via-black/50 to-transparent px-6 py-4 transition-opacity duration-300',
          controlsVisible ? 'pointer-events-auto opacity-100' : 'pointer-events-none opacity-0',
        )}
      >
        <div className="flex items-center gap-3">
          <h2 className="text-base font-bold text-white sm:text-lg">{item.title}</h2>
          {effectiveMode && (
            <span
              data-testid="player-engine-badge"
              className="rounded-full bg-white/10 px-2.5 py-0.5 text-xs font-semibold text-slate-200"
            >
              {formatStreamingModeBadge(effectiveMode)}
            </span>
          )}
        </div>

        <button
          type="button"
          onClick={handleClose}
          aria-label="Close player"
          className="inline-flex h-9 w-9 items-center justify-center rounded-full bg-white/10 text-white transition hover:bg-red-600"
        >
          <X className="h-5 w-5" aria-hidden="true" />
        </button>
      </div>

      {/* Video Surface */}
      <div className="relative flex flex-1 items-center justify-center bg-black">
        {streamSessionQuery.isLoading && (
          <div className="flex items-center gap-2 text-sm text-slate-300">
            <Loader2 className="h-5 w-5 animate-spin text-red-500" aria-hidden="true" />
            <span>Authorizing stream session…</span>
          </div>
        )}

        {errorMessage && (
          <div
            role="alert"
            className="z-30 rounded-xl border border-red-500/40 bg-red-950/80 px-5 py-3 text-sm text-red-200"
          >
            {errorMessage}
          </div>
        )}

        <video
          ref={videoRef}
          data-testid="locaflix-video-element"
          autoPlay={preferredAutoPlay}
          playsInline
          crossOrigin="anonymous"
          onClick={togglePlayPause}
          onLoadedMetadata={(e) => {
            const video = e.currentTarget;
            const pendingSeek = Math.max(targetResumeSeconds, lastKnownPositionRef.current);
            if (!initialSeekDoneRef.current && pendingSeek > 0) {
              initialSeekDoneRef.current = true;
              const clamped = Math.min(video.duration || pendingSeek, pendingSeek);
              lastKnownPositionRef.current = clamped;
              video.currentTime = clamped;
            }
            setProgress(lastKnownPositionRef.current, video.duration || item.durationSeconds);
            if (preferredAutoPlay && video.paused) {
              attemptAutoplay(video);
            }
          }}
          onPlay={() => setPlaying(true)}
          onPause={() => {
            setPlaying(false);
            void flushHeartbeat();
          }}
          onSeeked={() => {
            void flushHeartbeat();
          }}
          onTimeUpdate={(e) => {
            const video = e.currentTarget;
            if (video.readyState >= 1) {
              lastKnownPositionRef.current = video.currentTime;
            }
            setProgress(lastKnownPositionRef.current, video.duration || item.durationSeconds);
            syncActiveSubtitleCues();
          }}
          className="h-full max-h-screen w-full object-contain"
        >
          {streamToken &&
            item.subtitles.map((track) => (
              <track
                key={`${track.id}-${track.streamIndex}`}
                kind="subtitles"
                srcLang={track.languageCode}
                label={track.label}
                src={apiClient.buildSubtitleUrl(item.id, track.streamIndex, streamToken)}
                onLoad={syncActiveSubtitleCues}
              />
            ))}
        </video>

        {/* Custom Subtitle Overlay — anchored above the media player time bar so the last line never overlaps */}
        {activeSubtitleLines.length > 0 && (
          <div
            data-testid="subtitle-overlay"
            aria-live="polite"
            className="pointer-events-none absolute inset-x-6 bottom-32 z-20 flex flex-col items-center justify-end gap-1 text-center"
          >
            {activeSubtitleLines.map((line, index) => (
              <p
                key={`${index}-${line}`}
                className="max-w-4xl whitespace-pre-line rounded-lg bg-black/80 px-4 py-1.5 text-lg font-semibold leading-snug text-white shadow-2xl backdrop-blur-sm sm:text-xl md:text-2xl"
              >
                {line}
              </p>
            ))}
          </div>
        )}
      </div>

      {/* Bottom Controls */}
      <div
        data-testid="player-bottom-controls"
        data-visible={controlsVisible ? 'true' : 'false'}
        className={cn(
          'absolute inset-x-0 bottom-0 z-20 space-y-3 bg-gradient-to-t from-black/95 via-black/75 to-transparent px-6 pb-5 pt-10 transition-opacity duration-300',
          controlsVisible ? 'pointer-events-auto opacity-100' : 'pointer-events-none opacity-0',
        )}
      >
        {/* Storyboard Scrub Bar */}
        <StoryboardScrubber
          mediaId={item.id}
          apiClient={apiClient}
          streamToken={streamToken}
          currentTime={currentTime}
          duration={duration}
          onSeek={seekTo}
        />

        {/* Control Buttons */}
        <div className="flex items-center justify-between gap-4">
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={togglePlayPause}
              aria-label={isPlaying ? 'Pause' : 'Play'}
              className="inline-flex h-10 w-10 items-center justify-center rounded-full bg-white text-black transition hover:bg-red-500 hover:text-white"
            >
              {isPlaying ? (
                <Pause className="h-5 w-5 fill-current" aria-hidden="true" />
              ) : (
                <Play className="ml-0.5 h-5 w-5 fill-current" aria-hidden="true" />
              )}
            </button>

            <button
              type="button"
              onClick={() => seekBy(-SEEK_STEP_SECONDS)}
              aria-label="Rewind 10 seconds"
              className="inline-flex h-9 w-9 items-center justify-center rounded-full text-slate-200 transition hover:bg-white/10"
            >
              <RotateCcw className="h-4 w-4" aria-hidden="true" />
            </button>

            <button
              type="button"
              onClick={() => seekBy(SEEK_STEP_SECONDS)}
              aria-label="Forward 10 seconds"
              className="inline-flex h-9 w-9 items-center justify-center rounded-full text-slate-200 transition hover:bg-white/10"
            >
              <RotateCw className="h-4 w-4" aria-hidden="true" />
            </button>

            <button
              type="button"
              onClick={restartFromBeginning}
              aria-label="Start from beginning"
              title="Start from beginning"
              className="inline-flex h-9 w-9 items-center justify-center rounded-full text-slate-200 transition hover:bg-white/10"
            >
              <SkipBack className="h-4 w-4 fill-current" aria-hidden="true" />
            </button>

            <button
              type="button"
              onClick={toggleMute}
              aria-label={isMuted ? 'Unmute' : 'Mute'}
              className="inline-flex h-9 w-9 items-center justify-center rounded-full text-slate-200 transition hover:bg-white/10"
            >
              {isMuted ? (
                <VolumeX className="h-4 w-4 text-red-400" aria-hidden="true" />
              ) : (
                <Volume2 className="h-4 w-4" aria-hidden="true" />
              )}
            </button>

            <input
              type="range"
              aria-label="Volume"
              min={0}
              max={1}
              step={0.05}
              value={isMuted ? 0 : volume}
              onChange={(e) => setVolume(Number(e.target.value))}
              className="hidden w-20 cursor-pointer accent-red-600 sm:block"
            />
          </div>

          <div className="relative flex items-center gap-2">
            {/* Dynamic WebVTT Subtitle Switcher */}
            <div className="relative">
              <button
                type="button"
                onClick={() => {
                  setSubtitleMenuOpen((prev) => !prev);
                  setQualityMenuOpen(false);
                }}
                aria-label="Subtitles"
                aria-expanded={subtitleMenuOpen}
                className={cn(
                  'inline-flex items-center gap-1.5 rounded-lg border px-3 py-1.5 text-xs font-semibold transition',
                  activeSubtitleTrackIndex !== null
                    ? 'border-red-500/60 bg-red-600/25 text-red-200'
                    : 'border-white/15 bg-white/10 text-white hover:bg-white/20',
                )}
              >
                <Subtitles className="h-3.5 w-3.5" aria-hidden="true" />
                <span>CC</span>
              </button>

              {subtitleMenuOpen && (
                <div
                  role="menu"
                  aria-label="Select subtitle track"
                  className="absolute bottom-11 right-0 z-30 w-52 rounded-xl border border-white/15 bg-[#12121d]/95 p-1.5 shadow-2xl backdrop-blur-xl"
                >
                  <button
                    type="button"
                    role="menuitemradio"
                    aria-checked={activeSubtitleTrackIndex === null}
                    onClick={() => {
                      setActiveSubtitleTrack(null);
                      setSubtitleMenuOpen(false);
                    }}
                    className={cn(
                      'flex w-full items-center justify-between rounded-lg px-3 py-2 text-left text-xs font-medium transition',
                      activeSubtitleTrackIndex === null
                        ? 'bg-red-600 text-white'
                        : 'text-slate-200 hover:bg-white/10',
                    )}
                  >
                    <span>Off</span>
                  </button>
                  {item.subtitles.map((track) => (
                    <button
                      key={`${track.id}-${track.streamIndex}`}
                      type="button"
                      role="menuitemradio"
                      aria-checked={activeSubtitleTrackIndex === track.streamIndex}
                      onClick={() => {
                        setActiveSubtitleTrack(track.streamIndex);
                        setSubtitleMenuOpen(false);
                      }}
                      className={cn(
                        'flex w-full items-center justify-between rounded-lg px-3 py-2 text-left text-xs font-medium transition',
                        activeSubtitleTrackIndex === track.streamIndex
                          ? 'bg-red-600 text-white'
                          : 'text-slate-200 hover:bg-white/10',
                      )}
                    >
                      <span>{track.label}</span>
                      <span className="font-mono text-[10px] uppercase opacity-75">
                        {track.languageCode}
                      </span>
                    </button>
                  ))}
                </div>
              )}
            </div>

            <div className="relative">
              <button
                type="button"
                onClick={() => {
                  setQualityMenuOpen((prev) => !prev);
                  setSubtitleMenuOpen(false);
                }}
                aria-label="Quality settings"
                aria-expanded={qualityMenuOpen}
                className="inline-flex items-center gap-1.5 rounded-lg border border-white/15 bg-white/10 px-3 py-1.5 text-xs font-semibold text-white transition hover:bg-white/20"
              >
                <Settings className="h-3.5 w-3.5" aria-hidden="true" />
                <span className="uppercase">{selectedQuality}</span>
              </button>

              {qualityMenuOpen && (
                <div
                  role="menu"
                  aria-label="Select video quality"
                  className="absolute bottom-11 right-0 z-30 w-48 rounded-xl border border-white/15 bg-[#12121d]/95 p-1.5 shadow-2xl backdrop-blur-xl"
                >
                  {qualityOptions.map((option) => (
                    <button
                      key={option.id}
                      type="button"
                      role="menuitemradio"
                      aria-checked={selectedQuality === option.id}
                      onClick={() => {
                        setQuality(option.id);
                        setQualityMenuOpen(false);
                      }}
                      className={cn(
                        'flex w-full items-center justify-between rounded-lg px-3 py-2 text-left text-xs font-medium transition',
                        selectedQuality === option.id
                          ? 'bg-red-600 text-white'
                          : 'text-slate-200 hover:bg-white/10',
                      )}
                    >
                      <span>{option.label}</span>
                    </button>
                  ))}
                </div>
              )}
            </div>

            <button
              type="button"
              onClick={handleToggleFullscreen}
              aria-label={isFullscreen ? 'Exit fullscreen' : 'Enter fullscreen'}
              className="inline-flex h-9 w-9 items-center justify-center rounded-full text-slate-200 transition hover:bg-white/10"
            >
              {isFullscreen ? (
                <Minimize className="h-4 w-4" aria-hidden="true" />
              ) : (
                <Maximize className="h-4 w-4" aria-hidden="true" />
              )}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
