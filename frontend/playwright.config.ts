import { defineConfig } from '@playwright/test';

const baseURL = process.env['E2E_BASE_URL'];
if (!baseURL || !/^http:\/\/127\.0\.0\.1:\d+$/.test(baseURL)) {
  throw new Error('Use npm run e2e to create an isolated local environment.');
}

export default defineConfig({
  testDir: './e2e', testMatch: '**/*.e2e.ts',
  fullyParallel: false, workers: 1, retries: 0, forbidOnly: !!process.env['CI'],
  timeout: 120_000, expect: { timeout: 15_000 },
  reporter: [['list'], ['junit', { outputFile: 'test-results/e2e.xml' }]],
  outputDir: 'test-results',
  use: {
    baseURL, browserName: 'chromium', viewport: { width: 1440, height: 1000 },
    // Traces/HAR/video can expose Authorization, login bodies and credentials.
    trace: 'off', video: 'off', screenshot: 'only-on-failure',
  },
});
