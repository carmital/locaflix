import { useCallback, useEffect, useState, type ReactElement } from 'react';
import {
  ActivityIndicator,
  Pressable,
  SafeAreaView,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import {
  LocaflixApiError,
  MDNS_DISCOVERY_TIMEOUT_MS,
  useAuthStore,
  useConnectionStore,
  type LocaflixApiClient,
  type MdnsDiscoveryAdapter,
} from '@locaflix/core-sdk';
import { mobileMdnsAdapter } from '../discovery/ZeroconfDiscoveryBridge.js';
import { mobileStorageAdapter, resolveMobileClientPlatform } from '../platform/mobilePlatform.js';
import { CINEMA_COLORS, TOUCH_TARGET_MIN_PT } from '../theme/cinemaTheme.js';

export interface MobileLoginScreenProps {
  apiClient: LocaflixApiClient;
  mdnsAdapter?: MdnsDiscoveryAdapter;
}

export function MobileLoginScreen({
  apiClient,
  mdnsAdapter = mobileMdnsAdapter,
}: MobileLoginScreenProps): ReactElement {
  const localAddress = useConnectionStore((s) => s.localAddress);
  const remoteAddress = useConnectionStore((s) => s.remoteAddress);
  const setEndpoints = useConnectionStore((s) => s.setEndpoints);
  const probeAndConnect = useConnectionStore((s) => s.probeAndConnect);
  const setSession = useAuthStore((s) => s.setSession);

  const [discoveredUrl, setDiscoveredUrl] = useState<string | null>(null);
  const [isDiscovering, setIsDiscovering] = useState(false);
  const [lanUrl, setLanUrl] = useState(localAddress);
  const [wanUrl, setWanUrl] = useState(remoteAddress);
  const [showManualEndpoints, setShowManualEndpoints] = useState(false);
  const [username, setUsername] = useState('admin');
  const [password, setPassword] = useState('');
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const runDiscovery = useCallback(async (): Promise<void> => {
    setIsDiscovering(true);
    try {
      const found = await mdnsAdapter.discoverLocalServer(MDNS_DISCOVERY_TIMEOUT_MS);
      if (found) {
        setDiscoveredUrl(found);
        setLanUrl(found);
      }
    } finally {
      setIsDiscovering(false);
    }
  }, [mdnsAdapter]);

  useEffect(() => {
    void runDiscovery();
  }, [runDiscovery]);

  async function handleSignIn(): Promise<void> {
    if (username.trim().length === 0 || password.length === 0) {
      setErrorMessage('Please enter both username and password.');
      return;
    }

    setErrorMessage(null);
    setSubmitting(true);
    try {
      const trimmedLan = lanUrl.trim();
      const trimmedWan = wanUrl.trim() || trimmedLan;
      await setEndpoints(
        {
          localAddress: trimmedLan,
          remoteAddress: trimmedWan,
        },
        mobileStorageAdapter,
      );
      await probeAndConnect({ mdnsAdapter });
      const tokens = await apiClient.login({
        username: username.trim(),
        password,
      });
      await setSession(tokens, mobileStorageAdapter);
    } catch (err: unknown) {
      if (err instanceof LocaflixApiError) {
        if (err.status === 429 && err.retryAfterSeconds !== undefined) {
          setErrorMessage(
            `Too many sign-in attempts. Please wait ${err.retryAfterSeconds}s and try again.`,
          );
        } else {
          setErrorMessage(err.detail);
        }
      } else {
        setErrorMessage('Unable to connect to your Locaflix server.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  const platformLabel = resolveMobileClientPlatform() === 'IOS' ? 'iOS • AVPlayer' : 'Android • ExoPlayer';

  return (
    <SafeAreaView style={styles.safeArea}>
      <ScrollView contentContainerStyle={styles.container}>
        <View style={styles.brandBlock}>
          <Text style={styles.brandTitle}>LOCAFLIX</Text>
          <Text style={styles.brandSubtitle}>Private 4K Cinema • {platformLabel}</Text>
        </View>

        {/* Auto-Discovered LAN Server Pill */}
        <View style={styles.discoveryCard}>
          <View style={styles.discoveryHeader}>
            <Text style={styles.discoveryLabel}>Local Network Discovery (mDNS)</Text>
            <Pressable
              accessibilityRole="button"
              accessibilityLabel="Rescan local network"
              onPress={() => void runDiscovery()}
              style={styles.scanBtn}
            >
              <Text style={styles.scanBtnText}>{isDiscovering ? 'Scanning…' : 'Rescan'}</Text>
            </Pressable>
          </View>

          {discoveredUrl ? (
            <Pressable
              testID="discovered-lan-pill"
              accessibilityRole="button"
              accessibilityLabel={`Use discovered LAN server ${discoveredUrl}`}
              onPress={() => setLanUrl(discoveredUrl)}
              style={styles.discoveredPill}
            >
              <Text style={styles.discoveredPillText}>LAN Server Found: {discoveredUrl}</Text>
            </Pressable>
          ) : (
            <Text style={styles.discoveryHint}>
              {isDiscovering
                ? 'Listening for _locaflix._tcp.local. broadcasts…'
                : 'No local server broadcast detected yet. Use manual server URLs below.'}
            </Text>
          )}
        </View>

        <View style={styles.formCard}>
          <Text style={styles.fieldLabel}>Username</Text>
          <TextInput
            accessibilityLabel="Username"
            testID="mobile-login-username"
            value={username}
            onChangeText={setUsername}
            autoCapitalize="none"
            autoCorrect={false}
            placeholder="admin"
            placeholderTextColor={CINEMA_COLORS.textMuted}
            style={styles.input}
          />

          <Text style={styles.fieldLabel}>Password</Text>
          <TextInput
            accessibilityLabel="Password"
            testID="mobile-login-password"
            value={password}
            onChangeText={setPassword}
            secureTextEntry
            autoCapitalize="none"
            autoCorrect={false}
            placeholder="Enter your password"
            placeholderTextColor={CINEMA_COLORS.textMuted}
            style={styles.input}
          />

          <Pressable
            accessibilityRole="button"
            accessibilityLabel="Configure server endpoints"
            onPress={() => setShowManualEndpoints((prev) => !prev)}
            style={styles.toggleEndpointsBtn}
          >
            <Text style={styles.toggleEndpointsText}>
              {showManualEndpoints ? 'Hide Server Endpoints' : 'Manual LAN / WAN Endpoints'}
            </Text>
          </Pressable>

          {showManualEndpoints && (
            <View style={styles.endpointsGroup}>
              <Text style={styles.fieldLabel}>LAN Local URL</Text>
              <TextInput
                accessibilityLabel="LAN Local URL"
                testID="mobile-lan-url"
                value={lanUrl}
                onChangeText={setLanUrl}
                keyboardType="url"
                autoCapitalize="none"
                autoCorrect={false}
                placeholder="http://192.168.1.50:8080"
                placeholderTextColor={CINEMA_COLORS.textMuted}
                style={styles.input}
              />

              <Text style={styles.fieldLabel}>WAN Tunnel URL</Text>
              <TextInput
                accessibilityLabel="WAN Tunnel URL"
                testID="mobile-wan-url"
                value={wanUrl}
                onChangeText={setWanUrl}
                keyboardType="url"
                autoCapitalize="none"
                autoCorrect={false}
                placeholder="https://stream.example.com"
                placeholderTextColor={CINEMA_COLORS.textMuted}
                style={styles.input}
              />
            </View>
          )}

          {errorMessage && (
            <View accessibilityRole="alert" testID="mobile-login-error" style={styles.errorBox}>
              <Text style={styles.errorText}>{errorMessage}</Text>
            </View>
          )}

          <Pressable
            accessibilityRole="button"
            accessibilityLabel="Sign In"
            testID="mobile-login-submit"
            disabled={submitting}
            onPress={() => void handleSignIn()}
            style={styles.submitBtn}
          >
            {submitting ? (
              <ActivityIndicator size="small" color={CINEMA_COLORS.textPrimary} />
            ) : (
              <Text style={styles.submitBtnText}>Sign In</Text>
            )}
          </Pressable>
        </View>
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: CINEMA_COLORS.background,
  },
  container: {
    padding: 20,
    gap: 16,
  },
  brandBlock: {
    alignItems: 'center',
    marginTop: 24,
    marginBottom: 8,
  },
  brandTitle: {
    fontSize: 32,
    fontWeight: '800',
    color: CINEMA_COLORS.accent,
    letterSpacing: 2,
  },
  brandSubtitle: {
    marginTop: 6,
    fontSize: 13,
    color: CINEMA_COLORS.textSecondary,
  },
  discoveryCard: {
    backgroundColor: CINEMA_COLORS.surface,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 14,
    padding: 14,
    gap: 10,
  },
  discoveryHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  discoveryLabel: {
    fontSize: 12,
    fontWeight: '700',
    color: CINEMA_COLORS.textSecondary,
    textTransform: 'uppercase',
  },
  scanBtn: {
    minHeight: TOUCH_TARGET_MIN_PT,
    paddingHorizontal: 12,
    justifyContent: 'center',
  },
  scanBtnText: {
    fontSize: 13,
    fontWeight: '600',
    color: CINEMA_COLORS.directStream,
  },
  discoveredPill: {
    minHeight: TOUCH_TARGET_MIN_PT,
    backgroundColor: 'rgba(16, 185, 129, 0.16)',
    borderColor: 'rgba(16, 185, 129, 0.45)',
    borderWidth: 1,
    borderRadius: 10,
    paddingHorizontal: 12,
    justifyContent: 'center',
  },
  discoveredPillText: {
    color: CINEMA_COLORS.directPlay,
    fontSize: 13,
    fontWeight: '600',
  },
  discoveryHint: {
    fontSize: 12,
    color: CINEMA_COLORS.textMuted,
  },
  formCard: {
    backgroundColor: CINEMA_COLORS.surface,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 16,
    padding: 16,
    gap: 10,
  },
  fieldLabel: {
    fontSize: 12,
    fontWeight: '600',
    color: CINEMA_COLORS.textSecondary,
  },
  input: {
    minHeight: TOUCH_TARGET_MIN_PT,
    backgroundColor: CINEMA_COLORS.background,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 10,
    paddingHorizontal: 12,
    color: CINEMA_COLORS.textPrimary,
    fontSize: 15,
  },
  toggleEndpointsBtn: {
    minHeight: TOUCH_TARGET_MIN_PT,
    justifyContent: 'center',
  },
  toggleEndpointsText: {
    fontSize: 13,
    fontWeight: '600',
    color: CINEMA_COLORS.textSecondary,
  },
  endpointsGroup: {
    gap: 8,
  },
  errorBox: {
    backgroundColor: CINEMA_COLORS.dangerSurface,
    borderColor: CINEMA_COLORS.danger,
    borderWidth: 1,
    borderRadius: 10,
    padding: 12,
  },
  errorText: {
    color: '#fecaca',
    fontSize: 13,
  },
  submitBtn: {
    minHeight: 48,
    backgroundColor: CINEMA_COLORS.accent,
    borderRadius: 12,
    alignItems: 'center',
    justifyContent: 'center',
    marginTop: 6,
  },
  submitBtnText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 15,
    fontWeight: '700',
  },
});
