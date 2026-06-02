#!/usr/bin/env bash
# Regenerate .preview/player-screen-windowed.svg from generate-player-screen-svg.py
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../../../../" && pwd)"
cd "$ROOT"

if ! command -v python3 >/dev/null 2>&1; then
  echo "player-screen-preview: ERROR — python3 not found" >&2
  exit 1
fi

python3 .preview/generate-player-screen-svg.py
OUT=".preview/player-screen-windowed.svg"
if [[ ! -f "$OUT" ]]; then
  echo "player-screen-preview: ERROR — $OUT missing after generator" >&2
  exit 1
fi

echo "player-screen-preview: VERIFY OK — wrote $OUT"
