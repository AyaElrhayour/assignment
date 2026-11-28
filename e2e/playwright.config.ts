import { defineConfig } from "@playwright/test";
import { PORTS, PROBE_CATALOG, PROBE_OUT, PROBE_REVIEW, REPO, REVIEW_DIR } from "./support/paths.js";

// Playwright merges process.env into every webServer env, so omitting the keys from `env` would not remove them.
for (const name of ["ANTHROPIC_API_KEY", "GEMINI_API_KEY"]) delete process.env[name];

function api(port: number, extra: Record<string, string>) {
  return {
    command: `java -jar ${REPO}/backend/target/case-intake.jar`,
    cwd: `${REPO}/backend`,
    env: { SERVER_PORT: String(port), ...extra },
    url: `http://localhost:${port}/api/catalog`,
    reuseExistingServer: false,
    timeout: 120_000,
  };
}

function ui(port: number, apiPort: number) {
  return {
    command: `npm run dev -- --port ${port} --strictPort --bypass-lock`,
    cwd: `${REPO}/frontend`,
    env: { CASEINTAKE_API_URL: `http://localhost:${apiPort}` },
    url: `http://localhost:${port}`,
    reuseExistingServer: false,
    timeout: 120_000,
  };
}

export default defineConfig({
  testDir: "tests",
  fullyParallel: false,
  workers: process.env.CI ? 1 : undefined,
  retries: process.env.CI ? 1 : 0,
  failOnFlakyTests: !!process.env.CI,
  reporter: [["list"], ["html", { open: "never" }]],
  use: {
    channel: "chrome",
    trace: "on-first-retry",
    screenshot: "only-on-failure",
  },
  projects: [
    {
      name: "review-app",
      testIgnore: /catalog-change/,
      use: { baseURL: `http://localhost:${PORTS.ui}` },
    },
    {
      name: "catalog-change",
      testMatch: /catalog-change\.spec\.ts/,
      use: { baseURL: `http://localhost:${PORTS.probeUi}` },
    },
  ],
  webServer: [
    api(PORTS.api, { CASEINTAKE_PATHS_REVIEW: REVIEW_DIR }),
    ui(PORTS.ui, PORTS.api),
    api(PORTS.probeApi, {
      CASEINTAKE_PATHS_CATALOG: PROBE_CATALOG,
      CASEINTAKE_PATHS_OUT: PROBE_OUT,
      CASEINTAKE_PATHS_REVIEW: PROBE_REVIEW,
    }),
    ui(PORTS.probeUi, PORTS.probeApi),
  ],
});
