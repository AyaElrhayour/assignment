import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const raw = JSON.parse(readFileSync(join(dirname(fileURLToPath(import.meta.url)), "probe-fields.json"), "utf8"));

export function probeFieldsFor(catalog) {
  const section = catalog.sections[0].id;
  return raw.map((field) => ({ ...field, section }));
}
