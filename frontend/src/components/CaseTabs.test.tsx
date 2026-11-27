import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { detail } from "../test/fixtures";
import { CaseTabs } from "./CaseTabs";

const cases = detail.extraction.cases;

describe("CaseTabs", () => {
  it("renders nothing for one case", () => {
    const { container } = render(<CaseTabs cases={cases.slice(0, 1)} selectedIndex={0} onSelect={vi.fn()} />);
    expect(container).toBeEmptyDOMElement();
  });

  it("shows each case with how many fields need a look, and selects one", async () => {
    const onSelect = vi.fn();
    render(<CaseTabs cases={cases} selectedIndex={0} onSelect={onSelect} />);
    expect(screen.getByRole("tab", { name: /Ann, 54/ })).toHaveAttribute("aria-selected", "true");
    expect(screen.getByRole("tab", { name: /Ann, 54/ })).toHaveTextContent("3 to check");
    await userEvent.click(screen.getByRole("tab", { name: /Second patient/ }));
    expect(onSelect).toHaveBeenCalledWith(1);
  });
});
