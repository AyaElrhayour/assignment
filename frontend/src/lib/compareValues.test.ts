import { catalog } from "../test/fixtures";
import { compareField, displayValue, sameValue } from "./compareValues";

const field = (id: string) => catalog.fields.find((f) => f.id === id)!;
const extracted = (value: unknown) => ({
  status: "extracted" as const,
  value: value as never,
  confidence: "high" as const,
  provenance: [],
});

describe("sameValue", () => {
  it("ignores case, surrounding space, number formatting and list order", () => {
    expect(sameValue("EW", " ew ")).toBe(true);
    expect(sameValue(0.25, 0.25)).toBe(true);
    expect(sameValue(["Nausea", "dizziness"], ["dizziness ", "nausea"])).toBe(true);
    expect(sameValue("EW", "EK")).toBe(false);
    expect(sameValue(["a"], ["a", "b"])).toBe(false);
  });
});

describe("compareField", () => {
  it("is a match, a difference, or not in both", () => {
    expect(compareField(extracted("EW"), extracted("ew"))).toBe("match");
    expect(compareField(extracted("2026-01-05"), extracted("2026-01-12"))).toBe("differ");
    expect(compareField(extracted("x"), { status: "unknown" })).toBe("missing");
    expect(compareField(undefined, extracted("x"))).toBe("missing");
  });
});

describe("displayValue", () => {
  it("shows option labels, joined lists and plain words for unknown and conflict", () => {
    expect(displayValue(field("f_kind"), extracted("k_b"))).toBe("Kind B");
    expect(displayValue(field("f_tags"), extracted(["t_x", "t_y"]))).toBe("Tag X, Tag Y");
    expect(displayValue(field("f_items"), extracted(["iron", "folic acid"]))).toBe("iron, folic acid");
    expect(displayValue(field("f_items"), extracted([]))).toBe("None");
    expect(displayValue(field("f_years"), extracted(54))).toBe("54");
    expect(displayValue(field("f_name"), { status: "unknown" })).toBe("Not stated");
    expect(displayValue(field("f_name"), { status: "conflict" })).toBe("Conflicting values");
    expect(displayValue(field("f_name"), undefined)).toBe("Not stated");
  });
});
