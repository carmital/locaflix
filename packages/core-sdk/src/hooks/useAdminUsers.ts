import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query';
import type { LocaflixApiClient } from '../network/apiClient.js';
import type {
  AdminUserDto,
  CreateInviteRequest,
  InviteDto,
  UpdateUserAccessRequest,
} from '../types/api.js';
import { adminKeys } from './queryKeys.js';

export function useAdminUsers(
  apiClient: LocaflixApiClient,
  enabled = true,
): UseQueryResult<AdminUserDto[]> {
  return useQuery({
    queryKey: adminKeys.users(),
    queryFn: () => apiClient.listAdminUsers(),
    enabled,
  });
}

export function useUpdateAdminUserAccess(
  apiClient: LocaflixApiClient,
): UseMutationResult<AdminUserDto, Error, { userId: number; payload: UpdateUserAccessRequest }> {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ userId, payload }) => apiClient.updateAdminUserAccess(userId, payload),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: adminKeys.users() });
    },
  });
}

export function useSuspendAdminUser(
  apiClient: LocaflixApiClient,
): UseMutationResult<AdminUserDto, Error, number> {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (userId) => apiClient.suspendAdminUser(userId),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: adminKeys.users() });
    },
  });
}

export function useActivateAdminUser(
  apiClient: LocaflixApiClient,
): UseMutationResult<AdminUserDto, Error, number> {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (userId) => apiClient.activateAdminUser(userId),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: adminKeys.users() });
    },
  });
}

export function useDeleteAdminUser(
  apiClient: LocaflixApiClient,
): UseMutationResult<void, Error, number> {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (userId) => apiClient.deleteAdminUser(userId),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: adminKeys.users() });
    },
  });
}

export function useAdminInvites(
  apiClient: LocaflixApiClient,
  enabled = true,
): UseQueryResult<InviteDto[]> {
  return useQuery({
    queryKey: adminKeys.invites(),
    queryFn: () => apiClient.listAdminInvites(),
    enabled,
  });
}

export function useCreateAdminInvite(
  apiClient: LocaflixApiClient,
): UseMutationResult<InviteDto, Error, CreateInviteRequest> {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload) => apiClient.createAdminInvite(payload),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: adminKeys.invites() });
    },
  });
}

export function useRevokeAdminInvite(
  apiClient: LocaflixApiClient,
): UseMutationResult<void, Error, number> {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (inviteId) => apiClient.revokeAdminInvite(inviteId),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: adminKeys.invites() });
    },
  });
}
