package com.ytdlp.downloader

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import com.ytdlp.downloader.data.AppDatabase
import com.ytdlp.downloader.data.VideoRepository
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Live progress of an in-flight download, keyed by [Video.id] in the DB. */
data class DownloadProgress(
    val videoId: Long,
    val sourceUrl: String,
    val percent: Int,
    val statusLine: String,
)

class App : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val repository: VideoRepository by lazy { VideoRepository(database.videoDao()) }

    @Volatile
    var ytDlpReady: Boolean = false
        private set

    private val _ytDlpVersion = MutableStateFlow<String?>(null)
    val ytDlpVersion: StateFlow<String?> = _ytDlpVersion.asStateFlow()

    private val _activeDownloads = MutableStateFlow<Map<Long, DownloadProgress>>(emptyMap())
    /** Map of videoId -> live download progress. Empty means nothing in flight. */
    val activeDownloads: StateFlow<Map<Long, DownloadProgress>> = _activeDownloads.asStateFlow()

    fun publishProgress(progress: DownloadProgress) {
        _activeDownloads.update { it + (progress.videoId to progress) }
    }

    fun clearProgress(videoId: Long) {
        _activeDownloads.update { it - videoId }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        registerNotificationChannels()

        // Heavy native initialization (extracts python.zip.so, ffmpeg, aria2c,
        // quickjs) on a background thread so the launcher Activity is snappy.
        applicationScope.launch {
            try {
                YoutubeDL.getInstance().init(this@App)
                FFmpeg.getInstance().init(this@App)
                Aria2c.getInstance().init(this@App)
                _ytDlpVersion.value = YoutubeDL.getInstance().version(this@App)
                Log.i(TAG, "yt-dlp ${_ytDlpVersion.value} extracted")

                // Auto-pull the latest nightly yt-dlp binary BEFORE we mark
                // ourselves ready. YouTube's JS challenges, signature and
                // throttling logic change frequently, and the bundled binary
                // is the leading cause of the "HTTP 403 Forbidden" errors
                // users report. We don't fail readiness if the update fails
                // (e.g. no network) — we just fall back to the bundled
                // version, which still works for many sites.
                runCatching {
                    YoutubeDL.getInstance().updateYoutubeDL(
                        this@App,
                        YoutubeDL.UpdateChannel.NIGHTLY
                    )
                    _ytDlpVersion.value = YoutubeDL.getInstance().version(this@App)
                    Log.i(TAG, "yt-dlp updated to ${_ytDlpVersion.value}")
                }.onFailure { Log.w(TAG, "yt-dlp self-update failed (non-fatal)", it) }

                ytDlpReady = true
            } catch (e: YoutubeDLException) {
                Log.e(TAG, "Failed to initialise yt-dlp", e)
            } catch (e: Throwable) {
                Log.e(TAG, "Unexpected init failure", e)
            }
        }
    }

    private fun registerNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_DOWNLOADS,
                getString(R.string.channel_downloads),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = getString(R.string.channel_downloads_desc) }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PLAYBACK,
                getString(R.string.channel_playback),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = getString(R.string.channel_playback_desc) }
        )
    }

    companion object {
        const val TAG = "NoTube"
        const val CHANNEL_DOWNLOADS = "downloads"
        const val CHANNEL_PLAYBACK = "playback"

        @Volatile
        private var instance: App? = null

        fun get(): App = requireNotNull(instance) { "Application not yet created" }
    }
}
