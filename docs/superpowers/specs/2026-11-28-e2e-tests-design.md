# End-to-end tests: design

## Intent

Two goals, both from the user:

1. **Show QA skill.** The suite should read as a QA engineer's work: a written test plan, scenarios traced to the
   brief's requirements, page objects, no fixed sleeps, useful failure evidence.
2. **Protect the live session.** In the follow-up session the interviewers ask for a new document and a catalog
   change, made live. One command must tell, within a couple of minutes, whether anything a reviewer sees broke.

Today the backend has integration tests (pipeline end to end, API on a real Spring context) and the UI has Vitest tests
against a mocked API. Nothing drives the real UI against the real API in a real browser.

## Goals

- Drive the real React UI (Vite dev server, as `start.sh` runs it) against the real Spring Boot jar, reading the
  committed `catalog/`, `documents/` and `out/`.
- Cover every UI requirement of the brief, core and stretch, with a traceability table in the test plan.
- A catalog-change scenario that rehearses the live task automatically: a made-up field appears in the API and the UI as
  `unknown` with its note, in every case, with a control for its type.
- A data-driven sweep over every document, so a newly added document is covered without writing a test for it.
- Run with one command (`cd e2e && npm test`), offline after the first `npm ci`, in the installed Chrome.
- Run on every push in GitHub Actions, together with the existing backend and frontend tests and `tsc`.

## Non-goals

- Visual regression snapshots (pixel diffs are brittle across machines and fonts).
- Cross-browser runs beyond Chrome (Chromium-only is enough for a review tool; can be added as a project later).
- Load or performance testing.
- Live model calls of any kind. The pipeline is exercised only in replay mode.

## Anti-goals (would make it a failure even if it passes)

- Flaky tests: any fixed `waitForTimeout`, retries used to hide flakiness, order-dependent tests.
- Touching real data: a test run must never change `review/`, `out/` or `fixtures/` in the working copy.
- Hard-coding catalog content in a way that breaks on the live catalog change. Labels, sections and options are read
  from `/api/catalog`; expected values from `out/*.json`.
- Breaking the hard rules: `replay.sh` still reproduces `out/`, `start.sh` still starts the UI, and no catalog field id
  enters `backend/src/main` or `frontend/src`.

## Constraints

- Tests run offline (CLAUDE.md). Playwright is installed once with `npm ci` like the other dependencies; it uses the
  installed Google Chrome (`channel: "chrome"`), so no browser download is needed. CI runners have Chrome installed.
- The build needs a JDK 21 with `javac` (`JAVA_HOME`), as for `start.sh`.
- Ports: the e2e servers use their own ports (API 18080, UI 15173; catalog-change project API 18081, UI 15174) so the
  suite can run while `start.sh` is running on 8080 and 5173.

## Approaches considered

| Approach | Trade-off | Decision |
|---|---|---|
| **A. Playwright, TypeScript, in `e2e/`** | Second Node folder; current standard, auto-waiting locators, traces and HTML report, starts servers itself. | **Chosen by the user.** |
| B. Selenium / Selenide in the Maven build | One language with the backend; slower, manual waits, weaker SPA tooling. | Rejected. |
| C. Cypress | Good interactive runner; own binary download, in-browser runner makes starting the jar awkward, weaker keyboard and multi-tab support. | Rejected. |

## Design

### Layout

```
e2e/
  package.json            @playwright/test pinned, scripts: test, report
  playwright.config.ts    two projects: "review-app" and "catalog-change"
  global-setup.ts         builds the jar if stale, prepares temp dirs, runs replay for catalog-change
  support/
    api.ts                typed reads of /api/catalog, /api/documents, out/*.json (expected data)
    servers.ts            ports, temp paths, env for each project
  pages/                  page objects
    DocumentList.ts
    DocumentTextPane.ts
    FieldPanel.ts
    CompareView.ts
    ShortcutsDialog.ts
  tests/
    smoke.spec.ts
    navigation.spec.ts
    highlighting.spec.ts
    risk.spec.ts
    catalog-rendering.spec.ts
    review-actions.spec.ts
    keyboard.spec.ts
    duplicates.spec.ts
    states.spec.ts
    injection.spec.ts
    all-documents.spec.ts
    catalog-change.spec.ts
  TEST-PLAN.md
```

### Servers and isolation

- Playwright `webServer` starts, per project:
  - the jar: `java -jar backend/target/case-intake.jar` with `SERVER_PORT`, `CASEINTAKE_PATHS_REVIEW` set to a fresh
    temp folder, and both API key variables unset;
  - the UI: `npm run dev -- --port <ui port> --strictPort` in `frontend/`, with the API address from an environment
    variable.
- **One small product change:** `frontend/vite.config.ts` reads the proxy target from `CASEINTAKE_API_URL`, defaulting to
  `http://localhost:8080` so `start.sh` is unchanged. This is the only change outside `e2e/`.
