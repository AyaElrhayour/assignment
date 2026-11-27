#!/usr/bin/env bash
# Rebuilds out/ from the recorded model responses in fixtures/: no network, no API key.
# Usage: ./replay.sh [catalog.json]
set -euo pipefail
cd "$(dirname "$0")"

catalog="${1:-catalog/field_catalog.json}"
jar=backend/target/case-intake.jar

if [[ ! -f "$jar" ]] || [[ -n "$(find backend/src/main backend/pom.xml -newer "$jar" -print -quit)" ]]; then
  (cd backend && ./mvnw -q -DskipTests package)
fi

env -u ANTHROPIC_API_KEY -u GEMINI_API_KEY java -jar "$jar" pipeline --mode replay \
  --docs documents --catalog "$catalog" --out out --fixtures fixtures
