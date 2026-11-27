import type { FieldResult } from "../api/types";
import { risk, type Risk } from "../lib/risk";

const LABELS: Record<Risk | "missing", string> = {
  conflict: "Conflict",
  unknown: "Unknown",
  low: "Low",
  medium: "Medium",
  high: "High",
  missing: "Not in output",
};

export function StatusBadge({ result }: { result: FieldResult | undefined }) {
  const level = result ? risk(result) : "missing";
  return (
    <span className="badge" data-risk={level}>
      <span className="badge-icon" aria-hidden="true" />
      <span>{LABELS[level]}</span>
    </span>
  );
}
