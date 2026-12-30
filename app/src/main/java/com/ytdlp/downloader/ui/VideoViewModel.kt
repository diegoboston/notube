package com.ytdlp.downloader.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ytdlp.downloader.App
import com.ytdlp.downloader.DownloadProgress
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.MaxVideoHeight
import com.ytdlp.downloader.data.SettingsRepository
import com.ytdlp.downloader.data.StorageBreakdown
import com.ytdlp.downloader.data.StorageSlice
import com.ytdlp.downloader.data.StorageStats
import com.ytdlp.downloader.data.TitleCleanup
import com.ytdlp.downloader.data.Bookmark
import com.ytdlp.downloader.data.DownloadStatus
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.LocalMediaImport
import com.ytdlp.downloader.data.VideoQuality
import com.ytdlp.downloader.data.VideoRepository
import com.ytdlp.downloader.service.DownloadService
import com.ytdlp.downloader.service.PlaybackViewMode
import com.ytdlp.downloader.util.AppUpdate
import com.ytdlp.downloader.data.AppIcon
import com.ytdlp.downloader.util.GrandparentLauncher
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed class AppUpdateUiState {
    data object Checking : AppUpdateUiState()
    data class Downloading(val progress: Float?) : AppUpdateUiState()
    data class UpToDate(val versionName: String) : AppUpdateUiState()
    data class ReadyToInstall(val apk: File, val versionName: String) : AppUpdateUiState()
    data class Failed(val message: String) : AppUpdateUiState()
}

data class StorageState(
    val totalUsedBytes: Long,
    val freeDiskBytes: Long,
    val folderSlices: List<StorageSlice> = emptyList(),
)

/** Share or retry waiting for the user to pick a quality profile. */
data class PendingDownload(
    val url: String,
    val retryRowId: Long? = null,
)

/** Shared local media file waiting for a save folder. */
data class PendingSharedImport(
    val uri: Uri,
    val displayName: String,
    val mimeType: String?,
)

/** Video in the library whose shortest side exceeds the configured cap. */
data class OversizedVideoEntry(
    val title: String,
    val widthPx: Int,
    val heightPx: Int,
)

class VideoViewModel(app: Application) : AndroidViewModel(app) {

    private val typedApp: App = app as App
    private val repo: VideoRepository = typedApp.repository
    private val folderRepo = typedApp.folderRepository
    private val settings: SettingsRepository = typedApp.settings

    val videos: StateFlow<List<Video>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<LibraryFolder>> = folderRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _showPrivateOnly = MutableStateFlow(false)
    val showPrivateOnly: StateFlow<Boolean> = _showPrivateOnly

    /** Pop player route after backgrounding from private view. */
    private val _leavePrivateOnBackground = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val leavePrivateOnBackground: SharedFlow<Unit> = _leavePrivateOnBackground.asSharedFlow()