- Review actions write only to the temp review folder. Each review test works on its own document and case and
  clears what it set in `afterEach`, so tests stay independent and can run in parallel. Within the review-app
  project, review tests run serially (`test.describe.configure({ mode: "serial" })` only where they share a document).
- The catalog-change project: `global-setup.ts` copies `catalog/field_catalog.json` to a temp folder, appends one
  made-up field of each of the seven types (ids like `e2e_probe_string`, labels like "E2E probe string", in an
  existing section), runs `java -jar … pipeline --mode replay --catalog <tmp catalog> --out <tmp out>`, and the
  project's API reads that catalog and out folder (`CASEINTAKE_PATHS_CATALOG`, `CASEINTAKE_PATHS_OUT`).
- The base catalog for that copy is `E2E_CATALOG` if set, else `catalog/field_catalog.json`, so the same project can
  check a catalog edited live. Every path handed to the jar is absolute, because its defaults are relative to
  `backend/`.

### Selectors

Accessible roles and names first (`getByRole("tab", { name })`, `getByRole("navigation", { name: "Documents" })`),
existing `data-testid` (`field-row`, `document-text`) where no role fits. Rows are found by the field label taken from
the catalog. If a needed element has no accessible name, add an `aria-label` or role to the component (a small UI
change, tested by its Vitest test) rather than a CSS selector.

### Scenarios

Each spec traces to a brief requirement (ids in `TEST-PLAN.md`):

- **smoke**: app loads, document list shows every output in `out/` with title, case count and flags; no console errors.
- **navigation**: select a document; URL hash holds document, case, field; reload restores the selection; switch
  cases on D04 (two case tabs); D06 shows an intentional "no case" view.
- **highlighting**: select a field; its quote marks are strong, have the exact text of `provenance[].quote`, and the
  first is scrolled into view; clicking a mark selects its field (stretch); overlapping marks cycle.
- **risk**: the risk filter shows only conflict, unknown and low fields, and its counts match `out/`; status is shown
  by text, not colour alone.
- **catalog-rendering**: sections and field order equal the catalog; each type gets its control (coded → options,
  date → date input, coded_multi → multi-select, string_list → list, number → number input).
- **review-actions** (stretch): accept, reject, edit (valid value saved and shown as edited; invalid value rejected
  with the server's reason), clear; progress in the list updates; decisions survive a reload; the temp review file
  holds them.
- **keyboard** (stretch): `j`/`k` move, `a`/`r` decide and advance, `?` opens the shortcuts dialog, `Esc` closes it.
- **duplicates** (stretch): S01 + S02 listed with confidence and reason; compare view shows both texts and Match /
  Differs per catalog field, matching a comparison computed from `out/`.
- **states**: with Playwright route interception (the one place the API is faked): loading state while a slow
  response is pending, error state with a retry on a 500, empty list.
- **injection**: D07 shows the prompt-injection warning; no extracted value cites only text inside the flagged
  paragraph.
- **all-documents** (data-driven, protects a new document): for every document from `/api/documents`, open each case,
  check every catalog field has a row with the status from `out/`, and every extracted quote mark's text equals the
  document text at its offsets.
- **catalog-change**: every made-up field appears in every case of every document as unknown with the "newer than the
  recording" note, in its section, with the right control; existing fields unchanged.

### Failure evidence and reporting

Trace on first retry, screenshot and video on failure, HTML report (`npm run report`). Retries: 0 locally, 1 in CI,
and a test that only passes on retry is reported as flaky, not hidden.

### CI

`.github/workflows/ci.yml` on push and pull request: set up JDK 21 and Node 24, cache Maven and npm, run
`./mvnw test`, `npm test`, `npx tsc --noEmit`, `./replay.sh` plus a `git diff --exit-code out/` check, and the e2e
suite; upload the Playwright report as an artifact on failure. No secrets are used or needed.

### Documentation

- `e2e/TEST-PLAN.md`: scope, approach, environments, the traceability table (requirement → spec → test names),
  entry and exit criteria, known risks.
- README: a "End-to-end tests" section with the one command.
- NOTES.md: a short paragraph on the suite and how it was used before and after live changes.

### Using it in the live session

- New document: after `./run-pipeline.sh --only D09`, run `cd e2e && npm test`; `all-documents` covers D09 with no new
  test.
- Catalog change: run `npm test -- --project=catalog-change` against the edited catalog (the setup reads whichever
  catalog it is pointed at), then the full suite after the live run.

## Left to the builder

- Exact page-object method names and how specs share fixtures.
- Which made-up field goes in which section, as long as every type is covered.
- Small accessibility additions needed for stable selectors, each with a Vitest test.

## Calls I made (for the user to check)

- Dev server, not a production build, because that is what `start.sh` runs and the reviewers see.
- Chrome only, via the installed browser, to keep the offline rule.
- A CI workflow is included; it costs nothing to the hard rules and is part of the QA showcase.
- The only product change is the Vite proxy target read from an environment variable, plus any `aria-label`s needed.
