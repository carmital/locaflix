import type { ReactElement } from 'react';
import {
  calculateProgressPercent,
  formatRuntime,
  formatStreamingModeBadge,
  formatTimecode,
  type LocaflixApiClient,
  type MediaItem,
} from '@locaflix/core-sdk';
import { Play, Volume2, VolumeX } from 'lucide-react';
import { useHoverVideoPreview } from '../hooks/useHoverVideoPreview.js';
import { cn } from '../lib/cn.js';
import { AuthenticatedImage } from './AuthenticatedImage.js';

export interface MediaCardProps {
  item: MediaItem;
  apiClient?: LocaflixApiClient;
  showProgress?: boolean;
  onSelect: (item: MediaItem) => void;
  onPlay: (item: MediaItem) => void;
}

export function MediaCard({
  item,
  apiClient,
  showProgress = false,
  onSelect,
  onPlay,
}: MediaCardProps): ReactElement {
  const {
    videoRef,
    isPreviewPlaying,
    isMuted,
    handleMouseEnter,
    handleMouseLeave,
    toggleMute,
    stopPreview,
    handleTimeUpdate,
    handleEnded,
  } = useHoverVideoPreview(item, apiClient);

  const progressPercent =
    item.resumePositionSeconds !== null
      ? calculateProgressPercent(item.resumePositionSeconds, item.durationSeconds)
      : 0;
  const shouldRenderProgress = showProgress && progressPercent > 0;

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
            ref={videoRef}
            data-testid={`media-preview-video-${item.id}`}
            autoPlay
            muted={isMuted}
            playsInline
            crossOrigin="anonymous"
            onTimeUpdate={handleTimeUpdate}
            onEnded={handleEnded}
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
              toggleMute();
            }}
            aria-label={isMuted ? `Unmute ${item.title} preview` : `Mute ${item.title} preview`}
            title={isMuted ? 'Enable preview sound' : 'Mute preview sound'}
            className={cn(
              'absolute right-2 z-20 inline-flex h-8 w-8 items-center justify-center rounded-full border border-white/25 bg-black/75 text-white shadow-lg backdrop-blur-md transition hover:scale-105 hover:bg-black/90',
              shouldRenderProgress ? 'bottom-3' : 'bottom-2',
            )}
          >
            {isMuted ? (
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
