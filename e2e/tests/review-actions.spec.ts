import { ReviewApp } from "../pages/ReviewApp.js";
import {
  loadCatalog,
  loadOutput,
  outputIds,
  panelLabels,
  type CaseOutput,
  type FieldDef,
} from "../support/oracle.js";
import { clearAll, reviewFile } from "../support/review.js";
import { expect, test } from "../support/test.js";

const catalog = loadCatalog();
const docId = outputIds()[1]!;
const output = loadOutput(docId);

function extractedIn(c: CaseOutput, types: string[]): FieldDef | undefined {
  return catalog.fields.find((f) => types.includes(f.type) && c.fields[f.id]?.status === "extracted");
}

function target(types: string[]): { c: CaseOutput; field: FieldDef } {
  for (const c of output.cases) {
    const field = extractedIn(c, types);
    if (field) return { c, field };
  }
  throw new Error(`${docId} has no extracted ${types.join("/")} field`);
}

function firstExtractedLabel(c: CaseOutput): string {
  const field = catalog.fields.find((f) => c.fields[f.id]?.status === "extracted");
  if (!field) throw new Error(`${docId} case ${c.case_index} has no extracted field`);
  return panelLabels(catalog, [field])[0]!;
}

function validNewValue(field: FieldDef, old: number): number {
  const { min, max } = field.validation ?? {};
  const candidates = [old + 1, old - 1, min, max].filter(
    (v): v is number => v !== undefined && v !== old && (min === undefined || v >= min) && (max === undefined || v <= max),
  );
  if (!candidates[0] && candidates[0] !== 0) throw new Error(`no valid replacement for ${field.id}`);
  return candidates[0];
}

test.afterEach(async ({ request }) => {
  await clearAll(request, docId);
});

test("accept marks the field, updates progress and survives a reload", async ({ page }) => {
  const app = new ReviewApp(page);
  const c = output.cases[0]!;
  const field = catalog.fields.find((f) => c.fields[f.id]?.status === "extracted")!;
  const label = firstExtractedLabel(c);
  const total = output.cases.length * catalog.fields.length;
  await app.goto(`#/${docId}/${c.case_index}`);

  await app.fields.accept(label);
  await expect(app.fields.decision(label)).toHaveText("Accepted");
  await expect(app.documents.progress(docId)).toContainText(`1/${total} reviewed`);

  await page.reload();
  await expect(app.fields.decision(label)).toHaveText("Accepted");
  const saved = reviewFile(docId) as Record<string, Record<string, { action: string }>>;
  expect(saved[String(c.case_index)]?.[field.id]?.action).toBe("accept");
});

test("reject then undo returns the field to undecided", async ({ page }) => {
  const app = new ReviewApp(page);
  const c = output.cases[0]!;
  const label = firstExtractedLabel(c);
  await app.goto(`#/${docId}/${c.case_index}`);

  await app.fields.reject(label);
  await expect(app.fields.decision(label)).toHaveText("Rejected");

  await app.fields.undo(label);
  await expect(app.fields.decision(label)).toHaveCount(0);
  await expect.poll(() => reviewFile(docId)).toEqual({});
});

test("a valid edit is saved and shown apart from the model value", async ({ page }) => {
  const app = new ReviewApp(page);
  const { c, field } = target(["integer", "number"]);
  const old = c.fields[field.id]!.value as number;
  const next = validNewValue(field, old);
  const label = panelLabels(catalog, [field])[0]!;
  await app.goto(`#/${docId}/${c.case_index}`);

  const form = await app.fields.edit(label);
  await form.getByLabel(label).fill(String(next));
  await form.getByRole("button", { name: "Save" }).click();

  await expect(app.fields.decision(label)).toHaveText("Edited");
  await expect(app.fields.row(label).locator("p.field-model")).toHaveText(`Model: ${old}`);
  await expect(app.fields.row(label).getByLabel(label)).toHaveValue(String(next));
});

test.describe("refused edit", () => {
  test.use({ ignoredConsoleErrors: [/Failed to load resource.*status of 400/] });

  test("an invalid edit is refused with the server's reason", async ({ page }) => {
    const app = new ReviewApp(page);
    const withMax = catalog.fields.find((f) => f.validation?.max !== undefined && ["integer", "number"].includes(f.type));
    const withPattern = catalog.fields.find((f) => f.type === "string" && f.validation?.pattern);
    const field = withMax ?? withPattern;
    if (!field) throw new Error("no catalog field has a max or a pattern");
    const c = output.cases.find((x) => x.fields[field.id]);
    if (!c) throw new Error(`${docId} has no case with ${field.id}`);
    const label = panelLabels(catalog, [field])[0]!;
    const bad = withMax ? String(withMax.validation!.max! + 1) : "not a match 123";
    await app.goto(`#/${docId}/${c.case_index}`);

    const form = await app.fields.edit(label);
    await form.getByLabel(label).fill(bad);
    const refused = page.waitForResponse((r) => r.request().method() === "PATCH");
    await form.getByRole("button", { name: "Save" }).click();
    expect((await refused).status()).toBe(400);

    await expect(app.fields.editorError(label)).toContainText(withMax ? "above max" : "does not match pattern");
    await expect(app.fields.decision(label)).toHaveCount(0);
  });
});
