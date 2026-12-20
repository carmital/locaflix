import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query';
import type { LocaflixApiClient } from '../network/apiClient.js';
import type {
  AdminCacheClearResponse,
  AdminServerConfigDto,
  AdminServerConfigUpdateRequest,
  AdminSystemInfoDto,
} from '../types/api.js';
import { adminKeys, healthKeys } from './queryKeys.js';

export function useAdminConfig(
  client: LocaflixApiClient,
  enabled = true,
): UseQueryResult<AdminServerConfigDto> {
  return useQuery({
    queryKey: adminKeys.config(),
    queryFn: () => client.getAdminConfig(),
    enabled,
  });
}

export function useAdminSystemInfo(
  client: LocaflixApiClient,
  enabled = true,
): UseQueryResult<AdminSystemInfoDto> {
  return useQuery({
    queryKey: adminKeys.systemInfo(),
    queryFn: () => client.getAdminSystemInfo(),
    enabled,
  });
}

export function useUpdateAdminConfig(
  client: LocaflixApiClient,
): UseMutationResult<AdminServerConfigDto, Error, AdminServerConfigUpdateRequest> {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload) => client.updateAdminConfig(payload),
    onSuccess: async (updated) => {
      queryClient.setQueryData(adminKeys.config(), updated);
      await queryClient.invalidateQueries({ queryKey: adminKeys.systemInfo() });
      await queryClient.invalidateQueries({ queryKey: healthKeys.status() });
    },
  });
}

export function useResetAdminConfig(
  client: LocaflixApiClient,
): UseMutationResult<AdminServerConfigDto, Error, void> {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => client.resetAdminConfig(),
    onSuccess: async (reset) => {
      queryClient.setQueryData(adminKeys.config(), reset);
      await queryClient.invalidateQueries({ queryKey: adminKeys.systemInfo() });
      await queryClient.invalidateQueries({ queryKey: healthKeys.status() });
    },
  });
}

export function useClearAdminCache(
  client: LocaflixApiClient,
): UseMutationResult<AdminCacheClearResponse, Error, void> {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => client.clearAdminCache(),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: adminKeys.systemInfo() });
    },
  });
}
