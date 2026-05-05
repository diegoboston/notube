# Cookie Extraction for yt-dlp on Android

On Android most desktop cookie-extraction techniques don't apply — the app is
sandboxed, so it can't read Chrome's or Firefox's cookie store, and there is
no Playwright / mitmproxy that ships in an APK. What *does* work flows
through one technique:

> Log the user in inside our own `WebView`, then read the cookies from the
> app's `CookieManager`, write a Netscape `cookies.txt`, and pass it to
> `yt-dlp` running on-device via `youtubedl-android`.

This is the same approach used by Seal, LibreTube, and NewPipe-with-login
forks.

---

## 1. Dependencies

In `app/build.gradle.kts`:

```kotlin
dependencies {
    // yt-dlp on Android (active fork used by Seal)
    implementation("io.github.junkfood02.youtubedl-android:library:0.17.4")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.17.4")
    // (optional) implementation("io.github.junkfood02.youtubedl-android:aria2c:0.17.4")
}
```

In `AndroidManifest.xml` (the app already has `INTERNET`):

```xml
<uses-permission android:name="android.permission.INTERNET"/>
<application ...>
    <activity
        android:name=".login.LoginWebViewActivity"
        android:configChanges="orientation|screenSize|keyboardHidden"
        android:exported="false"/>
</application>
```

---

## 2. WebView login activity

The user signs in inside this WebView. Cookies land in the app's private
`CookieManager`, scoped to this app only.

```kotlin
package com.example.demo.login

import android.app.Activity
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity

class LoginWebViewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_START_URL = "start_url"
        const val EXTRA_DONE_URL_CONTAINS = "done_url_contains"
        const val EXTRA_REQUIRED_COOKIE = "required_cookie"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val startUrl = intent.getStringExtra(EXTRA_START_URL)
            ?: "https://accounts.google.com/ServiceLogin?service=youtube"
        val doneContains = intent.getStringExtra(EXTRA_DONE_URL_CONTAINS) ?: "youtube.com"
        val requiredCookie = intent.getStringExtra(EXTRA_REQUIRED_COOKIE) ?: "SAPISID"

        val web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.userAgentString = settings.userAgentString // keep WebView UA
        }
        setContentView(web)

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                if (url != null && url.contains(doneContains)) {
                    val cookies = CookieManager.getInstance().getCookie(url).orEmpty()
                    if (requiredCookie.isEmpty() || cookies.contains("$requiredCookie=")) {
                        CookieManager.getInstance().flush()
                        setResult(Activity.RESULT_OK)
                        finish()
                    }
                }
            }
        }
        web.loadUrl(startUrl)
    }
}
```

Launch from the main flow:

```kotlin
val launcher = registerForActivityResult(
    ActivityResultContracts.StartActivityForResult()
) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
        val cookiesFile = CookieJarExporter.exportYouTube(this)
        // hand cookiesFile.path to yt-dlp (see step 4)
    }
}
launcher.launch(Intent(this, LoginWebViewActivity::class.java))
```

---

## 3. Convert `CookieManager` → Netscape `cookies.txt`

Catch: Android's `CookieManager.getCookie(url)` only returns a
`name=value; name2=value2` header — no domain, expiry, secure, or httpOnly
metadata. yt-dlp is forgiving though: with sane defaults (domain matching
the host, path `/`, `secure=TRUE`, far-future expiry) it works fine.

Enumerate the host roots that matter and call `getCookie` for each:

```kotlin
package com.example.demo.login

import android.content.Context
import android.webkit.CookieManager
import java.io.File

object CookieJarExporter {

    private val YOUTUBE_HOSTS = listOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "google.com",
        "accounts.google.com",
    )

    fun exportYouTube(context: Context): File =
        export(context, YOUTUBE_HOSTS, fileName = "youtube_cookies.txt")

    fun export(context: Context, hosts: List<String>, fileName: String): File {
        val cm = CookieManager.getInstance().apply { flush() }
        val farFuture = (System.currentTimeMillis() / 1000L) + 60L * 60 * 24 * 365 // 1 year

        val out = File(context.filesDir, fileName)
        out.bufferedWriter().use { w ->
            w.write("# Netscape HTTP Cookie File\n")
            w.write("# Generated by ${context.packageName}\n\n")

            for (host in hosts) {
                val raw = cm.getCookie("https://$host") ?: continue
                for (pair in raw.split(";")) {
                    val eq = pair.indexOf('=')
                    if (eq <= 0) continue
                    val name = pair.substring(0, eq).trim()
                    val value = pair.substring(eq + 1).trim()
                    val domain = if (host.startsWith("www.") || host.startsWith("m."))
                        host.substringAfter('.') else host
                    val dotDomain = ".$domain"

                    // domain  includeSub  path  secure  expiry  name  value
                    w.write(
                        listOf(
                            dotDomain, "TRUE", "/", "TRUE",
                            farFuture.toString(), name, value
                        ).joinToString("\t")
                    )
                    w.write("\n")
                }
            }
        }
        // Don't let other apps read it
        out.setReadable(false, false)
        out.setReadable(true, true)
        return out
    }
}
```

