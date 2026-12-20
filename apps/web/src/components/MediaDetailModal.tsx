import { useEffect, useState, type ReactElement } from 'react';
import {
  formatAudioChannels,
  formatPlatformLabel,
  formatRuntime,
  formatStreamingModeBadge,
  formatTimecode,
  predictPlaybackPlan,
  useConnectionStore,
  useSeriesDetail,
  type LocaflixApiClient,
  type MediaItem,
} from '@locaflix/core-sdk';
import { Cpu, Film, Play, RotateCcw, Subtitles, X } from 'lucide-react';
import { cn } from '../lib/cn.js';
import { AuthenticatedImage } from './AuthenticatedImage.js';

export interface MediaDetailModalProps {
  item: MediaItem;
  apiClient: LocaflixApiClient;
  onClose: () => void;
  onPlay: (item: MediaItem, startFromBeginning?: boolean) => void;
}

export function MediaDetailModal({
  item,
  apiClient,
  onClose,
  onPlay,
}: MediaDetailModalProps): ReactElement {
  const networkMode = useConnectionStore((s) => s.getEffectiveNetworkMode());
  const seriesQuery = useSeriesDetail(apiClient, item.seriesId);
  const [selectedSeasonNumber, setSelectedSeasonNumber] = useState<number>(
    item.seasonNumber ?? 1,
  );

  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent): void {
      if (event.key === 'Escape') {
        onClose();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [onClose]);

  const playbackPlan = predictPlaybackPlan(
    'WEB',
    {
      containerFormat: item.containerFormat,
      videoCodec: item.videoCodec,
      audioCodec: item.audioCodec,
    },
    networkMode,
  );

  const hasResume = item.resumePositionSeconds !== null && item.resumePositionSeconds > 10;
  const activeSeason =
    seriesQuery.data?.seasons.find((s) => s.seasonNumber === selectedSeasonNumber) ??
    seriesQuery.data?.seasons[0] ??
    null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="media-detail-title"
        onClick={(e) => e.stopPropagation()}
        className="relative max-h-[90vh] w-full max-w-3xl overflow-y-auto rounded-2xl border border-white/15 bg-[#12121d] shadow-2xl"
      >
        <div className="relative h-56 w-full overflow-hidden bg-gradient-to-br from-[#1d1d30] via-[#12121d] to-[#2b0f1b] sm:h-64">
          <AuthenticatedImage
            src={item.backdropUrl ?? item.posterUrl}
            alt={`${item.title} backdrop`}
            className="h-full w-full object-cover opacity-50"
          />
          <div
            aria-hidden="true"
            className="absolute inset-0 bg-gradient-to-t from-[#12121d] via-[#12121d]/40 to-transparent"
          />

          <button
            type="button"
            onClick={onClose}
            aria-label="Close details"
            className="absolute right-4 top-4 inline-flex h-9 w-9 items-center justify-center rounded-full bg-black/65 text-slate-200 transition hover:bg-black hover:text-white"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>

          <div className="absolute bottom-4 left-6 right-6">
            <h2 id="media-detail-title" className="text-2xl font-extrabold text-white sm:text-3xl">
              {item.title}
            </h2>
            <div className="mt-1.5 flex flex-wrap items-center gap-2 text-xs text-slate-300">
              {item.releaseYear !== null && <span>{item.releaseYear}</span>}
              {item.ageRating && (
                <span className="rounded border border-white/20 px-1.5 py-0.5">
                  {item.ageRating}
                </span>
              )}
              <span>{formatRuntime(item.durationSeconds)}</span>
              <span>• {item.resolutionBadge}</span>
              {item.hdrFormat !== 'SDR' && <span>• {item.hdrFormat}</span>}
            </div>
          </div>
        </div>

        <div className="space-y-6 p-6">
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={() => onPlay(item, false)}
              className="inline-flex items-center gap-2 rounded-lg bg-red-600 px-5 py-2.5 text-sm font-bold text-white transition hover:bg-red-500"
            >
              <Play className="h-4 w-4 fill-current" aria-hidden="true" />
              <span>
                {hasResume
                  ? `Resume (${formatTimecode(item.resumePositionSeconds ?? 0)})`
                  : 'Play Now'}
              </span>
            </button>

            {hasResume && (
              <button
                type="button"
                onClick={() => onPlay(item, true)}
                className="inline-flex items-center gap-2 rounded-lg border border-white/15 bg-white/5 px-4 py-2.5 text-sm font-semibold text-slate-100 transition hover:bg-white/15"
              >
                <RotateCcw className="h-4 w-4" aria-hidden="true" />
                <span>Start Over</span>
              </button>
            )}

            {item.lastClientPlatform && hasResume && (
              <span className="text-xs text-slate-400">
                Last watched on {formatPlatformLabel(item.lastClientPlatform)}
              </span>
            )}
          </div>

          {item.overview && (
            <p className="text-sm leading-relaxed text-slate-300">{item.overview}</p>
          )}

          <section
            aria-label="Stream diagnostics"
            className="rounded-xl border border-white/10 bg-black/35 p-4"
          >
            <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
              <h3 className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-slate-300">
                <Cpu className="h-4 w-4 text-red-400" aria-hidden="true" />
                Stream Diagnostics
              </h3>
              <span
                className={cn(
                  'rounded-full px-2.5 py-0.5 text-xs font-semibold',
                  item.streamingMode === 'DIRECT_PLAY' && 'bg-emerald-500/20 text-emerald-300',
                  item.streamingMode === 'DIRECT_STREAM_REMUX' && 'bg-sky-500/20 text-sky-300',
                  item.streamingMode === 'HLS_TRANSCODE' && 'bg-amber-500/20 text-amber-300',
                )}
              >
                {formatStreamingModeBadge(item.streamingMode)}
              </span>
            </div>

            <dl className="grid grid-cols-2 gap-3 text-xs sm:grid-cols-4">
              <div>
                <dt className="text-slate-500">Container</dt>
                <dd className="font-mono font-semibold uppercase text-slate-200">
                  {item.containerFormat}
                </dd>
              </div>
              <div>
                <dt className="text-slate-500">Video</dt>
                <dd className="font-mono font-semibold uppercase text-slate-200">
                  {item.videoCodec} ({item.width}×{item.height})
                </dd>
              </div>
              <div>
                <dt className="text-slate-500">Audio</dt>
                <dd className="font-semibold text-slate-200">
                  {item.audioCodec.toUpperCase()} •{' '}
                  {formatAudioChannels(item.audioChannels, item.audioCodec)}
                </dd>
              </div>
              <div>
                <dt className="text-slate-500">HDR</dt>
                <dd className="font-semibold text-slate-200">{item.hdrFormat}</dd>
              </div>
            </dl>

            <p className="mt-3 border-t border-white/10 pt-2.5 text-xs text-slate-400">
              Engine decision: {playbackPlan.reason}
            </p>
          </section>

          <section aria-label="Subtitle tracks" className="space-y-2">
            <h3 className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-slate-300">
              <Subtitles className="h-4 w-4 text-amber-400" aria-hidden="true" />
              Subtitles ({item.subtitles.length})
            </h3>
            {item.subtitles.length === 0 ? (
              <p className="text-xs text-slate-500">No subtitle tracks available.</p>
            ) : (
              <div className="flex flex-wrap gap-2">
                {item.subtitles.map((track) => (
                  <span
                    key={`${track.id}-${track.streamIndex}`}
                    className="rounded-md border border-white/10 bg-white/5 px-2.5 py-1 text-xs text-slate-200"
                  >
                    {track.label} ({track.languageCode.toUpperCase()}){' '}
                    {track.embedded ? '• Embedded' : '• External'}
                  </span>
                ))}
              </div>
            )}
          </section>

          {item.seriesId !== null && seriesQuery.data && (
            <section aria-label="Episodes" className="space-y-3 border-t border-white/10 pt-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="flex items-center gap-2 text-sm font-bold text-white">
                  <Film className="h-4 w-4 text-red-400" aria-hidden="true" />
                  {seriesQuery.data.title} — Episodes
                </h3>
                <div className="flex flex-wrap gap-1.5">
                  {seriesQuery.data.seasons.map((season) => (
                    <button
                      key={season.id}
                      type="button"
                      onClick={() => setSelectedSeasonNumber(season.seasonNumber)}
                      className={cn(
                        'rounded-md px-2.5 py-1 text-xs font-semibold transition',
                        activeSeason?.seasonNumber === season.seasonNumber
                          ? 'bg-red-600 text-white'
                          : 'bg-white/5 text-slate-300 hover:bg-white/15',
                      )}
                    >
                      {season.title}
                    </button>
                  ))}
                </div>
              </div>

              {activeSeason && (
                <ul className="space-y-2">
                  {activeSeason.episodes.map((episode) => (
                    <li
                      key={episode.id}
                      className="flex items-center justify-between gap-3 rounded-lg border border-white/10 bg-black/30 px-3.5 py-2.5"
                    >
                      <div className="min-w-0">
                        <p className="truncate text-sm font-semibold text-white">
                          E{String(episode.episodeNumber ?? 0).padStart(2, '0')} • {episode.title}
                        </p>
                        <p className="text-xs text-slate-400">
                          {formatRuntime(episode.durationSeconds)} • {episode.resolutionBadge}
                        </p>
                      </div>
                      <button
                        type="button"
                        onClick={() => onPlay(episode, false)}
                        className="inline-flex shrink-0 items-center gap-1.5 rounded-md bg-white/10 px-3 py-1.5 text-xs font-semibold text-white transition hover:bg-red-600"
                      >
                        <Play className="h-3.5 w-3.5 fill-current" aria-hidden="true" />
                        Play
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          )}
        </div>
      </div>
    </div>
  );
}
