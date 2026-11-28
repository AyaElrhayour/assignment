import { useEffect, useRef, useState } from "react";
import type { FieldDef, FieldResult, JsonValue, ReviewAction, ReviewEntry } from "../api/types";
import { fieldRisk } from "../lib/risk";
import { FieldControl } from "./FieldControl";
import { FieldEditor } from "./FieldEditor";
import { StatusBadge } from "./StatusBadge";

export type OnReview = (action: ReviewAction | "clear", value?: JsonValue) => Promise<void>;

interface Props {
  field: FieldDef;
  result: FieldResult | undefined;
  selected: boolean;
  onSelect: (fieldId: string) => void;
  review?: ReviewEntry;
  onReview?: OnReview;
}

const DECISION_LABELS: Record<ReviewAction, string> = { accept: "Accepted", reject: "Rejected", edit: "Edited" };

export function FieldRow({ field, result, selected, onSelect, review, onReview }: Props) {
  const ref = useRef<HTMLDivElement>(null);
  const [editing, setEditing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const quotes = result?.provenance?.length ?? 0;
  const edited = review?.action === "edit";

  useEffect(() => {
    const row = ref.current;
    if (selected && row && typeof row.scrollIntoView === "function") {
      row.scrollIntoView({ block: "nearest" });
    }
  }, [selected]);

  async function act(action: ReviewAction | "clear", value?: JsonValue) {
    if (!onReview) {
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await onReview(action, value);
      setEditing(false);
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setBusy(false);
    }
  }

  const shown: FieldResult | undefined = edited
    ? { status: "extracted", value: review.value ?? null, confidence: "high", provenance: [] }
    : result;
  const modelValue =
    result?.status === "extracted"
      ? JSON.stringify(result.value).replace(/^"|"$/g, "")
      : result?.status === "conflict"
        ? "conflicting values"
        : "not stated";

  return (
    <div
      ref={ref}
      className="field-row"
      data-testid="field-row"
      data-field={field.id}
      data-risk={fieldRisk(result)}
      data-review={review?.action}
      data-selected={selected || undefined}
      onClick={() => onSelect(field.id)}
    >
      <button type="button" className="field-head" aria-pressed={selected}>
        <span className="field-label">{field.label}</span>
        <span className="field-marks">
          {review && <span className="decision" data-decision={review.action}>{DECISION_LABELS[review.action]}</span>}
          <StatusBadge result={result} />
        </span>
      </button>
      {editing ? (
        <FieldEditor
          field={field}
          initial={edited ? review.value : result?.status === "extracted" ? result.value : undefined}
          onSave={(value) => act("edit", value)}
          onCancel={() => {
            setEditing(false);
            setError(null);
          }}
          error={error}
          busy={busy}
        />
      ) : (
        <>
          <div className="field-body">
            <FieldControl field={field} result={shown} />
            {quotes > 1 && <span className="field-quotes">{quotes} quotes</span>}
          </div>
          {edited && <p className="field-model">Model: {modelValue}</p>}
        </>
      )}
      {result?.note && <p className="field-note">{result.note}</p>}
      {selected && quotes === 0 && <p className="field-noquote">Nothing in the document is quoted for this field.</p>}
      {onReview && !editing && (
        <div className="review-actions" onClick={(e) => e.stopPropagation()}>
          {review ? (
            <button type="button" className="button-quiet" disabled={busy} onClick={() => act("clear")}>
              Undo
            </button>
          ) : (
            <>
              <button type="button" className="button-quiet" disabled={busy} onClick={() => act("accept")}>
                Accept
              </button>
              <button type="button" className="button-quiet" disabled={busy} onClick={() => act("reject")}>
                Reject
              </button>
            </>
          )}
          <button type="button" className="button-quiet" disabled={busy} onClick={() => setEditing(true)}>
            Edit
          </button>
          {error && (
            <span className="field-error" role="alert">
              {error}
            </span>
          )}
        </div>
      )}
    </div>
  );
}
