import { describe, expect, it } from 'vitest';
import { formatPairingCode, parseLocaflixQrPayload } from '../pairing/qrPayloadParser.js';

describe('qrPayloadParser', () => {
  it('should format 6-digit PIN inputs into canonical XXX-XXX form', () => {
    expect(formatPairingCode('842')).toBe('842');
    expect(formatPairingCode('842910')).toBe('842-910');
    expect(formatPairingCode('84-29-1099')).toBe('842-910');
  });

  it('should parse valid locaflix://pair QR deep links with and without server query param', () => {
    expect(parseLocaflixQrPayload('locaflix://pair?code=842910')).toEqual({
      userCode: '842-910',
      serverUrl: null,
    });

    expect(
      parseLocaflixQrPayload('locaflix://pair?code=731-409&server=http%3A%2F%2F192.168.1.50%3A8080%2F'),
    ).toEqual({
      userCode: '731-409',
      serverUrl: 'http://192.168.1.50:8080',
    });
  });

  it('should parse bare 6-digit PIN strings cleanly', () => {
    expect(parseLocaflixQrPayload('123456')).toEqual({
      userCode: '123-456',
      serverUrl: null,
    });
    expect(parseLocaflixQrPayload(' 123-456 ')).toEqual({
      userCode: '123-456',
      serverUrl: null,
    });
  });

  it('should reject non-locaflix schemes, malformed codes, and non-string inputs', () => {
    expect(parseLocaflixQrPayload('https://evil.example/pair?code=123456')).toBeNull();
    expect(parseLocaflixQrPayload('javascript:alert(1)')).toBeNull();
    expect(parseLocaflixQrPayload('locaflix://other?code=123456')).toBeNull();
    expect(parseLocaflixQrPayload('locaflix://pair?code=12345')).toBeNull();
    expect(parseLocaflixQrPayload('123-45')).toBeNull();
    expect(parseLocaflixQrPayload('')).toBeNull();
    expect(parseLocaflixQrPayload(null)).toBeNull();
    expect(parseLocaflixQrPayload(123456)).toBeNull();
  });
});
