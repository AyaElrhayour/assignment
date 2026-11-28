import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { ApiError, api as defaultApi, type Api } from "./api/client";
import type {
  Catalog,
  DocumentDetail,
  DocumentSummary,
  DuplicateGroup,
  JsonValue,
  ReviewAction,
} from "./api/types";
import { CaseTabs } from "./components/CaseTabs";
import { CompareView } from "./components/CompareView";
import { DocumentList } from "./components/DocumentList";
import { DocumentText } from "./components/DocumentText";
import { DuplicateList } from "./components/DuplicateList";
import { FieldPanel } from "./components/FieldPanel";
import { RiskSummary } from "./components/RiskSummary";
import { Shortcuts } from "./components/Shortcuts";
import { ErrorState, InjectionWarning, Loading, NoCases } from "./components/StateViews";
import { visibleFieldIds } from "./lib/fieldOrder";
import type { KeyedSpan } from "./lib/highlight";
import { catalogRiskCounts, type Risk } from "./lib/risk";
import { parseHash, toHash, type Selection } from "./lib/selection";

type Pane = "list" | "text" | "fields";
const PANES: { id: Pane; label: string }[] = [
  { id: "list", label: "Documents" },
  { id: "text", label: "Text" },
  { id: "fields", label: "Fields" },
];

type Load<T> = { state: "loading" } | { state: "error"; message: string } | { state: "ready"; data: T };

const NARROW = "(max-width: 899px)";

function message(e: unknown): string {
  if (e instanceof ApiError && (e.status === 0 || e.status >= 502)) {
    return "The API is not running or cannot be reached. Start it with ./start.sh and try again.";
  }
  return e instanceof Error ? e.message : String(e);
}

function isNarrow(): boolean {
  return window.matchMedia?.(NARROW).matches ?? false;
}

