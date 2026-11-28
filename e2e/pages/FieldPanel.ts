import type { Locator, Page } from "@playwright/test";

export class FieldPanel {
  constructor(private readonly page: Page) {}

  row(label: string): Locator {
    return this.page
      .getByTestId("field-row")
      .filter({ has: this.page.locator(".field-label").getByText(label, { exact: true }) });
  }

  async select(label: string): Promise<void> {
    await this.row(label).locator(".field-head").click();
  }

  badge(label: string): Locator {
    return this.row(label).locator(".badge");
  }

  async sectionTitles(): Promise<string[]> {
    return this.page.locator(".field-panel h3.section-title").allTextContents();
  }

  async rowLabels(): Promise<string[]> {
    return this.page.locator('[data-testid="field-row"] .field-label').allTextContents();
  }

  caseTab(name: string): Locator {
    return this.page.getByRole("tablist", { name: "Cases" }).getByRole("tab", { name });
  }

  riskFilter(name: RegExp): Locator {
    return this.page.getByRole("group", { name: "Filter fields by risk" }).getByRole("button", { name });
  }

  async isSelected(label: string): Promise<boolean> {
    return (await this.row(label).locator(".field-head").getAttribute("aria-pressed")) === "true";
  }

  async accept(label: string): Promise<void> {
    await this.row(label).getByRole("button", { name: "Accept" }).click();
  }

  async reject(label: string): Promise<void> {
    await this.row(label).getByRole("button", { name: "Reject" }).click();
  }

  async undo(label: string): Promise<void> {
    await this.row(label).getByRole("button", { name: "Undo" }).click();
  }

  decision(label: string): Locator {
    return this.row(label).locator(".decision");
  }

  async edit(label: string): Promise<Locator> {
    await this.row(label).getByRole("button", { name: "Edit", exact: true }).click();
    return this.row(label).locator("form.field-editor");
  }

  editorError(label: string): Locator {
    return this.row(label).getByRole("alert");
  }
}
