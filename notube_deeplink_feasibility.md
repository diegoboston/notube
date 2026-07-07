# `notube:` Deep Link Feasibility

Can a special link `notube:someYouTubeURL` download a video when clicked?

Scope: Android app `com.ytdlp.downloader` (NoTube). Plan-only report — no code
changes made.

---

## Verdict

**Yes — feasible on Android**, with a small, low-risk change on top of what
already exists. The download pipeline (quality dialog → `DownloadService` →
yt-dlp) does not need to change; you only need a way to turn a `notube:` URI
into the same URL string that Share already produces.

| Metric | Value |
|--------|-------|
| Feasible on Android | Yes |
| Estimated code change | ~30–50 lines |
| Implementation risk | Low |
| Changes to download core | None |

---

## How it would work

```text
User taps notube:https://youtube.com/watch?v=…
  → Android resolves VIEW intent
  → MainActivity.handleShareIntent()
  → Extract https://… URL
  → queueShareDownload(url)
  → Quality dialog → DownloadService → yt-dlp
```

The `notube:` link is just a different entry point into the existing share
download flow.

---

## Current state

NoTube already downloads URLs that arrive via:

- **Share** (`ACTION_SEND` + `text/plain`) — browser, YouTube, Twitter, etc.
- **Generic link open** (`ACTION_VIEW` + `http`/`https`) — if the user picks
  NoTube as the handler.

There is **no custom URL scheme** today. `handleShareIntent()` in
`MainActivity` only accepts URLs that start with `http`, then calls
`viewModel.queueShareDownload()`.

Relevant files:

- `app/src/main/AndroidManifest.xml` — intent filters on `MainActivity`
- `app/src/main/java/com/ytdlp/downloader/MainActivity.kt` — `handleShareIntent()`

---

## Plan (do not implement yet)

### 1. Register the scheme in `AndroidManifest.xml`

Add an `intent-filter` on `MainActivity`:

```xml
<intent-filter>
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data android:scheme="notube" />
</intent-filter>
```

Optional: also accept `notube://…` if you want a more conventional form
(`notube://download?url=…`).

### 2. Parse `notube:` in `MainActivity.handleShareIntent()`

Extend the existing `ACTION_VIEW` branch:

| Input form | Parse strategy |
|------------|----------------|
| `notube:https://youtube.com/…` | Strip `notube:` prefix → remainder is the URL |
| `notube://download?url=…` | Read `url` query param (URL-decoded) |
| `notube:youtube.com/watch?v=…` | Prepend `https://` (current code rejects non-`http` URLs) |

Then pass the result to `queueShareDownload()` — same as Share.

### 3. Validate before downloading

- Require extracted URL to be `http` or `https`.
- Optionally restrict hosts (`youtube.com`, `youtu.be`, `m.youtube.com`) if
  you only want YouTube.
- Reject malformed / empty URLs with the existing `toast_unrecognized_share`.

### 4. (Optional) Document link format

Pick one canonical format and stick to it:

```text
notube:https://www.youtube.com/watch?v=VIDEO_ID
```

or, if you need query params / encoding:

```text
notube://download?url=https%3A%2F%2Fwww.youtube.com%2Fwatch%3Fv%3D…
```

---

## Where it works vs. where it doesn't

| Context | Likely behavior |
|---------|-----------------|
| Notes, Keep, Telegram, Signal, SMS | Works well — tap opens NoTube |
| Home-screen shortcut / QR code | Works |
| Another Android app opening the URI | Works via `Intent(ACTION_VIEW, Uri.parse(...))` |
| **Web page in Chrome** | Unreliable — browsers often block or warn on custom schemes from untrusted pages |
| **YouTube app / youtube.com** | Won't generate `notube:` links for you — you'd create/bookmark them yourself |
| **iOS / desktop** | No — Android-only unless you build equivalents |

This is a good shortcut for links you control (bookmarks, messages, automation).
It is **not** a universal "click any YouTube page and auto-download" mechanism.

---

## Format recommendation

`notube:https://…` (as suggested) is valid and simple — similar to `mailto:`.
Two caveats:

1. **Always include `https://`** — the current parser requires it.
2. **`notube://…` is slightly more standard** for Android docs, but
   `notube:https://…` is fine if you register `android:scheme="notube"` with no
   host.

If URLs might contain `&` or `?`, prefer a query-param form with `Uri.encode()`.

---

## Alternatives

| Approach | Pros | Cons |
|----------|------|------|
| **`notube:` custom scheme** (this idea) | Tiny change, no server | Browsers may block; user must create links |
| **`https://yourdomain/...` App Links** | Works from web, verified | Needs a domain + `assetlinks.json` |
| **Keep using Share** | Already works everywhere | Extra tap (Share → NoTube) |

---

## Effort and risk

- **Effort:** Low — manifest filter + ~15 lines of URI parsing, reusing the
  existing download path.
- **Risk:** Low technically; same yt-dlp / YouTube fragility the app already
  has.
- **Legal/ToS:** Same as current Share-to-download behavior — not new, but
  worth being aware of.

---

## Files that change shape

- `app/src/main/AndroidManifest.xml` — new `notube` intent-filter.
- `app/src/main/java/com/ytdlp/downloader/MainActivity.kt` — parse `notube:`
  URIs in `handleShareIntent()`.

Everything else is unchanged: `VideoViewModel.queueShareDownload()`,
`DownloadService`, yt-dlp integration.
