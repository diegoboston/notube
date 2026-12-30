package com.ytdlp.downloader.service

import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video

/**
 * Folder- and privacy-scoped manual-order queue for in-app skip, autoplay,
 * and validating [PlaybackHub.autoplayEvents] transitions.
 */
internal object PlaybackQueue {

    fun queueFor(anchorId: Long?, library: List<Video>, rootPath: String): List<Video> {
        val anchor = anchorId?.let { id -> library.find { it.id == id } }
        val isPrivate = anchor?.let { MoviesDir.isPrivatePath(rootPath, it.filePath) } ?: false
        val folderScope = anchor?.let { MoviesDir.folderScopePath(rootPath, it.filePath) }
            ?: rootPath
        return library.filter { video ->
            MoviesDir.isPrivatePath(rootPath, video.filePath) == isPrivate &&
                MoviesDir.folderScopePath(rootPath, video.filePath) == folderScope
        }
    }

    fun nextOf(currentId: Long?, library: List<Video>, rootPath: String): Video? {
        val queue = queueFor(currentId, library, rootPath)
        if (queue.isEmpty()) return null
        if (currentId == null) return queue.firstOrNull()
        val idx = queue.indexOfFirst { it.id == currentId }
        return if (idx < 0) queue.firstOrNull() else queue.getOrNull(idx + 1)
    }

    fun prefetchUrl(
        currentId: Long?, library: List<Video>, rootPath: String, playing: Boolean, looping: Boolean,
    ): String? {
        if (!playing || looping || currentId == null) return null
        if (library.none { it.id == currentId && it.playOnly }) return null
        return nextOf(currentId, library, rootPath)?.takeIf { it.playOnly }?.sourceUrl
    }

    fun previousOf(currentId: Long?, library: List<Video>, rootPath: String): Video? {
        val queue = queueFor(currentId, library, rootPath)
        if (queue.isEmpty()) return null
        if (currentId == null) return null
        val idx = queue.indexOfFirst { it.id == currentId }
        return if (idx <= 0) null else queue.getOrNull(idx - 1)
    }
}
