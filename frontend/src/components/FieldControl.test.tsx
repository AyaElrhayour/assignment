import { render, screen, within } from "@testing-library/react";
import type { FieldDef } from "../api/types";
import { catalog, detail } from "../test/fixtures";
import { FieldControl } from "./FieldControl";

const field = (id: string): FieldDef => catalog.fields.find((f) => f.id === id)!;
const result = (id: string) => detail.extraction.cases[0]!.fields[id]!;

describe("FieldControl", () => {
  it("shows text in a read-only text input", () => {
    render(<FieldControl field={field("f_name")} result={result("f_name")} />);
    const input = screen.getByRole("textbox", { name: "Name" });
    expect(input).toHaveValue("Ann");
    expect(input).toHaveAttribute("readonly");
  });

  it("shows whole and decimal numbers in number inputs", () => {
    render(<FieldControl field={field("f_years")} result={result("f_years")} />);
    expect(screen.getByRole("spinbutton", { name: "Years" })).toHaveValue(54);
  });

  it("shows a single choice as a select of the catalog options", () => {
    render(<FieldControl field={field("f_kind")} result={result("f_kind")} />);
    const select = screen.getByRole("combobox", { name: "Kind" });
    expect(select).toHaveDisplayValue("Kind B");
    expect(within(select).getAllByRole("option").map((o) => o.textContent)).toEqual(["—", "Kind A", "Kind B"]);
    expect(select).toBeDisabled();
  });

  it("shows a multiple choice as chips with the chosen ones pressed", () => {
    render(<FieldControl field={field("f_tags")} result={result("f_tags")} />);
    const group = screen.getByRole("group", { name: "Tags" });
    expect(within(group).getByRole("button", { name: "Tag Y" })).toHaveAttribute("aria-pressed", "true");
    expect(within(group).getByRole("button", { name: "Tag X" })).toHaveAttribute("aria-pressed", "false");
  });

  it("shows a date in a date input", () => {
    render(<FieldControl field={field("f_when")} result={result("f_when")} />);
    const input = screen.getByLabelText("When");
    expect(input).toHaveAttribute("type", "date");
    expect(input).toHaveValue("2025-05-04");
    expect(screen.getByText("2025-05-04").tagName).toBe("TIME");
  });

  it("shows a list of text as tags", () => {
    render(
      <FieldControl
        field={field("f_items")}
        result={{ status: "extracted", value: ["folic acid", "iron"], confidence: "medium", provenance: [] }}
      />,
    );
    const list = screen.getByRole("list", { name: "Items" });
    expect(within(list).getAllByRole("listitem").map((li) => li.textContent)).toEqual(["folic acid", "iron"]);
  });

  it("shows an empty list as an explicit none", () => {
    render(
      <FieldControl
        field={field("f_items")}
        result={{ status: "extracted", value: [], confidence: "high", provenance: [] }}
      />,
    );
    expect(screen.getByText("None")).toBeInTheDocument();
  });

  it("shows one plain placeholder instead of an empty control when nothing was extracted", () => {
    const { rerender } = render(<FieldControl field={field("f_when")} result={{ status: "unknown" }} />);
    expect(screen.getByText("Not stated")).toBeInTheDocument();
    expect(screen.queryByLabelText("When")).toBeNull();
    rerender(<FieldControl field={field("f_kind")} result={undefined} />);
    expect(screen.getByText("Not stated")).toBeInTheDocument();
    rerender(<FieldControl field={field("f_amount")} result={{ status: "conflict", note: "2.5 or 25" }} />);
    expect(screen.getByText("Conflicting values")).toBeInTheDocument();
  });

  it("keeps read-only inputs out of the tab order", () => {
    render(<FieldControl field={field("f_name")} result={result("f_name")} />);
    expect(screen.getByRole("textbox", { name: "Name" })).toHaveAttribute("tabindex", "-1");
  });
});
