import type { KeyboardEvent } from "react";
import type { CaseOutput } from "../api/types";
import { catalogRiskCounts } from "../lib/risk";

interface Props {
  cases: CaseOutput[];
  fieldIds: string[];
  selectedIndex: number;
  onSelect: (index: number) => void;
}

export function CaseTabs({ cases, fieldIds, selectedIndex, onSelect }: Props) {
  if (cases.length < 2) {
    return null;
  }
  const position = Math.max(0, cases.findIndex((c) => c.case_index === selectedIndex));

  function onKeyDown(e: KeyboardEvent) {
    const step = e.key === "ArrowRight" ? 1 : e.key === "ArrowLeft" ? -1 : 0;
    if (step === 0) {
      return;
    }
    e.preventDefault();
    const next = cases[(position + step + cases.length) % cases.length]!;
    onSelect(next.case_index);
  }

  return (
    <div className="case-tabs" role="tablist" aria-label="Cases" onKeyDown={onKeyDown}>
      {cases.map((c) => {
        const counts = catalogRiskCounts(fieldIds, c);
        const flagged = counts.conflict + counts.unknown + counts.low;
        const selected = c.case_index === selectedIndex;
        return (
          <button
            key={c.case_index}
            type="button"
            role="tab"
            className="case-tab"
            aria-selected={selected}
            tabIndex={selected ? 0 : -1}
            ref={(el) => {
              if (selected && el && el.ownerDocument.activeElement?.getAttribute("role") === "tab") {
                el.focus();
              }
            }}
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
