import type { Page } from "@playwright/test";
import { DocumentList } from "./DocumentList.js";
import { DocumentTextPane } from "./DocumentTextPane.js";
import { FieldPanel } from "./FieldPanel.js";

export class ReviewApp {
  readonly documents: DocumentList;
  readonly text: DocumentTextPane;
  readonly fields: FieldPanel;

  constructor(private readonly page: Page) {
    this.documents = new DocumentList(page);
    this.text = new DocumentTextPane(page);
    this.fields = new FieldPanel(page);
  }

  async goto(hash = ""): Promise<void> {
    await this.page.goto(hash ? `/${hash.startsWith("#") ? hash : `#${hash}`}` : "/");
  }
}
