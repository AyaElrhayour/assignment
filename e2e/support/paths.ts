import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

export const REPO = resolve(dirname(fileURLToPath(import.meta.url)), "..", "..");
export const TMP = join(REPO, "e2e", ".tmp");

export const PORTS = { api: 18080, ui: 15173, probeApi: 18081, probeUi: 15174 } as const;

export const REVIEW_DIR = join(TMP, "review");
export const PROBE_DIR = join(TMP, "probe");
export const PROBE_CATALOG = join(PROBE_DIR, "catalog.json");
export const PROBE_OUT = join(PROBE_DIR, "out");
export const PROBE_REVIEW = join(PROBE_DIR, "review");

export const BASE_CATALOG = process.env.E2E_CATALOG
  ? resolve(process.env.E2E_CATALOG)
  : join(REPO, "catalog", "field_catalog.json");
export const OUT_DIR = process.env.E2E_OUT ? resolve(process.env.E2E_OUT) : join(REPO, "out");
