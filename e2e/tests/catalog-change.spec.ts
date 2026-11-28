import { ReviewApp } from "../pages/ReviewApp.js";
import { firstOutputId, loadCatalog, loadOutput, outputIds, type Catalog } from "../support/oracle.js";
import { PORTS, PROBE_OUT } from "../support/paths.js";
import { PROBE_FIELDS } from "../support/probe.js";
import { expect, test } from "../support/test.js";

const baseCatalog = loadCatalog();
const sectionId = PROBE_FIELDS[0]!.section;
const sectionLabel = baseCatalog.sections.find((s) => s.id === sectionId)!.label;
const probeType = (type: string) => PROBE_FIELDS.find((f) => f.type === type)!;
const probeApi = `http://localhost:${PORTS.probeApi}`;

const firstDocWithCase = () => firstOutputId((output) => output.cases.length > 0, PROBE_OUT);
const missingNote = "may be newer than the recording";

test("replay with the changed catalog gives every probe field as unknown with the note", () => {
  const ids = outputIds(PROBE_OUT);
  expect(ids.length).toBeGreaterThan(0);
  for (const id of ids) {
    const original = loadOutput(id);
    const changed = loadOutput(id, PROBE_OUT);
    expect(changed.cases.length, id).toBe(original.cases.length);
    for (const [i, c] of changed.cases.entries()) {
      for (const probe of PROBE_FIELDS) {
        expect(c.fields[probe.id]?.status, `${id} case ${i} ${probe.id}`).toBe("unknown");
        expect(c.fields[probe.id]?.note, `${id} case ${i} ${probe.id}`).toContain(missingNote);
      }
      for (const field of baseCatalog.fields) {
        const recorded = original.cases[i]!.fields[field.id];
        if (recorded) {
          expect(c.fields[field.id], `${id} case ${i} ${field.id}`).toEqual(recorded);
        } else {
          expect(c.fields[field.id]?.status, `${id} case ${i} ${field.id}`).toBe("unknown");
          expect(c.fields[field.id]?.note, `${id} case ${i} ${field.id}`).toContain(missingNote);
        }
      }
    }
  }
});

test("the API serves the changed catalog", async ({ request }) => {
  const response = await request.get(`${probeApi}/api/catalog`);
  expect(response.ok()).toBe(true);
  const served = (await response.json()) as Catalog;
  const byId = new Map(served.fields.map((f) => [f.id, f]));
  for (const probe of PROBE_FIELDS) {
    expect(byId.get(probe.id), probe.id).toMatchObject(probe);
  }
  expect(served.fields.length).toBe(baseCatalog.fields.length + PROBE_FIELDS.length);
});

test("the UI shows each probe field in its section, as unknown", async ({ page }) => {
  const app = new ReviewApp(page);
  await app.goto(`#/${firstDocWithCase()}/0`);
  const labels = PROBE_FIELDS.map((f) => f.label);
  await expect(app.fields.row(labels[0]!)).toBeVisible();

  const rows = await app.fields.rowLabels();
  const inFirstSection = baseCatalog.fields.filter((f) => f.section === sectionId).map((f) => f.label);
  expect(rows.slice(0, inFirstSection.length + labels.length)).toEqual([...inFirstSection, ...labels]);
  expect((await app.fields.sectionTitles())[0]).toBe(sectionLabel);
  for (const label of labels) {
    await expect(app.fields.badge(label)).toHaveText("Unknown");
  }
});

test("editing a probe field offers the control for its type", async ({ page }) => {
  const app = new ReviewApp(page);
  await app.goto(`#/${firstDocWithCase()}/0`);
  await expect(app.fields.row(probeType("string").label)).toBeVisible();

  for (const probe of PROBE_FIELDS) {
    const editor = await app.fields.edit(probe.label);
    await expect(editor).toBeVisible();
    switch (probe.type) {
      case "coded": {
        const select = editor.getByLabel(probe.label, { exact: true });
        await expect(select).toHaveJSProperty("tagName", "SELECT");
        await expect(select.locator("option:not([value=''])")).toHaveText(["Yes", "No"]);
        break;
      }
      case "coded_multi":
        for (const option of probe.options!) await expect(editor.getByRole("checkbox", { name: option.label })).toBeVisible();
        await expect(editor.getByRole("checkbox")).toHaveCount(probe.options!.length);
        break;
      case "date":
        await expect(editor.locator('input[type="date"]')).toBeVisible();
        break;
      case "integer":
      case "number":
        await expect(editor.locator('input[type="number"]')).toBeVisible();
        break;
      case "string":
        await expect(editor.locator('input[type="text"]')).toBeVisible();
        break;
      case "string_list":
        await expect(editor.locator("textarea")).toBeVisible();
        break;
    }
    await editor.getByRole("button", { name: "Cancel" }).click();
    await expect(editor).toHaveCount(0);
  }
});

test.describe("an edit is checked against the probe field's own rules", () => {
  test.use({ ignoredConsoleErrors: [/Failed to load resource.*status of 400/] });

  test.afterEach(async ({ request }) => {
    const docId = firstDocWithCase();
    const response = await request.patch(
      `${probeApi}/api/documents/${docId}/cases/0/fields/${probeType("integer").id}`,
      { data: { action: "clear" } },
    );
    expect(response.ok()).toBe(true);
  });

  test("integer probe above its max is rejected", async ({ page }) => {
    const probe = probeType("integer");
    const app = new ReviewApp(page);
    await app.goto(`#/${firstDocWithCase()}/0`);
    const editor = await app.fields.edit(probe.label);
    await editor.locator('input[type="number"]').fill("11");
    await editor.getByRole("button", { name: "Save" }).click();
    await expect(app.fields.editorError(probe.label)).toContainText("above max 10");
  });
});
