---
name: history-screen-preview
description: >-
  Regenerates the code-derived history UI mock at .preview/history-screen.svg.
  Use when changing HistoryScreen.kt, HistoryLayout.kt, folder/video row layout,
  history-related strings or Theme.kt colors, or .preview/generate-history-screen-svg.py;
  also after any user-visible history layout tweak before finishing the task.
---

# History screen preview (SVG)

Keeps `.preview/history-screen.svg`
in sync with the main history list in `HistoryScreen.kt`.

## When to run

Run after edits that affect the **main** history list (not private-only empty state):

- `app/src/main/java/com/ytdlp/downloader/ui/screens/HistoryScreen.kt` — top bar, folder rows, video cards
- `app/src/main/java/com/ytdlp/downloader/ui/HistoryLayout.kt` — row spacing / indent behaviour reflected in mock
- `app/src/main/res/values/strings.xml` — `app_name`, `folder_*`, empty-state strings if shown in mock
- `app/src/main/java/com/ytdlp/downloader/ui/theme/Theme.kt` — colors used on history
- `.preview/generate-history-screen-svg.py` — layout constants / labels

Skip for logic-only changes (drag math, persistence, tests with no layout impact).

## Mandatory command

```bash
bash .cursor/skills/history-screen-preview/scripts/regenerate-history-screen-svg.sh
```

The script runs `python3 .preview/generate-history-screen-svg.py` and must print:

`history-screen-preview: VERIFY OK — wrote .preview/history-screen.svg`

## Keep generator and code aligned

If you change **dp padding, spacers, card structure, or default sample text** in Kotlin, update the matching constants in `generate-history-screen-svg.py` in the same task. The SVG is only faithful when both stay in sync.

## Pair with other skills

| Also changed | Also run |
| ------------ | -------- |
| Any `.kt` under `app/` | **compile-kotlin** |
| User-facing behaviour or README | **update-readme** — keep the embedded SVG in the History screen section |

## README embed

`README.md` **History screen** section must include the GitHub-visible image (do not remove):

```markdown
![History screen — main list](.preview/history-screen.svg)
```

After regenerating, confirm that path still points at the committed SVG.

## Completion gate

Before marking a history-UI task done:

- [ ] Ran `regenerate-history-screen-svg.sh` in this session (if layout/strings/theme touched)
- [ ] Script exited 0 and printed `VERIFY OK`
- [ ] Generator constants updated if Kotlin layout changed
- [ ] README embed still present when **update-readme** runs
