import { ReviewApp } from "../pages/ReviewApp.js";
import { loadCatalog, loadOutput, outputIds } from "../support/oracle.js";
import { expect, test } from "../support/test.js";

function firstIdWhere(predicate: (id: string) => boolean, what: string): string {
  const id = outputIds().find(predicate);
  if (!id) throw new Error(`no document in the output folder has ${what}`);
  return id;
}

function firstId(): string {
  const [id] = outputIds();
  if (!id) throw new Error("the output folder holds no documents");
  return id;
}

const multiCase = () => firstIdWhere((id) => loadOutput(id).cases.length >= 2, "two or more cases");

test("opening a document shows its title and id and puts it in the URL", async ({ page }) => {
  const app = new ReviewApp(page);
  const id = firstId();
  await app.goto();
  const title = (await app.documents.link(id).locator(".doc-title").textContent()) ?? "";
  expect(title).not.toBe("");

  await app.documents.open(id);

  await expect(app.documents.link(id)).toHaveAttribute("aria-current", "page");
  await expect(page.getByRole("heading", { level: 2, name: title })).toBeVisible();
  await expect(page).toHaveURL(new RegExp(`#/${id}/0$`));
});

test("a document with two cases has a tab per case and switching keeps the URL in step", async ({ page }) => {
  const app = new ReviewApp(page);
  const id = multiCase();
  const cases = loadOutput(id).cases;
  await app.goto(`#/${id}/0`);

  await expect(page.getByRole("tablist", { name: "Cases" }).getByRole("tab")).toHaveCount(cases.length);
  for (const { label } of cases) await expect(app.fields.caseTab(label)).toBeVisible();
  await expect(app.fields.caseTab(cases[0]!.label)).toHaveAttribute("aria-selected", "true");

  await app.fields.caseTab(cases[1]!.label).click();

  await expect(app.fields.caseTab(cases[1]!.label)).toHaveAttribute("aria-selected", "true");
  await expect(app.fields.caseTab(cases[0]!.label)).toHaveAttribute("aria-selected", "false");
  await expect(page).toHaveURL(new RegExp(`#/${id}/1$`));
});

test("the selection survives a reload", async ({ page }) => {
  const app = new ReviewApp(page);
  const id = multiCase();
  const cases = loadOutput(id).cases;
  const field = loadCatalog().fields[0]!;
  await app.goto(`#/${id}/1/${field.id}`);
  await expect(app.fields.caseTab(cases[1]!.label)).toHaveAttribute("aria-selected", "true");

  await page.reload();

  await expect(app.fields.caseTab(cases[1]!.label)).toHaveAttribute("aria-selected", "true");
  await expect(app.fields.row(field.label).locator(".field-head")).toHaveAttribute("aria-pressed", "true");
  expect(await app.fields.isSelected(field.label)).toBe(true);
});

test("a document with no case explains why", async ({ page }) => {
  const app = new ReviewApp(page);
  const id = firstIdWhere((candidate) => {
    const output = loadOutput(candidate);
    return output.cases.length === 0 && output.flags.includes("no_adverse_event");
  }, "no case and the no_adverse_event flag");
  const reason = loadOutput(id)
    .flags.find((flag) => flag.startsWith("no_case_reason:"))!
    .replace(/^no_case_reason:\s*/, "");
  await app.goto(`#/${id}/0`);

  await expect(app.text.noCase).toBeVisible();
  await expect(page.locator(".no-case-reason")).toHaveText(reason);
});
