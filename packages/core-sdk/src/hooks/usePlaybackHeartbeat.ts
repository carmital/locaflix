import { useCallback, useEffect, useRef } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { HEARTBEAT_INTERVAL_MS } from '../constants.js';
import type { LocaflixApiClient } from '../network/apiClient.js';
import type { PlaybackHeartbeatRequest, PlaybackProgressResponse } from '../types/api.js';
import { catalogKeys, playbackKeys } from './queryKeys.js';

export interface UsePlaybackHeartbeatOptions {
  mediaId: number | null;
  isPlaying: boolean;
  getPositionSeconds: () => number;
  getDurationSeconds: () => number;
  intervalMs?: number;
  onSynced?: (response: PlaybackProgressResponse) => void;
}

export interface UsePlaybackHeartbeatResult {
  flushHeartbeat: (overridePosition?: number, overrideDuration?: number) => Promise<PlaybackProgressResponse | null>;
  isSyncing: boolean;
}

export function isValidHeartbeatPosition(
  positionSeconds: number,
  durationSeconds: number,
): boolean {
  return (
    Number.isFinite(positionSeconds) &&
    Number.isFinite(durationSeconds) &&
    positionSeconds >= 0 &&
    durationSeconds > 0
  );
}

export function usePlaybackHeartbeat(
  client: LocaflixApiClient,
  options: UsePlaybackHeartbeatOptions,
): UsePlaybackHeartbeatResult {
  const {
    mediaId,
    isPlaying,
    getPositionSeconds,
    getDurationSeconds,
    intervalMs = HEARTBEAT_INTERVAL_MS,
    onSynced,
  } = options;

  const queryClient = useQueryClient();
  const latestGettersRef = useRef({ getPositionSeconds, getDurationSeconds, mediaId });
  latestGettersRef.current = { getPositionSeconds, getDurationSeconds, mediaId };

  const mutation = useMutation<PlaybackProgressResponse, Error, PlaybackHeartbeatRequest>({
    mutationFn: (payload) => client.recordPlaybackProgress(payload),
    onSuccess: async (data) => {
      onSynced?.(data);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: catalogKeys.all }),
        queryClient.invalidateQueries({ queryKey: playbackKeys.continueWatching() }),
      ]);
    },
  });

  const mutateAsyncRef = useRef(mutation.mutateAsync);
  mutateAsyncRef.current = mutation.mutateAsync;

  const flushHeartbeat = useCallback(
    async (
      overridePosition?: number,
      overrideDuration?: number,
    ): Promise<PlaybackProgressResponse | null> => {
      const currentMediaId = latestGettersRef.current.mediaId;
      if (currentMediaId === null || currentMediaId <= 0) {
        return null;
      }

      const positionSeconds = overridePosition ?? latestGettersRef.current.getPositionSeconds();
      const durationSeconds = overrideDuration ?? latestGettersRef.current.getDurationSeconds();
      if (!isValidHeartbeatPosition(positionSeconds, durationSeconds)) {
        return null;
      }

      const clampedPosition = Math.min(positionSeconds, durationSeconds);
      try {
        return await mutateAsyncRef.current({
          mediaId: currentMediaId,
          positionSeconds: clampedPosition,
          durationSeconds,
        });
      } catch {
        return null;
      }
    },
    [],
  );

  // Periodic 10-second heartbeat while actively playing
  useEffect(() => {
    if (!isPlaying || mediaId === null || mediaId <= 0) {
      return;
    }

    const timer = setInterval(() => {
      void flushHeartbeat();
    }, intervalMs);

    return () => {
      clearInterval(timer);
    };
  }, [isPlaying, mediaId, intervalMs, flushHeartbeat]);

  // Flush final position on unmount or media switch
  useEffect(() => {
    if (mediaId === null || mediaId <= 0) {
      return;
    }
    return () => {
      void flushHeartbeat();
    };
  }, [mediaId, flushHeartbeat]);

  return {
    flushHeartbeat,
    isSyncing: mutation.isPending,
  };
}