export function App({ api = defaultApi }: { api?: Api }) {
  const [base, setBase] = useState<
    Load<{ catalog: Catalog; documents: DocumentSummary[]; duplicates: DuplicateGroup[]; duplicatesError: string | null }>
  >({ state: "loading" });
  const [comparison, setComparison] = useState<Load<[DocumentDetail, DocumentDetail]> | null>(null);
  const [compareAttempt, setCompareAttempt] = useState(0);
  const [baseAttempt, setBaseAttempt] = useState(0);
  const [detail, setDetail] = useState<Load<DocumentDetail> | null>(null);
  const [detailAttempt, setDetailAttempt] = useState(0);
  const [selection, setSelection] = useState<Selection>(() => parseHash(window.location.hash));
  const [filter, setFilter] = useState<Risk | null>(null);
  const [showShortcuts, setShowShortcuts] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [pane, setPane] = useState<Pane>(() => (parseHash(window.location.hash).docId ? "text" : "list"));

  useEffect(() => {
    let current = true;
    setBase({ state: "loading" });
    const duplicates = api
      .duplicates()
      .then((d) => ({ groups: d.groups, error: null }))
      .catch((e: unknown) => ({ groups: [], error: message(e) }));
    Promise.all([api.catalog(), api.documents(), duplicates])
      .then(
        ([catalog, documents, dup]) =>
          current &&
          setBase({
            state: "ready",
            data: { catalog, documents, duplicates: dup.groups, duplicatesError: dup.error },
          }),
      )
      .catch((e: unknown) => current && setBase({ state: "error", message: message(e) }));
    return () => {
      current = false;
    };
  }, [api, baseAttempt]);

  useEffect(() => {
    const onHash = () => setSelection(parseHash(window.location.hash));
    window.addEventListener("hashchange", onHash);
    return () => window.removeEventListener("hashchange", onHash);
  }, []);

  useEffect(() => {
    const hash = toHash(selection);
    if (hash !== window.location.hash) {
      window.history.replaceState(null, "", hash || window.location.pathname);
    }
  }, [selection]);

  useEffect(() => {
    if (!selection.docId) {
      setDetail(null);
      return;
    }
    let current = true;
    setDetail({ state: "loading" });
    api
      .document(selection.docId)
      .then((data) => current && setDetail({ state: "ready", data }))
      .catch((e: unknown) => current && setDetail({ state: "error", message: message(e) }));
    return () => {
      current = false;
    };
  }, [api, selection.docId, detailAttempt]);

  useEffect(() => setFilter(null), [selection.docId, selection.caseIndex]);

  const comparePair = selection.compare;
  useEffect(() => {
    if (!comparePair) {
      setComparison(null);
      return;
    }
    let current = true;
    setComparison({ state: "loading" });
    Promise.all([api.document(comparePair[0]), api.document(comparePair[1])])
      .then((data) => current && setComparison({ state: "ready", data }))
      .catch((e: unknown) => current && setComparison({ state: "error", message: message(e) }));
    return () => {
      current = false;
    };
  }, [api, comparePair?.[0], comparePair?.[1], compareAttempt]);

  const doc = detail?.state === "ready" ? detail.data : null;
  const caseOutput =
    doc?.extraction.cases.find((c) => c.case_index === selection.caseIndex) ?? doc?.extraction.cases[0];

  const spans = useMemo<KeyedSpan[]>(
    () =>
      caseOutput
        ? Object.entries(caseOutput.fields).flatMap(([key, r]) =>
            (r.provenance ?? []).map((p) => ({ start: p.start, end: p.end, key })),
          )
        : [],
    [caseOutput],
  );

  const selectDocument = useCallback((docId: string) => {
    setSelection({ docId, caseIndex: 0, fieldId: null, compare: null });
    setPane("text");
  }, []);
  const selectComparison = useCallback((pair: [string, string]) => {
    setSelection({ docId: null, caseIndex: 0, fieldId: null, compare: pair });
    setPane("text");
  }, []);
  const selectCase = useCallback(
    (caseIndex: number) => setSelection((s) => ({ ...s, caseIndex, fieldId: null })),
    [],
  );
  const reviewField = useCallback(
    async (fieldId: string, action: ReviewAction | "clear", value?: JsonValue) => {
      if (!doc || !caseOutput) {
        return;
      }
      const caseKey = String(caseOutput.case_index);
      const entry = await api.review(doc.id, caseOutput.case_index, fieldId, {
        action,
        ...(value === undefined ? {} : { value }),
      });
      setDetail((d) => {
        if (d?.state !== "ready") {
          return d;
        }
        const byCase = { ...(d.data.review[caseKey] ?? {}) };
        if (entry) {
          byCase[fieldId] = entry;
        } else {
          delete byCase[fieldId];
        }
        return { state: "ready", data: { ...d.data, review: { ...d.data.review, [caseKey]: byCase } } };
      });
      const documents = await api.documents();
      setBase((b) => (b.state === "ready" ? { state: "ready", data: { ...b.data, documents } } : b));
    },
    [api, doc, caseOutput],
  );
  const selectField = useCallback((fieldId: string) => {
    setSelection((s) => ({ ...s, fieldId }));
    if (isNarrow()) {
      setPane("text");
    }
  }, []);

  const onKey = useRef<(e: KeyboardEvent) => void>(() => {});
  onKey.current = (e: KeyboardEvent) => {
    if (e.ctrlKey || e.metaKey || e.altKey || isTyping(e.target)) {
      return;
    }
    if (e.key === "Escape") {
      setShowShortcuts(false);
      return;
    }
    if (e.key === "?") {
      setShowShortcuts((v) => !v);
      return;
    }
    if (base.state !== "ready" || !caseOutput) {
      return;
    }
    const order = visibleFieldIds(base.data.catalog, caseOutput, filter);
    const at = selection.fieldId === null ? -1 : order.indexOf(selection.fieldId);
    const next = order[Math.min(at + 1, order.length - 1)];
    if (e.key === "j" && next) {
      selectField(next);
    } else if (e.key === "k" && order.length > 0) {
      selectField(order[at <= 0 ? (at === -1 ? order.length - 1 : 0) : at - 1]!);
    } else if ((e.key === "a" || e.key === "r") && selection.fieldId) {
      const fieldId = selection.fieldId;
      setNotice(null);
      reviewField(fieldId, e.key === "a" ? "accept" : "reject")
        .then(() => next && next !== fieldId && selectField(next))
        .catch((err: unknown) => setNotice(`The decision could not be saved: ${message(err)}`));
    } else {
      return;
    }
    e.preventDefault();
  };

  useEffect(() => {
    const listener = (e: KeyboardEvent) => onKey.current(e);
    window.addEventListener("keydown", listener);
    return () => window.removeEventListener("keydown", listener);
  }, []);

  if (base.state !== "ready") {
    return (
      <main className="app app-message">
        {base.state === "loading" ? (
          <Loading label="Loading documents" />
        ) : (
          <ErrorState
            title="Could not load the documents"
            message={base.message}
            onRetry={() => setBaseAttempt((n) => n + 1)}
          />
        )}
      </main>
    );
  }
  const { catalog, documents, duplicates, duplicatesError } = base.data;
  const fieldIds = catalog.fields.map((f) => f.id);

  return (
    <div className="app" data-pane={pane} data-mode={selection.compare ? "compare" : "review"}>
      {showShortcuts && <Shortcuts onClose={() => setShowShortcuts(false)} />}
      <div className="pane-switch">
        {PANES.map((p) => (
          <button key={p.id} type="button" aria-pressed={pane === p.id} onClick={() => setPane(p.id)}>
            {p.label}
          </button>
        ))}
      </div>
      <aside className="pane pane-list">
        <h1 className="app-title">Case review</h1>
        <p className="shortcut-hint">
          Press <kbd>?</kbd> for keyboard shortcuts
        </p>
        {documents.length === 0 ? (
          <p className="placeholder">No extracted documents yet. Run ./replay.sh to build them.</p>
        ) : (
          <DocumentList documents={documents} selectedId={selection.docId} onSelect={selectDocument} />
        )}
        <DuplicateList
          groups={duplicates}
          error={duplicatesError}
          selected={selection.compare}
          onSelect={selectComparison}
        />
      </aside>
      {selection.compare ? (
        <main className="pane pane-compare">
          {comparison?.state === "loading" && <Loading label="Loading the two documents" />}
          {comparison?.state === "error" && (
            <ErrorState
              title="Could not load the documents to compare"
              message={comparison.message}
              onRetry={() => setCompareAttempt((n) => n + 1)}
            />
          )}
          {comparison?.state === "ready" && (
            <CompareView
              catalog={catalog}
              a={comparison.data[0]}
              b={comparison.data[1]}
              group={duplicates.find(
                (g) => g.document_ids[0] === selection.compare![0] && g.document_ids[1] === selection.compare![1],
              )}
            />
          )}
        </main>
      ) : (
        <>
      <main className="pane pane-text">
        {!detail && <p className="placeholder">Choose a document to review.</p>}
        {detail?.state === "loading" && <Loading label="Loading document" />}
        {detail?.state === "error" && (
          <ErrorState
            title="Could not load this document"
            message={detail.message}
            onRetry={() => setDetailAttempt((n) => n + 1)}
          />
        )}
        {doc && (
          <>
            <header className="doc-header">
              <h2>{doc.title}</h2>
              <span className="doc-id">{doc.id}</span>
            </header>
            <InjectionWarning flags={doc.extraction.flags} />
            <DocumentText
              text={doc.text}
              spans={spans}
              activeKey={selection.fieldId}
              revealKey={pane}
              onSelectKey={selectField}
            />
          </>
        )}
      </main>
      <section className="pane pane-fields" aria-label="Fields">
        {notice && (
          <p className="field-error notice" role="alert">
            {notice}
          </p>
        )}
        {!detail && <p className="placeholder">Choose a document to see its fields.</p>}
        {detail?.state === "loading" && <Loading label="Loading fields" />}
        {doc && (
          <>
            <CaseTabs
              cases={doc.extraction.cases}
              fieldIds={fieldIds}
              selectedIndex={caseOutput?.case_index ?? 0}
              onSelect={selectCase}
            />
            {doc.extraction.cases.length === 1 && caseOutput && <p className="case-label">{caseOutput.label}</p>}
            {caseOutput ? (
              <>
                <RiskSummary counts={catalogRiskCounts(fieldIds, caseOutput)} filter={filter} onFilter={setFilter} />
                <FieldPanel
                  catalog={catalog}
                  caseOutput={caseOutput}
                  selectedFieldId={selection.fieldId}
                  onSelectField={selectField}
                  filter={filter}
                  review={doc.review?.[String(caseOutput.case_index)] ?? {}}
                  onReview={reviewField}
                />
              </>
            ) : (
              <NoCases flags={doc.extraction.flags} />
            )}
          </>
        )}
      </section>
        </>
      )}
    </div>
  );
}

function isTyping(target: EventTarget | null): boolean {
  return target instanceof HTMLElement && target.closest("input, textarea, select, [contenteditable='true']") !== null;
}
