---
name: score
description: Score the current extraction output. Runs tools/check.py on out/ against answers/, then runs replay.sh into a temp dir and checks it reproduces out/ exactly. Use after any pipeline, prompt or validation change, or whenever asked "how are we doing".
---

# Score

Run from the repo root. Report results; do not change code in this skill.

1. **Checker on committed output**
   ```bash
   python3 tools/check.py --catalog catalog/field_catalog.json --answers answers --out out --docs documents --json /tmp/score-report.json
   ```
   If `out/` does not exist yet, say so and stop.

2. **Replay reproducibility** (skip with a note if `replay.sh` does not exist yet)
   ```bash
   cp -r out /tmp/out-before && ./replay.sh && python3 - <<'EOF'
   import json, os, sys
   a, b = "/tmp/out-before", "out"
   fa, fb = sorted(os.listdir(a)), sorted(os.listdir(b))
   bad = [] if fa == fb else [f"file sets differ: {set(fa) ^ set(fb)}"]
   for f in set(fa) & set(fb):
       if json.load(open(os.path.join(a, f))) != json.load(open(os.path.join(b, f))):
           bad.append(f"{f} differs")
   print("replay: reproduces out/" if not bad else "replay: MISMATCH\n  " + "\n  ".join(bad))
   sys.exit(1 if bad else 0)
   EOF
   ```
   If replay rewrote `out/` differently, restore it with `rm -rf out && mv /tmp/out-before out` and report the mismatch as a blocker (it would stop the review).

3. **Summarize** in a short table:
   - field points and percent, per document and total
   - wrong at high / medium / low confidence (each wrong-high is the most expensive mistake: list them by name)
   - unknown where the answer had a value
   - case-count errors
   - provenance grounded percent, and any ungrounded fields
   - replay: reproduces / mismatch
   Compare with the previous score if one is in the conversation, and call out regressions.

Never "fix" a score by special-casing a document. Point regressions to the `extraction-auditor` agent.
