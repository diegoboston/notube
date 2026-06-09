---
name: update-readme
description: >-
  Keep README.md in sync with user-facing app changes. Use whenever you add,
  remove, or change features, UI, permissions, build steps, project layout,
  or agent skills in this repo.
---

# Update README

After **every** task that changes what the app does or how it is built, update `README.md` before marking the work complete.

## When to update

Update the README when you change any of:

- User-visible features or behaviour (screens, controls, flows)
- Permissions, storage paths, or offline/update behaviour
- Project layout (new packages, services, skills, CI)
- Build, test, or install instructions
- ASCII wireframes that no longer match the UI
- Player screen layout (also run **player-screen-preview** and keep the embedded SVG)
- History screen layout (also run **history-screen-preview** and keep the embedded SVG)

Do **not** skip this for "small" UI tweaks — padding, snackbars, and new toggles belong in the README too.

## What to edit

1. **Opening feature list** (numbered bullets at the top) — add or revise the bullet that best matches the change.
2. **Relevant deep-dive section** — e.g. history cards, player, settings, updating, unlisted library.
3. **Project layout tree** — if files or folders were added or renamed.
4. **Agent skills** — if `.cursor/skills/` changed, list the skill under **Cursor agent skills**.

Keep prose in the same voice as the existing README: complete sentences, concrete behaviour, no changelog tone.

## Checklist before finishing

- [ ] Feature list reflects the change
- [ ] At least one detailed section mentions it (if user-facing)
- [ ] Layout tree / skills section updated when structure changed
- [ ] No stale claims (remove or rewrite outdated text)

## Pair with other skills

| Change | Run before README |
| ------ | ----------------- |
| Any `.kt` under `app/` | **compile-kotlin** |
| History screen layout, history strings, or history theme colors | **history-screen-preview** |
| Player screen layout, player strings, or player theme colors | **player-screen-preview** |

Then update the README and re-read diffs for consistency.

The **History screen** section must keep this GitHub-rendered image (do not remove):

```markdown
![History screen — main list](.preview/history-screen.svg)
```

The **Player screen** section must keep this GitHub-rendered image (do not remove):

```markdown
![Player screen — windowed mode](.preview/player-screen-windowed.svg)
```
