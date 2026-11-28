import type { DocumentSummary } from "../api/types";
import { flagLabel, splitFlags } from "../lib/flags";

interface Props {
  documents: DocumentSummary[];
  selectedId: string | null;
  onSelect: (id: string) => void;
}

export function DocumentList({ documents, selectedId, onSelect }: Props) {
  return (
    <nav className="doc-list" aria-label="Documents">
      <ul>
        {documents.map((d) => (
          <li key={d.id}>
            <a
              href={`#/${encodeURIComponent(d.id)}/0`}
              data-doc={d.id}
              className="doc-item"
              aria-current={d.id === selectedId ? "page" : undefined}
              onClick={(e) => {
                e.preventDefault();
                onSelect(d.id);
              }}
            >
              <span className="doc-title">{d.title}</span>
              <span className="doc-meta">
                <span className="doc-id">{d.id}</span>
                <span>{d.caseCount === 1 ? "1 case" : `${d.caseCount} cases`}</span>
              </span>
              <Flags codes={splitFlags(d.flags).codes} />
              {d.progress.total > 0 && (
                <span
                  className="progress"
                  role="progressbar"
                  aria-label={`${d.title}: ${d.progress.reviewed} of ${d.progress.total} fields reviewed`}
                  aria-valuemin={0}
                  aria-valuemax={d.progress.total}
                  aria-valuenow={d.progress.reviewed}
                >
                  {d.progress.reviewed > 0 && (
                    <span
                      className="progress-bar"
                      style={{ width: `${(100 * d.progress.reviewed) / d.progress.total}%` }}
                    />
                  )}
                  <span className="progress-text">
                    {d.progress.reviewed}/{d.progress.total} reviewed
                  </span>
                </span>
              )}
            </a>
          </li>
        ))}
      </ul>
    </nav>
  );
}

function Flags({ codes }: { codes: string[] }) {
  if (codes.length === 0) {
    return null;
  }
  return (
    <span className="flags">
      {codes.map((f) => (
        <span key={f} className="flag">
          {flagLabel(f)}
        </span>
      ))}
    </span>
  );
}
