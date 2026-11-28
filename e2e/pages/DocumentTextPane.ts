import type { Locator, Page } from "@playwright/test";

export class DocumentTextPane {
  readonly root: Locator;
  readonly injectionWarning: Locator;
  readonly noCase: Locator;

  constructor(page: Page) {
    this.root = page.getByTestId("document-text");
    this.injectionWarning = page.getByRole("note");
    this.noCase = page.getByRole("heading", { name: "No reportable case" });
  }

  marks(): Locator {
    return this.root.locator("mark.cite");
  }

  activeMarks(): Locator {
    return this.root.locator("mark[data-active]");
  }

  async activeText(): Promise<string> {
    return (await this.activeMarks().allTextContents()).join("");
  }
}
