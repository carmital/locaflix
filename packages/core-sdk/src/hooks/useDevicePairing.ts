import {
  useMutation,
  useQuery,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query';
import { DEVICE_POLL_INTERVAL_MS } from '../constants.js';
import type { LocaflixApiClient } from '../network/apiClient.js';
import type {
  DeviceActivateRequest,
  DeviceActivateResponse,
  DeviceCodeRequest,
  DeviceCodeResponse,
  DevicePollResponse,
} from '../types/api.js';
import { pairingKeys } from './queryKeys.js';

export function useInitiateDeviceCode(
  client: LocaflixApiClient,
): UseMutationResult<DeviceCodeResponse, Error, DeviceCodeRequest> {
  return useMutation({
    mutationFn: (payload) => client.initiateDeviceCode(payload),
  });
}

export function useActivateDeviceCode(
  client: LocaflixApiClient,
): UseMutationResult<DeviceActivateResponse, Error, DeviceActivateRequest> {
  return useMutation({
    mutationFn: (payload) => client.activateDeviceCode(payload),
  });
}

export function useDevicePairingPoll(
  client: LocaflixApiClient,
  deviceCode: string | null,
  pollIntervalMs: number = DEVICE_POLL_INTERVAL_MS,
): UseQueryResult<DevicePollResponse> {
  return useQuery({
    queryKey: pairingKeys.poll(deviceCode ?? ''),
    queryFn: () => client.pollDeviceCode(deviceCode as string),
    enabled: deviceCode !== null && deviceCode.trim().length > 0,
    refetchInterval: (query) => {
      if (query.state.data?.status === 'APPROVED' || query.state.error !== null) {
        return false;
      }
      return pollIntervalMs;
    },
    retry: false,
  });
}
