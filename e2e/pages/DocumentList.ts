import type { Locator, Page } from "@playwright/test";

export class DocumentList {
  constructor(private readonly page: Page) {}

  link(id: string): Locator {
    return this.page.locator(`nav[aria-label="Documents"] a[data-doc="${id}"]`);
  }

  async open(id: string): Promise<void> {
    await this.link(id).click();
  }

  progress(id: string): Locator {
    return this.link(id).getByRole("progressbar");
  }
}
