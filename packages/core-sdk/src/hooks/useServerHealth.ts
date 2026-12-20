import { useQuery, type UseQueryResult } from '@tanstack/react-query';
import type { LocaflixApiClient } from '../network/apiClient.js';
import type { HealthStatusResponse } from '../types/api.js';
import { healthKeys } from './queryKeys.js';

export function useServerHealth(
  client: LocaflixApiClient,
  enabled = true,
): UseQueryResult<HealthStatusResponse> {
  return useQuery({
    queryKey: healthKeys.status(),
    queryFn: () => client.getHealth(),
    enabled,
    staleTime: 15_000,
  });
}
