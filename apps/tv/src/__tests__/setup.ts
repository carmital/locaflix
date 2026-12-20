import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';
import { resetMockAsyncStorage } from './mocks/asyncStorageMock.js';
import { resetMockTvEventHandlers } from './mocks/reactNativeTvMock.js';

afterEach(() => {
  cleanup();
  resetMockAsyncStorage();
  resetMockTvEventHandlers();
});
