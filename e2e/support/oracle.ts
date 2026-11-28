import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { BASE_CATALOG, OUT_DIR, REPO } from "./paths.js";

export type Risk = "conflict" | "unknown" | "low" | "medium" | "high";

export type FieldDef = {
  id: string;
  label: string;
  section: string;
  type: string;
  options?: { code: string; label: string }[];
  validation?: { pattern?: string; min?: number; max?: number };
};
export type Catalog = { sections: { id: string; label: string }[]; fields: FieldDef[] };

export type Provenance = { quote: string; start: number; end: number };
export type FieldResult = {
  status: "extracted" | "unknown" | "conflict";
  value?: unknown;
  confidence?: "low" | "medium" | "high";
  provenance?: Provenance[];
  note?: string;
};
export type CaseOutput = { case_index: number; label: string; fields: Record<string, FieldResult> };
export type DocumentOutput = {
  document_id: string;
  flags: string[];
  cases: CaseOutput[];
};

export const STATUS_TEXT: Record<Risk, string> = {
  conflict: "Conflict",
  unknown: "Unknown",
  low: "Low",
  medium: "Medium",
  high: "High",
};

export function loadCatalog(path: string = BASE_CATALOG): Catalog {
  return JSON.parse(readFileSync(path, "utf8")) as Catalog;
}

export function outputIds(outDir: string = OUT_DIR): string[] {
  return readdirSync(outDir)
    .filter((name) => name.endsWith(".json") && name !== "duplicates.json")
    .map((name) => name.replace(/\.json$/, ""))
    .sort();
}

export function loadOutput(id: string, outDir: string = OUT_DIR): DocumentOutput {
  return JSON.parse(readFileSync(join(outDir, `${id}.json`), "utf8")) as DocumentOutput;
}

export function loadText(id: string): string {
  const documents = join(REPO, "documents");
  for (const dir of [documents, join(documents, "stretch")]) {
    try {
      return readFileSync(join(dir, `${id}.txt`), "utf8");
    } catch {
      continue;
    }
  }
  throw new Error(`no ${id}.txt under ${documents}`);
}

export function sliceCodePoints(text: string, start: number, end: number): string {
  return Array.from(text).slice(start, end).join("");
}

export function riskOf(result: FieldResult | undefined): Risk {
  if (!result || result.status === "unknown") return "unknown";
  if (result.status === "conflict") return "conflict";
  return result.confidence ?? "low";
}

export function riskCounts(catalog: Catalog, output: CaseOutput): Record<Risk, number> {
  const counts: Record<Risk, number> = { conflict: 0, unknown: 0, low: 0, medium: 0, high: 0 };
  for (const field of catalog.fields) counts[riskOf(output.fields[field.id])]++;
  return counts;
}
