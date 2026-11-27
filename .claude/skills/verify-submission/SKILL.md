---
name: verify-submission
description: Full pre-submission gate for the case intake exercise. Checks the three conditions that stop the review (key in repo, replay.sh not reproducing out/, UI not starting from README) plus offline tests, type check and deliverables. Use before any push meant for submission, and before claiming the assignment is done.
---

# Verify submission

Run every check, then report a PASS/FAIL table. Do not stop at the first failure. Do not fix anything here;
list what needs fixing.

## Blockers (any FAIL here = review stops)

1. **No key in the repo or its history**: `scripts/scan-secrets.sh --all`. Also grep `fixtures/` for
   `x-api-key`, `authorization`, `api_key`, `key=`. Confirm `git config core.hooksPath` is `.githooks`.
2. **Replay reproduces `out/`**: run step 2 of the `score` skill. Also run `./replay.sh` with network
   disabled if possible (e.g. `unshare -rn ./replay.sh`) and with `ANTHROPIC_API_KEY` unset.
3. **UI starts from the README**: read `README.md`, run its one start command exactly as written with
   `ANTHROPIC_API_KEY` unset (in the background), wait for it, then `curl` `/api/catalog`, `/api/documents`,
   `/api/documents/D01`, and the UI root. Stop the processes afterwards.

## Required checks

4. `cd backend && ./mvnw -q -o test` (offline; if `-o` fails because deps are not cached, run once online then again offline).
5. `cd frontend && npm test -- --run` (or the configured equivalent) and `npx tsc --noEmit`.
6. Catalog generality: `grep -rnE '"?(<every field id in catalog/field_catalog.json>)"?' backend/src/main frontend/src`
   must return nothing. Build the id list from the catalog file, do not hard-code it.
7. Every `out/D0*.json` validates against `schema/extraction.schema.json` (use `python3 -c` with a small
   structural check if `jsonschema` is not installed), and every catalog field appears in every case.
8. `tools/check.py` provenance: 100% grounded.
9. Deliverables present: `README.md` (one start command, how to run with a key, provider+model), `NOTES.md`
   (checker output pasted, notes on D04/D06/D07/D08, decisions, AI tools + UI design prompt, what is missing),
   `out/` with 8 core files, `fixtures/`, executable `replay.sh` at root.
10. The GitHub repo is public (`gh repo view --json visibility`), and the pushed branch matches local HEAD.

## Report

| # | Check | Result | Detail |
Blockers first. End with the list of fixes needed, most severe first.
