import { defineConfig, devices } from '@playwright/test'

// Ports of their own, so a run never reuses the development servers. A fresh backend also means fresh rate limit
// buckets, which matters because registration allows only a few accounts per address an hour
const API_PORT = 18080
const APP_PORT = 15173
const APP_URL = `http://localhost:${APP_PORT}`

export default defineConfig({
  testDir: './tests',
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  // No retries: a test that passes on the second try is a bug to fix, not to hide
  retries: 0,
  reporter: process.env.CI ? [['github'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: APP_URL,
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: [
    {
      // The application against a throwaway PostgreSQL container, so every run starts from an empty database
      command: './mvnw --batch-mode --quiet spring-boot:test-run',
      cwd: '../backend',
      url: `http://localhost:${API_PORT}/api/auth/csrf`,
      env: {
        SERVER_PORT: String(API_PORT),
        SESSION_COOKIE_SECURE: 'false',
        APP_SEED_ENABLED: 'false',
        // Every test signs up its own users, all from this machine. Overrides app.rate-limits.registrations-per-ip-per-hour
        APP_RATELIMITS_REGISTRATIONSPERIPPERHOUR: '100',
      },
      timeout: 180_000,
      reuseExistingServer: false,
    },
    {
      command: `npm run dev -- --port ${APP_PORT} --strictPort`,
      cwd: '../frontend',
      url: APP_URL,
      env: { API_PROXY_TARGET: `http://localhost:${API_PORT}` },
      reuseExistingServer: false,
    },
  ],
})
