import type { CaseOutput } from "../api/types";
import { riskCounts } from "../lib/risk";

interface Props {
  cases: CaseOutput[];
  selectedIndex: number;
  onSelect: (index: number) => void;
}

export function CaseTabs({ cases, selectedIndex, onSelect }: Props) {
  if (cases.length < 2) {
    return null;
  }
  return (
    <div className="case-tabs" role="tablist" aria-label="Cases">
      {cases.map((c) => {
        const counts = riskCounts(c);
        const flagged = counts.conflict + counts.unknown + counts.low;
        return (
          <button
            key={c.case_index}
            type="button"
            role="tab"
            className="case-tab"
            aria-selected={c.case_index === selectedIndex}
            onClick={() => onSelect(c.case_index)}
          >
            <span>{c.label}</span>
            {flagged > 0 && <span className="case-tab-count">{flagged} to check</span>}
          </button>
        );
      })}
    </div>
  );
}
