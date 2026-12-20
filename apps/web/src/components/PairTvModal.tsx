import { useEffect, useState, type FormEvent, type ReactElement } from 'react';
import {
  formatPlatformLabel,
  LocaflixApiError,
  useActivateDeviceCode,
  type DeviceActivateResponse,
  type LocaflixApiClient,
} from '@locaflix/core-sdk';
import { CheckCircle2, Loader2, Tv, X } from 'lucide-react';

export interface PairTvModalProps {
  apiClient: LocaflixApiClient;
  onClose: () => void;
}

function formatSixDigitCode(raw: string): string {
  const digits = raw.replace(/\D/g, '').slice(0, 6);
  if (digits.length > 3) {
    return `${digits.slice(0, 3)}-${digits.slice(3)}`;
  }
  return digits;
}

export function PairTvModal({ apiClient, onClose }: PairTvModalProps): ReactElement {
  const activateMutation = useActivateDeviceCode(apiClient);
  const [codeInput, setCodeInput] = useState('');
  const [pairedDevice, setPairedDevice] = useState<DeviceActivateResponse | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent): void {
      if (event.key === 'Escape') {
        onClose();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [onClose]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    const digitsOnly = codeInput.replace(/\D/g, '');
    if (digitsOnly.length !== 6) {
      setErrorMessage('Enter the 6-digit code shown on your TV.');
      return;
    }

    setErrorMessage(null);
    try {
      const result = await activateMutation.mutateAsync({ userCode: formatSixDigitCode(digitsOnly) });
      setPairedDevice(result);
    } catch (error: unknown) {
      if (error instanceof LocaflixApiError) {
        setErrorMessage(error.detail || error.title);
      } else {
        setErrorMessage('Failed to pair TV device. Please verify the code and try again.');
      }
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="pair-tv-title"
        onClick={(e) => e.stopPropagation()}
        className="relative w-full max-w-md rounded-2xl border border-white/15 bg-[#12121d] p-6 shadow-2xl"
      >
        <button
          type="button"
          onClick={onClose}
          aria-label="Close TV pairing"
          className="absolute right-4 top-4 inline-flex h-8 w-8 items-center justify-center rounded-full bg-white/5 text-slate-300 transition hover:bg-white/15 hover:text-white"
        >
          <X className="h-4 w-4" aria-hidden="true" />
        </button>

        <div className="mb-5 flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-red-600/20 text-red-400 ring-1 ring-red-500/40">
            <Tv className="h-5 w-5" aria-hidden="true" />
          </div>
          <div>
            <h2 id="pair-tv-title" className="text-lg font-bold text-white">
              Pair a TV Device
            </h2>
            <p className="text-xs text-slate-400">
              Approve your Apple TV or Android TV using its 6-digit PIN
            </p>
          </div>
        </div>

        {pairedDevice ? (
          <div
            role="status"
            className="space-y-4 rounded-xl border border-emerald-500/30 bg-emerald-950/30 p-5 text-center"
          >
            <CheckCircle2 className="mx-auto h-10 w-10 text-emerald-400" aria-hidden="true" />
            <div>
              <p className="text-base font-bold text-white">TV Paired Successfully</p>
              <p className="mt-1 text-xs text-emerald-200">
                {pairedDevice.pairedDeviceName} ({formatPlatformLabel(pairedDevice.clientPlatform)})
                is now signed in.
              </p>
            </div>
            <button
              type="button"
              onClick={onClose}
              className="w-full rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white transition hover:bg-emerald-500"
            >
              Done
            </button>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label
                htmlFor="tv-pairing-code"
                className="mb-1.5 block text-xs font-medium uppercase tracking-wider text-slate-300"
              >
                6-Digit TV Code
              </label>
              <input
                id="tv-pairing-code"
                type="text"
                inputMode="numeric"
                autoComplete="one-time-code"
                value={codeInput}
                onChange={(e) => setCodeInput(formatSixDigitCode(e.target.value))}
                placeholder="842-910"
                className="w-full rounded-xl border border-white/15 bg-black/60 px-4 py-3 text-center font-mono text-2xl font-bold tracking-[0.25em] text-white placeholder-slate-600 focus:border-red-500 focus:outline-none focus:ring-1 focus:ring-red-500"
              />
            </div>

            {errorMessage && (
              <div
                role="alert"
                className="rounded-lg border border-red-500/40 bg-red-950/50 px-3.5 py-2 text-xs text-red-200"
              >
                {errorMessage}
              </div>
            )}

            <button
              type="submit"
              disabled={activateMutation.isPending}
              className="flex w-full items-center justify-center gap-2 rounded-lg bg-red-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-red-500 disabled:opacity-60"
            >
              {activateMutation.isPending && (
                <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
              )}
              {activateMutation.isPending ? 'Approving…' : 'Approve TV Login'}
            </button>
          </form>
        )}
      </div>
    </div>
  );
}
