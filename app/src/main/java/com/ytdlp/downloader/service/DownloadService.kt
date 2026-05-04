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
import com.ytdlp.downloader.MainActivity
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.Video
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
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
        if (url.isNullOrBlank()) {
            stopIfIdle()
            return START_NOT_STICKY
        }

        startForegroundCompat(buildProgressNotification(url, 0, getString(R.string.notif_preparing)))

        val processId = "dl-" + url.hashCode().toString()
        activeJobs.incrementAndGet()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                runDownload(url, processId)
            } catch (t: Throwable) {
                Log.e(App.TAG, "Download failed for $url", t)
                showFinishedNotification(getString(R.string.notif_failed_title), t.message ?: url)
            } finally {
                if (activeJobs.decrementAndGet() <= 0) stopIfIdle()
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun runDownload(url: String, processId: String) {
        // Wait briefly if yt-dlp init from App is still in flight.
        val app = applicationContext as App
        var waited = 0
        while (!app.ytDlpReady && waited < 30_000) {
            delay(250)
            waited += 250
        }
        if (!app.ytDlpReady) error("yt-dlp not initialised")

        val outDir = ensureMoviesDir()
        Log.i(App.TAG, "Downloading $url -> ${outDir.absolutePath}")

        // 1. Probe metadata first so we know the title / duration / id.
        val info = YoutubeDL.getInstance().getInfo(url)
        val videoId = info.id?.ifBlank { null } ?: url.hashCode().toString()
        val title = (info.title ?: info.fulltitle ?: "video").trim()
        val duration = info.duration.toLong()
        val uploader = info.uploader

        // 2. Build the actual download request.
        val outTemplate = File(outDir, "%(id)s.%(ext)s").absolutePath
        val request = YoutubeDLRequest(url).apply {
            // Best video + best audio merged into a single mp4 container.
            addOption("-f", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best")
            addOption("--merge-output-format", "mp4")
            addOption("-o", outTemplate)
            addOption("--no-mtime")
            addOption("--no-playlist")
            addOption("--write-thumbnail")
            addOption("--convert-thumbnails", "jpg")
            addOption("--no-warnings")
        }

        var lastNotifiedPercent = -1
        YoutubeDL.getInstance().execute(request, processId) { progress, _, line ->
            val pct = progress.toInt()
            if (pct != lastNotifiedPercent && pct in 0..100) {
                lastNotifiedPercent = pct
                updateProgress(url, pct, line)
            }
        }

        val mp4 = File(outDir, "$videoId.mp4")
        val finalFile = if (mp4.exists()) mp4 else outDir.listFiles { f ->
            f.nameWithoutExtension == videoId && f.extension.lowercase() in VIDEO_EXTS
        }?.firstOrNull() ?: error("Downloaded file not found in ${outDir.absolutePath}")

        val thumbFile = File(outDir, "$videoId.jpg").takeIf { it.exists() }

        val now = System.currentTimeMillis()
        val video = Video(
            sourceUrl = url,
            title = title,
            uploader = uploader,
            durationSec = duration,
            filePath = finalFile.absolutePath,
            thumbnailPath = thumbFile?.absolutePath,
            sizeBytes = finalFile.length(),
            createdAt = now,
        )
        app.repository.upsert(video)

        showFinishedNotification(getString(R.string.notif_done_title), title)
    }

    private fun ensureMoviesDir(): File {
        // /storage/emulated/0/Movies/NoTube
        val movies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val dir = File(movies, "NoTube")
        if (!dir.exists() && !dir.mkdirs()) {
            // Fallback to app-scoped media dir if MANAGE_EXTERNAL_STORAGE was denied.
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

    private fun updateProgress(url: String, percent: Int, line: String) {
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
        private const val NOTIF_ID_PROGRESS = 1001
        private const val NOTIF_ID_DONE_BASE = 2000
        private val VIDEO_EXTS = setOf("mp4", "mkv", "webm", "mov")

        fun start(context: Context, url: String) {
            val intent = Intent(context, DownloadService::class.java).apply {
                putExtra(EXTRA_URL, url)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
