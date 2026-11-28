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

export const STATUS_TEXT: Record<Risk | "missing", string> = {
  conflict: "Conflict",
  unknown: "Unknown",
  low: "Low",
  medium: "Medium",
  high: "High",
  missing: "Not in output",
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

export function firstOutputId(predicate: (output: DocumentOutput) => boolean = () => true, outDir: string = OUT_DIR): string {
  const id = outputIds(outDir).find((candidate) => predicate(loadOutput(candidate, outDir)));
  if (!id) throw new Error(`no document in ${outDir} matches`);
  return id;
}

export function distinctDocumentsWithCases(count: number): string[] {
  const ids = outputIds().filter((id) => loadOutput(id).cases.length > 0);
  if (ids.length < count) throw new Error(`need ${count} documents with a case in out/, found ${ids.length}`);
  return ids.slice(0, count);
}

export function statusText(result: FieldResult | undefined): string {
  return result ? STATUS_TEXT[riskOf(result)] : STATUS_TEXT.missing;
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

export type DuplicateGroupOutput = { document_ids: string[]; confidence?: string; reason?: string };

export function duplicateGroups(outDir: string = OUT_DIR): DuplicateGroupOutput[] {
  const file = JSON.parse(readFileSync(join(outDir, "duplicates.json"), "utf8")) as { groups: DuplicateGroupOutput[] };
  return file.groups;
}

export type Comparison = "Match" | "Differs" | "Not in both";

function normalise(value: unknown): unknown {
  if (typeof value === "string") return value.trim().toLowerCase();
  if (Array.isArray(value)) {
    const members = new Set(value.map((v) => JSON.stringify(normalise(v))));
    return [...members].sort();
  }
  return value;
}

export function compareResult(a?: FieldResult, b?: FieldResult): Comparison {
  if (a?.status !== "extracted" || b?.status !== "extracted") return "Not in both";
  return JSON.stringify(normalise(a.value)) === JSON.stringify(normalise(b.value)) ? "Match" : "Differs";
}

export function bestCasePair(
  catalog: Catalog,
  a: DocumentOutput,
  b: DocumentOutput,
): { a?: CaseOutput; b?: CaseOutput } {
  let best = { a: a.cases[0], b: b.cases[0] };
  let most = -1;
  for (const ca of a.cases) {
    for (const cb of b.cases) {
      const matches = catalog.fields.filter((f) => compareResult(ca.fields[f.id], cb.fields[f.id]) === "Match").length;
      if (matches > most) {
        most = matches;
        best = { a: ca, b: cb };
      }
    }
  }
  return best;
}

export function markedSegments(text: string, c: CaseOutput): string[] {
  const chars = Array.from(text);
  const spans = Object.entries(c.fields).flatMap(([fieldId, r]) =>
    (r.provenance ?? []).map((p) => ({ fieldId, start: p.start, end: p.end })).filter((s) => s.end > s.start),
  );
  const cuts = [...new Set([0, chars.length, ...spans.flatMap((s) => [s.start, s.end])])]
    .filter((n) => n >= 0 && n <= chars.length)
    .sort((x, y) => x - y);
  const pieces: { text: string; keys: string }[] = [];
  for (let i = 0; i + 1 < cuts.length; i++) {
    const from = cuts[i]!;
    const to = cuts[i + 1]!;
    const keys = [...new Set(spans.filter((s) => s.start <= from && to <= s.end).map((s) => s.fieldId))].join("\u0000");
    const piece = chars.slice(from, to).join("");
    const last = pieces[pieces.length - 1];
    if (last && last.keys === keys) last.text += piece;
    else pieces.push({ text: piece, keys });
  }
  return pieces.filter((p) => p.keys !== "").map((p) => p.text);
}
