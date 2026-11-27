import { useEffect, useRef } from "react";
import type { FieldDef, FieldResult } from "../api/types";
import { fieldRisk } from "../lib/risk";
import { FieldControl } from "./FieldControl";
import { StatusBadge } from "./StatusBadge";

interface Props {
  field: FieldDef;
  result: FieldResult | undefined;
  selected: boolean;
  onSelect: (fieldId: string) => void;
}

export function FieldRow({ field, result, selected, onSelect }: Props) {
  const ref = useRef<HTMLDivElement>(null);
  const quotes = result?.provenance?.length ?? 0;

  useEffect(() => {
    const row = ref.current;
    if (selected && row && typeof row.scrollIntoView === "function") {
      row.scrollIntoView({ block: "nearest" });
    }
  }, [selected]);

  return (
    <div
      ref={ref}
      className="field-row"
      data-testid="field-row"
      data-field={field.id}
      data-risk={fieldRisk(result)}
      data-selected={selected || undefined}
      onClick={() => onSelect(field.id)}
    >
      <button type="button" className="field-head" aria-pressed={selected}>
        <span className="field-label">{field.label}</span>
        <StatusBadge result={result} />
      </button>
      <div className="field-body">
        <FieldControl field={field} result={result} />
        {quotes > 1 && <span className="field-quotes">{quotes} quotes</span>}
      </div>
      {result?.note && <p className="field-note">{result.note}</p>}
      {selected && quotes === 0 && <p className="field-noquote">Nothing in the document is quoted for this field.</p>}
    </div>
  );
}
