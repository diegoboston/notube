# Audio artwork picker — design report

**NoTube** · plan document · 2026-07-14

---

## Goal

Let users set or replace poster artwork for **audio-only** library rows (`isAudioOnly = true`) — e.g. `Movies/NoTube/fenice.mp3` — without manually copying a sibling JPEG onto the phone or re-downloading through yt-dlp.

Today the only in-app thumbnail workflow is **Update thumbnail** on the player, which captures a frame from the **video track**. That path is intentionally disabled for audio-only files.

---

## Verdict

| Metric | Value |
|--------|-------|
| Feasible | **Yes** |
| Estimated code change | ~120–180 lines (picker + decode + UI wiring) |
| New dependencies | **None** — `activity-compose` already ships `PickVisualMedia` |
| Storage permission | **Not required** for one-shot gallery pick on API 26+ |
| Download / yt-dlp changes | **None** |
| Reuses existing persistence | **Yes** — `VideoRepository.updateThumbnail()` |

Low risk: the hard part (writing `{basename}.jpg`, updating Room, manifest sync, notification/Auto artwork) already exists.

---

## Problem context

### How thumbnails work today

On-disk layout (same as yt-dlp output):

```text
Movies/NoTube/
  fenice.mp3
  fenice.jpg    ← optional sibling; same basename
```

| Layer | Behaviour |
|-------|-----------|
| **Orphan import** (`StatePersister.scanForOrphans`) | Picks up sibling `.jpg` / `.jpeg` / `.png` / `.webp` when the media file is first adopted |
| **yt-dlp download** (`DownloadService`) | `--write-thumbnail` + `--convert-thumbnails jpg` for all qualities, including audio-only |
| **Player (audio)** | Shows `thumbnailPath` full-bleed; headphones placeholder when missing |
| **History list** | `AsyncImage(model = thumbnailPath)` or placeholder |
| **Notifications / lock screen** | `PlaybackMediaMetadata` reads sibling JPEG bytes + FileProvider URI |
| **Android Auto** | Embedded JPEG bytes from sibling file |

### Gap

| Scenario | Current outcome |
|----------|-----------------|
| User drops `fenice.mp3` manually, no sibling image | Row imports with `thumbnailPath = null`; headphones glyph everywhere |
| User adds `fenice.jpg` **after** import | Orphan scan **skips** known `filePath` rows — DB never updates |
| User wants custom art for audio-only | Must use filesystem workaround or re-download via NoTube with a YouTube URL |
| User taps **Update thumbnail** on audio player | Toast: *"Thumbnails can only be updated from the video track"* (`R.string.update_thumbnail_audio_only`) |

Relevant code:

- `PlayerScreen.kt` — `showUpdateThumbnail = !video.isAudioOnly`; `captureThumbnailFrame()` early-returns for audio
- `VideoRepository.updateThumbnail()` — already writes JPEG beside media and updates Room
- `VideoViewModel.updateThumbnail()` — already wraps repo + recycles `Bitmap`
- `MoviesDir.THUMB_EXTS` — `jpg`, `jpeg`, `png`, `webp` (import only; writes are always `.jpg`)

---

## Proposed feature: image picker

### What the user sees

On audio-only rows in the **player**, replace the hidden Update-thumbnail button with a visible **Set artwork** / **Change artwork** control in the same bookmarks toolbar row.

```text
┌─────────────────────────────────────────────┐
│  🔖   [ Set artwork ]                       │  ← audio-only player
└─────────────────────────────────────────────┘
```

Flow:

```text
Tap "Set artwork"
  → Android system photo picker (PickVisualMedia)
  → User selects image
  → App decodes URI → Bitmap
  → (If thumb already exists) Current / New confirm dialog — reuse existing ThumbnailReplaceDialog
  → VideoRepository.updateThumbnail(video, bitmap)
  → Player + history + notification artwork refresh
```

Label logic:

| State | Button text |
|-------|-------------|
| No `thumbnailPath` on disk | **Set artwork** |
| Existing sibling JPEG | **Change artwork** (same confirm preview as video) |

### What it is not (v1 scope)

- **Not** embedding cover art into MP3/M4A ID3 tags — NoTube does not read embedded art today
- **Not** replacing the video **Update thumbnail** flow (frame capture from `PlayerView` / `MediaMetadataRetriever`)
- **Not** a general image editor (crop/rotate) — v1 uses picked image as-is, scaled on write via existing JPEG compress

Optional later: history-row menu entry, `VideoEditDialog` artwork row, orphan resync for late-added sibling files.

