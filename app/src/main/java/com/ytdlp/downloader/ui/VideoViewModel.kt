package com.ytdlp.downloader.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ytdlp.downloader.App
import com.ytdlp.downloader.DownloadProgress
import com.ytdlp.downloader.data.SettingsRepository
import com.ytdlp.downloader.data.StorageStats
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.data.VideoQuality
import com.ytdlp.downloader.data.VideoRepository
import com.ytdlp.downloader.service.DownloadService
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class StorageState(
    val totalUsedBytes: Long,
    val cacheLimitBytes: Long,
    val freeDiskBytes: Long,
) {
    val overLimit: Boolean get() = cacheLimitBytes in 1..totalUsedBytes
    val notEnoughDisk: Boolean get() = freeDiskBytes in 0..cacheLimitBytes
}

class VideoViewModel(app: Application) : AndroidViewModel(app) {

    private val typedApp: App = app as App
    private val repo: VideoRepository = typedApp.repository
    private val settings: SettingsRepository = typedApp.settings

    val videos: StateFlow<List<Video>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Id of the video currently bound to the playback service, or null if
     * nothing is playing. The history list reads this to draw a bold border
     * around the row, and PlayerScreen sets/clears it as it binds/unbinds.
     */
    private val _nowPlayingId = MutableStateFlow<Long?>(null)
    val nowPlayingId: StateFlow<Long?> = _nowPlayingId.asStateFlow()

    val activeDownloads: StateFlow<Map<Long, DownloadProgress>> = typedApp.activeDownloads

    val ytDlpVersion: StateFlow<String?> = typedApp.ytDlpVersion

    val cacheSizeBytes: StateFlow<Long> = settings.cacheSizeBytes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000),
            SettingsRepository.DEFAULT_CACHE_SIZE_BYTES)

    val videoQuality: StateFlow<VideoQuality> = settings.videoQuality
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000),
            SettingsRepository.DEFAULT_VIDEO_QUALITY)

    /** Polled every few seconds — `StatFs` isn't a free op, this is plenty. */
    private val freeDiskFlow: Flow<Long> = flow {
        while (true) {
            emit(StorageStats.freeBytesForDownloads(getApplication()))
            delay(2_000)
        }
    }

    private val totalUsedFlow: Flow<Long> = videos.map { list ->
        list.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    }

    val storage: StateFlow<StorageState> =
        combineThree(totalUsedFlow, cacheSizeBytes, freeDiskFlow) { used, limit, free ->
            StorageState(used, limit, free)
        }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000),
            // Use Long.MAX_VALUE for the free-disk bootstrap value so the
            // "low disk" banner doesn't flash on first frame before StatFs
            // has actually been queried.
            StorageState(0, SettingsRepository.DEFAULT_CACHE_SIZE_BYTES, Long.MAX_VALUE)
        )

    fun delete(video: Video) {
        viewModelScope.launch { repo.deleteWithFiles(video) }
    }

    /** Mark [id] as the currently-playing video (or null when playback stops). */
    fun setNowPlaying(id: Long?) {
        _nowPlayingId.value = id
    }

    /**
     * Persist the latest playback position so we can resume from there next
     * time the same video is opened. Cheap targeted update — does not
     * rewrite the whole row.
     */
    fun saveLastPosition(videoId: Long, positionMs: Long) {
        viewModelScope.launch { repo.setLastPosition(videoId, positionMs) }
    }

    /**
     * Move [video] one slot up (towards the top of the history list) by
     * swapping its [Video.manualOrder] with the row immediately above it
     * in the *current* sorted view. No-op if it's already at the top or
     * the list hasn't loaded yet.
     *
     * Since `manualOrder` defaults to `createdAt` (ms precision), distinct
     * rows essentially never share a value, so a plain swap is sufficient.
     * If a tie ever does occur we bump `video`'s order by one so the user
     * still sees the row move.
     */
    fun moveUp(video: Video) {
        viewModelScope.launch {
            val list = videos.value
            val idx = list.indexOfFirst { it.id == video.id }
            if (idx <= 0) return@launch
            val above = list[idx - 1]
            val newVideoOrder: Long
            val newAboveOrder: Long
            if (above.manualOrder != video.manualOrder) {
                newVideoOrder = above.manualOrder
                newAboveOrder = video.manualOrder
            } else {
                // Tie — keep `above`'s order, push `video` one tick higher.
                newVideoOrder = video.manualOrder + 1
                newAboveOrder = above.manualOrder
            }
            repo.setManualOrder(video.id, newVideoOrder)
            repo.setManualOrder(above.id, newAboveOrder)
        }
    }

    /** Mirror of [moveUp] — swap with the row immediately below. */
    fun moveDown(video: Video) {
        viewModelScope.launch {
            val list = videos.value
            val idx = list.indexOfFirst { it.id == video.id }
            if (idx < 0 || idx >= list.lastIndex) return@launch
            val below = list[idx + 1]
            val newVideoOrder: Long
            val newBelowOrder: Long
            if (below.manualOrder != video.manualOrder) {
                newVideoOrder = below.manualOrder
                newBelowOrder = video.manualOrder
            } else {
                newVideoOrder = video.manualOrder - 1
                newBelowOrder = below.manualOrder
            }
            repo.setManualOrder(video.id, newVideoOrder)
            repo.setManualOrder(below.id, newBelowOrder)
        }
    }

    /**
     * Updates only the human-readable [Video.title]. Trimmed; no-op if the
     * new value is blank or unchanged. The change is picked up by the
     * persister observer and lands in the JSON manifest within ~2s, so it
     * survives a reinstall just like a real download.
     */
    fun rename(video: Video, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty() || cleaned == video.title) return
        viewModelScope.launch { repo.update(video.copy(title = cleaned)) }
    }

    fun retry(video: Video) {
        DownloadService.start(getApplication(), video.sourceUrl, video.id)
    }

    fun cancel(video: Video) {
        // Send SIGTERM; the service's catch block tears down the row + files.
        viewModelScope.launch(Dispatchers.IO) {
            DownloadService.cancel(video.id)
        }
    }

    fun setCacheSize(bytes: Long) {
        viewModelScope.launch { settings.setCacheSizeBytes(bytes) }
    }

    fun setVideoQuality(quality: VideoQuality) {
        viewModelScope.launch { settings.setVideoQuality(quality) }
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

    suspend fun byId(id: Long): Video? = repo.getById(id)
}

private fun <A, B, C, R> combineThree(
    a: Flow<A>, b: Flow<B>, c: Flow<C>,
    transform: (A, B, C) -> R,
): Flow<R> = kotlinx.coroutines.flow.combine(a, b, c, transform)
