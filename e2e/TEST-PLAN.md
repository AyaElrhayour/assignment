# End-to-end test plan

## Scope

In scope:

- The real React UI (the Vite dev server, as `start.sh` runs it) against the real Spring Boot jar, reading the
  committed `catalog/`, `documents/` and `out/`, in Google Chrome.
- Every UI requirement of the brief, core and stretch (table below).
- A rehearsal of the live catalog change: made-up fields of every type, replayed and shown.
- A sweep over every document, so a new document is covered without a new test.

Out of scope:

- Visual regression snapshots (pixel diffs are brittle across machines and fonts).
- Browsers other than Chrome.
- Load and performance.
- Live model calls. The pipeline is only replayed.
- Extraction quality. `tools/check.py` and the backend tests cover it.

## Approach

- **Real stack.** Playwright starts the jar and the dev server itself. The only fake is in `states.spec.ts`, which
  intercepts API calls to force a slow response, a 500 and an empty list.
- **Oracle from files.** Expected values are read from `out/*.json`, `catalog/field_catalog.json` and `documents/*.txt`
  (`support/oracle.ts`), never typed into a test. A new document or a catalog edit changes what is expected, not the
  tests. `E2E_OUT` points the oracle at another folder; the API still serves the real `out/`. It exists to show the
  per-document check fails on bad data.
- **Isolation.** The review folder is a fresh temp folder, so `review/`, `out/` and `fixtures/` are never touched.
  Each review test uses its own document and case and clears what it set in `afterEach`. No fixed sleeps; every wait
  is a locator assertion.
- **Page objects.** `pages/` wraps the document list, text pane, field panel, compare view and shortcuts dialog.
  Selectors are roles and accessible names first.
- **Console-error guard.** `support/test.ts` fails any test that logs a console error or page error. Narrow
  `ignoredConsoleErrors` allowances cover expected cases (the 400 of an invalid edit). `allowConsoleErrors` is used
  only in `states.spec.ts`, where failures are forced on purpose.
- **Evidence.** Trace on first retry, screenshot on failure, HTML report. Retries: 0 locally, 1 in CI; a test that
  passes only on retry is reported as flaky.

## Environments and how to run

| Project | API | UI | What it serves |
|---|---|---|---|
| `review-app` | 18080 | 15173 | The committed `catalog/`, `documents/`, `out/`; temp review folder |
| `catalog-change` | 18081 | 15174 | A temp catalog (the real one plus seven probe fields) and a temp `out/` replayed from it |

The ports differ from `start.sh` (8080, 5173), so the suite can run while the app is up. Vite runs with
`--bypass-lock` for the same reason.

```bash
cd e2e && npm ci && npm test            # everything
npm test -- --project=catalog-change    # one project
npm run report                          # open the HTML report
```

Needs the installed Google Chrome (no browser download) and a JDK 21 with `javac` (`JAVA_HOME`), as `start.sh` does.
`npm test` builds the jar when it is stale and runs `replay` for the catalog-change project.

Variables:

- `E2E_CATALOG`: base catalog for the probe copy. Use it to rehearse a catalog edited live. It also becomes the oracle's catalog, so use it only with
  `--project=catalog-change`.
- `E2E_OUT`: folder for the oracle's expected data only.

## Traceability

