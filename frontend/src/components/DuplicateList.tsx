import type { DuplicateGroup } from "../api/types";

interface Props {
  groups: DuplicateGroup[];
  error?: string | null;
  selected: [string, string] | null;
  onSelect: (pair: [string, string]) => void;
}

export function DuplicateList({ groups, error, selected, onSelect }: Props) {
  const pairs = groups.filter((g) => g.document_ids.length >= 2);
  if (error) {
    return (
      <p className="dup-list dup-error" role="status">
        Possible duplicates could not be loaded: {error}
      </p>
    );
  }
  if (pairs.length === 0) {
    return null;
  }
  return (
    <nav className="dup-list" aria-label="Possible duplicates">
      <h2 className="section-title">Possible duplicates</h2>
      <ul>
        {pairs.map((g) => {
          const pair: [string, string] = [g.document_ids[0]!, g.document_ids[1]!];
          const current = selected?.[0] === pair[0] && selected[1] === pair[1];
          return (
            <li key={g.document_ids.join("+")}>
              <a
                href={`#/compare/${pair.map(encodeURIComponent).join("/")}`}
                className="doc-item"
                aria-current={current ? "page" : undefined}
                onClick={(e) => {
                  e.preventDefault();
                  onSelect(pair);
                }}
              >
                <span className="doc-title">{g.document_ids.join(" + ")}</span>
                {g.confidence && <span className="doc-meta">confidence {g.confidence}</span>}
              </a>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
