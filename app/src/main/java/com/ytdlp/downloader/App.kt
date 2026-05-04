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
import kotlinx.coroutines.launch

class App : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val repository: VideoRepository by lazy { VideoRepository(database.videoDao()) }

    @Volatile
    var ytDlpReady: Boolean = false
        private set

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
                ytDlpReady = true
                Log.i(TAG, "yt-dlp / ffmpeg / aria2c / quickjs initialised")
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
        const val TAG = "YtDlpApp"
        const val CHANNEL_DOWNLOADS = "downloads"
        const val CHANNEL_PLAYBACK = "playback"

        @Volatile
        private var instance: App? = null

        fun get(): App = requireNotNull(instance) { "Application not yet created" }
    }
}
