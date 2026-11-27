import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import type { Catalog } from "../api/types";
import { catalog, detail } from "../test/fixtures";
import { FieldPanel } from "./FieldPanel";

const firstCase = detail.extraction.cases[0]!;

function renderPanel(c: Catalog = catalog, onSelect = vi.fn()) {
  render(<FieldPanel catalog={c} caseOutput={firstCase} selectedFieldId={null} onSelectField={onSelect} />);
  return onSelect;
}

describe("FieldPanel", () => {
  it("groups fields under the catalog sections, in catalog order, with catalog labels", () => {
    renderPanel();
    const sections = screen.getAllByRole("region");
    expect(sections.map((s) => within(s).getByRole("heading").textContent)).toEqual(["Who", "What"]);
    expect(within(sections[0]!).getAllByTestId("field-row").map((r) => r.dataset.field)).toEqual([
      "f_name",
      "f_years",
      "f_kind",
    ]);
    expect(within(sections[1]!).getAllByTestId("field-row").map((r) => r.dataset.field)).toEqual([
      "f_amount",
      "f_when",
      "f_tags",
      "f_items",
    ]);
  });

  it("renders a field added to the catalog without any code change", () => {
    const extended: Catalog = {
      ...catalog,
      fields: [...catalog.fields, { id: "f_new", label: "Brand new field", section: "s_who", type: "string" }],
    };
    renderPanel(extended);
    const row = screen.getByText("Brand new field").closest("[data-testid=field-row]") as HTMLElement;
    expect(row.dataset.field).toBe("f_new");
    expect(within(row).getByText("Not in output")).toBeInTheDocument();
  });

  it("shows status and confidence as text, and the notes of unknown and conflict fields", () => {
    renderPanel();
    const row = (id: string) => screen.getAllByTestId("field-row").find((r) => r.dataset.field === id)!;
    expect(within(row("f_name")).getByText("High")).toBeInTheDocument();
    expect(within(row("f_years")).getByText("Medium")).toBeInTheDocument();
    expect(within(row("f_kind")).getByText("Low")).toBeInTheDocument();
    expect(within(row("f_amount")).getByText("Conflict")).toBeInTheDocument();
    expect(within(row("f_amount")).getByText("2.5 or 25")).toBeInTheDocument();
    expect(within(row("f_items")).getByText("Unknown")).toBeInTheDocument();
    expect(within(row("f_items")).getByText("not stated")).toBeInTheDocument();
  });

  it("selects a field when its row is chosen", async () => {
    const onSelect = renderPanel();
    await userEvent.click(screen.getByRole("button", { name: /Years/ }));
    expect(onSelect).toHaveBeenCalledWith("f_years");
  });

  it("marks the selected field", () => {
    render(<FieldPanel catalog={catalog} caseOutput={firstCase} selectedFieldId="f_when" onSelectField={vi.fn()} />);
    expect(screen.getByRole("button", { name: /When/ })).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByRole("button", { name: /Name/ })).toHaveAttribute("aria-pressed", "false");
  });
});
