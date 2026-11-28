import { useState } from "react";
import type { FieldDef, JsonValue } from "../api/types";

interface Props {
  field: FieldDef;
  initial: JsonValue | undefined;
  onSave: (value: JsonValue) => void;
  onCancel: () => void;
  error?: string | null;
  busy?: boolean;
}

/** An editable control chosen from the catalog type; the server validates the value against the catalog. */
export function FieldEditor({ field, initial, onSave, onCancel, error, busy }: Props) {
  const [draft, setDraft] = useState<JsonValue>(initial ?? null);
  const label = field.label;

  function control() {
    switch (field.type) {
      case "coded":
        return (
          <select
            className="control"
            aria-label={label}
            value={typeof draft === "string" ? draft : ""}
            onChange={(e) => setDraft(e.target.value || null)}
          >
            <option value="">—</option>
            {(field.options ?? []).map((o) => (
              <option key={o.code} value={o.code}>
                {o.label}
              </option>
            ))}
          </select>
        );
      case "coded_multi": {
        const chosen = Array.isArray(draft) ? draft.map(String) : [];
        return (
          <fieldset className="choices">
            <legend className="sr-only">{label}</legend>
            {(field.options ?? []).map((o) => (
              <label key={o.code} className="choice">
                <input
                  type="checkbox"
                  checked={chosen.includes(o.code)}
                  onChange={(e) =>
                    setDraft(e.target.checked ? [...chosen, o.code] : chosen.filter((c) => c !== o.code))
                  }
                />
                {o.label}
              </label>
            ))}
          </fieldset>
        );
      }
      case "string_list":
        return (
          <textarea
            className="control"
            aria-label={label}
            rows={3}
            value={Array.isArray(draft) ? draft.map(String).join("\n") : ""}
            onChange={(e) => setDraft(e.target.value.split("\n"))}
          />
        );
      case "date":
        return (
          <input
            className="control"
            type="date"
            aria-label={label}
            value={typeof draft === "string" ? draft : ""}
            onChange={(e) => setDraft(e.target.value || null)}
          />
        );
      case "integer":
      case "number":
        return (
          <input
            className="control control-number"
            type="number"
            step={field.type === "integer" ? 1 : "any"}
            aria-label={label}
            value={typeof draft === "number" ? String(draft) : ""}
            onChange={(e) => setDraft(e.target.value === "" ? null : Number(e.target.value))}
          />
        );
      case "string":
        return (
          <input
            className="control"
            type="text"
            aria-label={label}
            value={typeof draft === "string" ? draft : ""}
            onChange={(e) => setDraft(e.target.value)}
          />
        );
    }
  }

  function value(): JsonValue {
    if (field.type === "string_list" && Array.isArray(draft)) {
      return draft.map((item) => String(item).trim()).filter((item) => item.length > 0);
    }
    return draft;
  }

  return (
    <form
      className="field-editor"
      onClick={(e) => e.stopPropagation()}
      onSubmit={(e) => {
        e.preventDefault();
        onSave(value());
      }}
    >
      {control()}
      {error && (
        <p className="field-error" role="alert">
          {error}
        </p>
      )}
      <div className="editor-actions">
        <button type="submit" className="button" disabled={busy}>
          Save
        </button>
        <button type="button" className="button-quiet" onClick={onCancel}>
          Cancel
        </button>
      </div>
    </form>
  );
}
