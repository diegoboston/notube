#!/usr/bin/env bash
# Regenerate .preview/history-screen.svg from generate-history-screen-svg.py
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../../../../" && pwd)"
cd "$ROOT"

if ! command -v python3 >/dev/null 2>&1; then
  echo "history-screen-preview: ERROR — python3 not found" >&2
  exit 1
fi

python3 .preview/generate-history-screen-svg.py
OUT=".preview/history-screen.svg"
if [[ ! -f "$OUT" ]]; then
  echo "history-screen-preview: ERROR — $OUT missing after generator" >&2
  exit 1
fi

echo "history-screen-preview: VERIFY OK — wrote $OUT"
