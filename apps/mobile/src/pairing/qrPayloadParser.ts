export interface ParsedQrPairing {
  userCode: string;
  serverUrl: string | null;
}

const SIX_DIGITS_PATTERN = /^\d{6}$/;

/**
 * Normalizes a raw user PIN input (e.g. "842910" or "842-910") into canonical "XXX-XXX" format.
 */
export function formatPairingCode(raw: string): string {
  const digits = raw.replace(/\D/g, '').slice(0, 6);
  if (digits.length <= 3) {
    return digits;
  }
  return `${digits.slice(0, 3)}-${digits.slice(3)}`;
}

/**
 * Parses a Locaflix TV pairing QR payload (`locaflix://pair?code=842910`) or a bare 6-digit PIN.
 * Rejects unknown URL schemes and malformed codes cleanly without throwing.
 */
export function parseLocaflixQrPayload(raw: unknown): ParsedQrPairing | null {
  if (typeof raw !== 'string') {
    return null;
  }
  const trimmed = raw.trim();
  if (trimmed.length === 0) {
    return null;
  }

  // Case 1: Deep-link URI locaflix://pair?code=XXXXXX(&server=...)
  if (trimmed.includes('://')) {
    let parsedUrl: URL;
    try {
      parsedUrl = new URL(trimmed);
    } catch {
      return null;
    }

    if (parsedUrl.protocol.toLowerCase() !== 'locaflix:') {
      return null;
    }
    const hostOrPath = `${parsedUrl.hostname}${parsedUrl.pathname}`.replace(/^\/+|\/+$/g, '').toLowerCase();
    if (hostOrPath !== 'pair') {
      return null;
    }

    const codeParam = parsedUrl.searchParams.get('code');
    if (!codeParam) {
      return null;
    }
    const digits = codeParam.replace(/\D/g, '');
    if (!SIX_DIGITS_PATTERN.test(digits)) {
      return null;
    }

    const serverParam = parsedUrl.searchParams.get('server');
    let serverUrl: string | null = null;
    if (serverParam) {
      try {
        const candidate = new URL(serverParam);
        if (candidate.protocol === 'http:' || candidate.protocol === 'https:') {
          serverUrl = candidate.toString().replace(/\/+$/, '');
        }
      } catch {
        serverUrl = null;
      }
    }

    return {
      userCode: `${digits.slice(0, 3)}-${digits.slice(3)}`,
      serverUrl,
    };
  }

  // Case 2: Bare 6-digit PIN ("842910" or "842-910")
  if (!/^[\d-\s]+$/.test(trimmed)) {
    return null;
  }
  const digits = trimmed.replace(/\D/g, '');
  if (!SIX_DIGITS_PATTERN.test(digits)) {
    return null;
  }

  return {
    userCode: `${digits.slice(0, 3)}-${digits.slice(3)}`,
    serverUrl: null,
  };
}
