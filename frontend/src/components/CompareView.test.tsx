import { render, screen, within } from "@testing-library/react";
import type { DocumentDetail } from "../api/types";
import { catalog, detail } from "../test/fixtures";
import { CompareView } from "./CompareView";

const other: DocumentDetail = {
  ...detail,
  id: "T9",
  title: "Follow-up report",
  text: "Follow-up about Ann, aged 54.\n",
  extraction: {
    ...detail.extraction,
    document_id: "T9",
    cases: [
      {
        case_index: 0,
        label: "Ann again",
        fields: {
          ...detail.extraction.cases[0]!.fields,
          f_name: { status: "extracted", value: " ann ", confidence: "high", provenance: [] },
          f_when: { status: "extracted", value: "2025-05-09", confidence: "high", provenance: [] },
        },
      },
    ],
  },
};
const group = { document_ids: ["T1", "T9"], confidence: "high" as const, reason: "Same patient Ann." };

describe("CompareView", () => {
  it("shows both documents side by side with the reason", () => {
    render(<CompareView catalog={catalog} a={detail} b={other} group={group} />);
    expect(screen.getByRole("heading", { name: /T1.*T9/ })).toBeInTheDocument();
    expect(screen.getByText("Same patient Ann.")).toBeInTheDocument();
    const texts = screen.getAllByTestId("document-text");
    expect(texts[0]).toHaveTextContent("Ann, aged 54");
    expect(texts[1]).toHaveTextContent("Follow-up about Ann");
  });

  it("lists every catalog field in order, marking matches and differences in words", () => {
    render(<CompareView catalog={catalog} a={detail} b={other} group={group} />);
    const rows = within(screen.getByRole("table")).getAllByRole("row").slice(1);
    expect(rows.map((r) => r.dataset.field)).toEqual(catalog.fields.map((f) => f.id));
    const row = (id: string) => rows.find((r) => r.dataset.field === id)!;
    expect(row("f_name")).toHaveAttribute("data-compare", "match");
    expect(within(row("f_name")).getByText("Match")).toBeInTheDocument();
    expect(row("f_when")).toHaveAttribute("data-compare", "differ");
    expect(within(row("f_when")).getByText("2025-05-04")).toBeInTheDocument();
    expect(within(row("f_when")).getByText("2025-05-09")).toBeInTheDocument();
    expect(row("f_items")).toHaveAttribute("data-compare", "missing");
    expect(screen.getByText(/4 match · 1 differ · 2 not in both/)).toBeInTheDocument();
  });

  it("compares the pair of cases that match best when a document has several", () => {
    const twoCases: DocumentDetail = {
      ...other,
      extraction: {
        ...other.extraction,
        cases: [
          {
            case_index: 0,
            label: "Someone else",
            fields: { f_name: { status: "extracted", value: "Bo", confidence: "high", provenance: [] } },
          },
          { ...other.extraction.cases[0]!, case_index: 1, label: "Ann again" },
        ],
      },
    };
    render(<CompareView catalog={catalog} a={detail} b={twoCases} group={group} />);
    expect(screen.getByText(/4 match · 1 differ · 2 not in both/)).toBeInTheDocument();
    expect(screen.getByText(/Ann, 54 and Ann again/)).toBeInTheDocument();
  });
});
