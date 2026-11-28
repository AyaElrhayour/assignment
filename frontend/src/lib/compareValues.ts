import type { FieldDef, FieldResult, JsonValue } from "../api/types";

export type Comparison = "match" | "differ" | "missing";

/** Mirrors the backend's duplicate check: case, surrounding space, number formatting and list order do not count. */
function key(v: JsonValue | undefined): string {
  if (typeof v === "string") {
    return v.trim().toLowerCase();
  }
  if (Array.isArray(v)) {
    return JSON.stringify([...new Set(v.map(key))].sort());
  }
  return JSON.stringify(v ?? null);
}

export function sameValue(a: JsonValue | undefined, b: JsonValue | undefined): boolean {
  return key(a) === key(b);
}

export function compareField(a: FieldResult | undefined, b: FieldResult | undefined): Comparison {
  if (a?.status !== "extracted" || b?.status !== "extracted") {
    return "missing";
  }
  return sameValue(a.value, b.value) ? "match" : "differ";
}

export function displayValue(field: FieldDef, r: FieldResult | undefined): string {
  if (r?.status === "conflict") {
    return "Conflicting values";
  }
  if (r?.status !== "extracted") {
    return "Not stated";
  }
  const label = (code: JsonValue) => field.options?.find((o) => o.code === code)?.label ?? String(code);
  if (Array.isArray(r.value)) {
    return r.value.length === 0 ? "None" : r.value.map((v) => (field.options ? label(v) : String(v))).join(", ");
  }
  return field.options ? label(r.value ?? null) : String(r.value);
}
