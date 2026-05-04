# NoTube

Tiny Android app — a YouTube-style green play button on the launcher — that:

1. Accepts a shared URL from any app (browser, YouTube, Twitter, ...).
2. Downloads the video **with audio** using
   [`yt-dlp` via youtubedl-android](https://github.com/yausername/youtubedl-android)
   directly on the device.
3. Saves the merged `.mp4` into the user-visible **`/Movies/NoTube/`**
   directory in internal storage.
4. Plays it back with **screen-off / audio-only support** by hosting the
   ExoPlayer inside an Android `MediaSessionService` (foreground media
   playback service). Audio keeps streaming with the screen off, lock screen
   shows the controls, Bluetooth headsets can pause/resume.
5. On launch shows a **history of recent videos** with a one-tap delete
   (removes both the row and the file from disk).
6. Works **fully offline** with previously-downloaded videos; the player
   reads them straight from disk.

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
app/
  src/main/
    AndroidManifest.xml         <- permissions + share intent filter
    java/com/ytdlp/downloader/
      App.kt                    <- initialises yt-dlp/ffmpeg/aria2c on boot
      MainActivity.kt           <- Compose host, navigation, share handler
      data/                     <- Room entity / DAO / repository
      service/
        DownloadService.kt      <- Foreground service running yt-dlp
        PlaybackService.kt      <- MediaSessionService (background audio)
      ui/
        VideoViewModel.kt
        screens/
          HistoryScreen.kt      <- recent videos + delete
          PlayerScreen.kt       <- ExoPlayer view + audio-only toggle
.github/workflows/android.yml   <- builds debug + release APKs
```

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

```bash
# One-time wrapper bootstrap
gradle wrapper --gradle-version 8.10.2 --distribution-type bin

# Debug APK
./gradlew :app:assembleDebug
# -> app/build/outputs/apk/debug/app-universal-debug.apk
```

## Building on GitHub

The workflow at `.github/workflows/android.yml` runs on every push and
produces both a debug and a release APK as workflow artifacts:

- `app-debug` — `app-universal-debug.apk`
- `app-release` — `app-universal-release.apk` (signed with the standard
  Android debug key so it's installable without any secret setup)

ABI splits are enabled, so smaller per-architecture APKs are also emitted
alongside the universal one.

## Using the app

- **Download**: in any app (e.g. YouTube), hit *Share -> NoTube*.
  A foreground notification shows the progress; when it finishes the video
  appears at the top of the history list.
- **Play**: tap any item. The player auto-starts. Tap the headphones icon in
  the top bar to switch to audio-only mode — playback keeps going with the
  screen turned off.
- **Delete**: tap the trash icon next to any item, confirm. Deletes both the
  database row and the underlying `.mp4` (+ thumbnail).

## Notes & limitations

- The very first launch unpacks ~30 MB of native binaries (Python, ffmpeg,
  aria2c, QuickJS) out of the APK; this takes a few seconds and is shown in
  the empty state hint.
- yt-dlp can be updated at runtime (`YoutubeDL.getInstance().updateYoutubeDL`).
  The current version of the app does not expose a UI for that yet, but you
  can wire it up to a settings screen if you need always-fresh extractors.
- Files are kept under `/storage/emulated/0/Movies/NoTube/` so they
  show up in the system Gallery and any other media app.
