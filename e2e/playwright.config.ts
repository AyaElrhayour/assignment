import { defineConfig } from "@playwright/test";
import { PORTS, REPO, REVIEW_DIR } from "./support/paths.js";

const KEY_VARIABLES = ["ANTHROPIC_API_KEY", "GEMINI_API_KEY"];

function cleanEnv(extra: Record<string, string>): Record<string, string> {
  const env: Record<string, string> = {};
  for (const [name, value] of Object.entries(process.env)) {
    if (value !== undefined && !KEY_VARIABLES.includes(name)) env[name] = value;
  }
  return { ...env, ...extra };
}

function api(port: number, extra: Record<string, string>) {
  return {
    command: `java -jar ${REPO}/backend/target/case-intake.jar`,
    cwd: `${REPO}/backend`,
    env: cleanEnv({ SERVER_PORT: String(port), ...extra }),
    url: `http://localhost:${port}/api/catalog`,
    reuseExistingServer: false,
    timeout: 120_000,
  };
}

function ui(port: number, apiPort: number) {
  return {
    command: `npm run dev -- --port ${port} --strictPort --bypass-lock`,
    cwd: `${REPO}/frontend`,
    env: cleanEnv({ CASEINTAKE_API_URL: `http://localhost:${apiPort}` }),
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
  ],
});
