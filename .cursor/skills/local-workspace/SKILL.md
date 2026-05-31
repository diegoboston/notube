---
name: local-workspace
description: >-
  This repo is the canonical local workspace — all source files are here. Do not
  rsync or fetch from shared6/GitHub to recover missing files. Use when a path
  is not found, when considering update.sh, rsync, shared6, or remote sync.
---

# Local workspace

## Rules

- **No rsync is needed, all files are local.**
- **`update.sh` is used FROM another machine to sync with this space** — it pulls
  `shared6:code/d-a/demo` into that machine’s parent directory. Agents working
  in this workspace must **not** run `update.sh` or rsync to “recover” sources.

## If a file looks missing

1. Re-read the path with normal tools (`Read`, `Glob`, `Grep`, `ls`, `find`) under
   `/home/diego/code/d-a/demo`.
2. Check for typos, wrong directory, or `.cursorignore` — not a remote copy gap.
3. Ask the user if the file is still absent after a local search. Do **not**:
   - `rsync` from `shared6`
   - curl/GitHub-fetch to replace project sources
   - run `update.sh`

## What `update.sh` is for (human workflow only)

Run **on another machine** (not by the agent in this repo) to:

1. Clean build artifacts locally on that machine
2. Pull the latest tree from `shared6:code/d-a/demo`
3. Review diff, commit, and push

This workspace **is** the source side of that pull — not the destination.
