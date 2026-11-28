import { ReviewApp } from "../pages/ReviewApp.js";
import { loadOutput, outputIds } from "../support/oracle.js";
import { expect, test } from "../support/test.js";

const FLAG = "possible_prompt_injection";
const flagged = () => outputIds().filter((id) => loadOutput(id).flags.includes(FLAG));

test("a document flagged for prompt injection shows the warning", async ({ page }) => {
  const app = new ReviewApp(page);
  const ids = flagged();
  expect(ids, "an output carries the injection flag").not.toHaveLength(0);
  for (const id of ids) {
    await app.goto(`#/${id}/0`);
    await expect(app.text.injectionWarning, id).toContainText("Contains text addressed to automated systems.");
  }
});

test("a document without the flag shows no warning", async ({ page }) => {
  const app = new ReviewApp(page);
  const id = outputIds().find((candidate) => !loadOutput(candidate).flags.includes(FLAG));
  if (!id) throw new Error("every output carries the injection flag");
  await app.goto(`#/${id}/0`);

  await expect(app.text.root).toBeVisible();
  await expect(app.text.injectionWarning).toHaveCount(0);
});
