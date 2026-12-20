import { useCallback, useEffect, useState, type ReactElement } from 'react';
import {
  ActivityIndicator,
  Pressable,
  SafeAreaView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import {
  LocaflixApiError,
  useAuthStore,
  useConnectionStore,
  useDevicePairingPoll,
  useInitiateDeviceCode,
  type DeviceCodeResponse,
  type DevicePollResponse,
  type LocaflixApiClient,
  type MdnsDiscoveryAdapter,
} from '@locaflix/core-sdk';
import {
  resolveTvClientPlatform,
  resolveTvDeviceName,
  tvMdnsAdapter,
  tvStorageAdapter,
} from '../platform/tvPlatform.js';
import { TV_THEME } from '../theme/tvTheme.js';

export interface TvPairingScreenProps {
  apiClient: LocaflixApiClient;
  mdnsAdapter?: MdnsDiscoveryAdapter;
  deviceName?: string;
  onPaired?: () => void;
}

export function TvPairingScreen({
  apiClient,
  mdnsAdapter = tvMdnsAdapter,
  deviceName = resolveTvDeviceName(),
  onPaired,
}: TvPairingScreenProps): ReactElement {
  const probeAndConnect = useConnectionStore((s) => s.probeAndConnect);
  const setEndpoints = useConnectionStore((s) => s.setEndpoints);
  const activeBaseUrl = useConnectionStore((s) => s.activeBaseUrl);
  const connectionMode = useConnectionStore((s) => s.mode);
  const setSession = useAuthStore((s) => s.setSession);

  const initiateMutation = useInitiateDeviceCode(apiClient);
  const [pairingSession, setPairingSession] = useState<DeviceCodeResponse | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const startPairing = useCallback(async (): Promise<void> => {
    setErrorMessage(null);
    setPairingSession(null);
    try {
      await probeAndConnect({ mdnsAdapter });
      const codeResponse = await initiateMutation.mutateAsync({
        deviceName,
        platform: resolveTvClientPlatform(),
      });
      setPairingSession(codeResponse);
    } catch (err: unknown) {
      if (err instanceof LocaflixApiError) {
        setErrorMessage(err.detail);
      } else {
        setErrorMessage('Unable to reach your Locaflix server on LAN or WAN.');
      }
    }
  }, [deviceName, initiateMutation, mdnsAdapter, probeAndConnect]);

  useEffect(() => {
    void startPairing();
    // Trigger initial pairing handshake on mount
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const pollQuery = useDevicePairingPoll(
    apiClient,
    pairingSession?.deviceCode ?? null,
  );

  useEffect(() => {
    const data = pollQuery.data;
    if (!data || data.status !== 'APPROVED') {
      return;
    }
    let cancelled = false;
    async function finalizePairing(
      approved: Extract<DevicePollResponse, { status: 'APPROVED' }>,
    ): Promise<void> {
      await setEndpoints(
        {
          localAddress: approved.localServerUrl,
          remoteAddress: approved.remoteServerUrl || approved.localServerUrl,
        },
        tvStorageAdapter,
      );
      await setSession(
        {
          accessToken: approved.accessToken,
          refreshToken: approved.refreshToken,
          expiresInSeconds: approved.expiresInSeconds,
          user: approved.user,
        },
        tvStorageAdapter,
      );
      if (!cancelled) {
        onPaired?.();
      }
    }
    void finalizePairing(data);
    return () => {
      cancelled = true;
    };
  }, [onPaired, pollQuery.data, setEndpoints, setSession]);

  const isExpired =
    pollQuery.error instanceof LocaflixApiError && pollQuery.error.status === 410;

  return (
    <SafeAreaView style={styles.safeArea}>
      <View style={styles.overscanFrame}>
        <View style={styles.header}>
          <Text style={styles.brand}>LOCAFLIX TV</Text>
          <Text testID="tv-pairing-server-status" style={styles.serverStatus}>
            {connectionMode === 'LAN' ? 'LAN Direct' : 'WAN Tunnel'} • {activeBaseUrl}
          </Text>
        </View>

        <View style={styles.body}>
          <View style={styles.instructionsCol}>
            <Text style={styles.heading}>Sign In From Your Phone or Browser</Text>
            <Text style={styles.instructionStep}>
              1. Open Locaflix on your iPhone, Android, or Web browser.
            </Text>
            <Text style={styles.instructionStep}>
              2. Tap “Pair TV” and scan this QR code or enter the 6-digit code.
            </Text>
            <Text style={styles.instructionStep}>
              3. This TV signs in automatically once approved.
            </Text>

            <Pressable
              testID="tv-pairing-refresh-btn"
              hasTVPreferredFocus
              accessibilityRole="button"
              accessibilityLabel="Generate new pairing code"
              onPress={() => void startPairing()}
              style={({ focused }) => [
                styles.refreshBtn,
                focused && styles.focusedBtn,
              ]}
            >
              <Text style={styles.refreshBtnText}>Refresh Code</Text>
            </Pressable>
          </View>

          <View style={styles.codeCard}>
            {initiateMutation.isPending && (
              <View style={styles.centerBox}>
                <ActivityIndicator size="large" color={TV_THEME.accent} />
                <Text style={styles.loadingText}>Requesting pairing code…</Text>
              </View>
            )}

            {errorMessage && (
              <View accessibilityRole="alert" testID="tv-pairing-error" style={styles.errorBox}>
                <Text style={styles.errorText}>{errorMessage}</Text>
              </View>
            )}

            {isExpired && (
              <View accessibilityRole="alert" testID="tv-pairing-expired" style={styles.errorBox}>
                <Text style={styles.errorText}>
                  Pairing code expired. Select “Refresh Code” to generate a new one.
                </Text>
              </View>
            )}

            {pairingSession && !isExpired && (
              <>
                <View testID="tv-pairing-qr-box" style={styles.qrBox}>
                  <Text style={styles.qrTitle}>QR PAIRING PAYLOAD</Text>
                  <Text testID="tv-pairing-qr-payload" style={styles.qrPayload}>
                    {pairingSession.qrPayload}
                  </Text>
                </View>

                <Text style={styles.pinLabel}>6-DIGIT PAIRING CODE</Text>
                <Text testID="tv-pairing-user-code" style={styles.pinCode}>
                  {pairingSession.userCode}
                </Text>

                <Text testID="tv-pairing-poll-status" style={styles.pollStatus}>
                  {pollQuery.data?.status === 'APPROVED'
                    ? 'Approved! Signing in…'
                    : 'Waiting for approval…'}
                </Text>
              </>
            )}
          </View>
        </View>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: TV_THEME.background,
  },
  overscanFrame: {
    flex: 1,
    paddingHorizontal: TV_THEME.overscanPaddingPercent,
    paddingVertical: TV_THEME.overscanPaddingPercent,
    justifyContent: 'space-between',
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  brand: {
    fontSize: 36,
    fontWeight: '800',
    color: TV_THEME.accent,
    letterSpacing: 2,
  },
  serverStatus: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.textSecondary,
  },
  body: {
    flex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 48,
  },
  instructionsCol: {
    flex: 1,
    gap: 20,
  },
  heading: {
    fontSize: 40,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
  },
  instructionStep: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.textSecondary,
    lineHeight: 34,
  },
  refreshBtn: {
    alignSelf: 'flex-start',
    marginTop: 12,
    paddingHorizontal: 28,
    paddingVertical: 16,
    borderRadius: 12,
    backgroundColor: TV_THEME.surface,
    borderWidth: 2,
    borderColor: TV_THEME.border,
  },
  focusedBtn: {
    backgroundColor: TV_THEME.accent,
    borderColor: TV_THEME.textPrimary,
    transform: [{ scale: TV_THEME.focusScale }],
  },
  refreshBtnText: {
    fontSize: TV_THEME.minReadableFontSp,
    fontWeight: '700',
    color: TV_THEME.textPrimary,
  },
  codeCard: {
    width: 460,
    backgroundColor: TV_THEME.surface,
    borderWidth: 2,
    borderColor: TV_THEME.border,
    borderRadius: 24,
    padding: 32,
    alignItems: 'center',
    gap: 18,
  },
  centerBox: {
    alignItems: 'center',
    gap: 16,
  },
  loadingText: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.textSecondary,
  },
  qrBox: {
    width: '100%',
    backgroundColor: TV_THEME.background,
    borderColor: TV_THEME.border,
    borderWidth: 1,
    borderRadius: 16,
    padding: 20,
    alignItems: 'center',
    gap: 8,
  },
  qrTitle: {
    fontSize: 18,
    fontWeight: '700',
    color: TV_THEME.textMuted,
  },
  qrPayload: {
    fontSize: 20,
    fontWeight: '600',
    color: TV_THEME.textPrimary,
    textAlign: 'center',
  },
  pinLabel: {
    fontSize: 20,
    fontWeight: '700',
    color: TV_THEME.textMuted,
    letterSpacing: 2,
  },
  pinCode: {
    fontSize: 56,
    fontWeight: '800',
    color: TV_THEME.textPrimary,
    letterSpacing: 8,
  },
  pollStatus: {
    fontSize: TV_THEME.minReadableFontSp,
    color: TV_THEME.directPlay,
    fontWeight: '600',
  },
  errorBox: {
    backgroundColor: 'rgba(127, 29, 29, 0.5)',
    borderColor: '#ef4444',
    borderWidth: 1,
    borderRadius: 12,
    padding: 16,
  },
  errorText: {
    fontSize: TV_THEME.minReadableFontSp,
    color: '#fecaca',
    textAlign: 'center',
  },
});
