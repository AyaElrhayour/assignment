import type { FieldDef, FieldResult, JsonValue } from "../api/types";

interface Props {
  field: FieldDef;
  result: FieldResult | undefined;
}

/**
 * Shows a value with the control its catalog type calls for, read-only; FieldEditor edits. A date also shows its
 * ISO value, because the browser renders date inputs in the local day/month order.
 */
export function FieldControl({ field, result }: Props) {
  if (result?.status !== "extracted") {
    return (
      <span className="control-empty">{result?.status === "conflict" ? "Conflicting values" : "Not stated"}</span>
    );
  }
  const value = result.value;
  switch (field.type) {
    case "coded":
      return (
        <select className="control" aria-label={field.label} value={typeof value === "string" ? value : ""} disabled>
          <option value="">—</option>
          {(field.options ?? []).map((o) => (
            <option key={o.code} value={o.code}>
              {o.label}
            </option>
          ))}
        </select>
      );
    case "coded_multi": {
      const chosen = new Set(Array.isArray(value) ? value.map(String) : []);
      return (
        <div className="chips" role="group" aria-label={field.label}>
          {(field.options ?? []).map((o) => (
            <button key={o.code} type="button" className="chip" aria-pressed={chosen.has(o.code)} disabled>
              {o.label}
            </button>
          ))}
        </div>
      );
    }
    case "string_list":
      if (Array.isArray(value) && value.length === 0) {
        return <span className="control-empty">None</span>;
      }
      return (
        <ul className="tags" aria-label={field.label}>
          {(Array.isArray(value) ? value : []).map((item, i) => (
            <li key={i} className="tag">
              {String(item)}
            </li>
          ))}
        </ul>
      );
    case "date":
      return (
        <span className="control-date">
          <input className="control" type="date" aria-label={field.label} value={text(value)} readOnly tabIndex={-1} />
          {typeof value === "string" && <time dateTime={value}>{value}</time>}
        </span>
      );
    case "integer":
    case "number":
      return (
        <input
          className="control control-number"
          type="number"
          step={field.type === "integer" ? 1 : "any"}
          aria-label={field.label}
          value={text(value)}
          readOnly
          tabIndex={-1}
        />
      );
    case "string":
      return (
        <input className="control" type="text" aria-label={field.label} value={text(value)} readOnly tabIndex={-1} />
      );
  }
}

function text(value: JsonValue | undefined): string {
  return value === undefined || value === null ? "" : String(value);
}
