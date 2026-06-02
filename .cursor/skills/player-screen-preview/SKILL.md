---
name: player-screen-preview
description: >-
  Regenerates the code-derived player UI mock at .preview/player-screen-windowed.svg.
  Use when changing PlayerScreen.kt, player chrome composables (seek, transpose,
  piano, footer), player-related strings or Theme.kt colors, or
  .preview/generate-player-screen-svg.py; also after any user-visible player layout
  tweak before finishing the task.
---

# Player screen preview (SVG)

Keeps `.preview/player-screen-windowed.svg`
in sync with the windowed player layout in `PlayerScreen.kt`.

## When to run

Run after edits that affect the **windowed** player chrome (not fullscreen-only paths):

- `app/src/main/java/com/ytdlp/downloader/ui/screens/PlayerScreen.kt` — especially `PlayerToolsSection` (fused seek / transpose / piano card)
- `app/src/main/java/com/ytdlp/downloader/ui/PianoKeyboard.kt` (embedded in player)
- `app/src/main/res/values/strings.xml` — `precise_seek_*`, `transpose_*`, `piano_*`, `player_*`, `update_thumbnail*`
- `app/src/main/java/com/ytdlp/downloader/ui/theme/Theme.kt` — colors used on the player
- `.preview/generate-player-screen-svg.py` — layout constants / labels

Skip for logic-only changes (playback hub, seek math, tests with no layout impact).

## Mandatory command

```bash
bash .cursor/skills/player-screen-preview/scripts/regenerate-player-screen-svg.sh
```

The script runs `python3 .preview/generate-player-screen-svg.py` and must print:

`player-screen-preview: VERIFY OK — wrote .preview/player-screen-windowed.svg`

## Keep generator and code aligned

If you change **dp padding, spacers, button sizes, card structure, or default sample text** in Kotlin, update the matching constants in `generate-player-screen-svg.py` in the same task. The SVG is only faithful when both stay in sync.

## Pair with other skills

| Also changed | Also run |
| ------------ | -------- |
| Any `.kt` under `app/` | **compile-kotlin** |
| User-facing behaviour or README | **update-readme** — keep the embedded SVG in the Player screen section |

## README embed

`README.md` **Player screen** section must include the GitHub-visible image (do not remove):

```markdown
![Player screen — windowed mode](.preview/player-screen-windowed.svg)
```

After regenerating, confirm that path still points at the committed SVG.

## Completion gate

Before marking a player-UI task done:

- [ ] Ran `regenerate-player-screen-svg.sh` in this session (if layout/strings/theme touched)
- [ ] Script exited 0 and printed `VERIFY OK`
- [ ] Generator constants updated if Kotlin layout changed
- [ ] README embed still present when **update-readme** runs
