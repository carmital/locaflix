import { resolve } from 'node:path';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: {
      '@locaflix/core-sdk': resolve(__dirname, '../../packages/core-sdk/src/index.ts'),
      'react-native': resolve(__dirname, './src/__tests__/mocks/reactNativeTvMock.tsx'),
      'react-native-video': resolve(__dirname, './src/__tests__/mocks/reactNativeVideoMock.tsx'),
      '@react-native-async-storage/async-storage': resolve(
        __dirname,
        './src/__tests__/mocks/asyncStorageMock.ts',
      ),
      'react-native-zeroconf': resolve(__dirname, './src/__tests__/mocks/zeroconfMock.ts'),
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/__tests__/setup.ts'],
    globals: false,
    clearMocks: true,
    restoreMocks: true,
  },
});
