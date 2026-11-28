import { ReviewApp } from "../pages/ReviewApp.js";
import { outputIds } from "../support/oracle.js";
import { expect, test } from "../support/test.js";

test.use({ allowConsoleErrors: true });

test("a slow document list shows the loading state", async ({ page }) => {
  const app = new ReviewApp(page);
  let release: () => void = () => {};
  const gate = new Promise<void>((resolve) => (release = resolve));
  await page.route("**/api/documents", async (route) => {
    await gate;
    await route.continue();
  });
  await app.goto();

  await expect(page.getByRole("status", { name: "Loading documents" })).toBeVisible();
  release();
  await expect(page.getByRole("status", { name: "Loading documents" })).toBeHidden();
  await expect(app.documents.link(outputIds()[0]!)).toBeVisible();
});

test("a failing API shows an error with a working retry", async ({ page }) => {
  const app = new ReviewApp(page);
  // StrictMode runs the load effect twice in dev, so failing only the first request would be discarded.
  let failing = true;
  await page.route("**/api/documents", async (route) => {
    if (!failing) return route.continue();
    await route.fulfill({ status: 500, contentType: "application/json", body: "{}" });
  });
  await app.goto();

  await expect(page.getByRole("alert")).toBeVisible();
  failing = false;
  await page.getByRole("button", { name: "Try again" }).click();

  await expect(page.getByRole("alert")).toBeHidden();
  await expect(app.documents.link(outputIds()[0]!)).toBeVisible();
});

test("an empty output folder looks intentional", async ({ page }) => {
  const app = new ReviewApp(page);
  await page.route("**/api/documents", (route) =>
    route.fulfill({ status: 200, contentType: "application/json", body: "[]" }),
  );
  await app.goto();

  await expect(page.getByText("No extracted documents yet. Run ./replay.sh to build them.")).toBeVisible();
});

test("a missing document shows an error, not a blank pane", async ({ page }) => {
  const app = new ReviewApp(page);
  await app.goto("#/NOPE/0");

  await expect(page.getByRole("alert")).toBeVisible();
  await expect(page.getByRole("button", { name: "Try again" })).toBeVisible();
});