For sites other than YouTube, just change the `hosts` list. The tab
separators are required — yt-dlp's parser is strict.

---

## 4. Hand the cookie file to `youtubedl-android`

```kotlin
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class Downloader(private val context: Context) {

    suspend fun init() = withContext(Dispatchers.IO) {
        YoutubeDL.getInstance().init(context)
        // FFmpeg.getInstance().init(context) // if the ffmpeg artifact was added
    }

    suspend fun download(url: String, cookiesFile: File, outDir: File) =
        withContext(Dispatchers.IO) {
            val req = YoutubeDLRequest(url).apply {
                addOption("-o", File(outDir, "%(title)s.%(ext)s").absolutePath)
                addOption("--cookies", cookiesFile.absolutePath)
                addOption("--no-mtime")
                // helpful on age-gated YouTube content:
                addOption("--extractor-args", "youtube:player_client=android,web")
            }
            YoutubeDL.getInstance().execute(req) { progress, _, line ->
                // progress 0..100, `line` is yt-dlp stdout
            }
        }
}
```

Call `init()` once (it unpacks the bundled Python + yt-dlp into the app data
dir on first launch — takes a few seconds), then `download(...)` whenever.

---

## 5. Refresh strategy

Cookies expire and get invalidated. Production-quality flow:

1. Try the download.
2. Catch `YoutubeDLException` and inspect the message (`HTTP Error 403`,
   `Sign in to confirm`, `members-only`).
3. If it looks auth-related, delete `youtube_cookies.txt`, re-launch
   `LoginWebViewActivity`, regenerate, retry once.

```kotlin
try {
    downloader.download(url, cookies, outDir)
} catch (e: YoutubeDLException) {
    if (e.message?.contains("Sign in") == true ||
        e.message?.contains("403") == true) {
        cookies.delete()
        relaunchLoginThenRetry()
    } else throw e
}
```

A full re-login usually isn't required — `WebView` keeps its session and
Google's short-lived cookies refresh automatically when `youtube.com` is
reloaded inside it. A robust pattern: on every download attempt, first load
`https://www.youtube.com/` invisibly in an off-screen `WebView` to refresh
cookies, then export and pass to yt-dlp.

```kotlin
suspend fun refreshCookies(context: Context): File = suspendCancellableCoroutine { cont ->
    val w = WebView(context).apply {
        settings.javaScriptEnabled = true
        webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                cont.resume(CookieJarExporter.exportYouTube(context)) {}
            }
        }
    }
    w.loadUrl("https://www.youtube.com/")
}
```

In real code, attach the WebView to a hidden `FrameLayout` so it actually
executes JS, and add a timeout.

---

## Things to be aware of

- **WebView's UA matters.** yt-dlp will hit YouTube with its own UA by
  default. If Google flags the mismatch, add `--user-agent "<the WebView's
  UA>"` to the request — pull it from `WebSettings.getDefaultUserAgent(context)`
  once at login.
- **YouTube TOS**: automated downloading violates it. App stores reject apps
  that download YouTube content. If sideloading or shipping outside Play,
  fine; if targeting Play, plan for rejection.
- **Never ship cookies inside the APK.** Each user's WebView produces their
  own cookies on their device. That's the whole point of doing it in-app
  rather than baking them into a build.
- **No root needed for any of this.** Everything stays in the app's sandbox.
- **If only YouTube metadata + public streams are needed (no auth-walled
  content), consider [`NewPipeExtractor`](https://github.com/TeamNewPipe/NewPipeExtractor)** —
  pure Java, no Python runtime, no cookies for most public videos. The
  yt-dlp + WebView dance is only worth it for login-gated content
  (members-only, age-restricted, private playlists).

---

## TODO checklist

- [ ] Add `youtubedl-android` (and optionally `ffmpeg`) dependencies to
      `app/build.gradle.kts`.
- [ ] Declare `LoginWebViewActivity` in `AndroidManifest.xml`.
- [ ] Implement `LoginWebViewActivity` (section 2).
- [ ] Implement `CookieJarExporter` (section 3).
- [ ] Wire `YoutubeDL.getInstance().init(context)` into app startup
      (Application class or first-use lazy init).
- [ ] Implement `Downloader` (section 4).
- [ ] Implement refresh-on-403 retry logic (section 5).
- [ ] Add an off-screen WebView pre-refresh before each download.
- [ ] Decide host list per target site (YouTube list provided; extend as
      needed).
- [ ] Pin `--user-agent` to `WebSettings.getDefaultUserAgent(context)` to
      avoid UA/cookie mismatch.
- [ ] Confirm distribution channel (Play vs. sideload) before investing in
      Play-store hardening.
