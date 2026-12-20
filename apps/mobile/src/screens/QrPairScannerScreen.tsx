import { useState, type ReactElement } from 'react';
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
  useActivateDeviceCode,
  type DeviceActivateResponse,
  type LocaflixApiClient,
} from '@locaflix/core-sdk';
import { formatPairingCode, parseLocaflixQrPayload } from '../pairing/qrPayloadParser.js';
import { CINEMA_COLORS, TOUCH_TARGET_MIN_PT } from '../theme/cinemaTheme.js';

export interface QrPairScannerScreenProps {
  apiClient: LocaflixApiClient;
  onBack: () => void;
  /** Optional camera scanner render prop for native camera integration or test injection. */
  renderCameraScanner?: (onBarcodeDetected: (rawData: string) => void) => ReactElement;
}

export function QrPairScannerScreen({
  apiClient,
  onBack,
  renderCameraScanner,
}: QrPairScannerScreenProps): ReactElement {
  const activateMutation = useActivateDeviceCode(apiClient);
  const [pinInput, setPinInput] = useState('');
  const [approvedDevice, setApprovedDevice] = useState<DeviceActivateResponse | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  async function approveCode(userCode: string): Promise<void> {
    setErrorMessage(null);
    setApprovedDevice(null);
    try {
      const response = await activateMutation.mutateAsync({ userCode });
      setApprovedDevice(response);
    } catch (err: unknown) {
      if (err instanceof LocaflixApiError) {
        setErrorMessage(err.detail);
      } else {
        setErrorMessage('Unable to approve TV pairing code. Check the code and try again.');
      }
    }
  }

  function handleBarcodeDetected(rawData: string): void {
    const parsed = parseLocaflixQrPayload(rawData);
    if (!parsed) {
      setErrorMessage('Unrecognized QR code. Scan the QR displayed on your Locaflix TV screen.');
      return;
    }
    setPinInput(parsed.userCode);
    void approveCode(parsed.userCode);
  }

  function handleManualSubmit(): void {
    const parsed = parseLocaflixQrPayload(pinInput);
    if (!parsed) {
      setErrorMessage('Please enter a valid 6-digit pairing code (e.g. 842-910).');
      return;
    }
    void approveCode(parsed.userCode);
  }

  return (
    <SafeAreaView style={styles.safeArea}>
      <View style={styles.topBar}>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel="Go back"
          testID="mobile-pair-back"
          onPress={onBack}
          style={styles.backBtn}
        >
          <Text style={styles.backBtnText}>← Back</Text>
        </Pressable>
        <Text style={styles.topBarTitle}>Pair Apple TV / Android TV</Text>
      </View>

      <ScrollView contentContainerStyle={styles.content}>
        <View style={styles.card}>
          <Text style={styles.cardTitle}>Scan TV QR Code</Text>
          <Text style={styles.cardHint}>
            Point your camera at the QR code shown on your living-room TV to sign it in instantly.
          </Text>

          {renderCameraScanner ? (
            <View testID="mobile-qr-camera-container" style={styles.cameraContainer}>
              {renderCameraScanner(handleBarcodeDetected)}
            </View>
          ) : (
            <View testID="mobile-qr-camera-placeholder" style={styles.cameraPlaceholder}>
              <Text style={styles.cameraPlaceholderText}>
                Camera QR Viewfinder (locaflix://pair?code=XXX-XXX)
              </Text>
            </View>
          )}
        </View>

        <View style={styles.card}>
          <Text style={styles.cardTitle}>Or Enter 6-Digit TV Code</Text>
          <TextInput
            accessibilityLabel="6-digit TV pairing code"
            testID="mobile-pair-pin-input"
            value={pinInput}
            onChangeText={(text) => setPinInput(formatPairingCode(text))}
            keyboardType="numeric"
            maxLength={7}
            placeholder="842-910"
            placeholderTextColor={CINEMA_COLORS.textMuted}
            style={styles.pinInput}
          />

          {errorMessage && (
            <View accessibilityRole="alert" testID="mobile-pair-error" style={styles.errorBox}>
              <Text style={styles.errorText}>{errorMessage}</Text>
            </View>
          )}

          {approvedDevice && (
            <View testID="mobile-pair-success" style={styles.successBox}>
              <Text style={styles.successTitle}>TV Paired Successfully</Text>
              <Text style={styles.successDetail}>
                {approvedDevice.pairedDeviceName} ({approvedDevice.clientPlatform}) is now signed in.
              </Text>
            </View>
          )}

          <Pressable
            accessibilityRole="button"
            accessibilityLabel="Approve TV Login"
            testID="mobile-pair-submit"
            disabled={activateMutation.isPending}
            onPress={handleManualSubmit}
            style={styles.submitBtn}
          >
            {activateMutation.isPending ? (
              <ActivityIndicator size="small" color={CINEMA_COLORS.textPrimary} />
            ) : (
              <Text style={styles.submitBtnText}>Approve TV Login</Text>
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
  topBar: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 14,
    paddingVertical: 10,
    borderBottomWidth: 1,
    borderColor: CINEMA_COLORS.border,
    gap: 12,
  },
  backBtn: {
    minHeight: TOUCH_TARGET_MIN_PT,
    justifyContent: 'center',
    paddingHorizontal: 6,
  },
  backBtnText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 15,
    fontWeight: '600',
  },
  topBarTitle: {
    flex: 1,
    color: CINEMA_COLORS.textPrimary,
    fontSize: 16,
    fontWeight: '700',
  },
  content: {
    padding: 18,
    gap: 16,
  },
  card: {
    backgroundColor: CINEMA_COLORS.surface,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 16,
    padding: 16,
    gap: 10,
  },
  cardTitle: {
    fontSize: 16,
    fontWeight: '700',
    color: CINEMA_COLORS.textPrimary,
  },
  cardHint: {
    fontSize: 13,
    color: CINEMA_COLORS.textSecondary,
    lineHeight: 18,
  },
  cameraContainer: {
    borderRadius: 12,
    overflow: 'hidden',
    minHeight: 160,
  },
  cameraPlaceholder: {
    minHeight: 140,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: CINEMA_COLORS.border,
    backgroundColor: CINEMA_COLORS.background,
    alignItems: 'center',
    justifyContent: 'center',
    padding: 16,
  },
  cameraPlaceholderText: {
    color: CINEMA_COLORS.textMuted,
    fontSize: 12,
    textAlign: 'center',
  },
  pinInput: {
    minHeight: 54,
    backgroundColor: CINEMA_COLORS.background,
    borderColor: CINEMA_COLORS.border,
    borderWidth: 1,
    borderRadius: 12,
    color: CINEMA_COLORS.textPrimary,
    fontSize: 24,
    fontWeight: '800',
    textAlign: 'center',
    letterSpacing: 4,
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
  successBox: {
    backgroundColor: 'rgba(16, 185, 129, 0.16)',
    borderColor: 'rgba(16, 185, 129, 0.45)',
    borderWidth: 1,
    borderRadius: 10,
    padding: 12,
    gap: 4,
  },
  successTitle: {
    color: CINEMA_COLORS.directPlay,
    fontSize: 14,
    fontWeight: '700',
  },
  successDetail: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 13,
  },
  submitBtn: {
    minHeight: 48,
    backgroundColor: CINEMA_COLORS.accent,
    borderRadius: 12,
    alignItems: 'center',
    justifyContent: 'center',
    marginTop: 4,
  },
  submitBtnText: {
    color: CINEMA_COLORS.textPrimary,
    fontSize: 15,
    fontWeight: '700',
  },
});
