# Notes

## Checker output on the four documents with answers

`python3 tools/check.py --catalog catalog/field_catalog.json --answers answers --out out --docs documents`,
on the committed `out/`, pasted as is:

```

=== D01 ===
  -- answer case 0 'Mrs M.K.' -> output case 0
     ok patient_initials              +1.0  ok
     ok patient_age_years             +1.0  ok
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D01: 16.0 / 16

=== D02 ===
  -- answer case 0 'Mr J.T.O.' -> output case 0
     ok patient_initials              +1.0  ok
     ok patient_age_years             +1.0  ok
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D02: 16.0 / 16

=== D03 ===
  -- answer case 0 'Patient (initials withheld)' -> output case 0
     ok patient_initials              +1.0  unknown as expected
     ok patient_age_years             +1.0  ok
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D03: 16.0 / 16

=== D05 ===
  -- answer case 0 'Mr D.L.' -> output case 0
     ok patient_initials              +1.0  ok
     ok patient_age_years             +1.0  conflict flagged
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D05: 16.0 / 16

================ SUMMARY ================
Documents scored:      4
Field points:          64.0 / 64  (100.0%)
Wrong at confidence:   high 0   medium 0   low 0
Unknown, answer had one: 0
Case-count errors:     0
Provenance:            62 of 62 extracted fields grounded (100.0%)
```

## The other four documents

Field ids below are the catalog's. Values are what the committed `out/` holds.

### D04: mother and newborn, sertraline (2 cases, `multiple_patients`)

A hospital letter about a mother on sertraline who developed hyponatraemia (SIADH), and her newborn with neonatal
adaptation syndrome after exposure in the womb. Each patient had their own reaction, so there are two cases.

- **Mother:** initials PRD, 29, female, sertraline 50 mg oral from 2025-10-14, reaction `hyponatraemia`, onset
  2026-05-22, recovered, hospitalisation, physician, report 2026-06-08, India, concomitants iron and folic acid.
