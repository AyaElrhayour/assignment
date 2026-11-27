#!/usr/bin/env bash
# Live run: calls the model, records every exchange under fixtures/, writes out/.
# Needs ANTHROPIC_API_KEY (exported, or in a git-ignored .env). Extra arguments go to the
# pipeline command, e.g. --only D01,D02
set -euo pipefail
cd "$(dirname "$0")"

if [[ -f .env ]]; then
  set -a
  source .env
  set +a
fi

(cd backend && ./mvnw -q -DskipTests package)

java -jar backend/target/case-intake.jar pipeline --mode live \
  --docs documents --catalog catalog/field_catalog.json --out out --fixtures fixtures "$@"
