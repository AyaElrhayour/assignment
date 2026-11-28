import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { BASE_CATALOG, OUT_DIR, PORTS } from "../support/paths.js";
import { expect, test } from "../support/test.js";

function documentsInOut(): { id: string; caseCount: number }[] {
  return readdirSync(OUT_DIR)
    .filter((name) => name.endsWith(".json") && name !== "duplicates.json")
    .map((name) => ({
      id: name.replace(/\.json$/, ""),
      caseCount: JSON.parse(readFileSync(join(OUT_DIR, name), "utf8")).cases.length,
    }));
}

test("the review screen loads with every document in out/", async ({ page }) => {
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "Case review" })).toBeVisible();

  const documents = documentsInOut();
  const links = page.getByRole("navigation", { name: "Documents" }).getByRole("link");
  await expect(links).toHaveCount(documents.length);
  for (const { id, caseCount } of documents) {
    const link = page.locator(`a[data-doc="${id}"]`);
    await expect(link).toContainText(caseCount === 1 ? "1 case" : `${caseCount} cases`);
  }
});

test("the API serves the catalog the UI renders", async ({ request }) => {
  const response = await request.get(`http://localhost:${PORTS.api}/api/catalog`);
  expect(response.ok()).toBe(true);
  expect(await response.json()).toEqual(JSON.parse(readFileSync(BASE_CATALOG, "utf8")));
});
