# Case intake

Extracts pharmacovigilance case fields from adverse-reaction reports with an LLM, serves them over a Spring Boot
API, and shows them in a React review screen. Everything is driven by `catalog/field_catalog.json`.

## Start the review UI (no API key needed)

```bash
./start.sh
```

Then open <http://localhost:5173>. The script builds the backend if needed, installs the UI dependencies on first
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

The key is read only from the `ANTHROPIC_API_KEY` environment variable (`run-pipeline.sh` loads `.env` if present).
Each document is sent twice, to extract and then to verify. Every exchange is recorded under
`fixtures/<doc>/<stage>.json` without headers or key, and `out/` is rewritten. Calls are rate-limited client side and
retried with backoff on 429, 529, 5xx and timeouts, honouring `retry-after`.

## Provider and model

Anthropic, model `claude-sonnet-5-5`, behind the `LlmProvider` interface. Settings live in
`backend/src/main/resources/application.yml` and can be overridden by environment variables, for example
`CASEINTAKE_LLM_MODEL`, `CASEINTAKE_LLM_REQUESTS_PER_MINUTE`, `CASEINTAKE_LLM_MAX_TOKENS`.

## Tests

```bash
(cd backend && ./mvnw test)
(cd frontend && npm test && npx tsc --noEmit)
python3 tools/check.py --catalog catalog/field_catalog.json --answers answers --out out --docs documents
```

All of them run offline from fixtures.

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
| `out/` | Pipeline output, one `<DOC_ID>.json` per document. |
| `fixtures/` | Recorded model requests and responses that produced `out/`. |
| `documents/`, `catalog/`, `schema/`, `answers/`, `tools/` | Provided material. |
| `start.sh`, `replay.sh`, `run-pipeline.sh` | The three entry points above. |

Design notes, scores and the choices that mattered are in `NOTES.md`.
