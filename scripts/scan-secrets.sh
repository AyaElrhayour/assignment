#!/usr/bin/env bash
# Scan for API keys. Exit 1 if anything looks like a secret.
#   scripts/scan-secrets.sh --staged   staged changes only (used by .githooks/pre-commit)
#   scripts/scan-secrets.sh --all      every tracked and untracked, non-ignored file, plus git history
set -euo pipefail

PATTERN='sk-ant-[A-Za-z0-9_-]{20,}|AIza[0-9A-Za-z_-]{35}|sk-[A-Za-z0-9]{32,}|gh[pousr]_[A-Za-z0-9]{30,}|"?(x-api-key|x-goog-api-key|authorization)"?[[:space:]]*[:=][[:space:]]*"?(Bearer[[:space:]]+)?[A-Za-z0-9_-]{16,}'
SELF='scripts/scan-secrets.sh'

mode="${1:---staged}"
cd "$(git rev-parse --show-toplevel)"

case "$mode" in
  --staged)
    hits=$(git diff --cached -U0 --no-color -- . ":(exclude)$SELF" | grep -E '^\+' | grep -Ei -- "$PATTERN" || true)
    ;;
  --all)
    hits=$( { git grep -nIEi -- "$PATTERN" -- . ":(exclude)$SELF" || true;
              git ls-files -o --exclude-standard -z | xargs -0 -r grep -nIEiH -- "$PATTERN" 2>/dev/null || true;
              git log -p --all --no-color -- . ":(exclude)$SELF" | grep -E '^\+' | grep -Ei -- "$PATTERN" | sed 's/^/history: /' || true; } )
    ;;
  *) echo "usage: $0 [--staged|--all]" >&2; exit 2 ;;
esac

if [[ -n "$hits" ]]; then
  echo "Possible secret found. Remove it before committing:" >&2
  echo "$hits" | sed -E 's/(sk-ant-|AIza|sk-|gh[pousr]_)[A-Za-z0-9_-]{4}[A-Za-z0-9_-]*/\1****REDACTED/g' >&2
  exit 1
fi
echo "secret scan ($mode): clean"
