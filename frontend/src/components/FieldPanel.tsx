import type { Catalog, CaseOutput, ReviewEntry } from "../api/types";
import { fieldGroups, riskFilter } from "../lib/fieldOrder";
import type { Risk } from "../lib/risk";
import { FieldRow, type OnReview } from "./FieldRow";

interface Props {
  catalog: Catalog;
  caseOutput: CaseOutput;
  selectedFieldId: string | null;
  onSelectField: (fieldId: string) => void;
  filter?: Risk | null;
  review?: Record<string, ReviewEntry>;
  onReview?: (fieldId: string, ...args: Parameters<OnReview>) => Promise<void>;
}

export function FieldPanel({
  catalog,
  caseOutput,
  selectedFieldId,
  onSelectField,
  filter = null,
  review = {},
  onReview,
}: Props) {
  const visible = riskFilter(caseOutput, filter);
  return (
    <div className="field-panel">
      {fieldGroups(catalog, visible).map(({ id, label, fields }) => (
        <section key={id} className="field-section" aria-labelledby={`section-${id}`}>
          <h3 id={`section-${id}`} className="section-title">
            {label}
          </h3>
          {fields.map((f) => (
            <FieldRow
              key={f.id}
              field={f}
              result={caseOutput.fields[f.id]}
              selected={f.id === selectedFieldId}
              onSelect={onSelectField}
              review={review[f.id]}
              onReview={onReview && ((action, value) => onReview(f.id, action, value))}
            />
          ))}
        </section>
      ))}
    </div>
  );
}
