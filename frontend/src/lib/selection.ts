export interface Selection {
  docId: string | null;
  caseIndex: number;
  fieldId: string | null;
  compare: [string, string] | null;
}

const COMPARE = "compare";

export function parseHash(hash: string): Selection {
  const parts = hash.replace(/^#\/?/, "").split("/").map(decodeURIComponent);
  if (parts[0] === COMPARE && parts[1] && parts[2]) {
    return { docId: null, caseIndex: 0, fieldId: null, compare: [parts[1], parts[2]] };
  }
  const [docId, caseIndex, fieldId] = parts;
  const index = Number(caseIndex);
  return {
    docId: docId || null,
    caseIndex: Number.isInteger(index) && index >= 0 ? index : 0,
    fieldId: fieldId || null,
    compare: null,
  };
}

export function toHash(s: Selection): string {
  if (s.compare) {
    return "#/" + [COMPARE, ...s.compare].map(encodeURIComponent).join("/");
  }
  if (!s.docId) {
    return "";
  }
  const parts = [s.docId, String(s.caseIndex), ...(s.fieldId ? [s.fieldId] : [])];
  return "#/" + parts.map(encodeURIComponent).join("/");
}
