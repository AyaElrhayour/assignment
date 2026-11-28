import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { DuplicateList } from "./DuplicateList";

describe("DuplicateList", () => {
  it("renders nothing without groups", () => {
    const { container } = render(<DuplicateList groups={[]} selected={null} onSelect={vi.fn()} />);
    expect(container).toBeEmptyDOMElement();
  });

  it("lists each pair with its confidence and opens it", async () => {
    const onSelect = vi.fn();
    render(
      <DuplicateList
        groups={[{ document_ids: ["S01", "S02"], confidence: "high", reason: "r" }]}
        selected={["S01", "S02"]}
        onSelect={onSelect}
      />,
    );
    const link = screen.getByRole("link", { name: /S01 \+ S02/ });
    expect(link).toHaveAttribute("aria-current", "page");
    expect(link).toHaveTextContent("confidence high");
    await userEvent.click(link);
    expect(onSelect).toHaveBeenCalledWith(["S01", "S02"]);
  });

  it("shows an error instead of an empty list when loading failed", () => {
    render(<DuplicateList groups={[]} error="Request failed with status 500" selected={null} onSelect={vi.fn()} />);
    expect(screen.getByRole("status")).toHaveTextContent("Possible duplicates could not be loaded");
  });
});
