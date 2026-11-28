import { readFileSync } from "node:fs";
import { DocumentList } from "../pages/DocumentList.js";
import { loadOutput, outputIds } from "../support/oracle.js";
import { BASE_CATALOG, PORTS } from "../support/paths.js";
import { expect, test } from "../support/test.js";

test("the review screen loads with every document in out/", async ({ page }) => {
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "Case review" })).toBeVisible();

  const documents = outputIds().map((id) => ({ id, caseCount: loadOutput(id).cases.length }));
  const links = page.getByRole("navigation", { name: "Documents" }).getByRole("link");
  await expect(links).toHaveCount(documents.length);
  for (const { id, caseCount } of documents) {
    const link = new DocumentList(page).link(id);
    await expect(link).toContainText(caseCount === 1 ? "1 case" : `${caseCount} cases`);
  }
});

test("the API serves the catalog the UI renders", async ({ request }) => {
  const response = await request.get(`http://localhost:${PORTS.api}/api/catalog`);
  expect(response.ok()).toBe(true);
  expect(await response.json()).toEqual(JSON.parse(readFileSync(BASE_CATALOG, "utf8")));
});
