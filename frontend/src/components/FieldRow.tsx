import type { FieldDef, FieldResult } from "../api/types";
import { FieldControl } from "./FieldControl";
import { StatusBadge } from "./StatusBadge";

interface Props {
  field: FieldDef;
  result: FieldResult | undefined;
  selected: boolean;
  onSelect: (fieldId: string) => void;
}

export function FieldRow({ field, result, selected, onSelect }: Props) {
  const quotes = result?.provenance?.length ?? 0;
  return (
    <div className="field-row" data-testid="field-row" data-field={field.id} data-selected={selected || undefined}>
      <button type="button" className="field-head" aria-pressed={selected} onClick={() => onSelect(field.id)}>
        <span className="field-label">{field.label}</span>
        <StatusBadge result={result} />
      </button>
      <div className="field-body">
        <FieldControl field={field} result={result} />
        {quotes > 1 && <span className="field-quotes">{quotes} quotes</span>}
      </div>
      {result?.note && <p className="field-note">{result.note}</p>}
    </div>
  );
}
