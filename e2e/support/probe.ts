import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { loadCatalog, type FieldDef } from "./oracle.js";

const raw = JSON.parse(
  readFileSync(join(dirname(fileURLToPath(import.meta.url)), "probe-fields.json"), "utf8"),
) as Omit<FieldDef, "section">[];

export const PROBE_FIELDS: FieldDef[] = raw.map((field) => ({
  ...field,
  section: loadCatalog().sections[0]!.id,
}));