    private val streamFolder = MutableStateFlow(LibraryFolder(MoviesDir.STREAM_FOLDER, Long.MIN_VALUE))
    val displayFolders: StateFlow<List<LibraryFolder>> =
        combine(folders, showPrivateOnly, videos, streamFolder) { all, privateOnly, entries, virtual ->
            val rootPath = MoviesDir.root(getApplication()).absolutePath
            val real = all.filter { folder ->
                if (privateOnly) {
                    MoviesDir.isPrivateLibraryFolder(rootPath, folder.path)
                } else {
                    MoviesDir.isPublicLibraryFolder(rootPath, folder.path)
                }
            }
            if (!privateOnly && entries.any { it.playOnly }) real + virtual else real
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val appIcon: StateFlow<AppIcon> = settings.appIcon
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), typedApp.initialAppIcon)

    val grandparentMode: StateFlow<Boolean> = appIcon
        .map { it.isGrandparentMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), typedApp.initialAppIcon.isGrandparentMode)

    val unlistedEnabled: StateFlow<Boolean> = combine(
        settings.unlistedEnabled,
        grandparentMode,
    ) { unlisted, grandparent -> showUnlistedSaveTarget(unlisted, grandparent) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Main list vs private-only list, depending on [showPrivateOnly]. */
    val displayVideos: StateFlow<List<Video>> = combine(videos, showPrivateOnly) { all, privateOnly ->
        val rootPath = MoviesDir.root(getApplication()).absolutePath
        if (privateOnly) {
            all.filter { MoviesDir.isPrivatePath(rootPath, it.filePath) }
        } else {
            all.filter { !MoviesDir.isPrivatePath(rootPath, it.filePath) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * id of the video currently loaded in the playback service. Sourced
     * from [PlaybackHub] so the history list keeps highlighting the
     * "active" video even after the user backs out of PlayerScreen and
     * audio keeps playing in the background.
     */
    val nowPlayingId: StateFlow<Long?> = typedApp.playback.currentVideoId

    val isPlaying: StateFlow<Boolean> = typedApp.playback.isPlaying

    val lastOpenedVideoId: StateFlow<Long?> = typedApp.playback.lastOpenedVideoId

    /**
     * Video shown in the player UI. Updated on open and in-app prev/next
     * without re-navigating — avoids title/chrome flicker from route swaps.
     */
    private val _playerVideoId = MutableStateFlow<Long?>(null)
    val playerVideoId: StateFlow<Long?> = _playerVideoId.asStateFlow()

    fun openPlayerVideo(videoId: Long) {
        _playerVideoId.value = videoId
        typedApp.playback.markOpened(videoId)
    }

    fun clearPlayerVideo() {
        _playerVideoId.value = null
    }

    /** Follow autoplay / notification skip while the player screen is open. */
    fun followPlayerTo(videoId: Long) {
        if (_playerVideoId.value != null) {
            _playerVideoId.value = videoId
        }
    }

    /** Whether a "next track" is reachable from the currently loaded video. */
    val hasNext: StateFlow<Boolean> = typedApp.playback.hasNext

    /** Whether a "previous track" is reachable from the currently loaded video. */
    val hasPrevious: StateFlow<Boolean> = typedApp.playback.hasPrevious

    val playbackViewMode: StateFlow<PlaybackViewMode?> =
        typedApp.playback.playbackViewMode

    fun effectivePlaybackMode(video: Video) =
        typedApp.playback.effectivePlaybackMode(video)

    fun setPlaybackViewMode(mode: PlaybackViewMode) {
        typedApp.playback.setPlaybackViewMode(mode)
    }

    val activeDownloads: StateFlow<Map<Long, DownloadProgress>> = typedApp.activeDownloads

    val ytDlpVersion: StateFlow<String?> = typedApp.ytDlpVersion

    val maxVideoHeightPx: StateFlow<Int> = settings.maxVideoHeightPx
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MaxVideoHeight.DEFAULT)

    val showBulkSongCollapse: StateFlow<Boolean> = settings.showBulkSongCollapse
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val showShuffle: StateFlow<Boolean> = settings.showShuffle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val skipDurationSecAt1x: StateFlow<Int> = settings.skipDurationSecAt1x
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            SettingsRepository.DEFAULT_SKIP_DURATION_SEC_AT_1X,
        )

    val oversizedVideos: StateFlow<List<OversizedVideoEntry>> =
        combine(videos, maxVideoHeightPx) { all, limitPx ->
            oversizedVideosFrom(all, limitPx)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList(),
        )

    private val _pendingDownload = MutableStateFlow<PendingDownload?>(null)
    val pendingDownload: StateFlow<PendingDownload?> = _pendingDownload

    private val _pendingSharedImport = MutableStateFlow<PendingSharedImport?>(null)
    val pendingSharedImport: StateFlow<PendingSharedImport?> = _pendingSharedImport

    private val requestedPlayer = MutableStateFlow<Long?>(null)
    val openSharedVideo = requestedPlayer.asStateFlow()
    fun sharedVideoOpened() { requestedPlayer.value = null }

    fun playOnly() {
        val pending = _pendingDownload.value ?: return
        _pendingDownload.value = null
        viewModelScope.launch {
            val existing = repo.findBySourceUrl(pending.url)
            if (existing != null && existing.downloadStatus != DownloadStatus.FAILED) {
                if (existing.downloadStatus == DownloadStatus.COMPLETE &&
                    !MoviesDir.isPrivatePath(MoviesDir.root(typedApp).absolutePath, existing.filePath)
                ) requestedPlayer.value = existing.id
                return@launch
            }
            val entry = Video(
                id = existing?.id ?: 0L,
                sourceUrl = pending.url, title = pending.url, uploader = null, durationSec = 0L,
                filePath = MoviesDir.STREAM_PREFIX + java.util.UUID.randomUUID(),
                thumbnailPath = null, sizeBytes = 0, createdAt = System.currentTimeMillis(),
                streamQuality = "AUTO",
            )
            val id = repo.insert(entry)
            typedApp.playback.playableLibrary.first { rows -> rows.any { it.id == id } }
            requestedPlayer.value = id
        }
    }

    /** Reopen saved entries. Grandparent mode still auto-downloads new URLs. */
    fun queueShareDownload(url: String) {
        viewModelScope.launch {
            val existing = repo.findBySourceUrl(url)
            when (existing?.downloadStatus) {
                DownloadStatus.COMPLETE -> {
                    if (!MoviesDir.isPrivatePath(MoviesDir.root(typedApp).absolutePath, existing.filePath)) {
                        requestedPlayer.value = existing.id
                    }
                    return@launch
                }
                DownloadStatus.DOWNLOADING -> return@launch
                DownloadStatus.FAILED, null -> Unit
            }
            if (grandparentMode.value) {
                startShareDownload(url, VideoQuality.BEST, DownloadSaveTarget.Main, retryRowId = null)
            } else {
                _pendingDownload.value = PendingDownload(url)
            }
        }
    }

    private fun startShareDownload(
        url: String,
        quality: VideoQuality,
        saveTarget: DownloadSaveTarget,
        retryRowId: Long?,
    ) {
        val app = getApplication<Application>()
        Toast.makeText(
            app,
            app.getString(R.string.toast_queued_for_download, url),
            Toast.LENGTH_SHORT,
        ).show()
        // Insert a placeholder row up-front (retries already own a row) so the
        // history list shows a "Preparing…" card the instant the user confirms,
        // instead of waiting on yt-dlp init + the playlist/metadata probes the
        // service runs before it would otherwise create the row. The service
        // reuses this row via preparedRowId.
        viewModelScope.launch {
            val preparedRowId = if (retryRowId == null) {
                createPreparedDownloadRow(url, quality, saveTarget)
            } else {
                null
            }
            DownloadService.start(
                app,
                url,
                quality,
                retryRowId = retryRowId,
                preparedRowId = preparedRowId,
                saveTarget = saveTarget,
            )
        }
    }

    /**
     * Inserts a [DownloadStatus.DOWNLOADING] placeholder so the history list
     * updates immediately on confirm. Points the in-flight row at its target
     * folder (via [MoviesDir.inFlightDownloadPath]) so it buckets under the
     * right header and main/unlisted scope before any file exists — mirroring
     * what [DownloadService] does once it takes over. Returns the new row id.
     */
    private suspend fun createPreparedDownloadRow(
        url: String,
        quality: VideoQuality,
        saveTarget: DownloadSaveTarget,
    ): Long {
        val app = getApplication<Application>()
        val placeholder = Video(
            sourceUrl = url,
            title = app.getString(R.string.download_preparing_title),
            uploader = null,
            durationSec = 0L,
            filePath = "",
            thumbnailPath = null,
            sizeBytes = 0L,
            createdAt = System.currentTimeMillis(),
            status = DownloadStatus.DOWNLOADING.name,
            isAudioOnly = quality.isAudioOnly,
            downloadQuality = quality.name,
        )
        val id = repo.insert(placeholder)
        val inFlightPath = MoviesDir.inFlightDownloadPath(saveTarget.outputDir(app), id)
        repo.update(placeholder.copy(id = id, filePath = inFlightPath))
        typedApp.publishProgress(
            DownloadProgress(id, url, 0, app.getString(R.string.download_preparing_status)),
        )
        return id
    }

    fun confirmPendingDownload(quality: VideoQuality, saveTarget: DownloadSaveTarget = DownloadSaveTarget.Main) {
        val pending = _pendingDownload.value ?: return
        _pendingDownload.value = null
        startShareDownload(pending.url, quality, saveTarget, retryRowId = pending.retryRowId)
    }

    fun dismissPendingDownload() {
        _pendingDownload.value = null
    }

    fun queueSharedMediaImport(uri: Uri, displayName: String, mimeType: String?) {
        if (grandparentMode.value) {
            val app = getApplication<Application>()
            viewModelScope.launch(Dispatchers.IO) {
                val result = runCatching {
                    repo.importSharedUri(uri, displayName, mimeType, DownloadSaveTarget.Main)
                }
                withContext(Dispatchers.Main) {
                    result.fold(
                        onSuccess = {
                            Toast.makeText(
                                app,
                                app.getString(R.string.settings_import_shared_done, it.displayTitle),
                                Toast.LENGTH_LONG,
                            ).show()
                        },
                        onFailure = { err ->
                            Toast.makeText(
                                app,
                                app.getString(
                                    R.string.settings_import_recent_failed,
                                    err.message ?: "import failed",
                                ),
                                Toast.LENGTH_LONG,
                            ).show()
                        },
                    )
                }
            }
            return
        }
        _pendingSharedImport.value = PendingSharedImport(uri, displayName, mimeType)
    }

    fun dismissSharedImport() {
        _pendingSharedImport.value = null
    }

    fun confirmSharedImport(
        saveTarget: DownloadSaveTarget,
        onResult: (Result<com.ytdlp.downloader.data.Video>) -> Unit,
    ) {
        val pending = _pendingSharedImport.value ?: return
        _pendingSharedImport.value = null
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                repo.importSharedUri(pending.uri, pending.displayName, pending.mimeType, saveTarget)
            }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    /** Polled every few seconds — `StatFs` isn't a free op, this is plenty. */
    private val freeDiskFlow: Flow<Long> = flow {
        while (true) {
            emit(StorageStats.freeBytesForDownloads(getApplication()))
            delay(2_000)
        }
    }

    val storage: StateFlow<StorageState> =
        combine(videos, folders, freeDiskFlow, unlistedEnabled) {
                _, allFolders, free, unlistedOn ->
            val app = getApplication<Application>()
            val root = MoviesDir.root(app)
            val rootPath = root.absolutePath
            val used = MoviesDir.totalMediaBytes(root, includePrivate = unlistedOn)
            val slices = StorageBreakdown.slicesFromScope(
                scopeBytes = MoviesDir.bytesByScope(rootPath, includePrivate = unlistedOn),
                folders = allFolders,
                rootPath = rootPath,
                mainLabel = app.getString(R.string.folder_root_name),
                unlistedLabel = app.getString(R.string.private_view_title),
                includeUnlistedCombined = unlistedOn,
            )
            StorageState(used, free, slices)
        }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000),
            StorageState(0, Long.MAX_VALUE)
        )

    fun unlockUnlisted() {
        if (grandparentMode.value) return
        viewModelScope.launch { settings.setUnlistedEnabled(true) }
    }

    fun setUnlistedEnabled(enabled: Boolean) {
        if (grandparentMode.value && enabled) return
        viewModelScope.launch {
            settings.setUnlistedEnabled(enabled)
            if (!enabled) exitPrivateViewModeIfActive()
        }
    }

    fun setAppIcon(icon: AppIcon) {
        viewModelScope.launch {
            settings.setAppIcon(icon)
            if (icon.isGrandparentMode) {
                exitPrivateViewModeIfActive()
            }
            GrandparentLauncher.apply(getApplication(), icon)
        }
    }

    fun setGrandparentMode(enabled: Boolean) {
        setAppIcon(AppIcon.fromGrandparentMode(enabled))
    }

    fun togglePrivateViewMode() {
        if (!unlistedEnabled.value) return
        if (_showPrivateOnly.value) {
            exitPrivateViewModeIfActive()
        } else {
            enterPrivateViewMode()
        }
    }

    /** Leave unlisted-only history view and restore main-library playback defaults. */
    fun exitPrivateViewModeIfActive() {
        if (!_showPrivateOnly.value) return
        typedApp.playback.stopAndClearPlayback()
        typedApp.playback.clearPlaybackViewMode()
        _showPrivateOnly.value = false
    }

    /**
     * Called when the activity loses foreground. Private view must not
     * survive across resume — return to the public main library. Grandparent
     * mode stops playback entirely (same teardown as leaving private view).
     */
    fun onAppBackgrounded() {
        // Flush before any muted/private teardown so Room still has the
        // pause position if the process is killed from the recents tray.
        typedApp.playback.flushCurrentPlaybackPosition()
        val inPrivateView = _showPrivateOnly.value
        val inGrandparentMode = grandparentMode.value
        exitPrivateViewModeIfActive()
        when {
            inPrivateView -> _leavePrivateOnBackground.tryEmit(Unit)
            inGrandparentMode && typedApp.playback.currentVideo()?.playOnly != true -> {
                typedApp.playback.stopAndClearPlayback()
                _leavePrivateOnBackground.tryEmit(Unit)
            }
            else -> typedApp.playback.stopPlaybackIfMuted()
        }
    }

    private fun enterPrivateViewMode() {
        typedApp.playback.stopAndClearPlayback()
        typedApp.playback.setPlaybackViewMode(PlaybackViewMode.MutedVideo)
        _showPrivateOnly.value = true
    }

    fun setCollapsed(video: Video, isCollapsed: Boolean) {
        viewModelScope.launch { repo.setCollapsed(video.id, isCollapsed) }
    }

    /** Collapse or expand every video card in [folderPath] (including Root). */
    fun setCollapsedInFolder(folderPath: String, isCollapsed: Boolean, privateScope: Boolean = false) {
        viewModelScope.launch {
            val rootPath = MoviesDir.root(getApplication()).absolutePath
            val listRootPath = if (privateScope) {
                MoviesDir.privateDirPath(rootPath)
            } else {
                rootPath
            }
            for (video in videos.value) {
                val inScope = if (privateScope) {
                    MoviesDir.isPrivatePath(rootPath, video.filePath)
                } else {
                    !MoviesDir.isPrivatePath(rootPath, video.filePath)
                }
                if (!inScope) continue
                val inFolder = if (isRootFolder(folderPath, listRootPath)) {
                    MoviesDir.isInRoot(listRootPath, video.filePath)
                } else {
                    MoviesDir.folderScopePath(rootPath, video.filePath) == folderPath
                }
                if (inFolder && video.isCollapsed != isCollapsed) {
                    repo.setCollapsed(video.id, isCollapsed)
                }
            }
        }
    }

    fun setPrivate(video: Video, makePrivate: Boolean) {
        viewModelScope.launch {
            runCatching { repo.setPrivate(video.id, makePrivate) }.onFailure { err ->
                Toast.makeText(
                    getApplication(),
                    err.message ?: "Could not move video",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun delete(video: Video) {
        viewModelScope.launch { repo.deleteWithFiles(video) }
    }

    /**
     * Persist the latest playback position so we can resume from there next
     * time the same video is opened. Cheap targeted update — does not
     * rewrite the whole row.
     */
    fun saveLastPosition(videoId: Long, positionMs: Long) {
        viewModelScope.launch {
            val video = repo.getById(videoId)
            val normalized = video?.let { typedApp.playback.normalizedSavePositionMs(it, positionMs) }
                ?: positionMs.coerceAtLeast(0L)
            repo.setLastPosition(videoId, normalized)
        }
    }

    /**
     * Persist per-song transpose (half-steps) and apply it on the active
     * controller when [videoId] is what's currently loaded.
     */
    fun setTransposeSemitones(videoId: Long, semitones: Int) {
        val clamped = semitones.coerceIn(
            com.ytdlp.downloader.service.PlaybackPitch.MIN_SEMITONES,
            com.ytdlp.downloader.service.PlaybackPitch.MAX_SEMITONES,
        )
        typedApp.playback.applyTransposeIfCurrent(videoId, clamped)
        viewModelScope.launch { repo.setTransposeSemitones(videoId, clamped) }
    }

    /** Remember [videoId] as the most-recently-opened video for the play button. */
    fun markVideoOpened(videoId: Long) {
        typedApp.playback.markOpened(videoId)
        viewModelScope.launch(Dispatchers.IO) {
            repo.backfillDurationIfMissing(videoId)
        }
    }

    /** Persist player-measured duration when the DB row still has none. */
    fun persistDiscoveredDuration(videoId: Long, durationMs: Long) {
        if (durationMs <= 0L) return
        viewModelScope.launch(Dispatchers.IO) {
            repo.backfillDurationIfMissing(videoId, durationMs / 1000L)
        }
    }

    /**
     * Synchronous best-effort resume position for [video]. Reads the hub's
     * in-memory cache first (most-recent observed position in this
     * process) and falls back to the row's persisted [Video.lastPositionMs]
     * — see PlaybackHub.resumePositionFor for the near-end "treat as
     * finished" rule that's shared with autoplay + skip.
     */
    fun resolveResumePosition(video: Video): Long =
        typedApp.playback.resumePositionFor(video)

    /**
     * Mirror the latest playback position into the hub's in-memory cache
     * so a subsequent open of the same video — or autoplay / skip —
     * resumes from there even before the throttled DB write has
     * committed. Cheap; just a map write on the hub.
     */
    fun rememberPlaybackPosition(videoId: Long, positionMs: Long) {
        typedApp.playback.rememberPosition(videoId, positionMs)
    }

    /** Pause/resume whatever the playback service currently has loaded. */
    fun togglePlayPause() {
        typedApp.playback.togglePlayPause()
    }

    /**
     * Skip to the next playable video in the user's manual ordering.
     * Routes through the same MediaSession command path that the
     * notification and Bluetooth headsets use so all surfaces stay in
     * sync.
     */
    /** @return id of the track now loaded, or null if skip was a no-op. */
    fun skipToNext(routeAnchorId: Long? = null): Long? =
        typedApp.playback.skipToNext(routeAnchorId)?.also { _playerVideoId.value = it }

    /** @return id of the track now loaded (or current anchor when rewinding to 0). */
    fun skipToPrevious(routeAnchorId: Long? = null): Long? =
        typedApp.playback.skipToPrevious(routeAnchorId)?.also { _playerVideoId.value = it }

    /**
     * Persist a hand-arranged ordering produced by the drag-to-reorder
     * gesture. We assign descending `manualOrder` values (10s of ms apart)
     * starting from `now()` so the new top-of-list always wins against any
     * future un-touched downloads — and ties are still essentially
     * impossible because the spacing is much larger than clock skew.
     */
    fun applyOrdering(orderedIds: List<Long>) {
        if (orderedIds.isEmpty()) return
        viewModelScope.launch {
            val base = System.currentTimeMillis()
            orderedIds.forEachIndexed { idx, id ->
                repo.setManualOrder(id, base - idx * 1_000L)
            }
        }
    }

    fun setFolderCollapsed(folder: LibraryFolder, isCollapsed: Boolean) {
        if (folder.path == MoviesDir.STREAM_FOLDER) {
            streamFolder.value = folder.copy(isCollapsed = isCollapsed)
            return
        }
        viewModelScope.launch { folderRepo.setCollapsed(folder.path, isCollapsed) }
    }

    fun setFolderAccentColor(folder: LibraryFolder, accentColorArgb: Int?) {
        if (folder.path == MoviesDir.STREAM_FOLDER) {
            streamFolder.value = folder.copy(accentColorArgb = accentColorArgb)
            return
        }
        viewModelScope.launch { folderRepo.setAccentColor(folder.path, accentColorArgb) }
    }

    fun createFolder(name: String, underPrivate: Boolean = false, onResult: (Result<LibraryFolder>) -> Unit = {}) {
        viewModelScope.launch {
            val result = folderRepo.createFolder(name, underPrivate = underPrivate)
            result.onFailure { err ->
                Toast.makeText(
                    getApplication(),
                    err.message ?: "Could not create folder",
                    Toast.LENGTH_LONG,
                ).show()
            }
            onResult(result)
        }
    }

    fun renameFolder(folder: LibraryFolder, newName: String) {
        viewModelScope.launch {
            folderRepo.renameFolder(folder, newName).onFailure { err ->
                Toast.makeText(
                    getApplication(),
                    err.message ?: "Could not rename folder",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun deleteFolder(folder: LibraryFolder) {
        viewModelScope.launch {
            val app = getApplication<App>()
            folderRepo.deleteFolder(folder)
                .onSuccess { warnings ->
                    if (warnings.isNotEmpty()) {
                        Toast.makeText(
                            app,
                            app.getString(R.string.folder_delete_partial_warning),
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
                .onFailure { err ->
                    Toast.makeText(
                        app,
                        err.message ?: "Could not delete folder",
                        Toast.LENGTH_LONG,
                    ).show()
                }
        }
    }

    /** Persists folder header order only — never moves videos on disk. */
    fun applyHistoryFolderOrder(orderedKeys: List<String>, privateScope: Boolean = false) {
        if (orderedKeys.isEmpty()) return
        viewModelScope.launch {
            val rootPath = MoviesDir.root(getApplication()).absolutePath
            val listRootPath = if (privateScope) {
                MoviesDir.privateDirPath(rootPath)
            } else {
                rootPath
            }
            val base = System.currentTimeMillis()
            folderOrderFromKeys(orderedKeys, listRootPath).forEachIndexed { idx, path ->
                folderRepo.setManualOrder(path, base - idx * 1_000L)
            }
        }
    }

    /**
     * Persists history layout after drag: top-level order, per-folder video
     * order, and on-disk moves when a video changed folders.
     */
    fun applyHistoryLayout(orderedKeys: List<String>, privateScope: Boolean = false) {
        if (orderedKeys.isEmpty()) return
        viewModelScope.launch {
            val root = MoviesDir.root(getApplication())
            val rootPath = root.absolutePath
            val listRootPath = if (privateScope) {
                MoviesDir.privateDirPath(rootPath)
            } else {
                rootPath
            }
            val layout = parseHistoryLayout(orderedKeys, listRootPath)
            val allVideos = videos.value
            val base = System.currentTimeMillis()

            layout.topLevelKeys.forEachIndexed { idx, key ->
                val order = base - idx * 1_000L
                val (kind, payload) = parseRowKey(key)
                when (kind) {
                    "folder" -> payload?.let { path ->
                        if (!isRootFolder(path, listRootPath)) {
                            folderRepo.setManualOrder(path, order)
                        }
                    }
                    "video" -> payload?.toLongOrNull()?.let { repo.setManualOrder(it, order) }
                }
            }
            layout.folderVideoIds.forEach { (_, ids) ->
                ids.forEachIndexed { idx, id ->
                    repo.setManualOrder(id, base - idx * 1_000L)
                }
            }
            layout.videoFolderPath.forEach { (id, folderPath) ->
                val video = allVideos.find { it.id == id } ?: return@forEach
                if (video.playOnly || folderPath == MoviesDir.STREAM_FOLDER) return@forEach
                if (!shouldRelocateVideoForLayout(
                        rootPath,
                        video.filePath,
                        folderPath,
                        listRootPath,
                    )
                ) {
                    return@forEach
                }
                val targetDir = if (folderPath == null) {
                    java.io.File(listRootPath)
                } else {
                    java.io.File(folderPath)
                }
                repo.moveToDirectory(video, targetDir).onFailure { err ->
                    Toast.makeText(
                        getApplication(),
                        err.message ?: "Could not move video",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    /**
     * Updates [Video.title] and optionally renames the media + thumbnail
     * files on disk. Survives reinstall via the JSON manifest.
     */
    /** Saves [frame] as this video's thumbnail (JPEG beside the media file). */
    fun updateThumbnail(video: Video, frame: Bitmap) {
        viewModelScope.launch {
            val result = repo.updateThumbnail(video, frame)
            frame.recycle()
            result.onFailure { err ->
                Toast.makeText(
                    getApplication(),
                    err.message ?: "Could not update thumbnail",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun observeBookmarks(videoId: Long): Flow<List<Bookmark>> = repo.observeBookmarks(videoId)

    fun addBookmark(videoId: Long, positionMs: Long) {
        viewModelScope.launch {
            val count = repo.countBookmarks(videoId)
            val label = getApplication<App>().getString(
                R.string.bookmark_default_label,
                count + 1,
            )
            repo.addBookmark(
                Bookmark(
                    videoId = videoId,
                    positionMs = positionMs.coerceAtLeast(0L),
                    label = label,
                ),
            )
        }
    }

    fun setStartBookmark(videoId: Long, positionMs: Long) {
        viewModelScope.launch {
            val pos = positionMs.coerceAtLeast(0L)
            val existing = repo.findStartBookmark(videoId)
            if (existing != null) {
                repo.updateBookmark(existing.copy(positionMs = pos))
            } else {
                repo.addBookmark(
                    Bookmark(
                        videoId = videoId,
                        positionMs = pos,
                        label = Bookmark.START_LABEL,
                    ),
                )
            }
        }
    }

    fun setEndBookmark(videoId: Long, positionMs: Long) {
        viewModelScope.launch {
            val pos = positionMs.coerceAtLeast(0L)
            val existing = repo.findEndBookmark(videoId)
            if (existing != null) {
                repo.updateBookmark(existing.copy(positionMs = pos))
            } else {
                repo.addBookmark(
                    Bookmark(
                        videoId = videoId,
                        positionMs = pos,
                        label = Bookmark.END_LABEL,
                    ),
                )
            }
        }
    }

    /** Arm/disarm the START→END loop for the track the hub has loaded. */
    fun setLoopEnabled(enabled: Boolean) {
        typedApp.playback.setLoopEnabled(enabled)
    }

    fun updateBookmarkLabel(bookmark: Bookmark, newLabel: String) {
        val trimmed = newLabel.trim()
        if (trimmed.isEmpty() || trimmed == bookmark.label) return
        viewModelScope.launch {
            repo.updateBookmark(bookmark.copy(label = trimmed))
        }
    }

    fun deleteBookmark(bookmark: Bookmark) {
        viewModelScope.launch { repo.deleteBookmark(bookmark.id) }
    }

    fun editVideo(
        video: Video,
        newTitle: String,
        newBaseName: String,
        saveTarget: DownloadSaveTarget,
    ) {
        viewModelScope.launch {
            val result = runCatching {
                var current = repo.renameVideo(video, newTitle, newBaseName).getOrThrow()
                val currentTarget = DownloadSaveTarget.fromVideo(getApplication(), current)
                if (saveTarget != currentTarget) {
                    current = repo.moveToDirectory(current, saveTarget.outputDir(getApplication()))
                        .getOrThrow()
                }
                current
            }
            result.onFailure { err ->
                Toast.makeText(
                    getApplication(),
                    err.message ?: "Could not save changes",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun retry(video: Video) {
        _pendingDownload.value = PendingDownload(video.sourceUrl, retryRowId = video.id)
    }

    fun cancel(video: Video) {
        // Send SIGTERM; the service's catch block tears down the row + files.
        viewModelScope.launch(Dispatchers.IO) {
            DownloadService.cancel(video.id)
        }
    }

    fun setMaxVideoHeightPx(value: Int) {
        viewModelScope.launch { settings.setMaxVideoHeightPx(value) }
    }

    fun setShowBulkSongCollapse(show: Boolean) {
        viewModelScope.launch { settings.setShowBulkSongCollapse(show) }
    }

    fun setShowShuffle(show: Boolean) {
        viewModelScope.launch { settings.setShowShuffle(show) }
    }

    fun setSkipDurationSecAt1x(value: Int) {
        viewModelScope.launch { settings.setSkipDurationSecAt1x(value) }
    }

    fun loadTitleCleanupPreview(onResult: (Result<List<TitleCleanup.Change>>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.planTitleCleanup() } }
            onResult(result)
        }
    }

    fun applyTitleCleanup(
        change: TitleCleanup.Change,
        onResult: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repo.applyTitleCleanup(change) }
            onResult(result)
        }
    }

    fun loadRecentDownloads(onResult: (List<LocalMediaImport.Candidate>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            onResult(LocalMediaImport.scanRecentDownloads())
        }
    }

    fun importRecentDownloads(
        candidates: List<LocalMediaImport.Candidate>,
        saveTarget: DownloadSaveTarget,
        onResult: (Result<LocalMediaImport.ImportResult>) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                repo.importFromDownloads(candidates, saveTarget)
            }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    /**
     * After DB migration 13→14, probe on-disk video resolution with a
     * snackbar showing how many files will be scanned.
     */
    fun runResolutionBackfillIfNeeded(showMessage: suspend (String) -> Unit) {
        viewModelScope.launch {
            if (!settings.consumeResolutionBackfillPending()) return@launch
            val count = withContext(Dispatchers.IO) {
                repo.countScannableVideosNeedingResolutionProbe()
            }
            if (count <= 0) return@launch
            val app = getApplication<Application>()
            showMessage(app.getString(R.string.resolution_backfill_scanning, count))
            val updated = withContext(Dispatchers.IO) {
                repo.backfillVideoResolutions()
            }
            if (updated > 0) {
                showMessage(app.getString(R.string.resolution_backfill_done, updated))
            }
        }
    }

    fun forceUpdateYoutubeDL(onResult: (Result<String?>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                YoutubeDL.getInstance().updateYoutubeDL(
                    getApplication(),
                    YoutubeDL.UpdateChannel.NIGHTLY
                )
                YoutubeDL.getInstance().version(getApplication())
            }
            onResult(result)
        }
    }

    /**
     * One-shot GitHub Releases check on cold start — returns the remote version
     * name when a newer build exists, or null when up to date or the check fails.
     * Marks [launchUpdatePromptHandled] only after the check finishes so a
     * cancelled UI coroutine does not suppress future prompts.
     */
    fun checkLaunchUpdateAvailable(onResult: (String?) -> Unit) {
        if (_launchUpdatePromptHandled.value) return
        viewModelScope.launch(Dispatchers.IO) {
            val result = try {
                val local = AppUpdate.installedVersionCode(getApplication())
                val release = AppUpdate.fetchLatestRelease()
                if (release.versionCode > local) release.versionName else null
            } catch (_: Exception) {
                null
            }
            _launchUpdatePromptHandled.value = true
            withContext(Dispatchers.Main.immediate) { onResult(result) }
        }
    }

    private val _appUpdateState = MutableStateFlow<AppUpdateUiState?>(null)
    /** Live app-update progress; survives navigation and rotation. Null when idle. */
    val appUpdateState: StateFlow<AppUpdateUiState?> = _appUpdateState.asStateFlow()

    private val _launchUpdatePromptHandled = MutableStateFlow(false)

    fun clearAppUpdateState() {
        _appUpdateState.value = null
    }

    /**
     * Checks GitHub Releases, downloads a newer APK when available, and
     * publishes [appUpdateState] until the Activity handles a terminal
     * state and calls [clearAppUpdateState].
     */
    fun startAppUpdateDownload() {
        val current = _appUpdateState.value
        if (current is AppUpdateUiState.Checking || current is AppUpdateUiState.Downloading) {
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _appUpdateState.value = AppUpdateUiState.Checking
            try {
                val local = AppUpdate.installedVersionCode(getApplication())
                val release = AppUpdate.fetchLatestRelease()
                if (release.versionCode <= local) {
                    AppUpdate.clearUpdateCache(getApplication())
                    _appUpdateState.value = AppUpdateUiState.UpToDate(release.versionName)
                    return@launch
                }
                _appUpdateState.value = AppUpdateUiState.Downloading(null)
                val apk = AppUpdate.resolveApkForUpdate(getApplication(), release) { frac ->
                    _appUpdateState.value = AppUpdateUiState.Downloading(frac)
                }
                _appUpdateState.value = AppUpdateUiState.ReadyToInstall(apk, release.versionName)
            } catch (e: Exception) {
                AppUpdate.clearUpdateCache(getApplication())
                _appUpdateState.value = AppUpdateUiState.Failed(e.message ?: e.toString())
            }
        }
    }

    suspend fun byId(id: Long): Video? = repo.getById(id)

    private fun oversizedVideosFrom(
        videos: List<Video>,
        limitPx: Int,
    ): List<OversizedVideoEntry> {
        if (limitPx <= 0) return emptyList()
        val rootPath = MoviesDir.root(getApplication()).absolutePath
        return videos
            .filter { video ->
                !MoviesDir.isPrivatePath(rootPath, video.filePath) &&
                    !video.isAudioOnly &&
                    video.downloadStatus == DownloadStatus.COMPLETE &&
                    MaxVideoHeight.exceedsLimit(
                        video.videoWidthPx,
                        video.videoHeightPx,
                        limitPx,
                    )
            }
            .sortedByDescending {
                MaxVideoHeight.shortestSidePx(it.videoWidthPx, it.videoHeightPx)
            }
            .map { video ->
                OversizedVideoEntry(
                    title = video.displayTitle,
                    widthPx = video.videoWidthPx,
                    heightPx = video.videoHeightPx,
                )
            }
    }
}
