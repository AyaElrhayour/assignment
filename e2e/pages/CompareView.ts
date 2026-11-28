import type { Locator, Page } from "@playwright/test";

export class CompareView {
  readonly texts: Locator;
  readonly reason: Locator;

  constructor(private readonly page: Page) {
    this.texts = page.locator(".compare-texts section");
    this.reason = page.locator(".compare-reason");
  }

  result(label: string): Locator {
    return this.page
      .locator("table.compare-table tbody tr")
      .filter({ has: this.page.getByRole("rowheader", { name: label, exact: true }) })
      .locator("td.compare-result");
  }
}
