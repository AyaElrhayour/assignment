#!/usr/bin/env bash
# Starts the API (port 8080, serving the committed out/ and documents/) and the review UI. No API key needed.
set -euo pipefail
cd "$(dirname "$0")"

jar=backend/target/case-intake.jar
if [[ ! -f "$jar" ]] || [[ -n "$(find backend/src/main backend/pom.xml -newer "$jar" -print -quit)" ]]; then
  echo "Building the backend..."
  (cd backend && ./mvnw -q -DskipTests package)
fi
if [[ ! -d frontend/node_modules ]]; then
  echo "Installing UI dependencies..."
  (cd frontend && npm ci --no-audit --no-fund)
fi

(cd backend && exec env -u ANTHROPIC_API_KEY -u GEMINI_API_KEY java -jar target/case-intake.jar) &
backend=$!
trap 'kill "$backend" 2>/dev/null || true' EXIT INT TERM

echo "Starting the API on http://localhost:8080 ..."
for _ in $(seq 1 120); do
  if ! kill -0 "$backend" 2>/dev/null; then
    echo "The API stopped during startup (is port 8080 already in use?)." >&2
    exit 1
  fi
  if (exec 3<>/dev/tcp/127.0.0.1/8080) 2>/dev/null; then
    break
  fi
  sleep 0.5
done

cd frontend
npm run dev
