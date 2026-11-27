import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { App } from "./App";
import { ApiError } from "./api/client";
import { fakeApi } from "./test/fixtures";

const api = () => fakeApi();

beforeEach(() => {
  window.history.replaceState(null, "", "/");
  Element.prototype.scrollIntoView = vi.fn();
});

describe("App", () => {
  it("shows a loading state, then an error with a working retry when the API is down", async () => {
    let calls = 0;
    const api = fakeApi({
      documents: async () => {
        calls++;
        if (calls === 1) {
          throw new ApiError(0, "Cannot reach the API: Failed to fetch");
        }
        return fakeApi().documents();
      },
    });
    render(<App api={api} />);
    expect(screen.getByRole("status")).toHaveAttribute("aria-busy", "true");

    expect(await screen.findByRole("alert")).toHaveTextContent("Cannot reach the API");
    await userEvent.click(screen.getByRole("button", { name: "Try again" }));

    expect(await screen.findByRole("navigation", { name: "Documents" })).toBeInTheDocument();
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("shows a document error in the text pane with a retry, keeping the list", async () => {
    let calls = 0;
    const api = fakeApi({
      document: async (id) => {
        calls++;
        if (calls === 1) {
          throw new ApiError(404, "No document " + id);
        }
        return fakeApi().document(id);
      },
    });
    window.history.replaceState(null, "", "/#/T1/0");
    render(<App api={api} />);

    expect(await screen.findByRole("alert")).toHaveTextContent("No document T1");
    expect(screen.getByRole("navigation", { name: "Documents" })).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(await screen.findByRole("heading", { name: "Report title" })).toBeInTheDocument();
  });

  it("filters the fields to one risk level from the summary", async () => {
    window.history.replaceState(null, "", "/#/T1/0");
    render(<App api={api()} />);
    await userEvent.click(await screen.findByRole("button", { name: "1 Conflict" }));

    expect(screen.getAllByTestId("field-row").map((r) => r.dataset.field)).toEqual(["f_amount"]);
    await userEvent.click(screen.getByRole("button", { name: /^All/ }));
    expect(screen.getAllByTestId("field-row")).toHaveLength(7);
  });

  it("warns above the text when the document holds instructions to automated systems", async () => {
    const flagged = fakeApi({
      document: async (id) => {
        const d = await fakeApi().document(id);
        return { ...d, extraction: { ...d.extraction, flags: ["possible_prompt_injection"] } };
      },
    });
    window.history.replaceState(null, "", "/#/T1/0");
    render(<App api={flagged} />);
    expect(await screen.findByRole("note")).toHaveTextContent(/automated systems/i);
  });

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
