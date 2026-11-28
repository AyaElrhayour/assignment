import { ReviewApp } from "../pages/ReviewApp.js";
import { ShortcutsDialog } from "../pages/ShortcutsDialog.js";
import { loadCatalog, distinctDocumentsWithCases, loadOutput, panelLabels } from "../support/oracle.js";
import { clearAll } from "../support/review.js";
import { expect, test } from "../support/test.js";

const catalog = loadCatalog();
const docId = distinctDocumentsWithCases(2)[1]!;
const caseIndex = loadOutput(docId).cases[0]!.case_index;
const labels = panelLabels(catalog);

test.beforeEach(async ({ page }) => {
  const app = new ReviewApp(page);
  await app.goto(`#/${docId}/${caseIndex}`);
  await expect.poll(() => app.fields.rowLabels()).toEqual(labels);
});

test.afterEach(async ({ request }) => {
  await clearAll(request, docId);
});

test("j and k move through the fields in order", async ({ page }) => {
  const app = new ReviewApp(page);
  await page.keyboard.press("j");
  await expect.poll(() => app.fields.isSelected(labels[0]!)).toBe(true);
  await page.keyboard.press("j");
  await expect.poll(() => app.fields.isSelected(labels[1]!)).toBe(true);
  expect(await app.fields.isSelected(labels[0]!)).toBe(false);
  await page.keyboard.press("k");
  await expect.poll(() => app.fields.isSelected(labels[0]!)).toBe(true);
  expect(await app.fields.isSelected(labels[1]!)).toBe(false);
});

test("a accepts and moves on, r rejects and moves on", async ({ page }) => {
  const app = new ReviewApp(page);
  await page.keyboard.press("j");
  await expect.poll(() => app.fields.isSelected(labels[0]!)).toBe(true);

  await page.keyboard.press("a");
  await expect(app.fields.decision(labels[0]!)).toHaveText("Accepted");
  await expect.poll(() => app.fields.isSelected(labels[1]!)).toBe(true);

  await page.keyboard.press("r");
  await expect(app.fields.decision(labels[1]!)).toHaveText("Rejected");
  await expect.poll(() => app.fields.isSelected(labels[2]!)).toBe(true);
});

test("? opens the shortcuts list and Esc closes it", async ({ page }) => {
  const shortcuts = new ShortcutsDialog(page);
  await expect(shortcuts.dialog).toHaveCount(0);
  await page.keyboard.press("?");
  await expect(shortcuts.dialog).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(shortcuts.dialog).toHaveCount(0);

  await page.keyboard.press("?");
  await expect(shortcuts.dialog).toBeVisible();
  await shortcuts.close();
  await expect(shortcuts.dialog).toHaveCount(0);
});

test("keys do nothing while typing in an edit box", async ({ page }) => {
  const app = new ReviewApp(page);
  const field = catalog.fields.find((f) => f.type === "string")!;
  const label = field.label;
  await app.fields.select(label);
  await expect.poll(() => app.fields.isSelected(label)).toBe(true);

  const form = await app.fields.edit(label);
  const box = form.getByLabel(label);
  await box.fill("");
  await box.press("j");
  await box.press("a");
  await box.press("?");

  await expect(box).toHaveValue("ja?");
  await expect(new ShortcutsDialog(page).dialog).toHaveCount(0);
  await expect(app.fields.decision(label)).toHaveCount(0);
  expect(await app.fields.isSelected(label)).toBe(true);
});
