import type { Catalog, DocumentDetail, DuplicateGroup } from "../api/types";
import { compareField, displayValue, type Comparison } from "../lib/compareValues";
import { fieldGroups } from "../lib/fieldOrder";
import { DocumentText } from "./DocumentText";

interface Props {
  catalog: Catalog;
  a: DocumentDetail;
  b: DocumentDetail;
  group: DuplicateGroup | undefined;
}

const LABELS: Record<Comparison, string> = { match: "Match", differ: "Differs", missing: "Not in both" };

export function CompareView({ catalog, a, b, group }: Props) {
  const caseA = a.extraction.cases[0];
  const caseB = b.extraction.cases[0];
  const rows = fieldGroups(catalog, () => true).flatMap((g) =>
    g.fields.map((f) => {
      const ra = caseA?.fields[f.id];
      const rb = caseB?.fields[f.id];
      return { field: f, section: g.label, ra, rb, comparison: compareField(ra, rb) };
    }),
  );
  const count = (c: Comparison) => rows.filter((r) => r.comparison === c).length;

  return (
    <div className="compare">
      <header className="compare-header">
        <h2>
          {a.id} and {b.id}: possible duplicate
        </h2>
        {group?.confidence && <span className="flag">confidence {group.confidence}</span>}
        {group?.reason && <p className="compare-reason">{group.reason}</p>}
        <p className="compare-summary">
          {count("match")} match · {count("differ")} differ · {count("missing")} not in both
        </p>
      </header>
      <div className="compare-texts">
        {[a, b].map((d) => (
          <section key={d.id} className="compare-text" aria-label={d.title}>
            <h3>
              {d.title} <span className="doc-id">{d.id}</span>
            </h3>
            <DocumentText text={d.text} spans={[]} activeKey={null} />
          </section>
        ))}
      </div>
      <table className="compare-table">
        <thead>
          <tr>
            <th scope="col">Field</th>
            <th scope="col">{a.id}</th>
            <th scope="col">{b.id}</th>
            <th scope="col">Result</th>
          </tr>
        </thead>
        <tbody>
          {rows.map(({ field, ra, rb, comparison }) => (
            <tr key={field.id} data-field={field.id} data-compare={comparison}>
              <th scope="row">{field.label}</th>
              <td>{displayValue(field, ra)}</td>
              <td>{displayValue(field, rb)}</td>
              <td className="compare-result">{LABELS[comparison]}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
