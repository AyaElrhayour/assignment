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

type Span = { fieldId: string; start: number; end: number; quote: string };

function caseSpans(docId: string, output: CaseOutput): Span[] {
  const text = loadText(docId);
  return Object.entries(output.fields).flatMap(([fieldId, result]) =>
    (result.provenance ?? []).map((p) => ({
      fieldId,
      start: p.start,
      end: p.end,
      quote: sliceCodePoints(text, p.start, p.end),
    })),
  );
}

const overlaps = (a: Span, b: Span) => a.start < b.end && b.start < a.end;

export function soleQuoteField(docId: string): { caseIndex: number; fieldId: string; quote: string } | undefined {
  for (const output of loadOutput(docId).cases) {
    const spans = caseSpans(docId, output);
    for (const [fieldId, result] of Object.entries(output.fields)) {
      if (result.provenance?.length !== 1) continue;
      const own = spans.find((s) => s.fieldId === fieldId);
      if (!own || own.quote.trim() === "") continue;
      const others = spans.filter((s) => s !== own);
      if (others.some((s) => overlaps(own, s) || s.quote.includes(own.quote))) continue;
      return { caseIndex: output.case_index, fieldId, quote: own.quote };
    }
  }
  return undefined;
}

export function overlappingPair():
  | { docId: string; caseIndex: number; a: string; b: string; quote: string }
  | undefined {
  for (const docId of outputIds()) {
    const text = loadText(docId);
    for (const output of loadOutput(docId).cases) {
      const spans = caseSpans(docId, output);
      const order = Object.keys(output.fields);
      for (const x of spans) {
        for (const y of spans) {
          if (order.indexOf(x.fieldId) >= order.indexOf(y.fieldId) || !overlaps(x, y)) continue;
          const start = Math.max(x.start, y.start);
          const end = Math.min(x.end, y.end);
          const quote = sliceCodePoints(text, start, end);
          if (quote.trim() === "") continue;
          const covering = spans.filter((s) => s.start <= start && end <= s.end);
          if (new Set(covering.map((s) => s.fieldId)).size !== 2) continue;
          const splitInside = spans.some((s) => (s.start > start && s.start < end) || (s.end > start && s.end < end));
          if (splitInside) continue;
          const repeated = spans.some((s) => s.quote.split(quote).length > (covering.includes(s) ? 2 : 1));
          if (repeated) continue;
          return { docId, caseIndex: output.case_index, a: x.fieldId, b: y.fieldId, quote };
        }
      }
    }
  }
  return undefined;
}

export function panelLabels(catalog: Catalog, fields: FieldDef[] = catalog.fields): string[] {
  return catalog.sections.flatMap((s) => fields.filter((f) => f.section === s.id)).map((f) => f.label);
}

export function populatedSections(catalog: Catalog): string[] {
  return catalog.sections.filter((s) => catalog.fields.some((f) => f.section === s.id)).map((s) => s.label);
}

export type ExtractedExample = { docId: string; caseIndex: number; field: FieldDef; value: unknown };

export function extractedExample(type: string, catalog: Catalog = loadCatalog()): ExtractedExample | null {
  const fields = catalog.fields.filter((f) => f.type === type);
  for (const docId of outputIds()) {
    for (const output of loadOutput(docId).cases) {
      for (const field of fields) {
        const result = output.fields[field.id];
        const empty = Array.isArray(result?.value) && type === "string_list" && result.value.length === 0;
        if (result?.status === "extracted" && result.value !== undefined && result.value !== "" && !empty) {
          return { docId, caseIndex: output.case_index, field, value: result.value };
        }
      }
    }
  }
  return null;
}
