import type { Catalog, CaseOutput, FieldDef, ReviewEntry } from "../api/types";
import { fieldRisk, type Risk } from "../lib/risk";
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
  const visible = (f: FieldDef) => filter === null || fieldRisk(caseOutput.fields[f.id]) === filter;
  return (
    <div className="field-panel">
      {groups(catalog, visible).map(({ id, label, fields }) => (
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

/** Catalog sections in catalog order; a field naming an undeclared section gets a group of its own at the end. */
function groups(
  catalog: Catalog,
  visible: (f: FieldDef) => boolean,
): { id: string; label: string; fields: FieldDef[] }[] {
  const declared = catalog.sections.map((s) => ({ id: s.id, label: s.label, fields: [] as FieldDef[] }));
  const byId = new Map(declared.map((group) => [group.id, group]));
  for (const f of catalog.fields.filter(visible)) {
    let group = byId.get(f.section);
    if (!group) {
      group = { id: f.section, label: f.section, fields: [] };
      byId.set(f.section, group);
      declared.push(group);
    }
    group.fields.push(f);
  }
  return declared.filter((group) => group.fields.length > 0);
}
