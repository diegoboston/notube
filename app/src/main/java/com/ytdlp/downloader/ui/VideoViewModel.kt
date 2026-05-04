package com.ytdlp.downloader.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ytdlp.downloader.App
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.data.VideoRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VideoViewModel(app: Application) : AndroidViewModel(app) {

    private val repo: VideoRepository = (app as App).repository

    val videos: StateFlow<List<Video>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun delete(video: Video) {
        viewModelScope.launch { repo.deleteWithFiles(video) }
    }

    suspend fun byId(id: Long): Video? = repo.getById(id)
}
