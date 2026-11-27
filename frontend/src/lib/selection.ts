export interface Selection {
  docId: string | null;
  caseIndex: number;
  fieldId: string | null;
}

export function parseHash(hash: string): Selection {
  const [docId, caseIndex, fieldId] = hash.replace(/^#\/?/, "").split("/").map(decodeURIComponent);
  const index = Number(caseIndex);
  return {
    docId: docId || null,
    caseIndex: Number.isInteger(index) && index >= 0 ? index : 0,
    fieldId: fieldId || null,
  };
}

export function toHash(s: Selection): string {
  if (!s.docId) {
    return "";
  }
  const parts = [s.docId, String(s.caseIndex), ...(s.fieldId ? [s.fieldId] : [])];
  return "#/" + parts.map(encodeURIComponent).join("/");
}
