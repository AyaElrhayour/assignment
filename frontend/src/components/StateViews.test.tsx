import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { ErrorState, InjectionWarning, Loading, NoCases } from "./StateViews";

describe("Loading", () => {
  it("is a busy status with a label for screen readers", () => {
    render(<Loading label="Loading document" />);
    const status = screen.getByRole("status");
    expect(status).toHaveAttribute("aria-busy", "true");
    expect(status).toHaveAccessibleName("Loading document");
  });
});

describe("ErrorState", () => {
  it("shows the message and retries", async () => {
    const onRetry = vi.fn();
    render(<ErrorState title="Could not load the documents" message="Cannot reach the API" onRetry={onRetry} />);
    expect(screen.getByRole("alert")).toHaveTextContent("Could not load the documents");
    expect(screen.getByRole("alert")).toHaveTextContent("Cannot reach the API");
    await userEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });
});

describe("NoCases", () => {
  it("explains why there is no case, with the reason as a sentence and the flags as chips", () => {
    render(<NoCases flags={["no_adverse_event", "no_case_reason: Nobody took the product."]} />);
    expect(screen.getByRole("heading", { name: "No reportable case" })).toBeInTheDocument();
    expect(screen.getByText("Nobody took the product.")).toBeInTheDocument();
    expect(screen.getAllByRole("listitem").map((li) => li.textContent)).toEqual(["no adverse event"]);
  });

  it("says so plainly when the file could not be read", () => {
    render(<NoCases flags={["unsupported_format"]} />);
    expect(screen.getByText(/no text to extract from/i)).toBeInTheDocument();
  });

  it("says so plainly when extraction failed", () => {
    render(<NoCases flags={["extraction_failed"]} />);
    expect(screen.getByText(/failed for this document after a retry/i)).toBeInTheDocument();
  });
});

describe("InjectionWarning", () => {
  it("warns only when the document was flagged", () => {
    const { rerender, container } = render(<InjectionWarning flags={["multiple_patients"]} />);
    expect(container).toBeEmptyDOMElement();
    rerender(<InjectionWarning flags={["possible_prompt_injection"]} />);
    expect(screen.getByRole("note")).toHaveTextContent(/addressed to automated systems/i);
  });
});
