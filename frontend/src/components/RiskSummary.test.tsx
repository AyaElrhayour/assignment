import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { RiskSummary } from "./RiskSummary";

const counts = { conflict: 1, unknown: 2, low: 0, medium: 3, high: 5 };

describe("RiskSummary", () => {
  it("shows how many fields are at each risk level that needs a look", () => {
    render(<RiskSummary counts={counts} filter={null} onFilter={vi.fn()} />);
    expect(screen.getByRole("button", { name: "1 Conflict" })).toBeEnabled();
    expect(screen.getByRole("button", { name: "2 Unknown" })).toBeEnabled();
    expect(screen.getByRole("button", { name: "0 Low" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "3 Medium" })).toBeEnabled();
    expect(screen.getByRole("button", { name: "All 11" })).toHaveAttribute("aria-pressed", "true");
  });

  it("filters to a level and back to all", async () => {
    const onFilter = vi.fn();
    const { rerender } = render(<RiskSummary counts={counts} filter={null} onFilter={onFilter} />);
    await userEvent.click(screen.getByRole("button", { name: "2 Unknown" }));
    expect(onFilter).toHaveBeenLastCalledWith("unknown");

    rerender(<RiskSummary counts={counts} filter="unknown" onFilter={onFilter} />);
    expect(screen.getByRole("button", { name: "2 Unknown" })).toHaveAttribute("aria-pressed", "true");
    await userEvent.click(screen.getByRole("button", { name: "2 Unknown" }));
    expect(onFilter).toHaveBeenLastCalledWith(null);
    await userEvent.click(screen.getByRole("button", { name: "All 11" }));
    expect(onFilter).toHaveBeenLastCalledWith(null);
  });
});
