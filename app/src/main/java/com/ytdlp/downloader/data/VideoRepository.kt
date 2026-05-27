package com.ytdlp.downloader.data

import kotlinx.coroutines.flow.Flow
import java.io.File

class VideoRepository(private val dao: VideoDao) {

    fun observeAll(): Flow<List<Video>> = dao.observeAll()

    suspend fun getById(id: Long): Video? = dao.getById(id)

    suspend fun findBySourceUrl(url: String): Video? = dao.findBySourceUrl(url)

    suspend fun insert(video: Video): Long = dao.upsert(video)

    suspend fun update(video: Video) = dao.update(video)

    /** Lightweight position-only update — avoids rewriting the whole row on every tick. */
    suspend fun setLastPosition(id: Long, positionMs: Long) =
        dao.setLastPosition(id, positionMs.coerceAtLeast(0L))

    /** Direct setter for the manual sort key; used by the up/down arrows. */
    suspend fun setManualOrder(id: Long, manualOrder: Long) =
        dao.setManualOrder(id, manualOrder)

    suspend fun setPrivate(id: Long, isPrivate: Boolean) {
        val video = dao.getById(id) ?: return
        if (video.isPrivate == isPrivate) return
        dao.update(video.copy(isPrivate = isPrivate))
    }

    suspend fun setCollapsed(id: Long, isCollapsed: Boolean) {
        val video = dao.getById(id) ?: return
        if (video.isCollapsed == isCollapsed) return
        dao.update(video.copy(isCollapsed = isCollapsed))
    }

    /**
     * Updates display [Video.title] and/or renames the media + thumbnail
     * files on disk. [newBaseName] is the filename without extension; when
     * blank or unchanged, files are left as-is.
     */
    suspend fun renameVideo(
        video: Video,
        newTitle: String,
        newBaseName: String,
    ): Result<Video> = runCatching {
        var updated = video
        val cleanedTitle = newTitle.trim()
        require(cleanedTitle.isNotEmpty()) { "Title cannot be empty" }

        if (cleanedTitle != video.title) {
            updated = updated.copy(title = cleanedTitle)
        }

        val currentFile = File(video.filePath)
        require(currentFile.exists()) { "Video file is missing on disk" }
        val currentBase = currentFile.nameWithoutExtension
        val cleanedBase = sanitizeFileBaseName(newBaseName.trim())
        require(cleanedBase.isNotEmpty()) { "Filename cannot be empty" }

        if (cleanedBase != currentBase) {
            val dir = currentFile.parentFile
                ?: throw IllegalStateException("Video file has no parent directory")
            val ext = currentFile.extension
            val targetFile = File(dir, "$cleanedBase.$ext")
            require(!targetFile.exists()) { "A file named ${targetFile.name} already exists" }
            check(currentFile.renameTo(targetFile)) { "Could not rename video file" }

            var newThumbPath: String? = video.thumbnailPath
            video.thumbnailPath?.let { thumbPath ->
                val thumbFile = File(thumbPath)
                if (thumbFile.exists()) {
                    val thumbExt = thumbFile.extension
                    val targetThumb = File(dir, "$cleanedBase.$thumbExt")
                    if (thumbFile.renameTo(targetThumb)) {
                        newThumbPath = targetThumb.absolutePath
                    }
                }
            }

            updated = updated.copy(
                filePath = targetFile.absolutePath,
                thumbnailPath = newThumbPath,
                sizeBytes = targetFile.length().coerceAtLeast(0L),
            )
        }

        if (updated != video) dao.update(updated)
        updated
    }

    /** Removes the database row AND deletes the underlying media files from disk. */
    suspend fun deleteWithFiles(video: Video) {
        if (video.filePath.isNotBlank()) {
            runCatching { File(video.filePath).delete() }
        }
        video.thumbnailPath?.let { runCatching { File(it).delete() } }
        dao.deleteById(video.id)
    }

    companion object {
        private val INVALID_FILENAME_CHARS = Regex("""[/\\:*?"<>|]""")

        fun sanitizeFileBaseName(raw: String): String =
            raw.replace(INVALID_FILENAME_CHARS, "_").trim()
    }
}
