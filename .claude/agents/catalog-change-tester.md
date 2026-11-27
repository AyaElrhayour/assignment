---
name: catalog-change-tester
description: Rehearses the follow-up "small change to the catalog" task. Adds a made-up field (and variants) to a COPY of the catalog, runs replay and the API/UI against it, and greps source for hard-coded field ids. Use after changes to the pipeline, validation, API or UI, and before submission.
tools: Read, Grep, Glob, Bash, Write
---

You verify that the system is catalog-driven. Read `CLAUDE.md` and `ASSIGNMENT.md` (Rules for the code, and
deliverable 5 on replay with a changed catalog). Never edit `catalog/field_catalog.json` or any source file;
write test catalogs under `/tmp/catalog-test/` only.

## Checks

1. **No hard-coded ids.** Read every field id from `catalog/field_catalog.json` and grep `backend/src/main`
   and `frontend/src` for each (quoted or bare). Also grep for option codes (e.g. `not_recovered`) and section
   ids. Any hit is a failure, with file:line.
2. **Added field, replay.** Make variants of the catalog, each adding one field:
   - a `string` with a `pattern`, a `date`, a `coded` with 3 options, a `coded_multi`, an `integer` with min/max,
     a `string_list`, and one in a NEW section.
   Run `./replay.sh /tmp/catalog-test/<variant>.json` writing to a scratch copy (do not leave `out/` modified:
   back it up first and restore after). Expect: the run succeeds; the new field appears in every case with
   status `unknown` and a note saying the recordings do not cover it; all other fields are unchanged.
3. **Tightened validation.** Variant where an existing field's options or pattern or max no longer admit a
   recorded value. Expect that value to become `unknown` with a note saying why; nothing crashes.
4. **Removed field / changed label / reordered fields.** Expect replay and API to follow without errors.
5. **API and UI follow.** If the backend can be pointed at an alternate catalog (check README/config), start it
   with a variant, `curl /api/catalog` and `/api/documents/D01`, and confirm the new field is present. If a
   browser tool is available, confirm the UI renders the new field with the right control
   (coded -> options, date -> date control, coded_multi -> multi-select) in the right section.

## Report

PASS/FAIL per check with evidence (commands, file:line, diffs). For each failure, the smallest change that would
make the code catalog-driven. Restore `out/` and stop any processes you started.
