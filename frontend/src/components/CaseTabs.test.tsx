import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { catalog, detail } from "../test/fixtures";
import { CaseTabs } from "./CaseTabs";

const cases = detail.extraction.cases;
const fieldIds = catalog.fields.map((f) => f.id);

describe("CaseTabs", () => {
  it("renders nothing for one case", () => {
    const { container } = render(<CaseTabs cases={cases.slice(0, 1)} fieldIds={fieldIds} selectedIndex={0} onSelect={vi.fn()} />);
    expect(container).toBeEmptyDOMElement();
  });

  it("shows each case with how many catalog fields need a look, and selects one", async () => {
    const onSelect = vi.fn();
    render(<CaseTabs cases={cases} fieldIds={fieldIds} selectedIndex={0} onSelect={onSelect} />);
    expect(screen.getByRole("tab", { name: /Ann, 54/ })).toHaveAttribute("aria-selected", "true");
    expect(screen.getByRole("tab", { name: /Ann, 54/ })).toHaveTextContent("3 to check");
    expect(screen.getByRole("tab", { name: /Second patient/ })).toHaveTextContent("6 to check");
    await userEvent.click(screen.getByRole("tab", { name: /Second patient/ }));
    expect(onSelect).toHaveBeenCalledWith(1);
  });

  it("moves between cases with the arrow keys", async () => {
    const onSelect = vi.fn();
    render(<CaseTabs cases={cases} fieldIds={fieldIds} selectedIndex={0} onSelect={onSelect} />);
    expect(screen.getByRole("tab", { name: /Ann, 54/ })).toHaveAttribute("tabindex", "0");
    expect(screen.getByRole("tab", { name: /Second patient/ })).toHaveAttribute("tabindex", "-1");
    screen.getByRole("tab", { name: /Ann, 54/ }).focus();
    await userEvent.keyboard("{ArrowRight}");
    expect(onSelect).toHaveBeenLastCalledWith(1);
    await userEvent.keyboard("{ArrowLeft}");
    expect(onSelect).toHaveBeenLastCalledWith(1);
  });
});
