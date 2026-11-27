import type { Risk } from "../lib/risk";

const LEVELS: { risk: Risk; label: string }[] = [
  { risk: "conflict", label: "Conflict" },
  { risk: "unknown", label: "Unknown" },
  { risk: "low", label: "Low" },
  { risk: "medium", label: "Medium" },
];

interface Props {
  counts: Record<Risk, number>;
  filter: Risk | null;
  onFilter: (risk: Risk | null) => void;
}

/** Risk first: the levels that need a look, each one click away from a filtered field list. */
export function RiskSummary({ counts, filter, onFilter }: Props) {
  const total = Object.values(counts).reduce((a, b) => a + b, 0);
  return (
    <div className="risk-summary" role="group" aria-label="Filter fields by risk">
      <button type="button" className="risk-filter" aria-pressed={filter === null} onClick={() => onFilter(null)}>
        All {total}
      </button>
      {LEVELS.map(({ risk, label }) => (
        <button
          key={risk}
          type="button"
          className="risk-filter"
          data-risk={risk}
          aria-pressed={filter === risk}
          disabled={counts[risk] === 0}
          onClick={() => onFilter(filter === risk ? null : risk)}
        >
          <strong>{counts[risk]}</strong> {label}
        </button>
      ))}
    </div>
  );
}
