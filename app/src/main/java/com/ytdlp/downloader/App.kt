package com.ytdlp.downloader

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import com.ytdlp.downloader.data.AppDatabase
import com.ytdlp.downloader.data.AppIcon
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.DownloadStatus
import com.ytdlp.downloader.data.FolderRepository
import com.ytdlp.downloader.data.SettingsRepository
import com.ytdlp.downloader.data.StatePersister
import com.ytdlp.downloader.data.VideoRepository
import com.ytdlp.downloader.service.PlaybackHub
import com.ytdlp.downloader.service.StreamResolver
import com.ytdlp.downloader.util.AppUpdate
import com.ytdlp.downloader.util.GrandparentLauncher
import com.ytdlp.downloader.util.StartupCleanup
import com.ytdlp.downloader.util.StartupCleanupResult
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** Live progress of an in-flight download, keyed by [Video.id] in the DB. */
data class DownloadProgress(
    val videoId: Long,
    val sourceUrl: String,
    val percent: Int,
    val statusLine: String,
)

class App : Application() {

    /** Read synchronously in [onCreate] so the first UI frame matches saved settings. */
    lateinit var initialAppIcon: AppIcon
        private set

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val repository: VideoRepository by lazy {
        VideoRepository(this, database.videoDao(), database.bookmarkDao())
    }
    val folderRepository: FolderRepository by lazy {
        FolderRepository(this, database.libraryFolderDao(), database.videoDao())
    }
    val settings: SettingsRepository by lazy { SettingsRepository(this) }
    val persister: StatePersister by lazy {
        StatePersister(this, repository, folderRepository, settings)
    }
    internal val streamResolver by lazy { StreamResolver(this) }
    val playback: PlaybackHub by lazy {
        // Stream the playable subset of the library straight into the hub.
        // The hub re-observes this snapshot every time a skip-next/-prev or
        // autoplay event fires, so re-orderings in the history list (and
        // just-completed downloads) are honoured immediately without any
        // cache to invalidate. The list is already sorted by manualOrder
        // DESC by the repository, so "next" is just whatever is one slot
        // below the current row.
        PlaybackHub(
            appContext = this,
            scope = applicationScope,
            playableLibrarySource = repository.observeAll().map { all ->
                all.filter { it.downloadStatus == DownloadStatus.COMPLETE }
            },
            libraryFoldersSource = folderRepository.observeAll(),
            bookmarksSource = repository.observeAllBookmarks(),
        )
    }

    private val _restoredCount = MutableStateFlow(0)
    /** Count of videos imported by the *most recent* manifest-restore +
     *  Movies/NoTube folder-scan pass. Emits 0 when nothing was newly
     *  imported. The UI shows a one-shot toast whenever this number
     *  changes to a positive value. */
    val restoredCount: StateFlow<Int> = _restoredCount.asStateFlow()

    private val _startupCleanup = MutableStateFlow<StartupCleanupResult?>(null)
    /** Result of the most recent startup cruft scan; UI shows a one-shot toast when set. */
    val startupCleanup: StateFlow<StartupCleanupResult?> = _startupCleanup.asStateFlow()

    /**
     * Re-attempt the manifest restore + folder scan. Safe to call repeatedly:
     * the persister only inserts rows for files not already in the DB, so
     * subsequent calls are cheap when nothing changed. Wire this to
     * lifecycle events so a freshly-granted storage permission immediately
     * unlocks discovery, and so files dropped into Movies/NoTube while
     * the app is in the background appear on the next resume.
     */
    fun retryRestore() {
        applicationScope.launch {
            runCatching {
                val restored = persister.restoreIfNeeded()
                folderRepository.syncFromDisk()
                val scanned = persister.scanForOrphans()
                val total = restored + scanned
                if (total > 0) _restoredCount.value = total
            }.onFailure { Log.w(TAG, "Retry restore failed", it) }
        }
    }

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
        runCatching { MoviesDir.ensurePrivateDirReady(this) }
            .onFailure { Log.w(TAG, "Failed to ensure .nomedia in unlisted dir", it) }

        applicationScope.launch {
            runCatching {
                val cleanup = StartupCleanup.run(this@App)
                if (cleanup.anythingDeleted) _startupCleanup.value = cleanup
            }.onFailure { Log.w(TAG, "Startup cleanup failed", it) }
        }

        initialAppIcon = runBlocking(Dispatchers.IO) {
            runCatching { settings.appIcon.first() }.getOrDefault(AppIcon.NIPOTINE)
        }
        applicationScope.launch {
            runCatching { GrandparentLauncher.apply(this@App, initialAppIcon) }
                .onFailure { Log.w(TAG, "Failed to apply launcher alias", it) }
        }

        applicationScope.launch {
            runCatching {
                val installed = AppUpdate.installedVersionCode(this@App)
                val previous = settings.lastInstalledVersionCode()
                if (previous != null && installed > previous) {
                    AppUpdate.clearUpdateCache(this@App)
                }
                settings.setLastInstalledVersionCode(installed)
            }.onFailure { Log.w(TAG, "Update cache cleanup failed", it) }
        }

        // Try to repopulate the local DB from the JSON manifest sitting next
        // to the videos in /Movies/NoTube/, then sweep the folder for any
        // video files that aren't covered by the manifest (e.g. the user
        // dropped them in by hand, or restored a backup from another tool).
        // Both passes no-op until storage permission is granted; MainActivity
        // will retry once the user grants MANAGE_EXTERNAL_STORAGE.
        applicationScope.launch {
            runCatching {
                val restored = persister.restoreIfNeeded()
                folderRepository.syncFromDisk()
                val scanned = persister.scanForOrphans()
                val total = restored + scanned
                if (total > 0) _restoredCount.value = total
            }.onFailure { Log.w(TAG, "Initial state restore failed", it) }
            // Now keep the manifest in sync going forward.
            persister.startObserving(applicationScope)
        }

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
