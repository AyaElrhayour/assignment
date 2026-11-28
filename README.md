# Case intake

Extracts pharmacovigilance case fields from adverse-reaction reports with an LLM, serves them over a Spring Boot
API, and shows them in a React review screen. Everything is driven by `catalog/field_catalog.json`.

## Start the review UI (no API key needed)

```bash
./start.sh
```

Then open <http://localhost:5173>. Each field can be accepted, rejected or edited; decisions are stored in
`review/<DOC_ID>.json` (git-ignored, outside `out/`, so replay is unaffected) through
`PATCH /api/documents/{id}/cases/{caseIndex}/fields/{fieldId}` with `{"action": "accept"|"reject"|"edit"|"clear",
"value"?: ...}`. An edited value is checked against the catalog first. Click a highlighted quote to select its field; press `?` for
the keyboard shortcuts (`j`/`k` next and previous field, `a`/`r` accept or reject and move on). The script builds the backend if needed, installs the UI dependencies on first
run, starts the API on port 8080 (serving the committed `out/` and `documents/`) and the UI dev server. Ctrl-C stops
both.

Requirements: a JDK 21 or newer with `javac` (a runtime-only Java cannot build the backend; set `JAVA_HOME` to a
full JDK if `java` on your path is a JRE), Node 24 with npm, and network access once to download Maven and npm
dependencies. After that nothing needs the network.

## Rebuild `out/` from the recordings (no key, no network)

```bash
./replay.sh                       # the committed catalog
./replay.sh path/to/catalog.json  # any other catalog
```

Replay reads the recorded model responses in `fixtures/` and runs every check in code against the given catalog:
catalog validation, quote grounding, the prompt-injection guard and the confidence caps. A field the recordings do
not cover, or a value that fails the new catalog, comes out `unknown` with a note saying why.

## Run the pipeline live (needs a key)

```bash
cp .env.example .env              # then put your key in .env (git-ignored)
./run-pipeline.sh                 # all documents
./run-pipeline.sh --only D01,D02  # some documents
```

The key is read only from the environment (`run-pipeline.sh` loads `.env` if present): `GEMINI_API_KEY` for Gemini,
`ANTHROPIC_API_KEY` for Anthropic. Each document is sent twice, to extract and then to verify. Every exchange is
recorded under `fixtures/<doc>/<stage>.json` without headers or key, and `out/` is rewritten. Calls are rate-limited
client side and retried with backoff on 429, 5xx and timeouts, honouring the delay the provider asks for.

After the documents, the pipeline lists cases that look like the same case across documents in
`out/duplicates.json` (confirmed by one model call per candidate pair). `./run-pipeline.sh --duplicates-only` re-runs
only that step.

## Provider and model

The provider sits behind the `LlmProvider` interface; switching is configuration only. Two adapters exist:

| `caseintake.llm.provider` | Model | Key variable | Base URL |
|---|---|---|---|
| `gemini` (default) | `gemini-3.6-flash` | `GEMINI_API_KEY` | `https://generativelanguage.googleapis.com` |
| `anthropic` | `claude-sonnet-5-5` | `ANTHROPIC_API_KEY` | `https://api.anthropic.com` |

Settings live in `backend/src/main/resources/application.yml`. Environment variables override them, for example
`CASEINTAKE_LLM_PROVIDER=anthropic CASEINTAKE_LLM_MODEL=claude-sonnet-5-5 CASEINTAKE_LLM_BASE_URL=https://api.anthropic.com
CASEINTAKE_LLM_REQUESTS_PER_MINUTE=20`. The Gemini default of 5 requests per minute suits the free tier.

The committed `out/` and `fixtures/` were produced with Anthropic `claude-sonnet-5-5`; Gemini is configured for new
live runs. Each fixture records the provider and model that produced it (`provider_model`), and replay uses the
recordings, so it needs neither provider. The Gemini free tier allows 20 generate requests per day for
`gemini-3.6-flash`; a document costs two (extract and verify), so a full run of all twelve does not fit in one day.

## Tests

```bash
(cd backend && ./mvnw test)
(cd frontend && npm test && npx tsc --noEmit)
python3 tools/check.py --catalog catalog/field_catalog.json --answers answers --out out --docs documents
```

All of them run offline from fixtures.

## End-to-end tests

```bash
cd e2e && npm ci && npm test
npm run report                          # open the HTML report
npm test -- --project=catalog-change    # one project
```

Playwright starts its own API and UI, drives the real screen in Google Chrome and reads the committed `out/`,
`documents/` and `catalog/`. It needs the installed Chrome (no browser download) and a JDK 21 with `javac`, like
`./start.sh`. There are two projects: `review-app` (API 18080, UI 15173) and `catalog-change` (API 18081, UI 15174),
so the suite can run while `start.sh` is up. The suite never changes `review/`, `out/` or `fixtures/`.

- `E2E_CATALOG=path/to/catalog.json`: base catalog for the `catalog-change` probe copy, to rehearse a catalog
  edited live. It also becomes the oracle's catalog, so use it only with `--project=catalog-change`.
- `E2E_OUT=path/to/out`: redirects the expected data only. The API still serves the real `out/`. It exists to show
  that the per-document check fails on bad data.

The plan and the traceability to the brief are in `e2e/TEST-PLAN.md`.

## Git hooks

```bash
git config core.hooksPath .githooks
```

The pre-commit hook blocks any commit whose staged changes look like they contain an API key.

## Layout

| Path | What |
|---|---|
| `backend/` | Java 21, Spring Boot 3: pipeline command (live and replay), REST API. |
| `frontend/` | React 19 + TypeScript review UI. |
| `e2e/` | Playwright end-to-end tests and `TEST-PLAN.md`. |
| `out/` | Pipeline output, one `<DOC_ID>.json` per document. |
| `fixtures/` | Recorded model requests and responses that produced `out/`. |
| `documents/`, `catalog/`, `schema/`, `answers/`, `tools/` | Provided material. |
| `start.sh`, `replay.sh`, `run-pipeline.sh` | The three entry points above. |

Design notes, scores and the choices that mattered are in `NOTES.md`.
