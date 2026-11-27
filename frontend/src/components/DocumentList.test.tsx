import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { DocumentList } from "./DocumentList";

const documents = [
  { id: "A1", title: "First", caseCount: 1, flags: [] },
  { id: "B2", title: "Second", caseCount: 0, flags: ["no_adverse_event", "no_case_reason: nobody took it"] },
];

describe("DocumentList", () => {
  it("shows title, id, case count and flag codes, and marks the open document", () => {
    render(<DocumentList documents={documents} selectedId="B2" onSelect={vi.fn()} />);
    const second = screen.getByText("Second").closest("a")!;
    expect(second).toHaveAttribute("aria-current", "page");
    expect(within(second).getByText("0 cases")).toBeInTheDocument();
    expect(within(second).getByText("no adverse event")).toBeInTheDocument();
    expect(within(second).queryByText(/nobody took it/)).toBeNull();
    expect(within(screen.getByText("First").closest("a")!).getByText("1 case")).toBeInTheDocument();
  });

  it("selects a document without leaving the page", async () => {
    const onSelect = vi.fn();
    render(<DocumentList documents={documents} selectedId={null} onSelect={onSelect} />);
    await userEvent.click(screen.getByText("First"));
    expect(onSelect).toHaveBeenCalledWith("A1");
  });
});
