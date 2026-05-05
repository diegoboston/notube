# Format selector TODO

Idea: let the user pick a yt-dlp format before each download instead of always
using the global BEST / LOWEST profile.

## Which videos have multiple formats

- **YouTube**: ~always. `yt-dlp -F` returns 20+ entries: video-only streams
  144p → 4K (mp4/webm, different vcodecs), several audio-only streams
  (m4a, opus, multiple bitrates), and a couple of pre-merged combined
  streams.
- **Twitter / X, Instagram, some Vimeo, direct `.mp4` URLs**: usually 1
  combined stream (or a tiny ladder of 2-3 muxed renditions). Effectively
  nothing to pick.
- The data is already in hand on every download: `runDownload` calls
  `YoutubeDL.getInstance().getInfo(url)` and only reads
  `id / title / duration / uploader` from the result, but `info.formats`
  on that same response is the full ladder
  (`format_id`, `ext`, `height`, `vcodec`, `acodec`, `tbr`,
  `filesize` / `filesize_approx`). "Does this URL have multiple formats?"
  is just `info.formats.size > 1`.

## Plan (do not implement yet)

### 1. Split probe from download

Move the `getInfo` call out of `DownloadService` into a small
`ResolveFormatsViewModel` (or a one-shot coroutine in `MainActivity`'s
share handler). Pass `info.formats` into the UI. `DownloadService` keeps
doing only the heavy foreground work; probing is fast and doesn't need a
foreground service.

### 2. New Compose screen `FormatPickerScreen`

When `MainActivity` receives `ACTION_SEND`, instead of calling
`DownloadService.start(url)`, navigate to this screen with the URL.
Shows a spinner while `getInfo` runs, then renders three grouped
sections built from `info.formats`:

- **Video + audio (merged)** — one row per video-only stream, each
  labelled with resolution, codec, estimated size (see below); picking
  one means yt-dlp merges it with `bestaudio`.
- **Combined streams** — the muxed mp4 / hls entries (this is what
  Twitter / Instagram give you).
- **Audio only** — `m4a` / `opus` rows, useful for the audio-only
  playback feature the app already has.

A **Download** button confirms the choice, **Cancel** pops back. If
`info.formats.size <= 1`, skip the screen entirely and go straight to
download — there's nothing to ask about.

#### Estimated file size per row

yt-dlp's `info.formats` already carries everything we need:

- **`filesize`** — exact bytes when the source returned `Content-Length`
  up front. For YouTube's DASH ladder this is essentially always set.
- **`filesize_approx`** — yt-dlp's own estimate, computed as
  `tbr * duration / 8`. Used when `Content-Length` isn't known
  (HLS, fragmented streams).
- **`tbr` / `vbr` / `abr`** — bitrates in kbps, plus `info.duration` on
  the parent response, as a final fallback if neither of the above is
  populated.

Model the three states cleanly with a small sealed type so the UI can
render them differently:

```kotlin
sealed interface FormatSize {
    data class Exact(val bytes: Long) : FormatSize
    data class Approx(val bytes: Long) : FormatSize
    data object Unknown : FormatSize
}
```

UI renders `38.2 MB`, `≈ 38.2 MB`, or `size unknown` accordingly.

The one wrinkle is the **video + audio (merged)** path: the picker row
represents a video-only stream, but yt-dlp will tack on `bestaudio` at
download time. Total displayed size has to be
`videoFormat.size + bestAudioFormat.size` (mp4 muxing overhead from
ffmpeg is negligible — no re-encoding, just remuxing). If either
component is `Approx`, the total is `Approx`. That's a couple of lines
in the viewmodel that builds the rows.

Edge cases:

- **Live streams** — `duration` is null/0, so any approximation is
  meaningless. Show "live — size unknown" and probably hide them
  altogether.
- **Some Twitter / Instagram muxed entries** — occasionally come back
  with neither `filesize` nor `tbr`. Falls into `Unknown`. Rare.
- **YouTube clip URLs** — yt-dlp uses the clip's duration so the
  estimate matches the clipped output, not the full video. Correct, just
  worth knowing.

This estimate ties into the existing **cache-size warning** machinery
in `HistoryScreen`. The picker can compare the row's estimated size
against `cacheSizeLimit - currentUsage` and `volumeFreeSpace` and show
an inline yellow warning on the row before commit, instead of failing
mid-download. Same banner copy as today, just one step earlier in the
flow.

### 3. Plumb a format id through `DownloadService`

Add `EXTRA_FORMAT_ID` next to `EXTRA_URL`. When present, swap

```kotlin
addOption("-f", quality.ytDlpFormatSelector)
```

for

```kotlin
addOption("-f", formatId)               // combined / audio-only
addOption("-f", "$formatId+bestaudio")  // video-only path
```

The dedupe logic (`inFlightUrls`, `findBySourceUrl`) keeps working
unchanged because the activity still calls `start()` exactly once.

### 4. Persist the choice on the row

Add `formatId: String?` to the `Video` entity (Room migration) and
mirror it in the `.notube_state.json` manifest. Retrying a failed row
reuses the same format instead of re-prompting, and a future
"re-download from history" entry could remember the last pick.

### 5. Settings escape hatch

"Ask every time" gets annoying fast when sharing in bulk:

- Toggle in `SettingsRepository`: **"Ask which format to use before
  downloading"**, default off. When off, behaviour stays exactly as
  today (BEST / LOWEST profile, no picker).
- Nicer middle-ground: **per-host defaults**. Remember
  `youtube.com → 1080p mp4` the first time you pick one, then only
  prompt for unfamiliar hosts. A small
  `Map<String, String>` in DataStore keyed by `Uri.parse(url).host`.

### 6. Cache the probe

Stuff the `VideoInfo` result into a small in-memory
`LruCache<String, VideoInfo>` keyed by URL so backing out of the picker
and re-entering it (or hitting a "change format" entry on a history
row) doesn't re-pay the 1-3 s `getInfo` round trip.

## Files that change shape

- `app/src/main/java/com/ytdlp/downloader/service/DownloadService.kt` —
  new `EXTRA_FORMAT_ID`, `-f` swap.
- `app/src/main/java/com/ytdlp/downloader/MainActivity.kt` — re-route
  the share intent through the picker.

Everything else is additive: a new `FormatPickerScreen`, a `formatId`
column on `Video`, a settings toggle, an optional per-host map.
