import { expect, test as base } from "@playwright/test";

type Options = { allowConsoleErrors: boolean; ignoredConsoleErrors: RegExp[] };
type Fixtures = { failOnConsoleErrors: void };

export const test = base.extend<Options & Fixtures>({
  allowConsoleErrors: [false, { option: true }],
  ignoredConsoleErrors: [[], { option: true }],
  failOnConsoleErrors: [
    async ({ page, allowConsoleErrors, ignoredConsoleErrors }, use) => {
      const errors: string[] = [];
      page.on("console", (message) => {
        if (message.type() === "error") errors.push(`console: ${message.text()}`);
      });
      page.on("pageerror", (error) => errors.push(`pageerror: ${error.message}`));
      await use();
      if (!allowConsoleErrors) expect(errors.filter((e) => !ignoredConsoleErrors.some((p) => p.test(e))), "browser console errors").toEqual([]);
    },
    { auto: true },
  ],
});

export { expect };
