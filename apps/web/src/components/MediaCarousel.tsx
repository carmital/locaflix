import { useRef, type ReactElement } from 'react';
import type { LocaflixApiClient, MediaItem } from '@locaflix/core-sdk';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { MediaCard } from './MediaCard.js';

export interface MediaCarouselProps {
  id: string;
  title: string;
  items: readonly MediaItem[];
  apiClient?: LocaflixApiClient;
  showProgress?: boolean;
  onSelectItem: (item: MediaItem) => void;
  onPlayItem: (item: MediaItem) => void;
}

const SCROLL_STEP_PX = 520;

export function MediaCarousel({
  id,
  title,
  items,
  apiClient,
  showProgress = false,
  onSelectItem,
  onPlayItem,
}: MediaCarouselProps): ReactElement | null {
  const railRef = useRef<HTMLDivElement | null>(null);

  if (items.length === 0) {
    return null;
  }

  function scrollRail(direction: -1 | 1): void {
    railRef.current?.scrollBy({
      left: direction * SCROLL_STEP_PX,
      behavior: 'smooth',
    });
  }

  return (
    <section aria-labelledby={`row-heading-${id}`} className="space-y-3">
      <div className="flex items-center justify-between">
        <h2
          id={`row-heading-${id}`}
          className="text-lg font-bold tracking-tight text-white sm:text-xl"
        >
          {title}
        </h2>

        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={() => scrollRail(-1)}
            aria-label={`Scroll ${title} left`}
            className="inline-flex h-8 w-8 items-center justify-center rounded-full border border-white/10 bg-white/5 text-slate-300 transition hover:bg-white/15 hover:text-white"
          >
            <ChevronLeft className="h-4 w-4" aria-hidden="true" />
          </button>
          <button
            type="button"
            onClick={() => scrollRail(1)}
            aria-label={`Scroll ${title} right`}
            className="inline-flex h-8 w-8 items-center justify-center rounded-full border border-white/10 bg-white/5 text-slate-300 transition hover:bg-white/15 hover:text-white"
          >
            <ChevronRight className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>
      </div>

      <div
        ref={railRef}
        className="scrollbar-none flex gap-4 overflow-x-auto pb-2 pt-1"
      >
        {items.map((item) => (
          <MediaCard
            key={item.id}
            item={item}
            apiClient={apiClient}
            showProgress={showProgress}
            onSelect={onSelectItem}
            onPlay={onPlayItem}
          />
        ))}
      </div>
    </section>
  );
}
