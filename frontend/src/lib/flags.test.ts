import { flagLabel, splitFlags } from "./flags";

describe("splitFlags", () => {
  it("separates the free-text no-case reason from the flag codes", () => {
    expect(splitFlags(["no_adverse_event", "no_case_reason: Nobody took the product."])).toEqual({
      codes: ["no_adverse_event"],
      reason: "Nobody took the product.",
    });
  });

  it("has no reason when none was given", () => {
    expect(splitFlags(["multiple_patients"])).toEqual({ codes: ["multiple_patients"], reason: null });
    expect(splitFlags(["no_case_reason:   "])).toEqual({ codes: [], reason: null });
  });
});

describe("flagLabel", () => {
  it("reads a flag code as words", () => {
    expect(flagLabel("possible_prompt_injection")).toBe("possible prompt injection");
  });
});
