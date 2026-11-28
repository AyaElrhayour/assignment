import { ReviewApp } from "../pages/ReviewApp.js";
import { loadCatalog, loadOutput, outputIds, riskCounts, riskOf, STATUS_TEXT, type Risk } from "../support/oracle.js";
import { expect, test } from "../support/test.js";

const catalog = loadCatalog();

function mostUnknowns(): { id: string; caseIndex: number } {
  let best: { id: string; caseIndex: number; n: number } | undefined;
  for (const id of outputIds()) {
    for (const c of loadOutput(id).cases) {
      const n = riskCounts(catalog, c).unknown;
      if (!best || n > best.n) best = { id, caseIndex: c.case_index, n };
    }
  }
  if (!best) throw new Error("the output folder holds no cases");
  return best;
}

const levels: { risk: Risk; name: string }[] = [
  { risk: "conflict", name: "Conflict" },
  { risk: "unknown", name: "Unknown" },
  { risk: "low", name: "Low" },
  { risk: "medium", name: "Medium" },
];

test("the risk filter counts match the output", async ({ page }) => {
  const app = new ReviewApp(page);
  const { id, caseIndex } = mostUnknowns();
  const counts = riskCounts(catalog, loadOutput(id).cases.find((c) => c.case_index === caseIndex)!);
  await app.goto(`#/${id}/${caseIndex}`);

  await expect(app.fields.riskFilter(/^All /)).toHaveText(`All ${catalog.fields.length}`);
  for (const { risk, name } of levels) {
    const button = app.fields.riskFilter(new RegExp(`^\\d+ ${name}$`));
    await expect(button).toHaveText(`${counts[risk]} ${name}`);
    if (counts[risk] === 0) await expect(button).toBeDisabled();
    else await expect(button).toBeEnabled();
  }
});

test("filtering shows only that level", async ({ page }) => {
  const app = new ReviewApp(page);
  const { id, caseIndex } = mostUnknowns();
  const output = loadOutput(id).cases.find((c) => c.case_index === caseIndex)!;
  const inPanelOrder = (fields: typeof catalog.fields) =>
    catalog.sections.flatMap((s) => fields.filter((f) => f.section === s.id)).map((f) => f.label);
  const all = inPanelOrder(catalog.fields);
  const unknown = inPanelOrder(catalog.fields.filter((f) => riskOf(output.fields[f.id]) === "unknown"));
  await app.goto(`#/${id}/${caseIndex}`);
  await expect.poll(() => app.fields.rowLabels()).toEqual(all);

  await app.fields.riskFilter(/^\d+ Unknown$/).click();
  await expect.poll(() => app.fields.rowLabels()).toEqual(unknown);

  await app.fields.riskFilter(/^\d+ Unknown$/).click();
  await expect.poll(() => app.fields.rowLabels()).toEqual(all);
});

test("status is written as text on every row", async ({ page }) => {
  const app = new ReviewApp(page);
  const { id, caseIndex } = mostUnknowns();
  const output = loadOutput(id).cases.find((c) => c.case_index === caseIndex)!;
  await app.goto(`#/${id}/${caseIndex}`);
  await expect(app.fields.row(catalog.fields[0]!.label)).toBeVisible();

  for (const field of catalog.fields) {
    await expect(app.fields.badge(field.label)).toContainText(STATUS_TEXT[riskOf(output.fields[field.id])]);
  }
});
