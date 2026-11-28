import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Shortcuts } from "./Shortcuts";

describe("Shortcuts", () => {
  it("lists every key and closes", async () => {
    const onClose = vi.fn();
    render(<Shortcuts onClose={onClose} />);
    const dialog = screen.getByRole("dialog", { name: "Keyboard shortcuts" });
    expect([...dialog.querySelectorAll("kbd")].map((k) => k.textContent)).toEqual(["j", "k", "a", "r", "?", "Esc"]);
    expect(screen.getByRole("button", { name: "Close" })).toHaveFocus();
    await userEvent.click(screen.getByRole("button", { name: "Close" }));
    expect(onClose).toHaveBeenCalled();
  });
});
