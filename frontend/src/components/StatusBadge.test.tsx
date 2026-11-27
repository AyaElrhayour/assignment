import { render, screen } from "@testing-library/react";
import { StatusBadge } from "./StatusBadge";

describe("StatusBadge", () => {
  it.each([
    [{ status: "conflict" as const }, "Conflict", "conflict"],
    [{ status: "unknown" as const }, "Unknown", "unknown"],
    [{ status: "extracted" as const, value: 1, confidence: "low" as const, provenance: [] }, "Low", "low"],
    [{ status: "extracted" as const, value: 1, confidence: "high" as const, provenance: [] }, "High", "high"],
    [undefined, "Not in output", "missing"],
  ])("says the risk in words and marks it for the shape cue", (result, text, level) => {
    render(<StatusBadge result={result} />);
    expect(screen.getByText(text).closest(".badge")).toHaveAttribute("data-risk", level);
  });
});
