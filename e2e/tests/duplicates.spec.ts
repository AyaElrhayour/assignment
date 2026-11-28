import { CompareView } from "../pages/CompareView.js";
import { ReviewApp } from "../pages/ReviewApp.js";
import { bestCasePair, compareResult, duplicateGroups, loadCatalog, loadOutput, panelLabels } from "../support/oracle.js";
import { expect, test } from "../support/test.js";

const catalog = loadCatalog();

function firstGroup() {
  const group = duplicateGroups()[0];
  if (!group) throw new Error("out/duplicates.json holds no group");
  expect(group.document_ids, "each group names exactly two documents").toHaveLength(2);
  return group;
}

test("possible duplicates are listed with their confidence", async ({ page }) => {
  const app = new ReviewApp(page);
  const groups = duplicateGroups();
  for (const g of groups) expect(g.document_ids, "each group names exactly two documents").toHaveLength(2);
  await app.goto();

  const nav = page.getByRole("navigation", { name: "Possible duplicates" });
  await expect(nav.getByRole("link")).toHaveCount(groups.length);
  for (const group of groups) {
    const [a, b] = group.document_ids;
    const link = nav.locator(`a[href="#/compare/${a}/${b}"]`);
    await expect(link).toContainText(group.document_ids.join(" + "));
    if (group.confidence) await expect(link).toContainText(`confidence ${group.confidence}`);
  }
});

test("a pair opens side by side with match and differ per field", async ({ page }) => {
  const app = new ReviewApp(page);
  const compare = new CompareView(page);
  const group = firstGroup();
  const [idA, idB] = group.document_ids as [string, string];
  await app.goto();

  await page.getByRole("navigation", { name: "Possible duplicates" }).getByRole("link").first().click();

  await expect(page).toHaveURL(new RegExp(`#/compare/${idA}/${idB}$`));
  await expect(compare.texts).toHaveCount(2);
  await expect(compare.texts.nth(0)).toContainText(idA);
  await expect(compare.texts.nth(1)).toContainText(idB);
  if (group.reason) await expect(compare.reason).toHaveText(group.reason);

  const pair = bestCasePair(catalog, loadOutput(idA), loadOutput(idB));
  for (const label of panelLabels(catalog)) {
    const field = catalog.fields.find((f) => f.label === label)!;
    await expect(compare.result(label), label).toHaveText(
      compareResult(pair.a?.fields[field.id], pair.b?.fields[field.id]),
    );
  }
});
