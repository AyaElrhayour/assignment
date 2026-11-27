import type { CaseOutput, FieldResult } from "../api/types";

export type Risk = "conflict" | "unknown" | "low" | "medium" | "high";

export const RISK_ORDER: readonly Risk[] = ["conflict", "unknown", "low", "medium", "high"];

export function risk(field: FieldResult): Risk {
  if (field.status === "conflict" || field.status === "unknown") {
    return field.status;
  }
  return field.confidence ?? "low";
}

export function riskCounts(c: CaseOutput): Record<Risk, number> {
  const counts: Record<Risk, number> = { conflict: 0, unknown: 0, low: 0, medium: 0, high: 0 };
  for (const field of Object.values(c.fields)) {
    counts[risk(field)]++;
  }
  return counts;
}

/** A catalog field the output does not hold is as risky as an unknown one. */
export function fieldRisk(field: FieldResult | undefined): Risk {
  return field ? risk(field) : "unknown";
}

export function catalogRiskCounts(fieldIds: string[], c: CaseOutput): Record<Risk, number> {
  const counts: Record<Risk, number> = { conflict: 0, unknown: 0, low: 0, medium: 0, high: 0 };
  for (const id of fieldIds) {
    counts[fieldRisk(c.fields[id])]++;
  }
  return counts;
}
