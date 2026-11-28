import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { catalog } from "../test/fixtures";
import { ApiError } from "../api/client";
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

  it("accepts, rejects and undoes a decision", async () => {
    const onReview = vi.fn().mockResolvedValue(undefined);
    const { rerender } = render(
      <FieldRow field={field} result={{ status: "unknown" }} selected={false} onSelect={vi.fn()} onReview={onReview} />,
    );
    await userEvent.click(screen.getByRole("button", { name: "Accept" }));
    expect(onReview).toHaveBeenLastCalledWith("accept", undefined);
    await userEvent.click(screen.getByRole("button", { name: "Reject" }));
    expect(onReview).toHaveBeenLastCalledWith("reject", undefined);

    rerender(
      <FieldRow
        field={field}
        result={{ status: "unknown" }}
        review={{ action: "reject", at: "t" }}
        selected={false}
        onSelect={vi.fn()}
        onReview={onReview}
      />,
    );
    expect(screen.getByText("Rejected")).toBeInTheDocument();
    expect(screen.getByTestId("field-row")).toHaveAttribute("data-review", "reject");
    await userEvent.click(screen.getByRole("button", { name: "Undo" }));
    expect(onReview).toHaveBeenLastCalledWith("clear", undefined);
  });

  it("edits a value and shows the reviewer's value apart from the model's", async () => {
    const onReview = vi.fn().mockResolvedValue(undefined);
    const extracted = {
      status: "extracted" as const,
      value: "Ann",
      confidence: "high" as const,
      provenance: [{ quote: "Ann", start: 0, end: 3 }],
    };
    const { rerender } = render(
      <FieldRow field={field} result={extracted} selected={false} onSelect={vi.fn()} onReview={onReview} />,
    );
    await userEvent.click(screen.getByRole("button", { name: "Edit" }));
    await userEvent.clear(screen.getByRole("textbox", { name: "Name" }));
    await userEvent.type(screen.getByRole("textbox", { name: "Name" }), "Anne");
    await userEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(onReview).toHaveBeenLastCalledWith("edit", "Anne");

    rerender(
      <FieldRow
        field={field}
        result={extracted}
        review={{ action: "edit", value: "Anne", at: "t" }}
        selected={false}
        onSelect={vi.fn()}
        onReview={onReview}
      />,
    );
    expect(screen.getByText("Edited")).toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: "Name" })).toHaveValue("Anne");
    expect(screen.getByText("Model: Ann")).toBeInTheDocument();
  });

  it("keeps the editor open and shows why an edit was refused", async () => {
    const onReview = vi.fn().mockRejectedValue(new ApiError(400, "Value \"X\" is not valid for Name: string expected"));
    render(<FieldRow field={field} result={{ status: "unknown" }} selected={false} onSelect={vi.fn()} onReview={onReview} />);
    await userEvent.click(screen.getByRole("button", { name: "Edit" }));
    await userEvent.type(screen.getByRole("textbox", { name: "Name" }), "X");
    await userEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("not valid for Name");
    expect(screen.getByRole("button", { name: "Save" })).toBeInTheDocument();
  });

  it("names a conflict as the model's answer when the reviewer resolved it", () => {
    render(
      <FieldRow
        field={field}
        result={{ status: "conflict", note: "54 or 45" }}
        review={{ action: "edit", value: "Ann", at: "t" }}
        selected={false}
        onSelect={vi.fn()}
        onReview={vi.fn()}
      />,
    );
    expect(screen.getByText("Model: conflicting values")).toBeInTheDocument();
  });
});