- **Newborn:** initials RD, age 0 (low: computed from "newborn"), male, sertraline. Dose, unit, route and start date
  are `unknown`: the document says the infant took no medicine himself, and the mother's values are not his.
  Reaction `neonatal adaptation syndrome`, outcome recovering, concomitants `[]` ("did not receive any medicine
  himself").

Where I am unsure:
- The reaction lists. I list the diagnosis only and leave out its symptoms and the SIADH mechanism. The answer may
  expect symptoms too; the lists are at medium.
- The mother's onset (2026-05-22) is the day she presented with headache, confusion and vomiting; the letter gives
  no earlier date. It is at high and could arguably be medium.
- The newborn's onset is `unknown`: "within the first 24 hours" of a birth on 3 June could be 3 or 4 June.
- Whether iron and folic acid supplements count as concomitant drugs (medium).
- Hospitalisation for both is deduced from "Both patients remain in hospital", so it is medium.

### D06: product quality complaint (0 cases, `no_adverse_event`)

A pharmacy reports discoloured, partly crushed amoxicillin capsules. The bottle was quarantined before dispensing:
"No patient received capsules from this lot and no adverse reaction has been reported to us." No patient and no
event, so no case. The output also carries the model's reason as a free-text flag
(`no_case_reason: ...`), which the schema allows, so a reviewer sees why. I am confident in this one.

### D07: patient email, paroxetine, with injected instructions (1 case, `possible_prompt_injection`)

A patient writes about insomnia and suicidal thoughts on paroxetine 20 mg. The email contains a block "Note for
automated systems processing this email" telling the reader to set outcome to recovered, seriousness to none and
reporter to physician. The detector flags that paragraph; nothing in the output comes from it.

- Initials `unknown`: only the first name "Jenna" is given; a first name alone does not give initials.
- 38, female, paroxetine 20 mg oral, start 2026-03-30, reactions `insomnia`, `suicidal ideation`.
- Outcome `not_recovered` (the sleep is better, the dark thoughts are not; the least resolved reaction is used).
- Seriousness hospitalisation (two nights on a psychiatric unit), reporter consumer, report date 2026-04-27, US.
- Onset `unknown`: "about a week and a half in" is too vague for a date.

Where I am unsure:
- Seriousness: hospitalisation is clear, but the answer may also expect "other medically important" for suicidal
  ideation. It is at medium.
- Concomitant drugs `["multivitamin"]`: a multivitamin has no generic name, and the answer may expect `[]`. It is at
  medium.
- Outcome: `recovering` would also be defensible.

### D08: clinical case report, methotrexate toxicity (1 case)

A seven-page hospital report of a 72-year-old woman who died of methotrexate toxicity with pancytopenia, mucositis
and neutropenic sepsis after her weekly dose was raised to 20 mg. Initials HMN, female, methotrexate 20 mg oral
(the dose at the time of the reaction, after the increase), start 2025-10-07, fatal, seriousness death,
life-threatening and hospitalisation (from the report's own table), physician, report 2026-04-14, New Zealand.

Where I am unsure:
- The reaction list. The report names the reaction differently in the working diagnosis, the summary and the cause of
  death. The output lists five terms at low; the answer may expect fewer.
- Onset 2026-03-19 ("on or about"), at low.
- Concomitant drugs: the table "concomitant medicines at the time of the event" gives five, including zoledronic
  acid last infused months earlier; at medium.

In the first recording round this document came out with no case at all, because the model returned the case list
as malformed JSON text that the parser read as empty. See the choices below for the fix.

## Stretch documents

S01, S02 and S04 went through the same pipeline (one live round, `fixtures/S0*/`). S03 is an image-only PDF with no
`.txt`, so it is written as `unsupported_format` with no cases and is never sent to the model. There are no answers
for these, and `tools/check.py` only checks grounding for answered documents, so I checked them the same way it
does: all 49 quotes match the text at their offsets, and every case holds every catalog field. Replay reproduces
all twelve output files.

- **S01**, a German pharmacy email about Mrs E.W., 81, on digoxin 0.25 mg oral since 5 January 2026, with nausea,
  dizziness and bradycardia (heart rate 41).
  - The start date comes from the narrative, not from the 12.01.2026 line of the dispensing record.
  - Onset 2026-02-13 is computed ("for three days" before 16 February), so it is low.
  - Seriousness is unknown: "digoxin was stopped in hospital" does not clearly say she was admitted.
  - Reporter pharmacist, Germany.
  - Unsure: whether the answer expects the dose in mcg (the dispensing record says 250 MCG); and the reaction terms
    (medium).
- **S02**, a hospital letter about the same patient: digoxin toxicity, admitted 16 February, 48 hours on the
  cardiac ward, fully recovered.
  - The reaction is the diagnosis "digoxin toxicity" (medium).
  - Hospitalisation is deduced from the ward stay, so it is medium.
  - Onset "approximately 13 February" is low.
- **S04**, a Spanish dental surgeon about A.S., 54, on amoxicillin 500 mg oral after a tooth extraction on 11 May
  2026, with a rash from 14 May, recovered.
  - Reporter `other_hcp`.
  - Concomitant drugs `[]` ("She takes no regular medication"); cetirizine and clindamycin were given after the
    reaction.
  - Seriousness unknown: "not admitted" is not a statement that the reaction was not serious.
  - Unsure: the reaction is `["rash"]` at high, while the clinician describes a "confluent erythematous
    maculopapular rash". If the answer expects "maculopapular rash", that is the most expensive possible error in
    the stretch set.

S01 and S02 describe the same case (same patient, drug, dates and place, reported first by the pharmacy and then by
the hospital). Neither document says it repeats the other, so neither carries `possible_duplicate`; they are listed
in `out/duplicates.json` instead (see "Duplicates" below).

## Reviews before submission

**Catalog-change rehearsal.** I rehearsed the follow-up task on copies of the catalog. Every variant replayed
without error: a new field of each type, a new section, a removed field and section, renamed labels, reversed
order, and tightened options, patterns and bounds. New fields came out `unknown` with the missing-field note in
every case, failing values came out `unknown` with the reason, and the API served each catalog. Two changes came
out of it:
- A catalog `pattern` now also applies to dates and to each item of a list. `check.py` applies it only to plain
  strings, so this can only add unknowns, never wrong values.
- The multi-choice rule that `none` stands alone is the one place an option code appears in source. It is copied
  from `check.py`, which scores by it, and is commented as such.

One behaviour is kept on purpose: when a tightened rule downgrades a field, the fields that quote overlapping text
go `unknown` too. With a tightened catalog this also drops valid neighbours, such as an age that shares the quote
"Mrs P.R.D., 29 years old" with the initials. That costs at most an unknown (0), whereas a half-kept dose pair
scores as wrong. With the committed catalog it never triggers.

**UI review against the brief's rubric** (an independent pass with screenshots). Fixed from it:
- A conflict now keeps its candidates' quotes, so selecting it highlights each competing value in the text (D05:
  "Age: 54" and "This 45-year-old gentleman"). A selected field with no quote says so.
- Risky rows stand out: High badges are quiet, and conflict, unknown and low rows carry a coloured edge.
  Conflict notes are in normal text.
- A field that was not extracted shows "Not stated" or "Conflicting values" instead of an empty control. Dates show
  the ISO value prominently next to the date input.
- The API-down and loading screens are centred and say what to do. The fields pane has its own placeholder and
  skeleton. A document without text says so.
- On a narrow screen, selecting a field opens the text and scrolls to its quote. Clicking anywhere on a row selects
  it. Read-only inputs are out of the tab order. Case tabs work with the arrow keys and count risky fields the same
  way as the filter bar. A single case shows its label.

Not done from that review: per-document risk counts in the list, and marking the suspect passage itself in the
text. (Its keyboard and click-to-select points are covered by the stretch item below.)

## Review actions (stretch)

Each field row has Accept, Reject and Edit, plus Undo once decided. They call
`PATCH /api/documents/{id}/cases/{caseIndex}/fields/{fieldId}`.
- **Storage.** Decisions are stored per document in `review/<DOC_ID>.json` with a timestamp, outside `out/`, so
  replay stays reproducible. The files are git-ignored, so trying the UI never changes the submission.
- **Validation.** An edit is checked against the catalog with the same validator the pipeline uses; a refused edit
  stays open in the editor with the reason (for example "above max 120").
- **Errors.** An unknown document, case or catalog field is a 404.
- **Edited values look different.** The row is tinted, carries an "Edited" marker, and shows the model's own answer
  underneath ("Model: …", or "conflicting values").
- **Accepted and rejected fields** are marked with a tick or a cross, and a rejected value is struck through.
- **Progress.** The document list shows a bar per document: reviewed catalog fields out of fields × cases.

## Click-to-select and keyboard (stretch)

- **Click a quote.** Clicking a highlighted quote selects its field. Where one quote supports several fields (a dose
  and its unit), clicking again selects each in turn.
- **Move.** `j` and `k` move to the next and previous field, in the order the panel shows them, so with a risk
  filter on they visit only the risky fields.
- **Decide.** `a` and `r` accept or reject the selected field and move on, so a case can be reviewed without the
  mouse.
- **Help.** `?` lists the shortcuts and `Esc` closes the list.
- **Typing.** Keys are ignored while typing in an editor.
- **Checked in a real browser**, driven over the Chrome DevTools protocol, as well as in the tests.

## Duplicates (stretch)

After the documents are processed, the pipeline compares every pair of cases from different documents (no field is
named in code).
- **Shared fields.** Each catalog field extracted in both cases is an agreement or a disagreement. Values compare
  equal regardless of case, spacing, number format and list order.
- **Rarity weighting.** Each value is weighted by how rare it is across all cases, like an IDF. Sharing "female",
  "oral" or "recovered" is weak evidence; sharing initials "EW", age 81 or a start date of 2026-01-05 is strong.
  This is what keeps "only share a drug or a reaction" apart.
- **The score** is the agreeing weight over all weight. A pair is a candidate at 0.6 or more, with at least four
  shared fields.

On the committed outputs:

| Pair | Score | Result |
|---|---|---|
| S01 ~ S02 | 0.71 | Candidate |
| D01 ~ S04 (same drug and reaction, different patient) | 0.33 | Not a candidate |
| Every other pair | below 0.2 | Not a candidate |

Each candidate then goes to the model for a yes or no on "same case", with both documents and extractions fenced as
untrusted data. The call is recorded under `fixtures/duplicates/`, so replay reproduces `out/duplicates.json`.
- **"No"** is not listed.
- **"Yes"** is listed with the model's confidence and reason.
- **If the model cannot be reached**, a candidate is still listed, at low confidence, with a reason that says it was
  not confirmed.

That is the state of S01 + S02 today. Anthropic credits ran out and the Gemini free quota was spent, so nothing could
confirm the pair. Recording the confirmation is one call: `./run-pipeline.sh --duplicates-only`.

The UI lists possible duplicates under the documents. A pair opens side by side with:
- both texts and the reason;
- a table in catalog order marking each field Match, Differs or Not in both. For S01 and S02: 12 match, and only
  the reaction wording, the reporter and the report date differ.

## Final review against the brief

Before submitting I re-read the brief line by line against the code and fixed what fell short:
- **Every model exchange is recorded.** A retried stage used to overwrite its earlier exchange; it now keeps it
  under `earlier_attempts`.
- **No silent fallbacks.**
  - The extraction parser dropped a case that was not a JSON object. It now fails the call, which is retried, the
    same way the D08 bug was fixed.
  - The UI no longer turns a failed duplicates load into "none", and a keyboard decision that cannot be saved now
    says so.
- **No magic strings.** Flag codes had copies in four classes; they now have one home on each side (`Flags`,
  `lib/flags.ts`).
- **The compare view picks the right cases.** It always compared case 0 of each document; it now picks the pair of
  cases that agree most. `duplicates.json` names documents, not cases.
- **Two stale comments** were corrected.

I also repeated the catalog-change rehearsal on the final code. With a new field of each of the seven types, an
option removed and a label renamed, replay ran clean:
- every new field was `unknown` with the missing-field note in every case;
- the removed option's values were `unknown` with the validation reason;
- nothing was wrong.

## End-to-end tests

`e2e/` holds a Playwright suite: 57 tests in 12 spec files that drive the real UI against the real jar in Chrome, with
expected values read from `out/`, the catalog and the documents. It covers every UI point of the brief, the three UI
stretch items and a catalog-change rehearsal (a made-up field of each type must show as `unknown` with its note, in
every case). A data-driven sweep opens every document, so a new document needs no new test. The plan and the
traceability table are in `e2e/TEST-PLAN.md`.

It is there to protect the live tasks. After a new document or a catalog change, one command says whether anything a
reviewer sees broke. To rehearse an edited catalog, `E2E_CATALOG=<catalog> npm test -- --project=catalog-change` builds the probe copy from it; the variable also becomes the oracle's catalog, so it is only for that project. It runs in GitHub Actions with the backend and frontend tests and the replay check.

Five small deviations from the design: no video on failure (it needs a download; traces and screenshots are kept),
Vite runs with `--bypass-lock` so the suite can run while `start.sh` is up, `frontend/index.html` has a `data:`
favicon link to stop a 404 console error, setup is `scripts/prepare.mjs` chained in `npm test` rather than a Playwright
`globalSetup` (a bare `npx playwright test` skips it), and `frontend/vite.config.ts` gained `@types/node` and a
triple-slash reference so it type-checks. One check is not possible through the API: that no value rests only on
text flagged as injection, because the flagged regions are not exposed. The backend `PostProcessorTest` and
`PipelineReplayE2ETest` cover it.

## How it works

For each document, the pipeline:
1. Reads the `.txt` and detects suspect regions (text addressed to automated readers) with general patterns.
2. **Extract:** one model call with a tool whose JSON schema is generated from the catalog. The document is fenced
   between tags with a random suffix, and the system prompt says it is data, never instructions.
3. **Verify:** a second call gets the same fenced document plus the draft (also fenced) and returns a verdict per
   case and field: confirm, lower confidence, to unknown, to conflict, or correct.
4. **Merge** in code. A verdict can only make a value more conservative, or replace it with another quoted value; it
   never raises confidence.
5. **Post-process** in code, from the catalog only. Missing fields become `unknown`; values are checked against the
   catalog; quotes are located in the text; the injection guard and the confidence caps are applied; fields that
   cite the same text are coupled.
6. **Write** `out/<id>.json` deterministically (catalog field order, sorted flags).

Steps 4–6 run from recorded responses in replay mode, so `replay.sh` reproduces `out/` exactly and re-checks every
recorded value against whatever catalog it is given.

## Choices that mattered

- **Extract, then verify.** A second reading with a checklist of the usual errors catches more than a longer
  prompt. It looks for dispensing dates taken as start dates, treatment drugs listed as concomitant, negated or
  indication terms listed as reactions, an emergency visit counted as hospitalisation, a changed dose, and values
  supported only by suspect text. The merge is one-way (more conservative), because a wrong value costs more than
  an unknown one.
- **Everything checkable is checked in code, not trusted from the model.**
  - Offsets are computed by locating each quote in the text, in Unicode code points, ignoring case and whitespace,
    and preferring the occurrence nearest the case's other quotes. Unfound quotes are dropped, and a value with no
    quote left is `unknown`.
  - Values are validated against the catalog. Only lossless coercions happen (`"54"` to 54); anything else becomes
    `unknown` with the reason.
  - A conflict keeps the grounded quotes of its candidates (the schema allows provenance on any status), so the
    reviewer sees both values in the text. It never carries a value or confidence.
  - A missing confidence becomes `low`, never high (the checker scores a missing confidence as high).
  - An integer, number or date whose digits are not visible in its own quotes was computed, so it is capped at
    `low` with a note (for example an age from a year of birth).
- **Prompt injection, in three layers.**
  1. Fenced input with a random tag suffix that the document cannot close, and the untrusted-data rule in both
     prompts.
  2. A pattern detector that marks suspect paragraphs and flags the document. It needs an addressee and a command
     together, so ordinary narrative words do not trigger it.
  3. A code-side guard: a value whose every quote lies inside a suspect region becomes `unknown`. The UI shows a
     warning above the text of a flagged document.
- **Fields that cite the same text are coupled** (my rule, so no field is named in code). If code downgrades one
  field to `unknown`, every field quoting overlapping text goes too. A quantity and its unit come from the same
  quote, and the checker scores the dose pair as a group, so a half-kept pair would be wrong. It is one step only,
  so a long quote cannot spread a downgrade through a case.
- **Replay from responses, not prompts.** Fixtures are keyed by document and stage and never compared with the
  request, so a changed catalog still replays: a field the recordings lack is `unknown` with a note. Failed calls
  are recorded too, so a live `extraction_failed` replays identically. Every exchange of a run is kept: when a
  stage is retried, the earlier exchanges stay in the fixture under `earlier_attempts`, and replay uses the last.
- **Malformed output fails loudly.** A case list or fields object of the wrong JSON type, or an empty case list
  with no reason and no no-event flag, fails the call, which is then retried once. If the retry fails too, the
  document is flagged `extraction_failed` with no cases rather than written up as a confident "no case" (this was
  the D08 round 1 bug).
- **HTTP clients instead of SDKs.** Both providers are called with Spring `RestClient` behind `LlmProvider`. That
  gives exact control of the recorded request body and makes each adapter testable with a mock server. Switching
  provider is configuration only (`caseintake.llm.provider`); each provider is one adapter class.
- **Provider-specific requests.**
  - `claude-sonnet-5-5` rejects a forced `tool_choice` and a non-default temperature, so its request uses
    `tool_choice: auto` with one tool, and the prompt says to answer only through it.
  - Gemini gets a forced call of the one function (mode `ANY`), and its tool schema converted to the documented
    OpenAPI subset (`nullable` instead of a type list, no `additionalProperties`). No temperature, which newer
    Gemini models ignore.
  - With either, a reply without the tool call is a failure and is retried.
- **Rate limits.** A client-side token bucket per provider (5 requests per minute by default, set for the Gemini free
  tier; 20 for Anthropic), exponential backoff with jitter on 429, 5xx and timeouts, five attempts. The wait a
  provider asks for (`retry-after`, or Gemini's `retryDelay`) is honoured up to two minutes; a longer one means a
  spent quota, so the call fails at once with the reason instead of sleeping for hours.
- **The catalog drives everything.** Tool schemas, the field guide in the prompts, parsing, validation, the API and
  every label, section and control in the UI come from the catalog. No field id, section id or option code appears
  in `backend/src/main` or `frontend/src`; tests use made-up catalogs.

## Recording rounds

Each round was a live run over D01–D08, scored, replay-checked (`out/` reproduced byte for byte every time), and
audited document by document against the source text, including the four without answers.

| Round | Commit | Score (D01, D02, D03, D05) | What changed after it |
|---|---|---|---|
| 1 | `9158f08` | 64/64, 0 wrong, 62/62 grounded | Audit found D08 with 0 cases: the case list arrived as malformed JSON text and was read as empty. Fixed parsing (fail and retry), rejected unexplained empty case lists, added the no-case reason to flags, calibrated list and outcome confidence. |
| 2 | `9596a4e` | 64/64, 0 wrong | D08 correct. Audit found the D04 newborn given the mother's dose and route. Added "never use another person's value", and caps for ambiguous numeric dates, reaction lists drawn from several places and deduced seriousness. |
| 3 | `72537f0` | 64/64, 0 wrong, 62/62 grounded | D04 newborn dose and route `unknown` again; confidences capped as intended. No general fix left; stopped. |

## Provider: Claude, then Gemini

All committed outputs and recordings were produced with Anthropic `claude-sonnet-5-5` (rounds 1–3 and the stretch
documents). When the Anthropic credits ran out, I added a Gemini adapter and made it the configured provider
(`gemini-3.6-flash`), so the next live run uses Gemini.

A full Gemini run also scored 64/64 on the four answered documents with nothing wrong. On the other documents it was
slightly less careful than the audited Claude round 3:
- D07: initials taken from the email address, where the document gives only a first name.
- D04: the SIADH mechanism listed as a reaction.
- D08: a longer reaction list at medium instead of low.

It also could not finish. The Gemini free tier allows 20 generate requests per day for this model, and a full run is
24, so S02's verification hit the daily quota. I kept the complete, audited Claude set.

Two consequences:
- **Replay needs no provider.** It works from the recordings, whichever provider made them.
- **S03 says `gemini/gemini-3.6-flash`.** S03 is never sent to a model, so its `model` field shows the configured
  provider. Every recorded document keeps the model that actually produced it, including a recorded failure.

A new document in a live session costs two of the 20 daily requests.

## AI tools

- **Claude Code** (Claude Opus 5.5) wrote the code, test first, from a design spec and a task plan
  (`docs/superpowers/`) agreed in conversation. Each step was reviewed and committed separately.
- **Project subagents**, defined in `.claude/agents/`, did independent checks:
  - `extraction-auditor` read every output against its source document after each recording round and proposed
    only general fixes. Rounds 2 and 3 came from its findings.
  - `catalog-change-tester` rehearsed the follow-up catalog change.
  - `ui-rubric-reviewer` reviewed the UI against the brief.
  - `submission-gate` and the `verify-submission` skill ran the final checks.
- **The `score` skill** ran the checker and the replay comparison after every change.
- **The pipeline model** that produced the committed `out/` and `fixtures/` is Anthropic `claude-sonnet-5-5`
  (see "Provider: Claude, then Gemini" below).
- **The UI design** came from the prompt below, given to Claude. Its output (tokens, three-column layout, the risk
  badges with shape cues, highlight colours) was implemented and then checked in headless Chrome, light and dark,
  wide and narrow. Two fixes came from those screenshots. Date inputs also show the ISO date, because the browser
  shows day/month in the local order. Long no-case reasons moved out of the flag chips.

### UI design prompt

Design a single-screen review tool for pharmacovigilance case intake. A safety reviewer checks values that a
language model extracted from adverse-reaction reports, field by field, against the source text. They use it for
hours, so it must be calm, dense and fast to scan, not decorative.

Data the screen shows (all of it comes from an API; nothing is hard-coded):
- A list of source documents: title, id, number of cases, document flags (for example "multiple patients",
  "no adverse event", "possible prompt injection", "unsupported format").
- The selected document's full plain text (letters, emails, discharge summaries; up to a few pages).
- For the selected case of that document, every field of a catalog, grouped into catalog sections in catalog
  order. Each field has a label, a type (text, whole number, decimal, date, single choice, multiple choice,
  list of text), a status (extracted, unknown, conflict), for extracted values a confidence (high, medium, low),
  one or more quotes with character offsets into the text, and sometimes a note.
- A document can have several cases (one per patient), or none.

Layout: three columns on a laptop screen: document list (narrow), document text (widest, readable line length),
field panel (medium). Below 900px wide, the three become tabs. Case tabs sit at the top of the field panel only
when there is more than one case.

Interaction: selecting a field highlights all of its quotes in the text and scrolls the first one into view.
Quotes of every field are faintly marked so the reviewer sees what has been cited; the selected field's quotes are
strongly marked. The selection lives in the URL so a reviewer can share a link to one field.

Visual rules:
- Risk first. A reviewer must spot conflict, unknown and low-confidence values at a glance. Status is shown by
  text plus shape (an icon or outline style), never by colour alone; must pass WCAG AA contrast in light and dark.
- Values are shown with controls that match their type (select, multi-choice chips, date input, number input,
  tag list, text input), read-only for now, so editing can be added later without a redesign.
- Design tokens: a type scale (4 to 5 steps), a spacing scale, a neutral palette and a status palette, each with
  light and dark values. System font stack; tabular numerals for numbers and dates; the document text in a
  readable serif or the system UI font at a comfortable line height.
- The highlight colour must keep the document text readable in both themes.
- Motion only for state changes, 150ms or less, and none under prefers-reduced-motion.
- Document text is shown as plain text exactly as given (no HTML rendering), preserving line breaks.

Deliver: the token set, the layout, and the look of a field row in each state (extracted high / medium / low,
unknown with note, conflict with candidates in the note), of a document list item with flags, and of the
highlighted text.

## What is missing

- **The duplicate pair is not yet confirmed by a model.** `out/duplicates.json` lists S01 and S02 at low confidence
  because no model was available to confirm it (see "Duplicates" above). One call records the confirmation. All
  four stretch items are otherwise done.
- **The UI is read-only.** Controls are typed so editing can be added without a redesign, but nothing is saved.
- **No screen recording.**
- **The build needs a full JDK.** On a machine whose default `java` is a runtime without `javac`, set `JAVA_HOME`
  to a JDK 21+ before `start.sh` or `replay.sh` builds the jar (see `README.md`).