---

## Technical design

### Android API choice

**Primary:** `ActivityResultContracts.PickVisualMedia(PickVisualMedia.ImageOnly)`

- Built into `androidx.activity:activity-compose:1.9.2` (already a dependency)
- System UI on Android 13+; Google Play services–backed picker on older devices when available
- Returns `content://` URI — **no `READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE` permission** for a single pick

**Fallback:** `ActivityResultContracts.GetContent()` with `"image/*"`

- Register only if `PickVisualMedia` is unavailable (unlikely at `minSdk 26`; keep as belt-and-suspenders if QA finds OEM gaps)

### Where to register the launcher

`MainActivity` already owns activity-result launchers (`notifPermLauncher`, `installPermissionLauncher`). Two options:

| Option | Pros | Cons |
|--------|------|------|
| **A. Launcher in `MainActivity`, callback into player** | Matches existing pattern; survives rotation if wired through ViewModel state | Slightly more plumbing |
| **B. `rememberLauncherForActivityResult` in `PlayerScreen`** | Local, Compose-idiomatic | Must ensure `video` id is stable across picker return |

**Recommendation:** Option B inside `PlayerScreen` (or a small `AudioArtworkPicker` composable). The player already holds `video`, confirm-dialog state, and `onUpdateThumbnail`. No new ViewModel surface strictly required.

### Decode picked URI → Bitmap

New small utility (suggested: `util/ArtworkPicker.kt`):

```kotlin
fun decodeImageUri(context: Context, uri: Uri, maxEdgePx: Int = 1280): Bitmap?
```

Implementation sketch:

1. `context.contentResolver.openInputStream(uri)`
2. `BitmapFactory.decodeStream` with `inSampleSize` downsampling if dimensions exceed `maxEdgePx`
3. Return `ARGB_8888` bitmap suitable for `VideoRepository.updateThumbnail`

Coil is already a dependency for display, but **decoding for write** should use `BitmapFactory` or `ImageDecoder` (API 28+) to avoid Coil cache side effects.

### Persistence (unchanged)

`VideoRepository.updateThumbnail()`:

- Writes `File(parent, "${mediaFile.nameWithoutExtension}.jpg")`
- JPEG quality 90
- Deletes old thumb file if path differed
- `dao.update(updated)` → manifest debounce persists `thumbnailPath`

After save, existing observers refresh history; `PlaybackHub` should call `refreshNowPlayingMetadataForAuto()` if the updated row is currently playing (verify — may already happen on row update; if not, add one refresh call in `VideoViewModel.updateThumbnail` success path).

### Confirm-before-replace

Reuse the existing `ThumbnailReplaceDialog` in `PlayerScreen` (current vs new preview). Video flow:

1. Capture frame → optional confirm → `commitThumbnail(frame)`

Audio flow (parallel):

1. Pick image → decode → optional confirm → same `commitThumbnail(bitmap)` → same `onUpdateThumbnail(video, frame)`

---

## UI wiring

### `PlayerScreen.kt`

| Change | Detail |
|--------|--------|
| `PlayerBookmarksSection` | Add `showSetArtwork: Boolean` (or generalise `showUpdateThumbnail` into an enum: `None`, `VideoFrame`, `ImagePicker`) |
| Audio branch | Show **Set artwork** / **Change artwork** `OutlinedButton` when `video.isAudioOnly` |
| Remove audio toast block | Replace `captureThumbnailFrame()` guard with separate `pickArtwork()` |
| Launcher | `val pickArtworkLauncher = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> … }` |

### Strings (`values/strings.xml`)

| Key | Suggested copy |
|-----|----------------|
| `set_artwork` | Set artwork |
| `change_artwork` | Change artwork |
| `set_artwork_picking` | Opening gallery… |
| `set_artwork_decode_failed` | Could not read that image |
| `set_artwork_save_failed` | Could not save artwork |

Keep `update_thumbnail_audio_only` for defensive fallback or remove once picker ships.

### `PlayerScreen` preview / SVG generator

Update `.preview/generate-player-screen-svg.py` if the audio-only player mock should show the new button (skill: `player-screen-preview`).

---

## Edge cases