| Requirement | Spec | Tests |
|---|---|---|
| Brief 3.1: document and fields side by side, grouped by catalog section | `smoke.spec.ts`, `navigation.spec.ts` | the review screen loads with every document in out/; opening a document shows its title and id and puts it in the URL |
| Brief 3.1: switch between cases | `navigation.spec.ts` | a document with two cases has a tab per case and switching keeps the URL in step; the selection survives a reload |
| Brief 3.2: selecting a field highlights its quote and scrolls it into view | `highlighting.spec.ts` | selecting a field marks its quotes strongly and scrolls the first into view; every cited quote is faintly marked; a field with no quote says so when selected |
| Brief 3.3: confidence and status visible at a glance | `risk.spec.ts` | status is written as text on every row |
| Brief 3.3: risky fields can be found without reading every row | `risk.spec.ts` | the risk filter counts match the output; filtering shows only that level |
| Brief 3.4: order, labels, sections from the catalog | `catalog-rendering.spec.ts`, `smoke.spec.ts` | sections and fields follow catalog order; the API serves the catalog the UI renders |
| Brief 3.4: a control per type (coded, date, coded_multi, others) | `catalog-rendering.spec.ts` | a coded / coded_multi / date / integer / number / string / string_list value is shown with its control |
| Brief 3.4: no field id in UI source | `catalog-change.spec.ts` | the UI shows each probe field in its section, as unknown (made-up ids render with no code change) |
| Brief 3.5: loading, empty and error states | `states.spec.ts` | a slow document list shows the loading state; a failing API shows an error with a working retry; an empty output folder looks intentional; a missing document shows an error, not a blank pane |
| Brief 3.5: a document with no cases looks intentional | `navigation.spec.ts` | a document with no case explains why |
| Every output is shown as written | `all-documents.spec.ts` | the API lists exactly the documents in out/; D01..S04: every case and field is shown as written; marked segments merge pieces covered by the same fields, as the page does |
| Prompt-injection flag is shown | `injection.spec.ts` | a document flagged for prompt injection shows the warning; a document without the flag shows no warning |
| Stretch: review actions (accept, reject, edit, clear) | `review-actions.spec.ts` | accept marks the field, updates progress and survives a reload; reject then undo returns the field to undecided; a valid edit is saved and shown apart from the model value; refused edit: an invalid edit is refused with the server's reason |
| Stretch: click-to-select | `highlighting.spec.ts` | clicking a quote selects its field; clicking a shared quote cycles through the fields that cite it |
| Stretch: keyboard shortcuts | `keyboard.spec.ts` | j and k move through the fields in order; a accepts and moves on, r rejects and moves on; ? opens the shortcuts list and Esc closes it; keys do nothing while typing in an edit box |
| Stretch: duplicates | `duplicates.spec.ts` | possible duplicates are listed with their confidence; a pair opens side by side with match and differ per field |
| UI starts from fixtures without a key | every spec | the servers start with both key variables removed from the environment and read only the committed `out/` |
| Pipeline and UI follow a catalog change | `catalog-change.spec.ts` | replay with the changed catalog gives every probe field as unknown with the note; the API serves the changed catalog; the UI shows each probe field in its section, as unknown; editing a probe field offers the control for its type; an edit is checked against the probe field's own rules |
| No value rests only on text flagged as injection | not checkable here | The API does not expose the flagged regions. Covered by `PostProcessorTest` and `PipelineReplayE2ETest` in the backend. |

## Entry criteria

- The backend jar builds (`./mvnw package` in `backend/`, done by `npm test` when stale).
- The unit tests are green: `./mvnw test`, `npm test` and `npx tsc --noEmit` in `frontend/`.
- `replay.sh` reproduces `out/`.

## Exit criteria

- All 57 tests across the two projects pass (12 spec files).
- No flaky mark: nothing passes only on retry.
- `git status` shows no change in `review/`, `out/` or `fixtures/` after a run.

## Deviations from the design

- Setup is `scripts/prepare.mjs` chained in `npm test`, not a Playwright `globalSetup`. A bare `npx playwright test`
  skips it, so always run `npm test`.
- `frontend/vite.config.ts` has `@types/node` and a triple-slash `node` reference so it type-checks.

## Risks and mitigations

| Risk | Mitigation |
|---|---|
| Port clash | Ports 18080, 18081, 15173, 15174 are away from the defaults; `--strictPort` fails loudly instead of moving. |
| Chrome not installed | `channel: "chrome"` fails with a clear message. CI runners have Chrome. |
| Slow first build | The jar is built once, only when stale; the web servers have a 120 s start timeout. |
| Wrong Java (JRE, no `javac`) | Set `JAVA_HOME` to a JDK 21, as for `start.sh`. |
| Live quota | No test calls a model. Both API keys are removed from the server environment. |
| A live change makes a test fail for a good reason | Expected data comes from the files, not the tests. A failure is a real difference to read, not noise. |

## Using it in the live session

- **New document.** After `./run-pipeline.sh --only D09`, run `cd e2e && npm test`. `all-documents.spec.ts` covers it
  with no new test.
- **Catalog change.** Run `E2E_CATALOG=<edited catalog> npm test -- --project=catalog-change`. The probe copy is built
  from the edited catalog (E2E_CATALOG also becomes the oracle's catalog, so do not use it for the full suite) and the pipeline is replayed against it. After the live run, run the full suite.
