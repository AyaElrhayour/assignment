import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { App } from "./App";
import { fakeApi } from "./test/fixtures";

beforeEach(() => {
  window.history.replaceState(null, "", "/");
  Element.prototype.scrollIntoView = vi.fn();
});

describe("App", () => {
  it("lists the documents and opens one", async () => {
    render(<App api={fakeApi()} />);
    const list = await screen.findByRole("navigation", { name: "Documents" });
    expect(within(list).getAllByRole("link").map((a) => a.dataset.doc)).toEqual(["T1", "T2"]);

    await userEvent.click(within(list).getByText("Report title"));

    expect(await screen.findByRole("heading", { name: "Report title" })).toBeInTheDocument();
    expect(screen.getByTestId("document-text").textContent).toContain("Ann, aged 54");
    expect(screen.getByRole("textbox", { name: "Name" })).toHaveValue("Ann");
    expect(window.location.hash).toBe("#/T1/0");
  });

  it("highlights the quotes of a selected field and puts it in the URL", async () => {
    window.history.replaceState(null, "", "/#/T1/0");
    render(<App api={fakeApi()} />);

    await userEvent.click(await screen.findByRole("button", { name: /Years/ }));

    expect(document.querySelector("mark[data-active]")?.textContent).toBe("aged 54");
    expect(window.location.hash).toBe("#/T1/0/f_years");
  });

  it("restores document, case and field from the URL", async () => {
    window.history.replaceState(null, "", "/#/T1/1/f_name");
    render(<App api={fakeApi()} />);

    expect(await screen.findByRole("textbox", { name: "Name" })).toHaveValue("Bo");
    expect(document.querySelector("mark[data-active]")?.textContent).toBe("She");
  });

  it("switches cases with the case tabs", async () => {
    window.history.replaceState(null, "", "/#/T1/0");
    render(<App api={fakeApi()} />);
    const tabs = await screen.findByRole("tablist", { name: "Cases" });

    await userEvent.click(within(tabs).getByRole("tab", { name: /Second patient/ }));

    expect(screen.getByRole("textbox", { name: "Name" })).toHaveValue("Bo");
    expect(within(tabs).getByRole("tab", { name: /Second patient/ })).toHaveAttribute("aria-selected", "true");
    expect(window.location.hash).toBe("#/T1/1");
  });

  it("shows no case tabs for a document with a single case or none", async () => {
    window.history.replaceState(null, "", "/#/T2/0");
    render(<App api={fakeApi()} />);
    expect(await screen.findByRole("heading", { name: "Second report" })).toBeInTheDocument();
    expect(screen.queryByRole("tablist", { name: "Cases" })).toBeNull();
    expect(screen.getByRole("heading", { name: "No reportable case" })).toBeInTheDocument();
  });

  it("shows the no-case reason as a sentence and only flag codes as chips", async () => {
    const api = fakeApi({
      document: async (id) => ({
        id,
        title: "Complaint",
        text: "Text.\n",
        extraction: {
          document_id: id,
          catalog_version: "t-1",
          model: "anthropic/m",
          flags: ["no_adverse_event", "no_case_reason: Nobody took the product."],
          cases: [],
        },
      }),
    });
    window.history.replaceState(null, "", "/#/T2/0");
    render(<App api={api} />);
    expect(await screen.findByText("Nobody took the product.")).toBeInTheDocument();
    const panel = screen.getByRole("heading", { name: "No reportable case" }).parentElement!;
    expect(within(panel).getAllByRole("listitem").map((li) => li.textContent)).toEqual(["no adverse event"]);
  });
});