| Case | Handling |
|------|----------|
| User cancels picker | No-op |
| Picked image huge (12 MP photo) | Downsample in `decodeImageUri` before compress |
| Picked image is PNG/WebP with transparency | Flatten onto white/black background before JPEG write, or accept JPEG default fill |
| `MANAGE_EXTERNAL_STORAGE` not granted (app-scoped fallback dir) | `updateThumbnail` writes next to media file in app-private `Movies/NoTube` — same as today |
| Rename media file after artwork set | `VideoRepository.rename` already moves sibling thumb with matching basename |
| Delete row | `deleteWithFiles` already removes thumbnail |
| Currently playing audio | Artwork should update in player pane + notification after Room update |
| Android Auto connected | `PlaybackMediaMetadata.thumbnailBytes` reads new JPEG on next metadata refresh |

---

## Optional follow-ups (out of v1)

### 1. Orphan thumb resync on resume

On `scanForOrphans` or a lighter pass: for each known row where `thumbnailPath` is null/ missing file, check for `{basename}.jpg` sibling and patch Room. Fixes manual `fenice.jpg` drops without re-import.

~40 lines in `StatePersister` or `VideoRepository`.

### 2. History list entry

Overflow on audio row: **Set artwork** without opening player. Same launcher + `updateThumbnail`; needs `video` context from history card.

### 3. Read embedded ID3/APIC from MP3

Would not replace sibling layout but could pre-fill artwork on import. Larger scope (`MediaMetadataRetriever` embedded picture API is inconsistent across formats).

---

## Implementation plan

### Phase 1 — MVP (player only)

1. Add `util/ArtworkPicker.kt` — URI decode + downsample
2. Add strings
3. Extend `PlayerBookmarksSection` — artwork button for `isAudioOnly`
4. Wire `rememberLauncherForActivityResult(PickVisualMedia.ImageOnly)` in `PlayerScreen`
5. Reuse `ThumbnailReplaceDialog` + `commitThumbnail` path
6. Verify notification / Auto metadata refresh after save
7. Unit test: `ArtworkPicker` decode with fixture bytes (optional); JVM test for downsample math

### Phase 2 — Polish

1. Orphan sibling-thumb resync
2. History-row menu entry
3. Regenerate player preview SVG
4. README § custom thumbnails + audio-only manual import

### Files touched (Phase 1 estimate)

| File | Change |
|------|--------|
| `util/ArtworkPicker.kt` | **New** (~40 lines) |
| `ui/screens/PlayerScreen.kt` | Picker launcher, button, wire confirm (~80 lines) |
| `res/values/strings.xml` | 4–5 strings |
| `ui/VideoViewModel.kt` | Optional: return `Result` from `updateThumbnail` for picker error surfacing (~10 lines) |
| `service/PlaybackHub.kt` or `VideoViewModel.kt` | Metadata refresh if missing (~5 lines) |

**No** manifest permission changes expected.

---

## Test plan

### Manual

- [ ] Audio-only row with no thumb → **Set artwork** → pick image → history + player show art
- [ ] Audio-only row with existing thumb → **Change artwork** → confirm dialog → replaced on disk
- [ ] Cancel picker → no file change
- [ ] Pick very large image → saves without OOM; reasonable file size
- [ ] Rename audio file → artwork moves with rename
- [ ] Delete row → `.jpg` removed
- [ ] Play audio with screen off → lock-screen art updates
- [ ] App-scoped storage fallback (no all-files permission) → still writes sibling jpg
- [ ] Video row → still shows **Update thumbnail** (frame capture), not artwork picker

### Automated

- [ ] `ArtworkPicker` downsampling: given WxH, `inSampleSize` yields max edge ≤ cap
- [ ] Existing `VideoRepository` tests if any; otherwise JVM test with temp dir for `updateThumbnail` (may already be integration-tested manually)

---

## Comparison with workarounds

| Approach | User steps | Survives reinstall | Works after orphan import |
|----------|------------|--------------------|---------------------------|
| Manual `fenice.jpg` on disk before first scan | High (filesystem) | Yes (manifest stores path) | Yes, if before import |
| Manual `fenice.jpg` after import | Medium | Yes, but DB stale until manifest edit / re-import | **No** (today) |
| Re-download via NoTube audio-only | Low (if URL known) | Yes | N/A |
| **Image picker (this feature)** | Low (in-app) | Yes | **Yes** — writes sibling + updates Room |

---

## Summary

An audio artwork picker is a **thin UI layer** on top of existing thumbnail storage. Use the system **Photo Picker** (`PickVisualMedia`), decode to `Bitmap`, and funnel into `VideoRepository.updateThumbnail()`. Expose it in the player toolbar for `isAudioOnly` rows as **Set artwork** / **Change artwork**, reusing the current-vs-new confirm dialog. No new permissions, no yt-dlp changes, ~half a day of work for Phase 1.
