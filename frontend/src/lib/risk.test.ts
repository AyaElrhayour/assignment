import type { CaseOutput, FieldResult } from "../api/types";
import { catalogRiskCounts, fieldRisk, risk, riskCounts } from "./risk";

const extracted = (confidence?: "high" | "medium" | "low"): FieldResult => ({
  status: "extracted",
  value: "x",
  ...(confidence ? { confidence } : {}),
  provenance: [{ quote: "x", start: 0, end: 1 }],
});

describe("risk", () => {
  it("ranks a field by status, then confidence", () => {
    expect(risk({ status: "conflict", note: "54 or 61" })).toBe("conflict");
    expect(risk({ status: "unknown" })).toBe("unknown");
    expect(risk(extracted("low"))).toBe("low");
    expect(risk(extracted("medium"))).toBe("medium");
    expect(risk(extracted("high"))).toBe("high");
  });

  it("treats an extracted value without confidence as low so it gets a look", () => {
    expect(risk(extracted())).toBe("low");
  });
});

describe("riskCounts", () => {
  it("counts every risk level in a case", () => {
    const c: CaseOutput = {
      case_index: 0,
      label: "P",
      fields: {
        a: { status: "conflict" },
        b: { status: "unknown" },
        c: { status: "unknown" },
        d: extracted("low"),
        e: extracted("high"),
      },
    };
    expect(riskCounts(c)).toEqual({ conflict: 1, unknown: 2, low: 1, medium: 0, high: 1 });
  });
});

describe("catalogRiskCounts", () => {
  it("counts catalog fields the output does not hold as unknown", () => {
    const c: CaseOutput = { case_index: 0, label: "P", fields: { a: extracted("high") } };
    expect(catalogRiskCounts(["a", "b"], c)).toEqual({ conflict: 0, unknown: 1, low: 0, medium: 0, high: 1 });
    expect(fieldRisk(undefined)).toBe("unknown");
  });
});
