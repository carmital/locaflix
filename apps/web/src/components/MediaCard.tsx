import { useCallback, useEffect, useRef, useState, type ReactElement } from 'react';
import Hls from 'hls.js';
import {
  calculateProgressPercent,
  formatRuntime,
  formatStreamingModeBadge,
  formatTimecode,
  type LocaflixApiClient,
  type MediaItem,
} from '@locaflix/core-sdk';
import { Play, Volume2, VolumeX } from 'lucide-react';
import { cn } from '../lib/cn.js';
import {
  HOVER_PREVIEW_DELAY_MS,
  calculatePreviewDurationSeconds,
} from '../lib/previewUtils.js';
import { AuthenticatedImage } from './AuthenticatedImage.js';
import { resolvePlaybackUrl } from './VideoPlayerModal.js';

export interface MediaCardProps {
  item: MediaItem;
  apiClient?: LocaflixApiClient;
  showProgress?: boolean;
  onSelect: (item: MediaItem) => void;
  onPlay: (item: MediaItem) => void;
}

type PreviewPhase = 'idle' | 'loading' | 'playing' | 'ended';

export function MediaCard({
  item,
  apiClient,
  showProgress = false,
  onSelect,
  onPlay,
}: MediaCardProps): ReactElement {
  const hoverTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const previewVideoRef = useRef<HTMLVideoElement | null>(null);
  const previewHlsRef = useRef<Hls | null>(null);
  const isHoveredRef = useRef(false);
  const cachedTokenRef = useRef<string | null>(null);

  const [previewPhase, setPreviewPhase] = useState<PreviewPhase>('idle');
  const [previewToken, setPreviewToken] = useState<string | null>(null);
  const [previewMuted, setPreviewMuted] = useState(true);

  const previewLimitSeconds = calculatePreviewDurationSeconds(item.durationSeconds);

  const clearHoverTimer = useCallback((): void => {
    if (hoverTimerRef.current !== null) {
      clearTimeout(hoverTimerRef.current);
      hoverTimerRef.current = null;
    }
  }, []);

  const stopPreview = useCallback(
    (nextPhase: 'idle' | 'ended'): void => {
      clearHoverTimer();
      if (previewHlsRef.current) {
        previewHlsRef.current.destroy();
        previewHlsRef.current = null;
      }
      const video = previewVideoRef.current;
      if (video) {
        video.pause();
        video.removeAttribute('src');
        video.load();
      }
      setPreviewMuted(true);
      setPreviewPhase(nextPhase);
    },
    [clearHoverTimer],
  );

  // Clean up timers and streams on unmount or item change
  useEffect(() => {
    cachedTokenRef.current = null;
    setPreviewToken(null);
    setPreviewPhase('idle');
    setPreviewMuted(true);
    return () => {
      isHoveredRef.current = false;
      clearHoverTimer();
      if (previewHlsRef.current) {
        previewHlsRef.current.destroy();
        previewHlsRef.current = null;
      }
    };
  }, [clearHoverTimer, item.id]);

  // Attach Direct Play or HLS preview stream whenever preview enters 'playing'
  useEffect(() => {
    if (previewPhase !== 'playing' || !apiClient || !previewToken) {
      return;
    }
    const video = previewVideoRef.current;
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
      previewHlsRef.current = hls;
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
      if (previewHlsRef.current) {
        previewHlsRef.current.destroy();
        previewHlsRef.current = null;
      }
      video.pause();
      video.removeAttribute('src');
      video.load();
    };
  }, [apiClient, item, previewPhase, previewToken, stopPreview]);

  // Sync mute state to inline preview <video>
  useEffect(() => {
    if (previewVideoRef.current) {
      previewVideoRef.current.muted = previewMuted;
    }
  }, [previewMuted]);

  function handleMouseEnter(): void {
    if (!apiClient) {
      return;
    }
    isHoveredRef.current = true;
    clearHoverTimer();
    setPreviewMuted(true);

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
  }

  function handleMouseLeave(): void {
    isHoveredRef.current = false;
    stopPreview('idle');
  }

  const progressPercent =
    item.resumePositionSeconds !== null
      ? calculateProgressPercent(item.resumePositionSeconds, item.durationSeconds)
      : 0;
  const shouldRenderProgress = showProgress && progressPercent > 0;
  const isPreviewPlaying = previewPhase === 'playing';

  return (
    <article
      data-testid={`media-card-${item.id}`}
      onMouseEnter={handleMouseEnter}
      onMouseLeave={handleMouseLeave}
      className="group relative flex w-44 shrink-0 flex-col overflow-hidden rounded-xl border border-white/10 bg-[#141420] shadow-lg transition duration-200 hover:-translate-y-1 hover:scale-[1.03] hover:border-red-500/40 hover:shadow-red-950/40 sm:w-52"
    >
      <div className="relative aspect-[2/3] w-full overflow-hidden bg-gradient-to-br from-[#1b1b2d] via-[#12121d] to-[#260e18]">
        <AuthenticatedImage
          src={item.posterUrl}
          alt={item.title}
          className="h-full w-full object-cover transition duration-300 group-hover:scale-105"
        />

        {isPreviewPlaying && (
          <video
            ref={previewVideoRef}
            data-testid={`media-preview-video-${item.id}`}
            autoPlay
            muted={previewMuted}
            playsInline
            crossOrigin="anonymous"
            onTimeUpdate={(e) => {
              if (e.currentTarget.currentTime >= previewLimitSeconds) {
                stopPreview('ended');
              }
            }}
            onEnded={() => stopPreview('ended')}
            className="absolute inset-0 z-10 h-full w-full object-cover"
          />
        )}

        <div className="pointer-events-none absolute left-2 top-2 z-20 flex flex-wrap gap-1">
          <span className="rounded bg-black/75 px-1.5 py-0.5 text-[10px] font-bold text-white backdrop-blur-sm">
            {item.resolutionBadge}
          </span>
          <span
            className={cn(
              'rounded px-1.5 py-0.5 text-[10px] font-semibold backdrop-blur-sm',
              item.streamingMode === 'DIRECT_PLAY' && 'bg-emerald-500/80 text-black',
              item.streamingMode === 'DIRECT_STREAM_REMUX' && 'bg-sky-500/80 text-black',
              item.streamingMode === 'HLS_TRANSCODE' && 'bg-amber-500/80 text-black',
            )}
          >
            {formatStreamingModeBadge(item.streamingMode)}
          </span>
        </div>

        <button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            isHoveredRef.current = false;
            stopPreview('idle');
            onPlay(item);
          }}
          aria-label={`Play ${item.title}`}
          className={cn(
            'absolute inset-0 z-10 flex items-center justify-center opacity-0 transition group-hover:opacity-100 focus:opacity-100',
            isPreviewPlaying ? 'bg-black/15' : 'bg-black/50',
          )}
        >
          <span className="flex h-12 w-12 items-center justify-center rounded-full bg-red-600/90 text-white shadow-lg shadow-red-900/50 transition hover:scale-110 hover:bg-red-600">
            <Play className="ml-0.5 h-5 w-5 fill-current" aria-hidden="true" />
          </span>
        </button>

        {isPreviewPlaying && (
          <button
            type="button"
            data-testid={`media-preview-mute-${item.id}`}
            onClick={(e) => {
              e.stopPropagation();
              setPreviewMuted((prev) => !prev);
            }}
            aria-label={previewMuted ? `Unmute ${item.title} preview` : `Mute ${item.title} preview`}
            title={previewMuted ? 'Enable preview sound' : 'Mute preview sound'}
            className={cn(
              'absolute right-2 z-20 inline-flex h-8 w-8 items-center justify-center rounded-full border border-white/25 bg-black/75 text-white shadow-lg backdrop-blur-md transition hover:scale-105 hover:bg-black/90',
              shouldRenderProgress ? 'bottom-3' : 'bottom-2',
            )}
          >
            {previewMuted ? (
              <VolumeX className="h-4 w-4 text-slate-200" aria-hidden="true" />
            ) : (
              <Volume2 className="h-4 w-4 text-red-400" aria-hidden="true" />
            )}
          </button>
        )}

        {shouldRenderProgress && (
          <div
            aria-label={`${Math.round(progressPercent)}% watched`}
            className="absolute bottom-0 left-0 right-0 z-20 h-1.5 bg-black/70"
          >
            <div
              data-testid={`media-progress-${item.id}`}
              className="h-full bg-red-600"
              style={{ width: `${progressPercent}%` }}
            />
          </div>
        )}
      </div>

      <button
        type="button"
        onClick={() => {
          isHoveredRef.current = false;
          stopPreview('idle');
          onSelect(item);
        }}
        className="flex flex-1 flex-col justify-between p-3 text-left focus:outline-none"
      >
        <div>
          <h3 className="line-clamp-1 text-sm font-semibold text-white group-hover:text-red-400">
            {item.title}
          </h3>
          <p className="mt-0.5 text-xs text-slate-400">
            {item.mediaType === 'EPISODE' &&
            item.seasonNumber !== null &&
            item.episodeNumber !== null
              ? `S${String(item.seasonNumber).padStart(2, '0')}E${String(item.episodeNumber).padStart(2, '0')} • `
              : ''}
            {item.releaseYear !== null ? `${item.releaseYear} • ` : ''}
            {formatRuntime(item.durationSeconds)}
          </p>
        </div>

        {shouldRenderProgress && item.resumePositionSeconds !== null && (
          <p className="mt-1.5 text-[11px] font-medium text-amber-400">
            Resume {formatTimecode(item.resumePositionSeconds)}
          </p>
        )}
      </button>
    </article>
  );
}
