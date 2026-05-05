package com.ytdlp.downloader.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.ytdlp.downloader.App
import com.ytdlp.downloader.DownloadProgress
import com.ytdlp.downloader.MainActivity
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.DownloadStatus
import com.ytdlp.downloader.data.Video
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class DownloadService : LifecycleService() {

    private val activeJobs = AtomicInteger(0)

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val url = intent?.getStringExtra(EXTRA_URL)
        if (intent == null || url.isNullOrBlank()) {
            stopIfIdle()
            return START_NOT_STICKY
        }

        val retryId = intent.getLongExtra(EXTRA_RETRY_ID, -1L).takeIf { it >= 0 }

        // First-line dedupe: refuse to even *enter* runDownload if another
        // start command for the exact same URL is already executing in
        // this process. The DB-level check inside runDownload covers slower
        // races (separate process restart, etc.) but `inFlightUrls` covers
        // the common "user double-tapped Share" / "system redelivered the
        // intent on rotation" case before any disk I/O has happened.
        if (retryId == null && !inFlightUrls.add(url)) {
            Log.i(App.TAG, "Skipping duplicate start for $url — already in flight")
            stopIfIdle()
            return START_NOT_STICKY
        }

        startForegroundCompat(buildProgressNotification(url, 0, getString(R.string.notif_preparing)))
        activeJobs.incrementAndGet()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                runDownload(url, retryId)
            } catch (t: Throwable) {
                Log.e(App.TAG, "Top-level download failure for $url", t)
            } finally {
                if (retryId == null) inFlightUrls.remove(url)
                if (activeJobs.decrementAndGet() <= 0) stopIfIdle()
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun runDownload(url: String, retryId: Long?) {
        val app = applicationContext as App

        // Dedupe re-entrant share/start calls. Without this, sharing the
        // same URL twice (or sharing while the first download is still
        // running, or rotating the device with the SEND intent still in
        // `getIntent()`) would queue a parallel yt-dlp run and ultimately
        // create a duplicate row + duplicate file on disk. The retry path
        // is exempt because it deliberately re-uses the existing row.
        var effectiveRetryId = retryId
        if (retryId == null) {
            val existing = app.repository.findBySourceUrl(url)
            when (existing?.downloadStatus) {
                DownloadStatus.DOWNLOADING -> {
                    Log.i(App.TAG, "Skipping duplicate download — $url already in flight (id=${existing.id})")
                    return
                }
                DownloadStatus.COMPLETE -> {
                    Log.i(App.TAG, "Skipping duplicate download — $url already downloaded (id=${existing.id})")
                    return
                }
                DownloadStatus.FAILED -> {
                    // Re-use the failed row instead of leaving a dead one
                    // around AND creating a fresh row for the same URL.
                    Log.i(App.TAG, "Re-trying previously failed $url (id=${existing.id})")
                    effectiveRetryId = existing.id
                }
                null -> Unit
            }
        }

        // Wait briefly if yt-dlp init from App is still in flight.
        var waited = 0
        while (!app.ytDlpReady && waited < 30_000) {
            delay(250)
            waited += 250
        }
        if (!app.ytDlpReady) {
            persistFailure(
                app, retryId, url,
                titleHint = url, errorMessage = "yt-dlp not initialised",
                logs = "App.ytDlpReady stayed false for 30s — initialisation never finished."
            )
            return
        }

        val outDir = ensureMoviesDir()
        Log.i(App.TAG, "Downloading $url -> ${outDir.absolutePath}")

        val logBuilder = StringBuilder()
        fun appendLog(line: String) {
            if (line.isBlank()) return
            logBuilder.appendLine(line)
            // Keep memory bounded; YouTube can spew megabytes if very verbose.
            if (logBuilder.length > 256 * 1024) {
                logBuilder.delete(0, logBuilder.length - 200 * 1024)
            }
        }

        // 1. Reserve a DB row immediately so the UI can show the in-flight item.
        var videoRow = if (effectiveRetryId != null) {
            app.repository.getById(effectiveRetryId)?.copy(
                status = DownloadStatus.DOWNLOADING.name,
                errorMessage = null,
                logs = null,
                createdAt = System.currentTimeMillis(),
            ) ?: newPlaceholder(url)
        } else {
            newPlaceholder(url)
        }
        videoRow = if (videoRow.id == 0L) {
            val id = app.repository.insert(videoRow)
            videoRow.copy(id = id)
        } else {
            app.repository.update(videoRow); videoRow
        }
        app.publishProgress(DownloadProgress(videoRow.id, url, 0, "Resolving link…"))

        // 2. Probe metadata (title / id / duration / thumbnail).
        val info = try {
            YoutubeDL.getInstance().getInfo(buildBaseRequest(url))
        } catch (t: Throwable) {
            val msg = t.message?.take(400) ?: t::class.java.simpleName
            appendLog("getInfo failed: ${t.message}")
            persistFailure(app, videoRow.id, url, url, msg, logBuilder.toString())
            return
        }
        val videoId = info.id?.ifBlank { null } ?: url.hashCode().toString()
        val title = (info.title ?: info.fulltitle ?: "video").trim()
        val duration = info.duration.toLong()
        val uploader = info.uploader

        videoRow = videoRow.copy(
            title = title,
            uploader = uploader,
            durationSec = duration,
        )
        app.repository.update(videoRow)
        app.publishProgress(DownloadProgress(videoRow.id, url, 0, "Starting download…"))

        // 3. Build the actual download request.
        // Read the current quality preference once, at the moment the download
        // actually starts. Changing the setting mid-download won't retroactively
        // affect a running job — that's deliberate, otherwise yt-dlp would have
        // to re-resolve formats halfway through.
        val quality = app.settings.videoQuality.first()
        val outTemplate = File(outDir, "%(id)s.%(ext)s").absolutePath
        val request = buildBaseRequest(url).apply {
            // bestvideo+bestaudio downloads two streams in parallel and ffmpeg
            // merges them, so audio is always full quality even when the user
            // picks LOWEST. See VideoQuality.ytDlpFormatSelector for the exact
            // chain (with fallbacks for sites that only serve combined streams).
            addOption("-f", quality.ytDlpFormatSelector)
            addOption("--merge-output-format", "mp4")
            addOption("-o", outTemplate)
            addOption("--no-mtime")
            addOption("--no-playlist")
            addOption("--write-thumbnail")
            addOption("--convert-thumbnails", "jpg")
            // Verbose so we capture useful diagnostic context if anything
            // goes wrong (signature errors, JS challenges, format negotiation).
            addOption("--verbose")
        }
        appendLog("Format selector: ${quality.ytDlpFormatSelector}  (profile: ${quality.name})")

        var lastNotifiedPercent = -1
        val processId = "dl-" + videoRow.id
        try {
            val response = YoutubeDL.getInstance().execute(request, processId) { progress, _, line ->
                appendLog(line)
                val pct = progress.toInt()
                if (pct != lastNotifiedPercent && pct in 0..100) {
                    lastNotifiedPercent = pct
                    val statusLine = line.lineSequence().lastOrNull { it.isNotBlank() } ?: ""
                    app.publishProgress(DownloadProgress(videoRow.id, url, pct, statusLine.take(200)))
                    updateProgressNotif(url, pct, statusLine.ifBlank { "Downloading $pct%" })
                }
            }
            // Append the final stdout buffer (some lines arrive only on close).
            appendLog(response.out)
            appendLog(response.err)

            val mp4 = File(outDir, "$videoId.mp4")
            val finalFile = if (mp4.exists()) mp4 else outDir.listFiles { f ->
                f.nameWithoutExtension == videoId && f.extension.lowercase() in VIDEO_EXTS
            }?.firstOrNull() ?: error("Downloaded file not found in ${outDir.absolutePath}")

            val thumbFile = File(outDir, "$videoId.jpg").takeIf { it.exists() }

            videoRow = videoRow.copy(
                filePath = finalFile.absolutePath,
                thumbnailPath = thumbFile?.absolutePath,
                sizeBytes = finalFile.length(),
                status = DownloadStatus.COMPLETE.name,
                errorMessage = null,
                logs = logBuilder.toString().takeIf { it.isNotBlank() },
                createdAt = System.currentTimeMillis(),
            )
            app.repository.update(videoRow)
            app.clearProgress(videoRow.id)

            showFinishedNotification(getString(R.string.notif_done_title), title)
        } catch (t: Throwable) {
            // User-initiated cancel: nuke the row and any partial files on
            // disk, no error UI necessary.
            if (t is YoutubeDL.CanceledException) {
                Log.i(App.TAG, "Download cancelled by user for $url")
                cleanupPartialFiles(outDir, videoId)
                runCatching { app.repository.deleteWithFiles(videoRow) }
                app.clearProgress(videoRow.id)
                showFinishedNotification(
                    getString(R.string.notif_cancelled_title),
                    title.ifBlank { url }
                )
                return
            }
            appendLog("EXCEPTION: ${t.message}")
            t.stackTrace.take(8).forEach { appendLog("  at $it") }
            val errMsg = (t.message ?: t::class.java.simpleName).lineSequence()
                .firstOrNull { it.isNotBlank() }?.take(400) ?: "Download failed"
            persistFailure(app, videoRow.id, url, title, errMsg, logBuilder.toString())
            showFinishedNotification(getString(R.string.notif_failed_title), errMsg.take(80))
        }
    }

    private fun cleanupPartialFiles(outDir: File, videoId: String) {
        runCatching {
            outDir.listFiles { f -> f.nameWithoutExtension.startsWith(videoId) }
                ?.forEach { it.delete() }
        }
    }

    private fun newPlaceholder(url: String): Video = Video(
        sourceUrl = url,
        title = url,
        uploader = null,
        durationSec = 0L,
        filePath = "",
        thumbnailPath = null,
        sizeBytes = 0L,
        createdAt = System.currentTimeMillis(),
        status = DownloadStatus.DOWNLOADING.name,
    )

    /**
     * Base request shared by getInfo and the download itself. Adding the
     * extractor args here means YouTube's `web_safari` player client is
     * tried alongside the default — this is the workaround for the recent
     * "HTTP 403 Forbidden" errors documented in
     * https://github.com/yt-dlp/yt-dlp/issues/15569.
     */
    private fun buildBaseRequest(url: String): YoutubeDLRequest = YoutubeDLRequest(url).apply {
        addOption(
            "--extractor-args",
            "youtube:player_client=default,web_safari,android,ios"
        )
    }

    private suspend fun persistFailure(
        app: App,
        rowId: Long?,
        sourceUrl: String,
        titleHint: String,
        errorMessage: String,
        logs: String,
    ) {
        val now = System.currentTimeMillis()
        val existing = rowId?.let { app.repository.getById(it) }
        val updated = (existing ?: Video(
            sourceUrl = sourceUrl,
            title = titleHint,
            uploader = null,
            durationSec = 0L,
            filePath = "",
            thumbnailPath = null,
            sizeBytes = 0L,
            createdAt = now,
        )).copy(
            status = DownloadStatus.FAILED.name,
            errorMessage = errorMessage,
            logs = logs.takeIf { it.isNotBlank() },
            createdAt = now,
        )
        if (updated.id == 0L) {
            val id = app.repository.insert(updated)
            app.clearProgress(id)
        } else {
            app.repository.update(updated)
            app.clearProgress(updated.id)
        }
        Log.e(App.TAG, "Download failed for $sourceUrl: $errorMessage")
    }

    private fun ensureMoviesDir(): File {
        val movies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val dir = File(movies, "NoTube")
        if (!dir.exists() && !dir.mkdirs()) {
            val fallback = File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "NoTube")
            fallback.mkdirs()
            return fallback
        }
        return dir
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID_PROGRESS,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIF_ID_PROGRESS, notification)
        }
    }

    private fun updateProgressNotif(url: String, percent: Int, line: String) {
        val notif = buildProgressNotification(url, percent, line)
        NotificationManagerCompat.from(this)
            .takeIf { it.areNotificationsEnabled() }
            ?.notify(NOTIF_ID_PROGRESS, notif)
    }

    private fun buildProgressNotification(url: String, percent: Int, status: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, App.CHANNEL_DOWNLOADS)
            .setContentTitle(getString(R.string.notif_downloading_title))
            .setContentText(status.take(80).ifBlank { url })
            .setSmallIcon(R.drawable.ic_download)
            .setProgress(100, percent.coerceIn(0, 100), percent <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .build()
    }

    private fun showFinishedNotification(title: String, text: String) {
        val openIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = NotificationCompat.Builder(this, App.CHANNEL_DOWNLOADS)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_download)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        NotificationManagerCompat.from(this)
            .takeIf { it.areNotificationsEnabled() }
            ?.notify(NOTIF_ID_DONE_BASE + System.currentTimeMillis().toInt(), notif)
    }

    private fun stopIfIdle() {
        if (activeJobs.get() <= 0) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    companion object {
        const val EXTRA_URL = "extra_url"
        const val EXTRA_RETRY_ID = "extra_retry_id"
        private const val NOTIF_ID_PROGRESS = 1001
        private const val NOTIF_ID_DONE_BASE = 2000
        private val VIDEO_EXTS = setOf("mp4", "mkv", "webm", "mov")

        // Process-lived set of URLs whose downloads are currently being
        // serviced. Backs the cheap "is this already running?" check in
        // `onStartCommand`. ConcurrentHashMap.newKeySet gives us atomic
        // putIfAbsent semantics via `add` returning false for duplicates.
        private val inFlightUrls: MutableSet<String> = ConcurrentHashMap.newKeySet()

        fun start(context: Context, url: String, retryRowId: Long? = null) {
            val intent = Intent(context, DownloadService::class.java).apply {
                putExtra(EXTRA_URL, url)
                if (retryRowId != null) putExtra(EXTRA_RETRY_ID, retryRowId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        /**
         * Send SIGTERM to the yt-dlp child process for [videoRowId]. The
         * worker coroutine will surface a [YoutubeDL.CanceledException]
         * which the service interprets as a user-initiated cancel.
         */
        fun cancel(videoRowId: Long) {
            runCatching { YoutubeDL.getInstance().destroyProcessById("dl-$videoRowId") }
        }
    }
}
