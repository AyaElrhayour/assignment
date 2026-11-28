import { ReviewApp } from "../pages/ReviewApp.js";
import { type CaseOutput, loadCatalog, loadOutput, loadText, markedSegments, outputIds, panelLabels, riskOf, STATUS_TEXT } from "../support/oracle.js";
import { expect, test } from "../support/test.js";

const catalog = loadCatalog();

test("the API lists exactly the documents in out/", async ({ request }) => {
  const response = await request.get("/api/documents");
  expect(response.ok()).toBe(true);
  const documents = (await response.json()) as { id: string }[];
  expect(documents.map((d) => d.id).sort()).toEqual(outputIds());
});

for (const id of outputIds()) {
  test(`${id}: every case and field is shown as written`, async ({ page }) => {
    const app = new ReviewApp(page);
    const output = loadOutput(id);
    await app.goto(`#/${id}/0`);

    if (output.cases.length === 0) {
      await expect(app.text.noCase).toBeVisible();
      return;
    }
    const text = loadText(id);
    await expect(app.text.root).toBeVisible();
    for (const c of output.cases) {
      if (output.cases.length >= 2) await app.fields.caseTab(c.label).click();
      await expect.poll(() => app.fields.rowLabels(), `${id} ${c.label} rows`).toEqual(panelLabels(catalog));
      for (const field of catalog.fields) {
        await expect(app.fields.badge(field.label), `${id} ${c.label} ${field.label}`).toHaveText(
          STATUS_TEXT[riskOf(c.fields[field.id])],
        );
      }
      await expect
        .poll(() => app.text.marks().allTextContents(), `${id} ${c.label} marks`)
        .toEqual(markedSegments(text, c));
    }
  });
}

test("marked segments merge pieces covered by the same fields, as the page does", () => {
  const quote = (start: number, end: number) => ({ quote: "", start, end });
  const c: CaseOutput = {
    case_index: 0,
    label: "synthetic",
    fields: {
      one: { status: "extracted", provenance: [quote(0, 2), quote(2, 4)] },
      two: { status: "extracted", provenance: [quote(6, 8)] },
      three: { status: "extracted", provenance: [quote(6, 8)] },
      four: { status: "extracted", provenance: [quote(8, 9)] },
    },
  };
  expect(markedSegments("abcdefghij", c)).toEqual(["abcd", "gh", "i"]);
});
