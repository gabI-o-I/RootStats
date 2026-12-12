import { defineConfig } from '@playwright/test'

const baseURL = process.env.ROOTSTATS_E2E_URL ?? 'https://localhost:18443'

export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  forbidOnly: Boolean(process.env.CI),
  retries: 0,
  use: {
    baseURL,
    browserName: 'chromium',
    actionTimeout: 8000,
    ignoreHTTPSErrors: new URL(baseURL).hostname === 'localhost',
    launchOptions: { executablePath: process.env.ROOTSTATS_E2E_CHROMIUM },
    trace: 'retain-on-failure',
  },
})
