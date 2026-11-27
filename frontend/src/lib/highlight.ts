import { cpToUtf16 } from "./codePoints";

export interface KeyedSpan {
  start: number;
  end: number;
  key: string;
}

export interface Segment {
  text: string;
  keys: string[];
}

/** Cuts the text at every span boundary; each piece carries the keys of the spans covering it. */
export function segments(text: string, spans: KeyedSpan[]): Segment[] {
  const units = spans
    .map((s) => ({ start: cpToUtf16(text, s.start), end: cpToUtf16(text, s.end), key: s.key }))
    .filter((s) => s.end > s.start);
  const cuts = [...new Set([0, text.length, ...units.flatMap((s) => [s.start, s.end])])].sort((a, b) => a - b);
  const out: Segment[] = [];
  for (let i = 0; i + 1 < cuts.length; i++) {
    const from = cuts[i]!;
    const to = cuts[i + 1]!;
    const keys = [...new Set(units.filter((s) => s.start <= from && to <= s.end).map((s) => s.key))];
    const last = out[out.length - 1];
    if (last && sameKeys(last.keys, keys)) {
      last.text += text.slice(from, to);
    } else {
      out.push({ text: text.slice(from, to), keys });
    }
  }
  return out;
}

function sameKeys(a: string[], b: string[]): boolean {
  return a.length === b.length && a.every((k, i) => k === b[i]);
}
