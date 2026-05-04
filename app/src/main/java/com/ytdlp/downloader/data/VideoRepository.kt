package com.ytdlp.downloader.data

import kotlinx.coroutines.flow.Flow
import java.io.File

class VideoRepository(private val dao: VideoDao) {

    fun observeAll(): Flow<List<Video>> = dao.observeAll()

    suspend fun getById(id: Long): Video? = dao.getById(id)

    suspend fun findBySourceUrl(url: String): Video? = dao.findBySourceUrl(url)

    suspend fun insert(video: Video): Long = dao.upsert(video)

    suspend fun update(video: Video) = dao.update(video)

    /** Removes the database row AND deletes the underlying media files from disk. */
    suspend fun deleteWithFiles(video: Video) {
        if (video.filePath.isNotBlank()) {
            runCatching { File(video.filePath).delete() }
        }
        video.thumbnailPath?.let { runCatching { File(it).delete() } }
        dao.deleteById(video.id)
    }
}
