import { defineConfig, devices } from '@playwright/test';
import os from 'node:os';
import path from 'node:path';

export const PORT = 18090;
export const ADMIN_PASSWORD = 'e2e-admin';

export default defineConfig({
  testDir: 'tests',
  // All tests share one server and reset its data, so they run one after the other.
  workers: 1,
  fullyParallel: false,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? 'github' : 'list',
  use: {
    baseURL: `http://localhost:${PORT}`,
    trace: 'retain-on-failure',
  },
  projects: [
    { name: 'desktop', use: { ...devices['Desktop Chrome'] } },
    { name: 'mobile', use: { ...devices['Pixel 7'] } },
  ],
  webServer: {
    // In CI a step before builds the jar, so that build errors show in the log.
    command: `${process.env.CI ? '' : 'mvn -q -f ../pom.xml -DskipTests package && '}java -jar ../target/groupselection-0.0.1-SNAPSHOT.jar`,
    url: `http://localhost:${PORT}/api/event`,
    env: {
      PORT: String(PORT),
      ADMIN_PASSWORD,
      DATA_FILE: path.join(os.tmpdir(), 'groupbuilder-e2e.json'),
    },
    timeout: 240_000,
    reuseExistingServer: false,
  },
});
