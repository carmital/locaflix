import { useMemo, useRef, useState, type MouseEvent, type ReactElement } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  findStoryboardCueAtTime,
  formatTimecode,
  parseStoryboardVtt,
  streamKeys,
  type LocaflixApiClient,
} from '@locaflix/core-sdk';

export interface StoryboardScrubberProps {
  mediaId: number;
  apiClient: LocaflixApiClient;
  streamToken: string | null;
  currentTime: number;
  duration: number;
  onSeek: (targetSeconds: number) => void;
}

export function StoryboardScrubber({
  mediaId,
  apiClient,
  streamToken,
  currentTime,
  duration,
  onSeek,
}: StoryboardScrubberProps): ReactElement {
  const trackRef = useRef<HTMLDivElement | null>(null);
  const [hoverState, setHoverState] = useState<{
    timeSeconds: number;
    percent: number;
  } | null>(null);

  const vttQuery = useQuery({
    queryKey: streamKeys.storyboardVtt(mediaId),
    queryFn: () => apiClient.getStoryboardVtt(mediaId, streamToken as string),
    enabled: streamToken !== null && mediaId > 0,
    staleTime: 60 * 60 * 1000,
    retry: false,
  });

  const cues = useMemo(
    () => (vttQuery.data ? parseStoryboardVtt(vttQuery.data) : []),
    [vttQuery.data],
  );

  const activeCue = useMemo(() => {
    if (!hoverState || cues.length === 0) {
      return null;
    }
    return findStoryboardCueAtTime(cues, hoverState.timeSeconds);
  }, [cues, hoverState]);

  const spriteUrl = useMemo(() => {
    if (!streamToken) {
      return null;
    }
    return apiClient.buildStoryboardImageUrl(mediaId, streamToken);
  }, [apiClient, mediaId, streamToken]);

  const effectiveDuration =
    duration > 0 ? duration : (cues[cues.length - 1]?.endSeconds ?? 0);

  function handleMouseMove(event: MouseEvent<HTMLDivElement>): void {
    const rect = trackRef.current?.getBoundingClientRect();
    if (!rect || rect.width <= 0 || effectiveDuration <= 0) {
      return;
    }
    const ratio = Math.min(1, Math.max(0, (event.clientX - rect.left) / rect.width));
    setHoverState({
      timeSeconds: ratio * effectiveDuration,
      percent: ratio * 100,
    });
  }

  const progressRatio =
    duration > 0 ? Math.min(100, Math.max(0, (currentTime / duration) * 100)) : 0;
  const maxSliderValue = duration > 0 ? duration : 100;
  const clampedCurrentTime = Math.min(maxSliderValue, Math.max(0, currentTime));

  return (
    <div className="flex items-center gap-3">
      <span className="w-14 font-mono text-xs text-slate-300">
        {formatTimecode(currentTime)}
      </span>

      <div
        ref={trackRef}
        data-testid="storyboard-scrub-track"
        onMouseMove={handleMouseMove}
        onMouseLeave={() => setHoverState(null)}
        className="group relative flex flex-1 items-center py-2"
      >
        {hoverState && (
          <div
            data-testid="storyboard-preview"
            className="pointer-events-none absolute bottom-8 z-30 -translate-x-1/2 overflow-hidden rounded-lg border border-white/25 bg-[#0a0a0f] shadow-2xl"
            style={{
              left: `${Math.min(92, Math.max(8, hoverState.percent))}%`,
            }}
          >
            {activeCue && spriteUrl && (
              <div
                data-testid="storyboard-sprite-frame"
                className="bg-no-repeat"
                style={{
                  width: `${activeCue.width}px`,
                  height: `${activeCue.height}px`,
                  backgroundImage: `url("${spriteUrl}")`,
                  backgroundPosition: `-${activeCue.x}px -${activeCue.y}px`,
                }}
              />
            )}
            <div className="bg-black/90 px-2 py-1 text-center font-mono text-[11px] font-semibold text-white">
              {formatTimecode(hoverState.timeSeconds)}
            </div>
          </div>
        )}

        {/* Pixel-locked visual track, red fill, and thumb dot sharing the exact progressRatio% */}
        <div className="pointer-events-none relative h-1.5 w-full rounded-full bg-white/25">
          <div
            data-testid="storyboard-progress-fill"
            className="absolute inset-y-0 left-0 rounded-full bg-[#e50914] will-change-[width]"
            style={{ width: `${progressRatio}%` }}
          />
          <div
            data-testid="storyboard-progress-thumb"
            className="absolute top-1/2 h-3.5 w-3.5 -translate-x-1/2 -translate-y-1/2 rounded-full bg-[#e50914] shadow-md ring-2 ring-white/85 transition-transform duration-150 will-change-[left] group-hover:scale-125"
            style={{ left: `${progressRatio}%` }}
          />
        </div>

        <input
          type="range"
          aria-label="Seek timeline"
          min={0}
          max={maxSliderValue}
          step="any"
          value={clampedCurrentTime}
          onChange={(e) => onSeek(Number(e.target.value))}
          className="absolute inset-0 z-10 h-full w-full cursor-pointer opacity-0"
        />
      </div>

      <span className="w-14 text-right font-mono text-xs text-slate-400">
        {formatTimecode(duration)}
      </span>
    </div>
  );
}
