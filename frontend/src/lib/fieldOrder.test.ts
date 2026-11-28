import { catalog, detail } from "../test/fixtures";
import { fieldGroups, visibleFieldIds } from "./fieldOrder";

const firstCase = detail.extraction.cases[0]!;

describe("fieldGroups", () => {
  it("groups fields by catalog section in catalog order", () => {
    expect(fieldGroups(catalog, () => true).map((g) => [g.label, g.fields.map((f) => f.id)])).toEqual([
      ["Who", ["f_name", "f_years", "f_kind"]],
      ["What", ["f_amount", "f_when", "f_tags", "f_items"]],
    ]);
  });

  it("puts a field of an undeclared section in its own group at the end and drops empty groups", () => {
    const c = {
      ...catalog,
      fields: [{ id: "f_x", label: "X", section: "s_other", type: "string" as const }],
    };
    expect(fieldGroups(c, () => true).map((g) => g.id)).toEqual(["s_other"]);
  });
});

describe("visibleFieldIds", () => {
  it("lists the fields in display order, filtered by risk", () => {
    expect(visibleFieldIds(catalog, firstCase, null)).toEqual([
      "f_name",
      "f_years",
      "f_kind",
      "f_amount",
      "f_when",
      "f_tags",
      "f_items",
    ]);
    expect(visibleFieldIds(catalog, firstCase, "high")).toEqual(["f_name", "f_when", "f_tags"]);
  });
});
