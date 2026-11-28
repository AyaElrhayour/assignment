import { render, screen, waitFor, within } from "@testing-library/react";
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

    expect(await screen.findByRole("alert")).toHaveTextContent("The API is not running");
    await userEvent.click(screen.getByRole("button", { name: "Try again" }));

    expect(await screen.findByRole("navigation", { name: "Documents" })).toBeInTheDocument();
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("explains an unreachable API in plain words", async () => {
    const api = fakeApi({
      documents: async () => {
        throw new ApiError(502, "Request failed with status 502");
      },
    });
    render(<App api={api} />);
    expect(await screen.findByRole("alert")).toHaveTextContent("The API is not running");
    expect(screen.getByRole("alert")).toHaveTextContent("./start.sh");
  });

  it("tells the reviewer where fields will appear before a document is chosen", async () => {
    render(<App api={fakeApi()} />);
    expect(await screen.findByText("Choose a document to see its fields.")).toBeInTheDocument();
  });

  it("shows the case label when a document has a single case", async () => {
    const single = fakeApi({
      document: async (id) => {
        const d = await fakeApi().document("T1");
        return { ...d, id, extraction: { ...d.extraction, cases: d.extraction.cases.slice(0, 1) } };
      },
    });
    window.history.replaceState(null, "", "/#/T1/0");
    render(<App api={single} />);
    expect(await screen.findByText("Ann, 54")).toBeInTheDocument();
  });

  it("opens the text on a narrow screen when a field is selected", async () => {
    window.matchMedia = vi.fn().mockImplementation((q: string) => ({
      matches: q.includes("max-width"),
      media: q,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
    }));
    window.history.replaceState(null, "", "/#/T1/0");
    const { container } = render(<App api={fakeApi()} />);
    await userEvent.click(await screen.findByRole("button", { name: "Fields" }));
    expect(container.querySelector(".app")).toHaveAttribute("data-pane", "fields");
    await userEvent.click(screen.getByRole("button", { name: /Years/ }));
    expect(container.querySelector(".app")).toHaveAttribute("data-pane", "text");
    Reflect.deleteProperty(window, "matchMedia");
  });

  it("stores a review decision, shows it and refreshes the document progress", async () => {
    const review = vi.fn(async (_id: string, _c: number, _f: string, request: { action: string; value?: unknown }) =>
      request.action === "clear" ? null : { ...request, at: "t" },
    );
    let listed = 0;
    const api = fakeApi({
      review: review as never,
      documents: async () => {
        listed++;
        return fakeApi().documents();
      },
    });
    window.history.replaceState(null, "", "/#/T1/0");
    render(<App api={api} />);
    const row = (await screen.findAllByTestId("field-row")).find((r) => r.dataset.field === "f_years")!;

    await userEvent.click(within(row).getByRole("button", { name: "Accept" }));

    expect(review).toHaveBeenCalledWith("T1", 0, "f_years", { action: "accept" });
    expect(await within(row).findByText("Accepted")).toBeInTheDocument();
    expect(listed).toBe(2);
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
        review: {},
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

  it("lists possible duplicates and opens them side by side", async () => {
    const api = fakeApi({
      duplicates: async () => ({ groups: [{ document_ids: ["T1", "T2"], confidence: "low", reason: "Unconfirmed." }] }),
    });
    render(<App api={api} />);
    const dupes = await screen.findByRole("navigation", { name: "Possible duplicates" });

    await userEvent.click(within(dupes).getByRole("link", { name: /T1.*T2/ }));

    expect(window.location.hash).toBe("#/compare/T1/T2");
    expect(await screen.findByText("Unconfirmed.")).toBeInTheDocument();
    expect(screen.getAllByTestId("document-text")).toHaveLength(2);
  });

  it("says so when the possible duplicates cannot be loaded, instead of showing none", async () => {
    const api = fakeApi({
      duplicates: async () => {
        throw new ApiError(500, "Request failed with status 500");
      },
    });
    render(<App api={api} />);
    expect(await screen.findByText(/Possible duplicates could not be loaded/)).toBeInTheDocument();
    expect(screen.getByRole("navigation", { name: "Documents" })).toBeInTheDocument();
  });

  describe("keyboard and quote selection", () => {
    const selectedRow = () =>
      screen.getAllByTestId("field-row").find((r) => r.hasAttribute("data-selected"))?.dataset.field;

    it("selects a field by clicking its highlighted quote", async () => {
      window.history.replaceState(null, "", "/#/T1/0");
      render(<App api={fakeApi()} />);
      await screen.findByTestId("document-text");
      const mark = [...document.querySelectorAll("mark")].find((m) => m.textContent === "aged 54")!;

      await userEvent.click(mark);

      expect(selectedRow()).toBe("f_years");
      expect(window.location.hash).toBe("#/T1/0/f_years");
    });

    it("moves through fields with j and k in display order", async () => {
      window.history.replaceState(null, "", "/#/T1/0");
      render(<App api={fakeApi()} />);
      await screen.findByTestId("document-text");

      await userEvent.keyboard("j");
      expect(selectedRow()).toBe("f_name");
      await userEvent.keyboard("jj");
      expect(selectedRow()).toBe("f_kind");
      await userEvent.keyboard("k");
      expect(selectedRow()).toBe("f_years");
    });

    it("follows the risk filter when moving", async () => {
      window.history.replaceState(null, "", "/#/T1/0");
      render(<App api={fakeApi()} />);
      await userEvent.click(await screen.findByRole("button", { name: "1 Conflict" }));

      await userEvent.keyboard("j");
      expect(selectedRow()).toBe("f_amount");
      await userEvent.keyboard("j");
      expect(selectedRow()).toBe("f_amount");
    });

    it("accepts and rejects the selected field, then moves on", async () => {
      const review = vi.fn(async (_d: string, _c: number, _f: string, request: { action: string }) => ({
        action: request.action,
        at: "t",
      }));
      window.history.replaceState(null, "", "/#/T1/0/f_years");
      render(<App api={fakeApi({ review: review as never })} />);
      await screen.findByTestId("document-text");

      await userEvent.keyboard("a");
      expect(review).toHaveBeenLastCalledWith("T1", 0, "f_years", { action: "accept" });
      await waitFor(() => expect(selectedRow()).toBe("f_kind"));
      await userEvent.keyboard("r");
      expect(review).toHaveBeenLastCalledWith("T1", 0, "f_kind", { action: "reject" });
    });

    it("shows why a keyboard decision could not be saved", async () => {
      const review = vi.fn(async () => {
        throw new ApiError(0, "Cannot reach the API: Failed to fetch");
      });
      window.history.replaceState(null, "", "/#/T1/0/f_years");
      render(<App api={fakeApi({ review: review as never })} />);
      await screen.findByTestId("document-text");

      await userEvent.keyboard("a");

      expect(await screen.findByRole("alert")).toHaveTextContent(/could not be saved/);
      expect(selectedRow()).toBe("f_years");
    });

    it("ignores shortcuts while typing", async () => {
      window.history.replaceState(null, "", "/#/T1/0/f_name");
      render(<App api={fakeApi()} />);
      const row = (await screen.findAllByTestId("field-row")).find((r) => r.dataset.field === "f_name")!;
      await userEvent.click(within(row).getByRole("button", { name: "Edit" }));

      await userEvent.type(within(row).getByRole("textbox", { name: "Name" }), "jk");

      expect(selectedRow()).toBe("f_name");
      expect(within(row).getByRole("textbox", { name: "Name" })).toHaveValue("Annjk");
    });

    it("shows and hides the shortcut list with ? and Escape", async () => {
      window.history.replaceState(null, "", "/#/T1/0");
      render(<App api={fakeApi()} />);
      await screen.findByTestId("document-text");

      await userEvent.keyboard("?");
      expect(screen.getByRole("dialog", { name: "Keyboard shortcuts" })).toHaveTextContent("Accept");
      await userEvent.keyboard("{Escape}");
      expect(screen.queryByRole("dialog", { name: "Keyboard shortcuts" })).toBeNull();
    });
  });
});
