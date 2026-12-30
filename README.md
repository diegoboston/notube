# NoTube

Tiny Android app — a YouTube-style green play button on the launcher — that:

1. Accepts a shared **URL** from any app (browser, YouTube, Twitter, ...) or a
   shared **video/audio file** (e.g. WhatsApp → Share → NoTube). URLs open the
   **quality picker** before each download — best quality, space saver, or
   audio only, plus a **Save to** destination (main library, any folder you've
   created). Shared files open an **Import** dialog with the same **Save to**
   picker and copy the media into your library.
2. Downloads the video **with audio** using
   [`yt-dlp` via youtubedl-android](https://github.com/yausername/youtubedl-android)
   directly on the device.
3. Saves the merged `.mp4` into the user-visible **`/Movies/NoTube/`**
   directory in internal storage.
4. Plays it back with **screen-off / audio-only support** by hosting the
   ExoPlayer inside an Android `MediaSessionService` (foreground media
   playback service). Audio keeps streaming with the screen off, the lock
   screen shows the transport controls, and Bluetooth headsets can
   pause/resume — the `WAKE_LOCK` permission keeps the CPU alive for the
   background thread while the display is off. A top-bar icon on video
   downloads **cycles three session-wide modes**: full A/V, audio-only view
   (poster art, audio on), and muted video (video visible, volume off).
   The choice lives in `PlaybackHub` and survives skip, autoplay, and
   reopening the player.
   Muted playback **stops** when you leave the player or the app
   (non-muted modes keep playing in the background).
   A dedicated **"Audio only"** download choice skips the video stream
   entirely and saves a tiny `.m4a` (plus the thumbnail) for pure-audio
   rows — those have no mode toggle.
5. **Autoplays the next video** when one ends. After a 2 s breather the
   playback hub picks the next item in your manual ordering, loads it on
   the same `MediaSession`, and (if a player screen is open) silently
   navigates to it so the title and seek bar follow along. This works
   with the screen off too, turning a hand-curated history into a queue.
6. **Prev / next on every surface.** Skip-previous and skip-next are
   wired up on the player top bar, the media notification, **Android
   Auto**, and Bluetooth / wired-headset hardware buttons, all routed
   through the same `PlaybackHub` lookup that autoplay uses — so the
   in-app buttons, the lock-screen controls, and your headset's
   track-skip key always agree on what "next" means. Skip-previous always
   jumps to the previous video in library order (or snaps to START, or
   0:00 if none, when there is no predecessor). The media notification and Android Auto show
   each video's on-disk **thumbnail** as artwork when one exists. On Android
   Auto, the browse tree lists **Main** (unfiled videos) and your library
   folders (empty folders hidden); songs inside each folder follow your
   manual order. Picking a title resumes from the last saved position
   (persisted on pause, when leaving the app, and periodically while
   playing, so force-stopping after a pause still restores mid-track);
   autoplay and skip stay within the same folder as on the phone.
7. **Transpose (pitch shift).** Each song remembers a per-video transpose
   in half-steps (−12…+12 semitones) via ExoPlayer's pitch parameter.
   Playback **speed** is controlled separately (25%–400%, session-sticky).
   Transpose persists in Room + the JSON manifest and is reapplied when
   you reopen the video, skip, or autoplay into it.
   **Speed** (25%–400%, sticky for the session), **Transpose**, and **Piano** share one gray
   tools card below transport: speed and transpose are always visible on
   one line each; piano starts collapsed.
8. **Playable piano on the player.** Expand **Piano** inside that card
   opens a keyboard (~1.5 octaves visible). Tap keys for synthesized notes
   that **mix with** the track (sonification audio — ExoPlayer keeps
   playing). Notes fade out on release instead of cutting off abruptly.
   C keys are labelled (C2–C7). Drag horizontally to scroll across the
   range. Starts collapsed; only loads when first expanded.
9. **Bookmarks on the player.** Tap the bookmark icon to save the current
   scrubber position for that video. The start icon next to it creates or
   updates a reserved **START** bookmark: first play, skip-back-to-beginning,
   autoplay, and next/prev with no saved resume open there instead of 0:00.
   Mid-track last-play position still resumes. Bookmarks appear one per line
   below the toolbar (time, editable label, delete). Tap a row to jump there.
   Each video keeps its own list; deleting a video removes its bookmarks.
   When a download finishes, timestamp lines in the YouTube description are
   saved as bookmarks if the video has none yet. The time is the first
   timestamp on the line (`00:00` in `01 - Lupin - 00:00 - 04:00`); the label
   is the text before it (`01 - Lupin`). A second timestamp is the range end
   and is ignored. A line that starts with the timestamp uses the text after
   it as the label. A retry does not add another copy when bookmarks already
   exist.
10. **Chapters and description on the player.** New downloads capture the
   official chapter list and full description from yt-dlp metadata.
   Collapsible **Chapters** and **Description** sections sit above
   bookmarks; tap a chapter row or any `M:SS` / `H:MM:SS` timestamp in
   the description to seek. Those same description lines are also saved as
   bookmarks on a new download (see above). Existing library rows are left
   unchanged.
11. **Custom thumbnails from the player.** Tap **Update thumbnail** (on the
   same row as the bookmark and start icons) to grab the frame at the current scrubber
   position (from the visible video surface, or from the file if you're in
   audio-only view). Saves as `{basename}.jpg` next to the media file; if
   a thumbnail already exists you get a current-vs-new preview and must
   confirm before replacing.
11. On launch shows a **history of recent videos** that you can
   **organize into folders** mirrored as subdirectories under
   `Movies/NoTube/` (tap **+** on the history top bar to create one),
   **drag-and-drop to reorder** folder headers and videos (long-press to
   lift; drop a video under a folder header to move it there, or under
   **Root** to move it back to the unfiled library — file + thumbnail
   move on disk with rollback if the database update fails), **shuffle songs within a folder** (shuffle icon on folder headers with two or more items), **collapse folder headers** (tap the chevron to show/hide songs; when open, the double-chevron icon collapses or expands every song card at once), **edit folder name, accent color, and delete** (pencil icon; accent circle on the header opens the color picker),
   **collapse/expand per video card** (chevron — state saved on each row),
   **edit title and on-disk filename**, and one-tap delete (removes both
   the row and the file from disk). Autoplay + prev/next walk only through
   videos in the **same folder** (or the unfiled root) as the current
   track (public videos only).
11. Shows library storage in use and free device space above history.
12. Works **fully offline** with previously-downloaded videos; the player
    reads them straight from disk.
13. On each cold open of the history screen, **checks GitHub Releases** for a
    newer signed APK. When one exists, a snackbar offers **Update now** —
    tapping it downloads the build and hands off to the system installer
    (same flow as **Settings → Update app**).
14. **Grandparent mode** (on by default) — simplified **Nipotine** branding for
    less technical users: the launcher shows a family photo and the name
    **Nipotine**; on each cold start a splash shows the photo with an Italian
    caption about sharing videos into the app and a large **vai!** button — tap
    anywhere to continue; the history top bar shows
    only **Settings** (no new-folder or queue transport icons); the title reads
    **Nipotine** instead of **NoTube**; the root folder is labelled **Guarda i
    tuoi video** instead of **Main**; and the unlisted library is hidden (videos
    and folders stay on disk — they reappear when Grandparent mode is off and
    unlisted was unlocked).     Sharing a URL or file **skips the quality/save
    dialog** entirely — downloads always use best quality (capped to the
    resolution setting, 1080p by default) and save to the main library. The
    cold-open **update available** snackbar is suppressed (updates remain in
    **Settings → Update app**). Playback **stops when the app leaves the
    foreground** (same as unlisted/private view). Disable
    in **Settings → Grandparent mode** (first row under UI settings, above Skip
    duration) to restore the full NoTube UI and launcher icon.

## Play only

In the standard NoTube share dialog, tap **Play only** to start streaming.
The **play-only** folder appears with your first entry. Sharing the same URL
again opens the saved entry. Grandparent mode keeps automatic downloads for
new URLs.

The library saves the original URL, thumbnail link, description, chapters,
bookmarks, playback position, transpose and quality. No audio or video file is saved.
NoTube keeps up to eight resolved stream catalogs in memory for up to 30
minutes, expiring them a minute before a known signed URL deadline. Playback
errors invalidate the entry. These URLs stay out of backups.

During Play-only playback, NoTube resolves the next entry in folder order
without fetching its media. Pausing or looping prevents new prefetches.
Playback can reuse a lookup already in progress.
**Download for offline playback** converts the same entry to a local download
after the selected file is ready.

Choose **Auto**, **Audio only**, **360p**, **720p** or **1080p** in each
player footer. The resolution choices are ceilings subject to the global
maximum and available formats. Auto checks estimated bandwidth every ten
seconds and changes tiers after two consistent samples. Switching tiers can
briefly rebuffer. Hiding the player or switching off the screen disables video
without changing the saved preference. Returning to the player restores it.

Play-only needs a separate direct HTTPS audio track. Sources offering only
combined audio/video or segmented playlists are unsupported. When no compatible
video track is available, audio can still play.

## YouTube JS challenges

Modern YouTube playback requires solving JavaScript challenges in the page's
`player.js`. This used to need a separate helper (often called `ytdlp-jsc`).
Starting with `youtubedl-android` **0.18.1** the library bundles **QuickJS**
inside the python runtime, and the official `yt-dlp` zipimport binary ships
`yt-dlp-ejs`. So the two combined give us full on-device JS execution with no
extra Gradle dependency. You can verify it's working in `logcat`:

```
[debug] JS runtimes: quickjs-2025-04-26
[youtube] [jsc:quickjs] Solving JS challenges using quickjs
```

## Project layout

```
.
├── README.md
├── build.gradle.kts              <- root Android Gradle plugin
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat         <- Gradle wrapper (committed)
├── gradle/wrapper/
├── .github/workflows/android.yml <- CI: unit tests + GitHub Release on main
├── .cursor/skills/               <- Cursor agent skills (compile, README sync)
│   ├── compile-kotlin/
│   ├── history-screen-preview/   <- regenerate history SVG mock after UI edits
│   ├── player-screen-preview/    <- regenerate player SVG mock after UI edits
│   ├── update-changelog/         <- sync report/changelog.md with git history
│   └── update-readme/
├── report/
│   └── changelog.md              <- commit-by-commit release log (newest first)
├── .preview/                     <- code-derived UI mocks (SVG; not screenshots)
│   ├── icon-preview.svg
│   ├── history-screen.svg
│   ├── generate-history-screen-svg.py
│   ├── player-screen-windowed.svg
│   └── generate-player-screen-svg.py
├── update.sh                     <- optional local helper script
└── app/
    ├── build.gradle.kts          <- deps, signing, ABI splits
    ├── proguard-rules.pro
    ├── keystore/notube.keystore  <- shared debug+release signing key (see Updating)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml   <- permissions, share intent, services
        │   ├── res/                  <- launcher icons, themes, strings, backup rules
        │   └── java/com/ytdlp/downloader/
        │       ├── App.kt                  <- Application; yt-dlp/ffmpeg init; PlaybackHub
        │       ├── MainActivity.kt         <- Compose NavHost, share handler, permissions
        │       ├── data/
        │       │   ├── Video.kt              <- Room entity + DownloadStatus
        │       │   ├── Bookmark.kt           <- per-video timeline bookmarks
        │       │   ├── BookmarkDao.kt
        │       │   ├── LibraryFolder.kt      <- folder metadata (order, collapse)
        │       │   ├── MoviesDir.kt          <- NoTube root path + recursive size scan
        │       │   ├── VideoDao.kt
        │       │   ├── AppDatabase.kt        <- Room v14 + migrations
        │       │   ├── VideoRepository.kt    <- CRUD, rename, thumbnail, bookmarks
        │       │   ├── SettingsRepository.kt <- DataStore: skip duration
        │       │   ├── TitleCleanup.kt      <- strip folder prefix from titles
        │       │   ├── LocalMediaImport.kt  <- Downloads scan + shared-file helpers
        │       │   ├── VideoQuality.kt       <- per-download quality profiles + yt-dlp -f
        │       │   ├── DownloadSaveTarget.kt <- share-time save destination (main/folder)
        │       │   ├── StateManifest.kt      <- JSON schema for .notube_state.json
        │       │   ├── StatePersister.kt     <- manifest write/restore + orphan import
        │       │   └── StorageStats.kt       <- StatFs helpers for warning banners
        │       ├── service/
        │       │   ├── DownloadService.kt    <- foreground yt-dlp download + notifications
        │       │   ├── PlaybackService.kt    <- MediaSessionService (background audio)
        │       │   ├── PlaybackHub.kt        <- now-playing, autoplay, skip, position cache
        │       │   ├── PlaybackMediaMetadata.kt <- session title/artwork for notif + Auto
        │       │   ├── PlaybackViewMode.kt   <- session A/V / audio-only / muted mode
        │       │   └── PlaybackPitch.kt      <- per-song transpose → ExoPlayer pitch @ 1×
        │       ├── util/
        │       │   ├── GrandparentLauncher.kt  <- Nipotine / NoTube launcher alias toggle
        │       │   └── ThumbnailCapture.kt   <- PixelCopy / MediaMetadataRetriever frames
        │       └── ui/
        │           ├── VideoViewModel.kt
        │           ├── ImportMediaDialog.kt  <- recent Downloads import picker
        │           ├── SharedMediaImportDialog.kt <- share-to-app file import
        │           ├── DownloadQualityDialog.kt <- share-time quality picker
        │           ├── TopAppBarBackNavigation.kt
        │           ├── PianoLayout.kt         <- keyboard geometry + hit-test
        │           ├── PianoSoundEngine.kt    <- sonification AudioTrack synth
        │           ├── PianoKeyboard.kt       <- scrollable piano composable
        │           ├── theme/Theme.kt
        │           └── screens/
        │               ├── GrandparentSplashScreen.kt <- Nipotine cold-start splash
        │               ├── HistoryScreen.kt  <- list, reorder, collapse, edit
        │               ├── PlayerScreen.kt   <- player, collapsible tools, fullscreen
        │               ├── SettingsScreen.kt <- title cleanup, yt-dlp, app update
        │               └── LogsScreen.kt     <- failed-download log viewer
        ├── test/java/.../            <- JVM unit tests (pitch, piano layout, manifest JSON, …)
        └── androidTest/java/.../     <- on-device smoke tests (needs emulator / device)
```

On-device media and metadata live outside the APK at
`/storage/emulated/0/Movies/NoTube/` (or the app-scoped fallback): video/audio
files, sibling `{basename}.jpg` thumbnails, and `.notube_state.json`.

## Permissions

| Permission                       | Why                                                             |
| -------------------------------- | --------------------------------------------------------------- |
| `INTERNET`                       | yt-dlp downloads from the network                               |
| `FOREGROUND_SERVICE`, `_DATA_SYNC`, `_MEDIA_PLAYBACK` | Long-running download + media session                |
| `WAKE_LOCK`                      | Keep playback running with screen off                           |
| `POST_NOTIFICATIONS`             | Progress + done notifications (API 33+)                         |
| `MANAGE_EXTERNAL_STORAGE`        | Write directly into the public `Movies/` directory on API 30+   |

When you launch the app for the first time it will:
1. Ask for the notification permission.
2. Open Settings so you can grant **All files access** (required to write into
   `Movies/`). If you decline, downloads fall back to the app-private
   `Android/data/com.ytdlp.downloader/files/Movies/NoTube/` instead.

## Building locally

You only need a JDK 17 and an Android SDK (or just Android Studio).

The Gradle wrapper (`gradlew`, `gradle/wrapper/`) is committed so `./gradlew`
works after clone. Keep `local.properties` (SDK path) out of git — it is in
`.gitignore`.

```bash
# Debug APK (universal, all ABIs)
./gradlew :app:assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk

# Release APK for arm64 phones (OnePlus, Pixel, Samsung, … since ~2017):
./gradlew :app:assembleRelease -Pabi=arm64-v8a
# -> app/build/outputs/apk/release/app-release.apk  (~73 MB)

# Universal build (all ABIs, ~226 MB) — emulators + legacy 32-bit devices:
./gradlew :app:assembleRelease

# Unit tests (JVM, no device)
./gradlew :app:testDebugUnitTest

# Instrumented tests (device or emulator required)
./gradlew :app:connectedDebugAndroidTest
```

## Building on GitHub

The workflow at `.github/workflows/android.yml` runs unit tests and builds
an **arm64-v8a** release APK (~73 MB) on every push and PR. On pushes to
`main`/`master` it also publishes that APK to a GitHub Release (versioned
`app-1.0.N.apk` plus a stable `app.apk` alias for in-app updates). That
ABI covers OnePlus, Pixel, Samsung, and most phones since ~2017. For
emulators or 32-bit-only devices, build locally without `-Pabi`
(~226 MB universal).

## Screens at a glance

### History screen

Code-derived mock (1 dp = 1 px at 360dp width), regenerated by the
**history-screen-preview** skill after layout changes:

![History screen — main list](.preview/history-screen.svg)

Source: [`.preview/generate-history-screen-svg.py`](.preview/generate-history-screen-svg.py)
→ [`.preview/history-screen.svg`](.preview/history-screen.svg).
Shows the top bar (**Nipotine** title and **Settings** only when Grandparent
mode is on — the default; with Grandparent mode off you also get new folder,
queue transport, and **NoTube** as the title), the **Guarda i tuoi video** root
block (Grandparent mode) or **Main** (full UI) with an expanded now-playing card
plus a collapsed neighbour, and a coloured **Trip** folder with an indented
video row.

### History card

Each downloaded video is one card in the list. The list uses equal
horizontal inset (8 dp) on both sides; videos filed under a folder show a
slim (3 dp) folder-colour stripe to the left of the card.
The collapsed/expanded state is stored as `isCollapsed` on each `Video`
row (Room + manifest) and survives scrolling, leaving the history screen,
reinstalls, and drag-to-reorder. The chevron at the top right toggles
between the **expanded** layout (full metadata + actions + watched-
progress strip) and a **collapsed** one-liner — handy when a long history
starts to drown the title you're actually looking for.

Each card also has **edit** (title + filename),
and **delete** in the action row when not downloading.

Expanded — chevron points up, full body visible:

```
┌─────────────────────────────────────────────────────┐
│  Long YouTube title that can wrap up to 3      ⌃    │
│  lines if it really needs the room                  │
│                                                     │
│  ┌──────────┐  12:34 · 87.4 MB    ▶  ✎  🗑  │
│  │ thumbnail│                                       │
│  └──────────┘                                       │
│  ▬▬▬▬▬▬▬▬░░░░░  ← watched-progress strip            │
└─────────────────────────────────────────────────────┘
```

Collapsed — chevron flips, title clamps to a single line, everything
else hides (same reduced outer/card padding as the expanded state):

```
┌───────────────────────────────────────────────────┐
│  Long YouTube title that can wrap up to 3 lin… ⌄  │
└───────────────────────────────────────────────────┘
```

While downloading the action column swaps to a cancel button and a
live progress bar + the latest yt-dlp status line take the bottom
row:

```
┌─────────────────────────────────────────────────────┐
│  Resolving title from yt-dlp…                  ⌃    │
│                                                     │
│  ┌──────────┐  Downloading · 47%          ⏹        │
│  │ thumbnail│                                       │
│  └──────────┘                                       │
│  ▬▬▬▬▬░░░░░░░░  47%  ·  45.6MB at 3.2MiB/s          │
└─────────────────────────────────────────────────────┘
```

Failed downloads stay in history with the card painted in the theme's
`errorContainer`, a red `⚠` glyph in place of the thumbnail, and two
extra actions — **retry** (↻) and **logs** (🐞):

```
┌─────────────────────────────────────────────────────┐
│  Failed download title                         ⌃    │
│                                                     │
│  ┌──────────┐  Failed · tap for logs   ↻  🐞  ✎  🗑 │
│  │    ⚠     │                                       │
│  └──────────┘                                       │
│  Error: HTTP 403 forbidden …                        │
└─────────────────────────────────────────────────────┘
```

### Player screen

Code-derived mock (1 dp = 1 px at 360dp width), regenerated by the
**player-screen-preview** skill after layout changes:

![Player screen — windowed mode](.preview/player-screen-windowed.svg)

Source: [`.preview/generate-player-screen-svg.py`](.preview/generate-player-screen-svg.py)
→ [`.preview/player-screen-windowed.svg`](.preview/player-screen-windowed.svg).
Android Studio: `PlayerWindowedChromePreview` at the bottom of `PlayerScreen.kt`
(same composables, no ExoPlayer).

In **windowed** mode the player is a Scaffold with a top bar (back +
audio/video toggle + delete), a video pane fitted to the source's
natural aspect ratio with the fullscreen button overlaid, then the
seek bar, transport row, and the on-disk file path footer (source link,
file size, and video resolution — resolution omitted for audio-only rows).
**Double-tap** the left or right half of the video (or poster art) to
seek back or forward by 3 seconds of timeline at 1×, scaled linearly
with playback speed (e.g. ±6 s at 2×, ±1.5 s at ½×); the ± buttons
in the transport row show the same amount and update when you change
speed:

```
┌─────────────────────────────────────────────────────┐
│  ←  Long video title…                 📹  🗑     │  top bar
├─────────────────────────────────────────────────────┤
│  ┌──────────────────────────────────────────┐  ⛶   │
│  │                                          │       │
│  │             [video frame]                │       │  video
│  │            (natural aspect)              │       │  pane
│  │                                          │       │
│  └──────────────────────────────────────────┘       │
│                                                     │
│  ────────●────────────────────────────────────────  │  position scrub (drag bar)
│  3:21                                         12:34 │
│                                                     │
│         ⏮     -3s     ▶ / ⏸     +3s     ⏭        │  transport
│                                                     │
│  🔖  |▶  [ Update thumbnail ]                       │  bookmarks + thumbnail
│  0:45  Bookmark 1                            ✎  🗑  │
│                                                     │
│  ┌ Speed      100%  (-) (+)              ↺        │   │  one tools card
│  │ Transpose   +2   (-) (+)              ↺        │   │
│  │ Piano     🔊 35%  (-) (+)                 ⌄    │   │  piano collapsible
│  └─────────────────────────────────────────────┘   │
│                                                     │
│  Stored at /storage/emulated/0/Movies/NoTube/…      │
│  Source youtube.com/watch?v=…                       │
│  128.5 MB · 1920×1080                               │
└─────────────────────────────────────────────────────┘
```

Tap **Piano** to expand (chevron flips to **▾**); speed and transpose stay
on one line each.

Expanded **Piano**:

```
│  ┌ Speed      100%  (-) (+)              ↺        │   │
│  │ Transpose   +2   (-) (+)              ↺        │   │
│  │ Piano     🔊 35%  (-) (+)                 ⌃    │   │
│  │   [C2][D][E][F][G][A][B][C3]…  ← drag →     │   │  ~1.5 octaves visible
│  └─────────────────────────────────────────────┘   │
```

Tap **⛶** to enter **fullscreen** in one step: horizontal videos rotate to
landscape and vertical clips stay portrait; the top bar, seek bar, transport
row, footer, and the system bars all hide, and the video pane grows to
fill the screen.
Exiting fullscreen (Back, or the overlay’s **⛶** button) restores
portrait/unlocked orientation. **Pinch** to zoom in (up to 5×) and pan while zoomed;
zoom resets when you leave fullscreen. **Double-tap** the left or right
half of the video to seek back or forward by 3 seconds of timeline at
1×, scaled linearly with playback speed (same rule as the windowed ±
buttons). **Tap the video** to show a bottom
overlay with the position scrubber, elapsed/total time, a compact row of
pill transport + speed controls (previous, play/pause, next, speed
**−** / **+**, reset), and an exit-fullscreen button; tap the picture again
(outside the controls) to hide it. The overlay auto-hides after a few
seconds while playing and stays up when paused.
Back exits fullscreen first, then the player:

```
┌─────────────────────────────────────────────────────┐
│                                                ⛶ x │  ← shown with overlay
│                                                     │
│                  [video frame]                      │
│                  (fills screen)                     │
│                                                     │
│  ▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓  │  gradient + controls
│  ────────●────────────────────────────────────────  │
│  3:21                                    12:34     │
│  ⏮  ▶  ⏭   Speed 100% (-) (+) ↺                    │
└─────────────────────────────────────────────────────┘
```

For **audio-only rows** (and any video where the user has tapped the
headphones toggle) the video surface is replaced with the thumbnail
poster art — the controls below stay identical and playback keeps
running with the screen off:

```
┌─────────────────────────────────────────────────────┐
│  ←  Podcast episode title             🎧  🗑     │
├─────────────────────────────────────────────────────┤
│  ┌──────────────────────────────────────────┐  ⛶   │
│  │           [poster artwork]               │       │
│  │           (fills the pane)               │       │
│  └──────────────────────────────────────────┘       │
│                                                     │
│  ●━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━●  │
│   …same seek bar / transport row / footer as above  │
└─────────────────────────────────────────────────────┘
```

| Icon | What it does |
| ---- | ------------ |
| 🗑 | delete this row + the file on disk |
| 🐞 | open the captured yt-dlp log for a failed row |
| 📹 | full A/V — tap to cycle playback display modes |
| 🎧 | audio-only view — poster art, audio on |
| 🔇 | muted video — video plays silently |
| ✎ | change display title and on-disk filename |
| ↻ | retry a failed download |
| ↺ | reset transpose to concert pitch (0 semitones) |

On **main-library** video downloads the top-bar icon **cycles** 📹 → 🎧 → 🔇 → 📹
on each tap (full A/V, audio-only view with poster art, muted video).
The mode is remembered for the whole session
in `PlaybackHub` (skip, autoplay, and reopening the player all honour
it). Audio-only *downloads* have no toggle — they always show poster art.

**Speed**, **Transpose**, and **Piano** share one gray tools card below the
bookmark list (windowed mode only — transpose and piano are not duplicated
in fullscreen; **Speed** appears in the fullscreen overlay under the
scrubber, merged with previous, play/pause, next, and speed controls as small pills).
**Speed** and **Transpose** are always visible, each on a single line. **Piano** is
collapsible inside the same card (starts collapsed). Card padding is
tighter than the main position scrubber / transport row.

The **position scrubber** above transport uses the same drag-bar chrome as
the old fine-seek control: a thin track and circular thumb you drag (or
tap) to jump anywhere in the timeline, with elapsed / total time underneath.
Scrubbing and the ±seek buttons (and double-tap seek) keep playing if
playback was already running — they do not pause the track.

**Speed** is first in the card. Each row uses the same aligned layout:
label, fixed-width value, pill **−** / **+** buttons, then reset on the
right. Tap **−** or **+** to step playback speed in 25% increments from
**25%** to **400%** (linear — not the old stepped `⅛×`…`3×` buckets).
The current value appears as a percentage (e.g. `100%`) in a fixed-width
slot so the buttons do not shift. Tap the reset icon to return to **100%**.
Speed stays applied until you change it or open a different video (session
sticky, like transpose controls — not a momentary scrub). Pitch transpose
still shifts semitones independently via `PlaybackPitch.applyWithSpeed`.
In fullscreen, speed uses the same pill **−** / **+** / reset controls in
the merged row under the scrubber (no separate speed line above it).

**Transpose** sits on the next line with the same columns: label,
fixed-width offset (e.g. `+2`), pill **−** / **+**, and reset — no slider
bar. Pitch shifts in semitones while ExoPlayer honours the current speed
setting. The value is stored as `transposeSemitones` on each `Video` row
and written into the manifest on the next debounced snapshot.

**Piano** is the collapsible block at the bottom of the card. Its header
uses the same aligned layout: label, small volume icon plus fixed-width
loudness as a percentage (e.g. `35%`), pill **−** / **+**, and the expand chevron on the right.
Tap **−** / **+** to adjust synthesized piano loudness (10%–100% in 5%
steps; default 35%) without changing track volume. When expanded it shows a keyboard (~1.5 white keys' worth of width on screen).
**Tap** a key to play a synthesized note with a natural decay on release;
**drag** horizontally on the keyboard to scroll across five octaves
(C2–C7). Each C natural is labelled at the foot of its white key (C2,
C3, …). Piano audio uses Android's **sonification** stream so it **mixes
with** ExoPlayer instead of stealing media audio focus — your download
keeps playing. The sound engine and keyboard layout only initialize the
first time you expand **Piano**.

**Bookmarks** sit above the tools card. A bookmark icon adds a marker at
the current scrubber position (labels default to "Bookmark 1", "Bookmark 2",
…). The start icon beside it writes a reserved **START** bookmark (tapping
again moves it). START is the new 0:00 for first play, skip-back when there
is no previous track, autoplay, and next/prev when there is no mid-track
resume; a saved last-play position still wins. Each row shows the time,
label, edit pencil, and delete button; tap the row to seek. Bookmarks are
stored per video in Room and removed when the video is deleted. **Update
thumbnail** shares the same toolbar row
(windowed mode only; hidden for audio-only *downloads* because there is no
video track to sample). It captures whatever frame the scrubber is on:
`PixelCopy` from the visible `PlayerView` when the video pane is showing,
otherwise `MediaMetadataRetriever` at the current position. The JPEG is
written beside the media file as `{basename}.jpg` (same layout yt-dlp
uses). Replacing an existing on-disk thumbnail opens a **Current / New**
dialog — confirm to swap, cancel to discard the preview bitmap.

## Using the app

- **Download**: in any app (e.g. YouTube), hit *Share → NoTube*.
  A dialog asks you to pick **Best quality**, **Space saver**, or
  **Audio only** (audio is always taken from the best available stream
  for the two video choices) and where to **Save to** — **Main** (unfiled
  root) or any folder you've created. Tap **Download**
  to queue it — the history list shows a **Preparing…** card the instant
  you confirm (before yt-dlp has even resolved the link), which then fills
  in the real title and a live progress bar with the latest yt-dlp status
  line, mirrored in the notification shade. A single yt-dlp run extracts
  metadata and downloads each video. Playlist links can require an additional
  lookup to identify the entries. Duration comes from
  yt-dlp metadata when available; if that is missing (e.g. a direct
  `.mp4` URL), the app probes the finished file on disk before marking
  the row complete.
- **Play**: tap any completed item. The player auto-starts from the last
  saved scrubber position (written on pause, when the app leaves the
  foreground, and while playing in the background — so force-stopping
  after a pause still resumes mid-track; positions within 5 s of the end
  count as finished and restart at START if one is set, otherwise 0:00). The video
  surface honours the source's natural aspect ratio — vertical 9:16
  shorts and 21:9 ultrawides render at their intended geometry instead
  of being squashed into a 16:9 letterbox. The transport row underneath
  has skip-previous / ±seek (configurable 1–10 s of timeline at 1× in
  Settings, scaled by speed) / play-pause / skip-next, and the
  fullscreen button overlaid on the video enters fullscreen (landscape for
  wide sources, portrait for vertical 9:16), hides
  the top bar + system bars, and lets the picture grow to the full
  screen (back exits). Pinch
  to zoom in fullscreen; tap the video to show or hide the position
  scrubber and a compact pill row (previous, play/pause, next, speed
  **−** / **+**, reset).
- **Speed**: use the first row in the tools card below transport (or the
  matching pills in the fullscreen overlay under the scrubber). Windowed
  mode uses label, value, pill **−** / **+**, and reset; fullscreen uses
  the same controls merged into the transport pill row. Tap **−** or **+**
  to step in 25% increments
  from 25% to 400%; the value sticks until you reset or change videos.
  Reset returns to 100%.
- **Transpose**: use the row below speed in the same card — same aligned
  columns (label, fixed-width offset, pill **−** / **+**, reset). Shift
  pitch in half-steps from −12 to +12 semitones while honouring the current
  speed — handy for matching a singer or backing track. The value is saved
  per video (`transposeSemitones` in Room + manifest) and reapplied whenever
  that row loads (open, skip, autoplay). Tap the reset icon to return to
  concert pitch.
- **Piano**: expand **Piano** in the tools card to play along while listening.
  The collapsed header shows loudness as a percentage with the same pill
  **−** / **+** controls as speed and transpose. Tap keys for synthesized
  notes that fade out when you lift your finger; drag left/right to scroll
  the keyboard across higher or lower octaves. C naturals are labelled
  (C2–C7). Playback continues underneath — the piano uses a separate
  sonification audio stream.
- **Bookmarks**: tap the bookmark icon above the tools card to save the
  current position. The start icon sets or updates a **START** bookmark —
  that time replaces 0:00 for first play, skip-back-to-beginning, autoplay,
  and next/prev when there is no saved resume. Last-play position still
  resumes mid-track. Rows show time, label, edit, and delete; tap a row to
  seek. Each video has its own list; deleting the video clears its bookmarks.
  A finished download also imports bookmarks from timestamp lines in the
  YouTube description when the video does not already have any: first
  timestamp on the line is the position, the text before it is the label
  (`01 - Lupin - 00:00 - 04:00` becomes `00:00` / `01 - Lupin`), and a second
  timestamp on that line is ignored. Lines that open with the timestamp use
  the following text as the label.
- **Update thumbnail**: on the same row as the bookmark and start icons, tap **Update thumbnail**
  to save the frame at the current playback position as the history-card
  poster. With the video pane visible the app snapshots the on-screen
  frame; if you've toggled audio-only view on a normal download it falls
  back to decoding that timestamp from the file. The image is stored as
  `{basename}.jpg` next to the media file. If a thumbnail already exists
  on disk, a side-by-side **Current / New** dialog appears — confirm to
  replace, cancel to keep the old one. Not offered for rows downloaded
  with the audio-only profile (no video stream to sample).
- **Audio only**: there are two flavours.
  - *Per-session mode cycle.* For any normally-downloaded **main-library**
    video, tap the top-bar icon to cycle **full A/V** (videocam) →
    **audio-only view** (headphones, poster art, audio on) → **muted video**
    (volume-off icon, video visible but silent) → back to full A/V.
    Mute is only offered on video downloads — not on audio-only rows. The
    choice is stored in `PlaybackHub` and survives skip, autoplay, and
    reopening the player.
    Playback keeps going with the screen off in full and audio-only
    modes; **muted mode stops when you leave the player or the app**
    (backing out of the player, sending the app to the background, or
    swiping it away from recents).
  - *Audio-only downloads.* When sharing a link, pick **Audio only** in
    the quality dialog to skip the video stream entirely. yt-dlp downloads
    only `bestaudio[ext=m4a]` (with a `-x --audio-format m4a`
    re-encode fallback) plus the thumbnail, the row gets an
    `isAudioOnly` flag in Room (DB v4 migration), a **♪** prefix on the
    title in the history list and player chrome, and the player
    permanently shows the artwork in place of the video pane. These
    rows are typically an order of magnitude smaller than the space-saver
    video profile and are perfect for podcasts, lectures, or DJ sets.
- **Prev / next**: every skip surface routes through the same lookup in
  `PlaybackHub`, so the player top bar, the media notification, and a
  Bluetooth / headset track-skip button all advance through your
  manually-ordered history identically — no separate queue object to
  keep in sync. Skip-previous always jumps to the previous video in
  library order (or snaps to the start when there is no predecessor).
  The button stays disabled (top bar) or
  silently no-ops (notification, BT) when no neighbour exists, so a
  tap is never a lie.
- **Folders**: subdirectories of `Movies/NoTube/` are library folders. Unfiled
  videos appear under a pinned **Root** header at the top of the list — drag
  a video into Root to move it back out of a folder. Root keeps collapse and
  accent metadata in the manifest like user folders. Tap **+** to create a
  folder on disk. Folder cards show the name and a split count — e.g. “3 videos,
  2 audio-only” (or “Empty”). Long-press a folder header to reorder it among other folders;
  long-press a video to reorder within its section or drag it under another
  folder (or Root) to move the media file. Only the video you drop changes
  folders — other videos in the list are unaffected. Tap the shuffle icon on a
  folder header to randomize song order within that folder (including **Root**).
  Tap the folder chevron to show or hide its songs. When a folder is open, the
  double-chevron icon beside it collapses every song card to a title line (if any
  card is expanded) or expands every card (when they are all collapsed). Collapse a folder to hide
  its videos in the list.   Tap the pencil on a folder header to rename it
  (user folders only), tap the accent circle beside the chevron to pick a color — the folder card and the 3 dp indent stripe
  beside its videos fill with that color (tap the barred circle swatch to reset; **Root**
  has the circle but no pencil), or tap the trash icon inside the edit dialog to delete the folder — the app confirms how many files are inside,
  then removes every song and the folder (already-missing files warn but do not block). Orphan
  scan and storage totals include all subfolders.
- **Autoplay**: when a video reaches the end, NoTube waits 2 s and then
  loads the next video in your manual order **within the same folder**
  (unfiled root counts as its own folder) on the *same* media session.
  No UI is required — autoplay keeps running with the screen off — and if
  the player screen happens to be open it follows the new track so the
  title, seek bar, and resume-position machinery stay in sync. Pressing
  back from the 5th autoplayed video lands you on the history list, not
  on video #4 (each step replaces the back-stack entry instead of piling
  up). Seeking back into the current video, hitting pause, or picking a
  different row cancels the pending autoplay timer.
- **Collapse**: tap the chevron on a card to toggle between the full layout
  and a single-line title. The choice is saved per video (`isCollapsed`).
  List outer padding (8 dp horizontal, 4 dp vertical), card insets (4 dp),
  and inter-card spacing (4 dp between blocks; videos under a folder header
  sit flush) are kept minimal in both states so more rows fit on screen.
- **Edit**: tap the pencil icon to change the **display title** and the
  **filename** (without extension). Saving renames the `.mp4` (or other
  media file) and any sibling thumbnail on disk, then updates the database
  and manifest paths.
- **Reorder**: long-press any folder header (except Root) or video card to
  lift it, then drag it up or down. On drop, order is persisted (`manualOrder`
  on folders and videos) and any video that changed sections is moved on disk
  into the matching subdirectory (or back to the NoTube root via the Root
  header). Moves rename files on disk — they are never deleted as part of a
  move; if the database update fails, the rename is rolled back.
- **Delete**: tap the trash icon next to any completed/failed item, confirm.
  Deletes both the database row and the underlying `.mp4` (+ thumbnail).
- **Failed downloads** stay in history with a red error tile. Tap the row
  (or the bug icon) to open a full **Logs** screen with every line of yt-dlp
  output captured during the run; tap the refresh icon to retry — you'll
  be asked to pick a quality and save destination again. The logs screen
  has a copy-to-clipboard button so you can paste the output into a yt-dlp
  issue if the failure is real.

### Download quality picker

Every time you share a **URL** into NoTube, a dialog appears before the
download starts. When you share a **video or audio file** (WhatsApp, Files,
…), an **Import shared file** dialog appears instead — same **Save to**
dropdown, no quality picker.

```
┌─────────────────────────────────────────────────────┐
│  Choose download quality                            │
│                                                     │
│  Audio is always taken from the highest-quality     │
│  stream — the choice below only affects video.      │
│                                                     │
│  ◉ Best quality                                     │
│    Highest resolution — best for watching/casting   │
│  ○ Space saver                                      │
│    Smallest video stream — ~10× smaller files       │
│  ○ Audio only                                       │
│    Skip video — best audio + thumbnail only         │
│                                                     │
│  Save to  [ Main                              ▾ ]   │
│           Main · My lectures · …                    │
│                                                     │
│              [ Cancel ]        [ Download ]         │
└─────────────────────────────────────────────────────┘
```

Three quality profiles — same yt-dlp format selectors as before:

- **Best quality** — `bestvideo[ext=mp4]+bestaudio[ext=m4a] / bestvideo+bestaudio / best[ext=mp4] / best`. Largest stream available, typically 1080p on YouTube.
- **Space saver** — `worstvideo[ext=mp4]+bestaudio[ext=m4a] / worstvideo+bestaudio / worst[ext=mp4] / worst`. Smallest stream available, typically 144p on YouTube. Roughly 10× smaller files than best quality.
- **Audio only** — `bestaudio[ext=m4a]/bestaudio/best` with `-x --audio-format m4a`. Skips the video stream entirely and writes a small `.m4a` (plus thumbnail) instead of an `.mp4`. The row is tagged `isAudioOnly = true` and the player permanently shows the artwork in place of the video pane.

Below the quality radios, **Save to** is a dropdown listing **Main**
(the unfiled library root) and every folder you've created on the history
screen. The choice is independent of quality
— any profile can land in any destination. **Main** writes into
`Movies/NoTube/` and shows the in-progress card under the **Root** header.
A **folder** writes into that subdirectory and shows the card inside that
folder's section.

The key trick — **audio is always best in both video profiles**. yt-dlp's
`+` syntax tells it to download the video and audio streams
*independently* (YouTube serves them as separate `.m4a` and `.mp4`
URLs), and the on-device ffmpeg merges them losslessly into one MP4
container. So "space saver" gives you tiny 144p video but full-quality
audio — perfect for listening with the screen off, where the video
frames don't matter anyway. The "Audio only" profile takes that one
step further and drops the video URL entirely.

For the rare site that only ships combined audio+video streams (Twitter,
Instagram, some Vimeo), each profile falls back through `/best[ext=mp4]/best`
or `/worst[ext=mp4]/worst` (or just `/best` for audio-only) so the
download still succeeds, just without the mix-and-match advantage.

The chosen profile and save destination are passed straight into
`DownloadService` via the intent; neither is stored in Room. Retrying a
failed row re-opens the picker (pre-filled from the row's current folder).
Sharing a playlist applies the same quality and **Save
to** pick to every entry in the fan-out.

## Settings and storage

Settings is organized into **UI settings**, **Maximum resolution**, **Library
maintenance**, **Storage**, and **About**.

**UI settings** groups playback and history chrome:

- **Grandparent mode** — simplified Nipotine UI (on by default). When on,
  the launcher icon and name switch to Nipotine, a startup splash with a
  **vai!** button appears on each cold open (tap anywhere to dismiss), the
  history list shows only Settings in the top bar, the
  root folder reads **Guarda i tuoi video**, and unlisted is hidden (not
  deleted). Playback stops when the app leaves the foreground. Turn off to
  restore the full NoTube experience.
- **Skip duration** — how far the player's ±seek buttons and double-tap seek
  jump along the timeline at 100% speed (1–10 seconds in 1 s steps, default
  5 s). The actual skip scales linearly with the current playback speed
  (e.g. 10 s at 200%).
- **Expand/collapse all songs** — the double-chevron on an open folder header
  that compacts or expands every song at once. Per-folder and per-song
  show/hide chevrons are always available.
- **Shuffle button** — the shuffle icon on folder headers with two or more songs.
- **Show unlisted** — when the unlisted library is enabled, lets you hide the
  unlisted toggle from the history top bar.

**Maximum resolution** (dropdown, tap **ⓘ** for details) caps the video track
when you pick **Best quality** — 720p, 1080p (default), 1440p, 2160p, or no
limit. The cap uses the **shorter side** of the frame (yt-dlp `res`), so
1080×1920 portrait Shorts and 1920×1080 landscape both count as 1080p. yt-dlp
still pulls the best audio stream; **Space saver** and **Audio only** ignore
this cap.

**Library maintenance** (tap **ⓘ** for details on both actions) offers two
side-by-side buttons:

- **Fix library titles** scans for videos saved in a folder whose name is a
  prefix of the title — e.g. folder *Sophia the first* and title *Sophia the
  first – Song name*. Confirm to rename the media files and update the
  database. Rows that would collide with an existing filename are marked and
  skipped.
- **Import recent downloads** lists video and audio files in **Downloads** and
  WhatsApp **Statuses** (`Android/media/com.whatsapp/WhatsApp/Media/.Statuses`)
  modified during the last hour. Check the ones you want, pick **Save to**
  (same destinations as the download dialog), and confirm — files from
  Downloads are **moved** into `Movies/NoTube/` (or the folder you chose);
  WhatsApp statuses are **copied** so the originals remain for WhatsApp to use.

**Storage** shows space used by the library and free space on the device.
Expand **Storage breakdown** for usage by folder and videos above your
maximum resolution. History shows the same storage totals.

In the player, tap refresh beside **Description** to fetch the latest text
without downloading the media again. For space saver and audio-only downloads,
tap **Download HD** by the file details. NoTube keeps the original until
it verifies a higher-resolution download of at least 720p. Allow enough
free space for both copies and temporary files during the download.

## Fighting YouTube 403 / signature errors

YouTube changes its JS challenges and signature scheme on a near-monthly
basis, which is the usual source of `HTTP error 403 forbidden` reports. The
app does two things to mitigate this automatically:

1. **Auto-update yt-dlp on boot.** On every app start we call
   `YoutubeDL.updateYoutubeDL(NIGHTLY)` before marking the engine ready.
   First launch downloads ~3 MB; subsequent launches are a quick HEAD
   request.    The current version is always shown in **Settings**.
2. **Use the modern `web_safari` player client.** Every request adds
   `--extractor-args "youtube:player_client=default,web_safari,android,ios"`,
   which is the workaround documented in
   [yt-dlp/yt-dlp#15569](https://github.com/yt-dlp/yt-dlp/issues/15569).

If a download still 403s after the auto-update, open **Settings → Update yt-dlp (nightly)** to force-pull the freshest binary, then tap the
retry button on the failed row.

## Surviving an uninstall

The actual `.mp4` files in `/storage/emulated/0/Movies/NoTube/` survive an
uninstall on their own (shared storage isn't tied to the app's data directory).
What used to vanish was the metadata: titles, uploaders, durations, sizes,
manual order, resume positions, collapsed flags, audio-only
classification, per-song transpose, player bookmarks, and settings (max resolution, skip interval, folder UI toggles) —
all of which lived in the app-private Room DB / DataStore.

To make the app pick up where it left off after a reinstall or an
*App info → Storage → Clear data*, NoTube writes a JSON manifest
`/Movies/NoTube/.notube_state.json` next to the videos, debounced ~2 s after
every change. On startup, if the local DB is empty and the manifest is
readable, the app re-imports every entry whose backing video file is still on
disk and restores settings plus bookmarks (keyed by file path). A toast tells
you how many videos were brought back. The leading dot keeps Android's
MediaScanner from picking the file up; it's pure JSON, safe to inspect or
hand-edit.

On every cold start the app also sweeps stale app-private cruft — leftover
update APKs in cache, interrupted yt-dlp binary downloads, and partial
media fragments (`.part`, `.ytdl`, orphan format shards) under
Movies/NoTube — and shows a toast with how much space was reclaimed in each
category when anything was deleted.

**Room migrations** keep existing installs working when the schema grows:
v4 adds `isAudioOnly`, v6 adds `isCollapsed`, v7 adds
`transposeSemitones`, v12 adds bookmarks, v13 adds `videoWidthPx` /
`videoHeightPx`, v14 schedules a one-shot resolution scan (snackbar with
the file count, then background probing).

If you reinstall and don't grant *All files access* until after the first
launch, no problem — the restore runs again every time the activity resumes,
so as soon as the permission lands the history shows up.

### Importing manually-placed videos

If you drop your own `.mp4` (`.mkv`, `.webm`, `.mov`, `.m4v`, `.3gp`) files
straight into `Movies/NoTube/` — for example by `adb push`, by sideloading from
a desktop, or by restoring a backup that doesn't include the manifest — NoTube
will pick them up too. On launch and on every resume, the app sweeps the
folder and adopts any video file that isn't already in its history:

- the title defaults to the filename (sans extension),
- if a sibling `<basename>.jpg` / `.webp` / `.png` exists, it's used as the
  thumbnail (this is exactly the layout `yt-dlp` writes, so files copied
  from another machine are picked up nicely),
- the duration is probed locally with `MediaMetadataRetriever`,
- for video files, width and height are probed and stored on the row
  (`videoWidthPx` / `videoHeightPx`; 0 for audio-only or legacy rows).
  If a row still has no duration after download or when you open it in the player, the app
  probes the file on disk and/or reads ExoPlayer's measured length and
  writes it back to the database.

These rows are written into the manifest like any other, so subsequent
reinstalls restore them with the same metadata.

## Updating without uninstalling

By default Android Gradle Plugin signs debug builds with a per-machine
`~/.android/debug.keystore` and leaves release builds unsigned. That means
two consecutive CI builds (or a debug build from your laptop and a release
build from the runner) end up signed with **different** certificates, and
when you try to install the second APK on top of the first the package
manager refuses with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. The only way
out is to uninstall first — which wipes the Room DB along with it.

NoTube ships a stable, self-signed RSA-2048 keystore at
`app/keystore/notube.keystore` (password `notubeapp`, alias `notube`,
valid until ~2126) and pins both `debug` and `release` to it via
`signingConfigs`. Every build on every machine is signed with the same
certificate, so `adb install -r` and "tap-to-install" updates from a
file manager both work without uninstalling.

This is a **personal sideload key**, not a Play Store key — it's
deliberately committed to the repo so anyone who clones the project gets
the same signature. If you ever publish to the Play Store, swap it for a
real release keystore stored as a GitHub secret.

The `versionCode` is also auto-bumped on CI from `GITHUB_RUN_NUMBER`
(`versionName = "1.0.<run>"`), so each successive build is a strict
upgrade rather than a same-version reinstall — you get the proper "Update"
flow in your file manager / installer.

On every cold open of the history screen the app quietly hits the GitHub
Releases API. When a newer build exists, a snackbar asks **Update now?**
— accept to download the APK and launch the system installer (same path as
**Settings → Update app**). Dismiss to keep the current version; the prompt
is shown once per app session.

## Cursor agent skills

Project-local skills under `.cursor/skills/` guide automated edits:

| Skill | When to run |
| ----- | ----------- |
| **compile-kotlin** | After any `.kt` change — run `compile-kotlin.sh` (Java 17 env, compile, all JVM unit tests; must print `VERIFY OK`) |
| **history-screen-preview** | After history UI layout/strings/theme edits — regenerates `.preview/history-screen.svg` (must print `VERIFY OK`; keep README embed above in sync) |
| **player-screen-preview** | After player UI layout/strings/theme edits — regenerates `.preview/player-screen-windowed.svg` (must print `VERIFY OK`; keep README embed above in sync) |
| **update-changelog** | After commits land on `main` — run `pending-commits.sh`, append missing entries to `report/changelog.md` (Boston EDT/EST timestamps) |
| **update-readme** | After user-facing or structural changes — keeps this README accurate |

Both skills are invoked by Cursor agents working in this repo; see each
skill's `SKILL.md` for the exact command or checklist.

## Notes & limitations

- The very first launch unpacks ~30 MB of native binaries (Python, ffmpeg,
  aria2c, QuickJS) out of the APK; this takes a few seconds and is shown in
  the empty state hint.
- yt-dlp can be updated at runtime (`YoutubeDL.getInstance().updateYoutubeDL`).
  The app auto-updates on boot and exposes **Settings → Update yt-dlp (nightly)**
  for a manual pull.
- Files are kept under `/storage/emulated/0/Movies/NoTube/` so they
  show up in the system Gallery and any other media app.
