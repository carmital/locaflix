import type { ZeroconfService } from 'react-native-zeroconf';

export default class MockZeroconf {
  public scan(): void {}
  public stop(): void {}
  public on(_event: string, _listener: (arg?: ZeroconfService | Error) => void): void {}
  public removeAllListeners(): void {}
}
