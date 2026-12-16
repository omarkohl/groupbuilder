import { defineConfig, devices } from '@playwright/test';
import base from './playwright.config';

// Makes the screenshots in docs/images ("make screenshots"). Uses the same server as the e2e tests.
export default defineConfig({
  ...base,
  testDir: 'screenshots',
  retries: 0,
  reporter: 'list',
  projects: [{ name: 'screenshots', use: { ...devices['Desktop Chrome'], locale: 'en-US' } }],
});
