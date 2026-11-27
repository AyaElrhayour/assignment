import { parseHash, toHash } from "./selection";

describe("selection hash", () => {
  it("round-trips document, case and field", () => {
    const s = { docId: "D 1", caseIndex: 2, fieldId: "f_x" };
    expect(toHash(s)).toBe("#/D%201/2/f_x");
    expect(parseHash(toHash(s))).toEqual(s);
  });

  it("leaves the field out when none is selected", () => {
    expect(toHash({ docId: "D1", caseIndex: 0, fieldId: null })).toBe("#/D1/0");
  });

  it("reads an empty or partial hash as defaults", () => {
    expect(parseHash("")).toEqual({ docId: null, caseIndex: 0, fieldId: null });
    expect(parseHash("#/D1")).toEqual({ docId: "D1", caseIndex: 0, fieldId: null });
    expect(parseHash("#/D1/x")).toEqual({ docId: "D1", caseIndex: 0, fieldId: null });
    expect(parseHash("#/D1/-3")).toEqual({ docId: "D1", caseIndex: 0, fieldId: null });
  });

  it("has no hash without a document", () => {
    expect(toHash({ docId: null, caseIndex: 0, fieldId: null })).toBe("");
  });
});
