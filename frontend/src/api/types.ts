export type FieldType = "string" | "integer" | "number" | "date" | "coded" | "coded_multi" | "string_list";

export interface OptionDef {
  code: string;
  label: string;
}

export interface Validation {
  pattern?: string;
  min?: number;
  max?: number;
}

export interface FieldDef {
  id: string;
  label: string;
  section: string;
  type: FieldType;
  options?: OptionDef[];
  validation?: Validation;
  guidance?: string;
}

export interface SectionDef {
  id: string;
  label: string;
}

export interface Catalog {
  catalog_version: string;
  description?: string;
  sections: SectionDef[];
  fields: FieldDef[];
}

export type Status = "extracted" | "unknown" | "conflict";
export type Confidence = "high" | "medium" | "low";
export type JsonValue = string | number | boolean | null | JsonValue[] | { [key: string]: JsonValue };

export interface Provenance {
  quote: string;
  start: number;
  end: number;
}

export interface FieldResult {
  status: Status;
  value?: JsonValue;
  confidence?: Confidence;
  provenance?: Provenance[];
  note?: string;
}

export interface CaseOutput {
  case_index: number;
  label: string;
  fields: Record<string, FieldResult>;
}

export interface Extraction {
  document_id: string;
  catalog_version: string;
  model: string;
  flags: string[];
  cases: CaseOutput[];
}

export interface Progress {
  reviewed: number;
  total: number;
}

export interface DocumentSummary {
  id: string;
  title: string;
  caseCount: number;
  flags: string[];
  progress: Progress;
}

export type ReviewAction = "accept" | "reject" | "edit";

export interface ReviewEntry {
  action: ReviewAction;
  value?: JsonValue;
  at: string;
}

export interface ReviewRequest {
  action: ReviewAction | "clear";
  value?: JsonValue;
}

/** Reviewer decisions keyed by case index, then field id. */
export type Review = Record<string, Record<string, ReviewEntry>>;

export interface DocumentDetail {
  id: string;
  title: string;
  text: string;
  extraction: Extraction;
  review: Review;
}

export interface DuplicateGroup {
  document_ids: string[];
  confidence?: Confidence;
  reason?: string;
}

export interface Duplicates {
  groups: DuplicateGroup[];
}
