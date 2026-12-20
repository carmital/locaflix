import { useCallback, useEffect, useRef, useState, type RefObject, type SyntheticEvent } from 'react';
import Hls from 'hls.js';
import type { LocaflixApiClient, MediaItem } from '@locaflix/core-sdk';
import {
  HOVER_PREVIEW_DELAY_MS,
  calculatePreviewDurationSeconds,
} from '../lib/previewUtils.js';
import { resolvePlaybackUrl } from '../components/VideoPlayerModal.js';

type PreviewPhase = 'idle' | 'loading' | 'playing' | 'ended';

export interface UseHoverVideoPreviewResult {
  videoRef: RefObject<HTMLVideoElement | null>;
  isPreviewPlaying: boolean;
  isMuted: boolean;
  previewLimitSeconds: number;
  handleMouseEnter: () => void;
  handleMouseLeave: () => void;
  toggleMute: () => void;
  stopPreview: (nextPhase?: 'idle' | 'ended') => void;
  handleTimeUpdate: (event: SyntheticEvent<HTMLVideoElement>) => void;
  handleEnded: () => void;
}

export function useHoverVideoPreview(
  item: MediaItem,
  apiClient?: LocaflixApiClient,
): UseHoverVideoPreviewResult {
  const hoverTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const hlsRef = useRef<Hls | null>(null);
  const isHoveredRef = useRef(false);
  const cachedTokenRef = useRef<string | null>(null);

  const [previewPhase, setPreviewPhase] = useState<PreviewPhase>('idle');
  const [previewToken, setPreviewToken] = useState<string | null>(null);
  const [isMuted, setIsMuted] = useState(true);

  const previewLimitSeconds = calculatePreviewDurationSeconds(item.durationSeconds);

  const clearHoverTimer = useCallback((): void => {
    if (hoverTimerRef.current !== null) {
      clearTimeout(hoverTimerRef.current);
      hoverTimerRef.current = null;
    }
  }, []);

  const stopPreview = useCallback(
    (nextPhase: 'idle' | 'ended' = 'idle'): void => {
      clearHoverTimer();
      if (hlsRef.current) {
        hlsRef.current.destroy();
        hlsRef.current = null;
      }
      const video = videoRef.current;
      if (video) {
        video.pause();
        video.removeAttribute('src');
        video.load();
      }
      setIsMuted(true);
      setPreviewPhase(nextPhase);
    },
    [clearHoverTimer],
  );

  // Reset and clean up on item change or unmount
  useEffect(() => {
    cachedTokenRef.current = null;
    setPreviewToken(null);
    setPreviewPhase('idle');
    setIsMuted(true);
    return () => {
      isHoveredRef.current = false;
      clearHoverTimer();
      if (hlsRef.current) {
        hlsRef.current.destroy();
        hlsRef.current = null;
      }
    };
  }, [clearHoverTimer, item.id]);

  // Attach Direct Play or HLS preview stream when active
  useEffect(() => {
    if (previewPhase !== 'playing' || !apiClient || !previewToken) {
      return;
    }
    const video = videoRef.current;
    if (!video) {
      return;
    }

    const resolved = resolvePlaybackUrl(apiClient, item, 'original', previewToken);
    video.muted = true;
    video.currentTime = 0;

    if (resolved.engine === 'direct') {
      video.src = resolved.url;
      video.load();
      void video.play().catch(() => {
        // Ignore headless/jsdom play rejection
      });
    } else if (Hls.isSupported()) {
      const hls = new Hls({
        enableWorker: true,
        lowLatencyMode: false,
        maxBufferLength: 10,
      });
      hlsRef.current = hls;
      hls.loadSource(resolved.url);
      hls.attachMedia(video);
      hls.on(Hls.Events.MANIFEST_PARSED, () => {
        void video.play().catch(() => {
          // Ignore headless/jsdom play rejection
        });
      });
      hls.on(Hls.Events.ERROR, (_event, data) => {
        if (data.fatal) {
          stopPreview('ended');
        }
      });
    } else if (video.canPlayType('application/vnd.apple.mpegurl')) {
      video.src = resolved.url;
      video.load();
      void video.play().catch(() => {
        // Ignore playback block
      });
    }

    return () => {
      if (hlsRef.current) {
        hlsRef.current.destroy();
        hlsRef.current = null;
      }
      video.pause();
      video.removeAttribute('src');
      video.load();
    };
  }, [apiClient, item, previewPhase, previewToken, stopPreview]);

  // Sync mute toggle to inline preview <video>
  useEffect(() => {
    if (videoRef.current) {
      videoRef.current.muted = isMuted;
    }
  }, [isMuted]);

  const handleMouseEnter = useCallback((): void => {
    if (!apiClient) {
      return;
    }
    isHoveredRef.current = true;
    clearHoverTimer();
    setIsMuted(true);

    hoverTimerRef.current = setTimeout(() => {
      if (!isHoveredRef.current) {
        return;
      }
      if (cachedTokenRef.current) {
        setPreviewToken(cachedTokenRef.current);
        setPreviewPhase('playing');
        return;
      }
      setPreviewPhase('loading');
      void apiClient
        .issueStreamToken(item.id)
        .then((session) => {
          cachedTokenRef.current = session.streamToken;
          if (!isHoveredRef.current) {
            return;
          }
          setPreviewToken(session.streamToken);
          setPreviewPhase('playing');
        })
        .catch(() => {
          if (isHoveredRef.current) {
            setPreviewPhase('idle');
          }
        });
    }, HOVER_PREVIEW_DELAY_MS);
  }, [apiClient, clearHoverTimer, item.id]);

  const handleMouseLeave = useCallback((): void => {
    isHoveredRef.current = false;
    stopPreview('idle');
  }, [stopPreview]);

  const toggleMute = useCallback((): void => {
    setIsMuted((prev) => !prev);
  }, []);

  const handleTimeUpdate = useCallback(
    (event: SyntheticEvent<HTMLVideoElement>): void => {
      if (event.currentTarget.currentTime >= previewLimitSeconds) {
        stopPreview('ended');
      }
    },
    [previewLimitSeconds, stopPreview],
  );

  const handleEnded = useCallback((): void => {
    stopPreview('ended');
  }, [stopPreview]);

  return {
    videoRef,
    isPreviewPlaying: previewPhase === 'playing',
    isMuted,
    previewLimitSeconds,
    handleMouseEnter,
    handleMouseLeave,
    toggleMute,
    stopPreview,
    handleTimeUpdate,
    handleEnded,
  };
}
