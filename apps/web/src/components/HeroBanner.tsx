import type { ReactElement } from 'react';
import {
  formatAudioChannels,
  formatRuntime,
  formatStreamingModeBadge,
  formatTimecode,
  type LocaflixApiClient,
  type MediaItem,
} from '@locaflix/core-sdk';
import { Info, Play, Sparkles, Volume2, VolumeX } from 'lucide-react';
import { useHoverVideoPreview } from '../hooks/useHoverVideoPreview.js';
import { cn } from '../lib/cn.js';
import { AuthenticatedImage } from './AuthenticatedImage.js';

export interface HeroBannerProps {
  item: MediaItem;
  apiClient?: LocaflixApiClient;
  onPlay: (item: MediaItem) => void;
  onMoreInfo: (item: MediaItem) => void;
}

export function HeroBanner({
  item,
  apiClient,
  onPlay,
  onMoreInfo,
}: HeroBannerProps): ReactElement {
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

  const hasResume = item.resumePositionSeconds !== null && item.resumePositionSeconds > 10;
  const playLabel = hasResume
    ? `Resume from ${formatTimecode(item.resumePositionSeconds ?? 0)}`
    : 'Play';

  return (
    <section
      data-testid="hero-banner"
      aria-label={`Featured: ${item.title}`}
      onMouseEnter={handleMouseEnter}
      onMouseLeave={handleMouseLeave}
      className="relative overflow-hidden rounded-2xl border border-white/10 bg-gradient-to-br from-[#161624] via-[#0e0e18] to-[#1a0b12] shadow-2xl"
    >
      <div className="absolute inset-0">
        <AuthenticatedImage
          src={item.backdropUrl ?? item.posterUrl}
          alt={`${item.title} backdrop`}
          className="h-full w-full object-cover opacity-45"
        />

        {isPreviewPlaying && (
          <video
            ref={videoRef}
            data-testid="hero-preview-video"
            autoPlay
            muted={isMuted}
            playsInline
            crossOrigin="anonymous"
            onTimeUpdate={handleTimeUpdate}
            onEnded={handleEnded}
            className="absolute inset-0 h-full w-full object-cover opacity-80"
          />
        )}

        <div
          aria-hidden="true"
          className="absolute inset-0 bg-gradient-to-r from-[#0a0a0f] via-[#0a0a0f]/75 to-transparent"
        />
        <div
          aria-hidden="true"
          className="absolute inset-0 bg-gradient-to-t from-[#0a0a0f] via-transparent to-black/20"
        />
      </div>

      {isPreviewPlaying && (
        <button
          type="button"
          data-testid="hero-preview-mute"
          onClick={(e) => {
            e.stopPropagation();
            toggleMute();
          }}
          aria-label={isMuted ? `Unmute ${item.title} preview` : `Mute ${item.title} preview`}
          title={isMuted ? 'Enable preview sound' : 'Mute preview sound'}
          className="absolute bottom-5 right-5 z-20 inline-flex h-10 w-10 items-center justify-center rounded-full border border-white/25 bg-black/70 text-white shadow-lg backdrop-blur-md transition hover:scale-105 hover:bg-black/90"
        >
          {isMuted ? (
            <VolumeX className="h-5 w-5 text-slate-200" aria-hidden="true" />
          ) : (
            <Volume2 className="h-5 w-5 text-red-400" aria-hidden="true" />
          )}
        </button>
      )}

      <div className="relative z-10 flex min-h-[340px] max-w-2xl flex-col justify-end p-6 sm:min-h-[420px] sm:p-10">
        <div className="mb-3 flex flex-wrap items-center gap-2 text-xs font-semibold">
          <span className="inline-flex items-center gap-1 rounded-full bg-red-600/25 px-2.5 py-0.5 text-red-300 ring-1 ring-red-500/40">
            <Sparkles className="h-3 w-3" aria-hidden="true" />
            Featured
          </span>
          <span className="rounded bg-white/10 px-2 py-0.5 text-white">
            {item.resolutionBadge}
          </span>
          {item.hdrFormat !== 'SDR' && (
            <span className="rounded bg-amber-500/20 px-2 py-0.5 text-amber-300 ring-1 ring-amber-400/30">
              {item.hdrFormat === 'DOLBY_VISION' ? 'Dolby Vision' : 'HDR10'}
            </span>
          )}
          <span className="rounded bg-white/10 px-2 py-0.5 text-slate-200">
            {formatAudioChannels(item.audioChannels, item.audioCodec)}
          </span>
          <span
            className={cn(
              'rounded px-2 py-0.5 ring-1',
              item.streamingMode === 'DIRECT_PLAY' &&
                'bg-emerald-500/15 text-emerald-300 ring-emerald-500/30',
              item.streamingMode === 'DIRECT_STREAM_REMUX' &&
                'bg-sky-500/15 text-sky-300 ring-sky-500/30',
              item.streamingMode === 'HLS_TRANSCODE' &&
                'bg-amber-500/15 text-amber-300 ring-amber-500/30',
            )}
          >
            {formatStreamingModeBadge(item.streamingMode)}
          </span>
        </div>

        <h1 className="text-3xl font-extrabold tracking-tight text-white sm:text-5xl">
          {item.title}
        </h1>

        <div className="mt-2 flex flex-wrap items-center gap-2.5 text-xs text-slate-300">
          {item.releaseYear !== null && <span>{item.releaseYear}</span>}
          {item.ageRating && (
            <span className="rounded border border-white/20 px-1.5 py-0.5 text-[11px]">
              {item.ageRating}
            </span>
          )}
          <span>{formatRuntime(item.durationSeconds)}</span>
          {item.genres.length > 0 && <span>• {item.genres.slice(0, 3).join(', ')}</span>}
        </div>

        {item.overview && (
          <p className="mt-4 line-clamp-3 text-sm leading-relaxed text-slate-300 sm:text-base">
            {item.overview}
          </p>
        )}

        <div className="mt-6 flex flex-wrap items-center gap-3">
          <button
            type="button"
            onClick={() => {
              stopPreview('idle');
              onPlay(item);
            }}
            className="inline-flex items-center gap-2 rounded-lg bg-red-600 px-5 py-2.5 text-sm font-bold text-white shadow-lg shadow-red-900/40 transition hover:bg-red-500"
          >
            <Play className="h-4 w-4 fill-current" aria-hidden="true" />
            <span>{playLabel}</span>
          </button>

          <button
            type="button"
            onClick={() => {
              stopPreview('idle');
              onMoreInfo(item);
            }}
            className="inline-flex items-center gap-2 rounded-lg border border-white/20 bg-white/10 px-5 py-2.5 text-sm font-semibold text-white backdrop-blur-md transition hover:bg-white/20"
          >
            <Info className="h-4 w-4" aria-hidden="true" />
            <span>More Info</span>
          </button>
        </div>
      </div>
    </section>
  );
}
