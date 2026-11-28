import { render } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { DocumentText } from "./DocumentText";

const text = "😀 Report. Ann, aged 54.\n<b>not bold</b>\n";

describe("DocumentText", () => {
  it("renders the text exactly, as text, never as HTML", () => {
    const { container } = render(<DocumentText text={text} spans={[]} activeKey={null} />);
    expect(container.querySelector("b")).toBeNull();
    expect(container.textContent).toBe(text);
  });

  it("marks every cited span and flags the active field's spans", () => {
    const { container } = render(
      <DocumentText
        text={text}
        spans={[
          { start: 10, end: 13, key: "f_name" },
          { start: 15, end: 22, key: "f_years" },
        ]}
        activeKey="f_years"
      />,
    );
    const marks = [...container.querySelectorAll("mark")];
    expect(marks.map((m) => m.textContent)).toEqual(["Ann", "aged 54"]);
    expect(container.querySelectorAll("mark[data-active]")).toHaveLength(1);
    expect(container.querySelector("mark[data-active]")?.textContent).toBe("aged 54");
  });

  it("scrolls the first active span into view", () => {
    const scroll = vi.fn();
    Element.prototype.scrollIntoView = scroll;
    const { container, rerender } = render(
      <DocumentText text={text} spans={[{ start: 10, end: 13, key: "f_name" }]} activeKey={null} />,
    );
    expect(scroll).not.toHaveBeenCalled();
    rerender(<DocumentText text={text} spans={[{ start: 10, end: 13, key: "f_name" }]} activeKey="f_name" />);
    expect(scroll).toHaveBeenCalledTimes(1);
    expect(scroll.mock.contexts[0]).toBe(container.querySelector("mark[data-active]"));
  });

  it("says so when the document has no text", () => {
    const { getByText } = render(<DocumentText text="" spans={[]} activeKey={null} />);
    expect(getByText("This document has no extractable text.")).toBeInTheDocument();
  });

  it("scrolls again when the text becomes visible", () => {
    const scroll = vi.fn();
    Element.prototype.scrollIntoView = scroll;
    const spans = [{ start: 10, end: 13, key: "f_name" }];
    const { rerender } = render(<DocumentText text={text} spans={spans} activeKey="f_name" revealKey="fields" />);
    rerender(<DocumentText text={text} spans={spans} activeKey="f_name" revealKey="text" />);
    expect(scroll).toHaveBeenCalledTimes(2);
  });

  it("selects a field when its highlighted quote is clicked, cycling through fields that share it", async () => {
    const onSelectKey = vi.fn();
    const spans = [
      { start: 10, end: 13, key: "f_name" },
      { start: 10, end: 13, key: "f_kind" },
    ];
    const { container, rerender } = render(
      <DocumentText text={text} spans={spans} activeKey={null} onSelectKey={onSelectKey} />,
    );
    await userEvent.click(container.querySelector("mark")!);
    expect(onSelectKey).toHaveBeenLastCalledWith("f_name");

    rerender(<DocumentText text={text} spans={spans} activeKey="f_name" onSelectKey={onSelectKey} />);
    await userEvent.click(container.querySelector("mark")!);
    expect(onSelectKey).toHaveBeenLastCalledWith("f_kind");
  });
});
