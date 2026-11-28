import { ReviewApp } from "../pages/ReviewApp.js";
import {
  loadCatalog,
  loadOutput,
  loadText,
  outputIds,
  overlappingPair,
  sliceCodePoints,
  soleQuoteField,
} from "../support/oracle.js";
import { expect, test } from "../support/test.js";

const catalog = loadCatalog();
const labelOf = (id: string) => catalog.fields.find((f) => f.id === id)?.label ?? id;
const norm = (s: string) => s.replace(/\s+/g, " ").trim();
const exactMark = (app: ReviewApp, quote: string) =>
  app.text.root.locator("mark.cite").filter({ hasText: new RegExp(`^\\s*${norm(quote).replace(/[.*+?^${}()|[\]\\]/g, "\\$&").replace(/ /g, "\\s+")}\\s*$`) });
const squash = (s: string) => s.replace(/\s+/g, "");

function firstDoc(): string {
  const [id] = outputIds();
  if (!id) throw new Error("the output folder holds no documents");
  return id;
}

test("selecting a field marks its quotes strongly and scrolls the first into view", async ({ page }) => {
  const app = new ReviewApp(page);
  const id = outputIds().find((d) => loadOutput(d).cases[0]?.fields) ?? firstDoc();
  const output = loadOutput(id).cases[0]!;
  const [fieldId, result] = Object.entries(output.fields)
    .filter(([, r]) => r.status === "extracted")
    .sort((a, b) => (b[1].provenance?.length ?? 0) - (a[1].provenance?.length ?? 0))[0]!;
  const text = loadText(id);
  await app.goto(`#/${id}/${output.case_index}`);

  await app.fields.select(labelOf(fieldId));

  await expect(app.text.activeMarks().first()).toBeVisible();
  const spans = [...(result.provenance ?? [])].sort((a, b) => a.start - b.start);
  const expected = spans.map((p) => sliceCodePoints(text, p.start, p.end)).join("");
  await expect.poll(async () => squash(await app.text.activeText())).toBe(squash(expected));
  await expect(app.text.activeMarks().first()).toBeInViewport();
});

test("every cited quote is faintly marked", async ({ page }) => {
  const app = new ReviewApp(page);
  const id = firstDoc();
  const output = loadOutput(id).cases[0]!;
  const text = loadText(id);
  await app.goto(`#/${id}/${output.case_index}`);

  await expect(app.text.marks().first()).toBeVisible();
  const all = squash((await app.text.marks().allTextContents()).join(""));
  const quotes = Object.values(output.fields).flatMap((r) => r.provenance ?? []);
  expect(quotes.length).toBeGreaterThan(0);
  for (const p of quotes) {
    const quote = sliceCodePoints(text, p.start, p.end);
    expect(all).toContain(squash(quote));
  }
  await expect(app.text.activeMarks()).toHaveCount(0);
});

test("clicking a quote selects its field", async ({ page }) => {
  const app = new ReviewApp(page);
  const id = outputIds().find((d) => soleQuoteField(d));
  const sole = id ? soleQuoteField(id) : undefined;
  if (!id || !sole) throw new Error("no output has a field with a quote of its own");
  await app.goto(`#/${id}/${sole.caseIndex}`);

  await exactMark(app, sole.quote).click();

  await expect(app.fields.row(labelOf(sole.fieldId)).locator(".field-head")).toHaveAttribute("aria-pressed", "true");
  await expect(page).toHaveURL(new RegExp(`#/${id}/${sole.caseIndex}/${sole.fieldId}$`));
});

test("clicking a shared quote cycles through the fields that cite it", async ({ page }) => {
  const app = new ReviewApp(page);
  const pair = overlappingPair();
  if (!pair) throw new Error("no output has two fields sharing a quote");
  await app.goto(`#/${pair.docId}/${pair.caseIndex}`);
  const mark = exactMark(app, pair.quote);
  const selected = async () => ({
    a: await app.fields.isSelected(labelOf(pair.a)),
    b: await app.fields.isSelected(labelOf(pair.b)),
  });

  await mark.click();
  await expect.poll(selected).toEqual({ a: true, b: false });
  await mark.click();
  await expect.poll(selected).toEqual({ a: false, b: true });
  await mark.click();
  await expect.poll(selected).toEqual({ a: true, b: false });
});

test("a field with no quote says so when selected", async ({ page }) => {
  const app = new ReviewApp(page);
  const id = outputIds().find((d) =>
    catalog.fields.some((f) => loadOutput(d).cases[0]?.fields[f.id]?.status !== "extracted"),
  );
  if (!id) throw new Error("no output has a field without a value");
  const output = loadOutput(id).cases[0]!;
  const field = catalog.fields.find(
    (f) => (output.fields[f.id]?.provenance?.length ?? 0) === 0 && output.fields[f.id]?.status !== "extracted",
  );
  if (!field) throw new Error("no field without a quote");
  await app.goto(`#/${id}/${output.case_index}`);

  await app.fields.select(field.label);

  await expect(app.fields.row(field.label)).toContainText("Nothing in the document is quoted");
});
