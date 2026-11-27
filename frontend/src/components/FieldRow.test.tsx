import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { catalog } from "../test/fixtures";
import { FieldRow } from "./FieldRow";

const field = catalog.fields[0]!;

describe("FieldRow", () => {
  it("selects its field from the header button", async () => {
    const onSelect = vi.fn();
    render(<FieldRow field={field} result={{ status: "unknown", note: "withheld" }} selected={false} onSelect={onSelect} />);
    await userEvent.click(screen.getByRole("button", { name: /Name/ }));
    expect(onSelect).toHaveBeenCalledWith(field.id);
    expect(screen.getByText("withheld")).toBeInTheDocument();
  });

  it("selects its field from anywhere in the row", async () => {
    const onSelect = vi.fn();
    render(<FieldRow field={field} result={{ status: "unknown", note: "withheld" }} selected={false} onSelect={onSelect} />);
    await userEvent.click(screen.getByText("withheld"));
    expect(onSelect).toHaveBeenCalledTimes(1);
    expect(onSelect).toHaveBeenCalledWith(field.id);
  });

  it("says so when the selected field has no quote to highlight", () => {
    const { rerender } = render(
      <FieldRow field={field} result={{ status: "unknown" }} selected={false} onSelect={vi.fn()} />,
    );
    expect(screen.queryByText("Nothing in the document is quoted for this field.")).toBeNull();
    rerender(<FieldRow field={field} result={{ status: "unknown" }} selected onSelect={vi.fn()} />);
    expect(screen.getByText("Nothing in the document is quoted for this field.")).toBeInTheDocument();
  });

  it("carries its risk for the row styling", () => {
    render(<FieldRow field={field} result={{ status: "conflict" }} selected={false} onSelect={vi.fn()} />);
    expect(screen.getByTestId("field-row")).toHaveAttribute("data-risk", "conflict");
  });

  it("counts quotes only when there are several", () => {
    const { rerender } = render(
      <FieldRow
        field={field}
        result={{ status: "extracted", value: "A", confidence: "high", provenance: [{ quote: "A", start: 0, end: 1 }] }}
        selected
        onSelect={vi.fn()}
      />,
    );
    expect(screen.queryByText(/quotes/)).toBeNull();
    rerender(
      <FieldRow
        field={field}
        result={{
          status: "extracted",
          value: "A",
          confidence: "high",
          provenance: [
            { quote: "A", start: 0, end: 1 },
            { quote: "B", start: 2, end: 3 },
          ],
        }}
        selected
        onSelect={vi.fn()}
      />,
    );
    expect(screen.getByText("2 quotes")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Name/ })).toHaveAttribute("aria-pressed", "true");
  });
});
