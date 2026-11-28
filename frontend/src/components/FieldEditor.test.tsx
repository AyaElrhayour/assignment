import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import type { FieldDef } from "../api/types";
import { catalog } from "../test/fixtures";
import { FieldEditor } from "./FieldEditor";

const field = (id: string): FieldDef => catalog.fields.find((f) => f.id === id)!;

async function save(id: string, initial: unknown, edit: () => Promise<void>) {
  const onSave = vi.fn();
  render(<FieldEditor field={field(id)} initial={initial as never} onSave={onSave} onCancel={vi.fn()} />);
  await edit();
  await userEvent.click(screen.getByRole("button", { name: "Save" }));
  return onSave.mock.calls[0]?.[0];
}

describe("FieldEditor", () => {
  it("edits text", async () => {
    const v = await save("f_name", "Ann", async () => {
      await userEvent.clear(screen.getByRole("textbox", { name: "Name" }));
      await userEvent.type(screen.getByRole("textbox", { name: "Name" }), "Anne");
    });
    expect(v).toBe("Anne");
  });

  it("edits whole numbers as numbers", async () => {
    const v = await save("f_years", 54, async () => {
      await userEvent.clear(screen.getByRole("spinbutton", { name: "Years" }));
      await userEvent.type(screen.getByRole("spinbutton", { name: "Years" }), "45");
    });
    expect(v).toBe(45);
  });

  it("sends an empty number as null so the server explains why it is refused", async () => {
    const v = await save("f_amount", undefined, async () => {});
    expect(v).toBeNull();
  });

  it("picks one option code", async () => {
    const v = await save("f_kind", "k_b", async () => {
      await userEvent.selectOptions(screen.getByRole("combobox", { name: "Kind" }), "Kind A");
    });
    expect(v).toBe("k_a");
  });

  it("toggles several option codes", async () => {
    const v = await save("f_tags", ["t_y"], async () => {
      await userEvent.click(screen.getByRole("checkbox", { name: "Tag X" }));
      await userEvent.click(screen.getByRole("checkbox", { name: "Tag Y" }));
    });
    expect(v).toEqual(["t_x"]);
  });

  it("edits a list one item per line, dropping blank lines", async () => {
    const v = await save("f_items", ["iron"], async () => {
      await userEvent.type(screen.getByRole("textbox", { name: "Items" }), "{enter}{enter}folic acid");
    });
    expect(v).toEqual(["iron", "folic acid"]);
  });

  it("edits a date in ISO form", async () => {
    const v = await save("f_when", "2025-05-04", async () => {});
    expect(v).toBe("2025-05-04");
  });

  it("cancels without saving", async () => {
    const onSave = vi.fn();
    const onCancel = vi.fn();
    render(<FieldEditor field={field("f_name")} initial="Ann" onSave={onSave} onCancel={onCancel} />);
    await userEvent.click(screen.getByRole("button", { name: "Cancel" }));
    expect(onCancel).toHaveBeenCalled();
    expect(onSave).not.toHaveBeenCalled();
  });
});
