import { useEffect, useMemo, useRef } from "react";
import { segments, type KeyedSpan } from "../lib/highlight";

interface Props {
  text: string;
  spans: KeyedSpan[];
  activeKey: string | null;
  revealKey?: string;
  onSelectKey?: (key: string) => void;
}

/** Plain text nodes only: document text is untrusted and never parsed as HTML. */
export function DocumentText({ text, spans, activeKey, revealKey, onSelectKey }: Props) {
  const ref = useRef<HTMLDivElement>(null);
  const parts = useMemo(() => segments(text, spans), [text, spans]);

  useEffect(() => {
    if (!activeKey) {
      return;
    }
    const first = ref.current?.querySelector("mark[data-active]");
    const reduce = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches ?? false;
    if (first && typeof first.scrollIntoView === "function") {
      first.scrollIntoView({ block: "center", behavior: reduce ? "auto" : "smooth" });
    }
  }, [activeKey, parts, revealKey]);

  if (text.length === 0) {
    return <p className="doc-text doc-text-empty">This document has no extractable text.</p>;
  }

  return (
    <div className="doc-text" data-testid="document-text" ref={ref}>
      {parts.map((p, i) =>
        p.keys.length === 0 ? (
          p.text
        ) : (
          <mark
            key={i}
            className="cite"
            data-active={(activeKey !== null && p.keys.includes(activeKey)) || undefined}
            onClick={onSelectKey && (() => onSelectKey(nextKey(p.keys, activeKey)))}
          >
            {p.text}
          </mark>
        ),
      )}
    </div>
  );
}

/** A quote shared by several fields (a dose and its unit) selects each of them in turn. */
function nextKey(keys: string[], activeKey: string | null): string {
  const at = activeKey === null ? -1 : keys.indexOf(activeKey);
  return keys[(at + 1) % keys.length]!;
}
