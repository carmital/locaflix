import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';
import { resetMockAsyncStorage } from './mocks/asyncStorageMock.js';
import { resetMockAppState } from './mocks/reactNativeMock.js';

afterEach(() => {
  cleanup();
  resetMockAsyncStorage();
  resetMockAppState();
});
