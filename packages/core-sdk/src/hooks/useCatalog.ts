import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query';
import type { CatalogQueryParams, LocaflixApiClient } from '../network/apiClient.js';
import type {
  CatalogSectionsResponse,
  LibraryScanResponse,
  MediaItem,
  SeriesDetail,
  StreamTokenResponse,
} from '../types/api.js';
import { catalogKeys, mediaKeys, seriesKeys, streamKeys } from './queryKeys.js';

export function useCatalogSections(
  client: LocaflixApiClient,
  params?: CatalogQueryParams,
  enabled = true,
): UseQueryResult<CatalogSectionsResponse> {
  return useQuery({
    queryKey: catalogKeys.sections(params),
    queryFn: () => client.getCatalogSections(params),
    enabled,
  });
}

export function useMediaDetail(
  client: LocaflixApiClient,
  mediaId: number | null,
): UseQueryResult<MediaItem> {
  return useQuery({
    queryKey: mediaKeys.detail(mediaId ?? -1),
    queryFn: () => client.getMediaDetail(mediaId as number),
    enabled: mediaId !== null && mediaId > 0,
  });
}

export function useSeriesDetail(
  client: LocaflixApiClient,
  seriesId: number | null,
): UseQueryResult<SeriesDetail> {
  return useQuery({
    queryKey: seriesKeys.detail(seriesId ?? -1),
    queryFn: () => client.getSeriesDetail(seriesId as number),
    enabled: seriesId !== null && seriesId > 0,
  });
}

export function useStreamSession(
  client: LocaflixApiClient,
  mediaId: number | null,
): UseQueryResult<StreamTokenResponse> {
  return useQuery({
    queryKey: streamKeys.token(mediaId ?? -1),
    queryFn: () => client.issueStreamToken(mediaId as number),
    enabled: mediaId !== null && mediaId > 0,
    staleTime: 60 * 60 * 1000,
  });
}

export function useTriggerLibraryScan(
  client: LocaflixApiClient,
): UseMutationResult<LibraryScanResponse, Error, void> {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => client.triggerLibraryScan(),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: catalogKeys.all });
    },
  });
}
