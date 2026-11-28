import { expect, test as base } from "@playwright/test";

type Options = { allowConsoleErrors: boolean };
type Fixtures = { failOnConsoleErrors: void };

export const test = base.extend<Options & Fixtures>({
  allowConsoleErrors: [false, { option: true }],
  failOnConsoleErrors: [
    async ({ page, allowConsoleErrors }, use) => {
      const errors: string[] = [];
      page.on("console", (message) => {
        if (message.type() === "error") errors.push(`console: ${message.text()}`);
      });
      page.on("pageerror", (error) => errors.push(`pageerror: ${error.message}`));
      await use();
      if (!allowConsoleErrors) expect(errors, "browser console errors").toEqual([]);
    },
    { auto: true },
  ],
});

export { expect };
