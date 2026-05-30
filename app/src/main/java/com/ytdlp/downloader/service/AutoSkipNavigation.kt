package com.ytdlp.downloader.service

import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video

/** Public-only skip helpers for Android Auto external controls. */
internal object AutoSkipNavigation {

    fun nextPublicInManualOrder(currentId: Long?, full: List<Video>, rootPath: String): Video? {
        val public = full.filter { !MoviesDir.isPrivatePath(rootPath, it.filePath) }
        if (public.isEmpty()) return null
        if (currentId == null) return public.firstOrNull()
        val pubIdx = public.indexOfFirst { it.id == currentId }
        if (pubIdx >= 0) return public.getOrNull(pubIdx + 1)
        val fullIdx = full.indexOfFirst { it.id == currentId }
        if (fullIdx < 0) return public.firstOrNull()
        return full.drop(fullIdx + 1).firstOrNull { !MoviesDir.isPrivatePath(rootPath, it.filePath) }
    }

    fun previousPublicInManualOrder(currentId: Long?, full: List<Video>, rootPath: String): Video? {
        val public = full.filter { !MoviesDir.isPrivatePath(rootPath, it.filePath) }
        if (currentId == null) return null
        val pubIdx = public.indexOfFirst { it.id == currentId }
        if (pubIdx > 0) return public[pubIdx - 1]
        val fullIdx = full.indexOfFirst { it.id == currentId }
        if (fullIdx <= 0) return null
        return full.take(fullIdx).lastOrNull { !MoviesDir.isPrivatePath(rootPath, it.filePath) }
    }
}
