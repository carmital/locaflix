import { useQuery, type UseQueryResult } from '@tanstack/react-query';
import type { LocaflixApiClient } from '../network/apiClient.js';
import type { SsoProviderDto } from '../types/api.js';
import { ssoKeys } from './queryKeys.js';

export function useSsoProviders(
  apiClient: LocaflixApiClient,
  enabled = true,
): UseQueryResult<SsoProviderDto[]> {
  return useQuery({
    queryKey: ssoKeys.providers(),
    queryFn: () => apiClient.getSsoProviders(),
    enabled,
    retry: false,
    staleTime: 60_000,
  });
}
