import { ReviewApp } from "../pages/ReviewApp.js";
import { extractedExample, loadCatalog, loadOutput, outputIds } from "../support/oracle.js";
import { expect, test } from "../support/test.js";

const catalog = loadCatalog();

test("sections and fields follow catalog order", async ({ page }) => {
  const app = new ReviewApp(page);
  const [id] = outputIds();
  const populated = catalog.sections.filter((s) => catalog.fields.some((f) => f.section === s.id));
  const labels = populated.flatMap((s) => catalog.fields.filter((f) => f.section === s.id).map((f) => f.label));
  expect(loadOutput(id).cases.length).toBeGreaterThan(0);

  await app.goto(`#/${id}/0`);

  await expect(app.fields.row(labels[0])).toBeVisible();
  expect(await app.fields.sectionTitles()).toEqual(populated.map((s) => s.label));
  expect(await app.fields.rowLabels()).toEqual(labels);
});

for (const type of ["coded", "coded_multi", "date", "integer", "number", "string", "string_list"]) {
  test(`a ${type} value is shown with its control`, async ({ page }) => {
    const example = extractedExample(type, catalog);
    test.skip(!example, `no ${type} field has an extracted value in the outputs`);
    const { docId, caseIndex, field, value } = example!;
    const app = new ReviewApp(page);
    await app.goto(`#/${docId}/${caseIndex}`);
    const row = app.fields.row(field.label);
    await expect(row).toBeVisible();

    switch (type) {
      case "coded": {
        const select = row.locator(`select[aria-label="${field.label}"]`);
        await expect(select).toBeDisabled();
        await expect(select).toHaveValue(String(value));
        await expect(select.locator("option:not([value=''])")).toHaveText(field.options!.map((o) => o.label));
        break;
      }
      case "coded_multi": {
        const group = row.getByRole("group", { name: field.label, exact: true });
        const chosen = (value as unknown[]).map(String);
        await expect(group.getByRole("button")).toHaveText(field.options!.map((o) => o.label));
        for (const [i, option] of field.options!.entries()) {
          await expect(group.getByRole("button").nth(i)).toHaveAttribute(
            "aria-pressed",
            String(chosen.includes(option.code)),
          );
        }
        break;
      }
      case "date":
        await expect(row.locator(`input[type="date"][aria-label="${field.label}"]`)).toHaveValue(String(value));
        break;
      case "integer":
      case "number":
        await expect(row.locator(`input[type="number"][aria-label="${field.label}"]`)).toHaveValue(String(value));
        break;
      case "string":
        await expect(row.locator(`input[type="text"][aria-label="${field.label}"]`)).toHaveValue(String(value));
        break;
      case "string_list":
        await expect(row.getByRole("list", { name: field.label, exact: true }).getByRole("listitem")).toHaveText(
          (value as unknown[]).map(String),
        );
        break;
    }
  });
}
