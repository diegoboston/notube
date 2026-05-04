package com.ytdlp.downloader.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ytdlp.downloader.App
import com.ytdlp.downloader.DownloadProgress
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.data.VideoRepository
import com.ytdlp.downloader.service.DownloadService
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VideoViewModel(app: Application) : AndroidViewModel(app) {

    private val typedApp: App = app as App
    private val repo: VideoRepository = typedApp.repository

    val videos: StateFlow<List<Video>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeDownloads: StateFlow<Map<Long, DownloadProgress>> = typedApp.activeDownloads

    val ytDlpVersion: StateFlow<String?> = typedApp.ytDlpVersion

    fun delete(video: Video) {
        viewModelScope.launch { repo.deleteWithFiles(video) }
    }

    fun retry(video: Video) {
        DownloadService.start(getApplication(), video.sourceUrl, video.id)
    }

    /** Manually pull the latest yt-dlp nightly. Useful when YouTube breaks. */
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
