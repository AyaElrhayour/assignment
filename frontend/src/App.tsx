import { useCallback, useEffect, useMemo, useState } from "react";
import { api as defaultApi, type Api } from "./api/client";
import type { Catalog, DocumentDetail, DocumentSummary } from "./api/types";
import { CaseTabs } from "./components/CaseTabs";
import { DocumentList } from "./components/DocumentList";
import { DocumentText } from "./components/DocumentText";
import { FieldPanel } from "./components/FieldPanel";
import { flagLabel, splitFlags } from "./lib/flags";
import type { KeyedSpan } from "./lib/highlight";
import { parseHash, toHash, type Selection } from "./lib/selection";

type Pane = "list" | "text" | "fields";
const PANES: { id: Pane; label: string }[] = [
  { id: "list", label: "Documents" },
  { id: "text", label: "Text" },
  { id: "fields", label: "Fields" },
];

export function App({ api = defaultApi }: { api?: Api }) {
  const [catalog, setCatalog] = useState<Catalog | null>(null);
  const [documents, setDocuments] = useState<DocumentSummary[] | null>(null);
  const [detail, setDetail] = useState<DocumentDetail | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [selection, setSelection] = useState<Selection>(() => parseHash(window.location.hash));
  const [pane, setPane] = useState<Pane>(() => (parseHash(window.location.hash).docId ? "text" : "list"));

  useEffect(() => {
    Promise.all([api.catalog(), api.documents()])
      .then(([c, d]) => {
        setCatalog(c);
        setDocuments(d);
      })
      .catch((e: unknown) => setError(e instanceof Error ? e.message : String(e)));
  }, [api]);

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
    setDetail(null);
    api
      .document(selection.docId)
      .then((d) => current && setDetail(d))
      .catch((e: unknown) => current && setError(e instanceof Error ? e.message : String(e)));
    return () => {
      current = false;
    };
  }, [api, selection.docId]);

  const caseOutput = detail?.extraction.cases.find((c) => c.case_index === selection.caseIndex)
    ?? detail?.extraction.cases[0];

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
    setSelection({ docId, caseIndex: 0, fieldId: null });
    setPane("text");
  }, []);
  const selectCase = useCallback(
    (caseIndex: number) => setSelection((s) => ({ ...s, caseIndex, fieldId: null })),
    [],
  );
  const selectField = useCallback((fieldId: string) => setSelection((s) => ({ ...s, fieldId })), []);

  if (error) {
    return (
      <main className="app app-message">
        <p role="alert">{error}</p>
      </main>
    );
  }
  if (!catalog || !documents) {
    return (
      <main className="app app-message">
        <p>Loading…</p>
      </main>
    );
  }

  return (
    <div className="app" data-pane={pane}>
      <div className="pane-switch">
        {PANES.map((p) => (
          <button key={p.id} type="button" aria-pressed={pane === p.id} onClick={() => setPane(p.id)}>
            {p.label}
          </button>
        ))}
      </div>
      <aside className="pane pane-list">
        <h1 className="app-title">Case review</h1>
        <DocumentList documents={documents} selectedId={selection.docId} onSelect={selectDocument} />
      </aside>
      <main className="pane pane-text">
        {detail ? (
          <>
            <header className="doc-header">
              <h2>{detail.title}</h2>
              <span className="doc-id">{detail.id}</span>
            </header>
            <DocumentText text={detail.text} spans={spans} activeKey={selection.fieldId} />
          </>
        ) : (
          <p className="placeholder">{selection.docId ? "Loading…" : "Choose a document to review."}</p>
        )}
      </main>
      <section className="pane pane-fields" aria-label="Fields">
        {detail && (
          <>
            <CaseTabs
              cases={detail.extraction.cases}
              selectedIndex={caseOutput?.case_index ?? 0}
              onSelect={selectCase}
            />
            {caseOutput ? (
              <FieldPanel
                catalog={catalog}
                caseOutput={caseOutput}
                selectedFieldId={selection.fieldId}
                onSelectField={selectField}
              />
            ) : (
              <NoCase flags={detail.extraction.flags} />
            )}
          </>
        )}
      </section>
    </div>
  );
}

function NoCase({ flags }: { flags: string[] }) {
  const { codes, reason } = splitFlags(flags);
  return (
    <div className="no-case">
      <h3>No reportable case</h3>
      {reason && <p className="no-case-reason">{reason}</p>}
      {codes.length > 0 && (
        <ul className="flags">
          {codes.map((f) => (
            <li key={f} className="flag">
              {flagLabel(f)}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
