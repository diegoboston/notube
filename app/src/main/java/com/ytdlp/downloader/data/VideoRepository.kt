package com.ytdlp.downloader.data

import android.content.Context
import androidx.room.withTransaction
import android.graphics.Bitmap
import com.ytdlp.downloader.service.PlaybackPitch
import com.ytdlp.downloader.util.MediaProbe
import com.ytdlp.downloader.util.parseDescriptionBookmarks
import java.io.FileOutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.File

class VideoRepository(
    private val context: Context,
    private val dao: VideoDao,
    private val bookmarkDao: BookmarkDao,
) {

    private val rootPath: String
        get() = MoviesDir.root(context).absolutePath

    suspend fun refreshDescription(video: Video, description: String) =
        AppDatabase.get(context).withTransaction {
            val current = dao.getById(video.id) ?: return@withTransaction false
            if (dao.refreshDescription(video.id, video.sourceUrl, description) != 1) {
                return@withTransaction false
            }
            val changes = descriptionBookmarkChanges(
                current.description.orEmpty(), description, current.durationSec,
                bookmarkDao.observeByVideoId(video.id).first(),
            )
            changes.remove.forEach { bookmarkDao.deleteById(it.id) }
            val now = System.currentTimeMillis()
            bookmarkDao.insertAll(changes.add.mapIndexed { index, mark ->
                Bookmark(videoId = video.id, positionMs = mark.positionMs,
                    label = mark.label, createdAt = now + index)
            })
            true
        }

    suspend fun upgradeVideo(video: Video, file: java.io.File, resolution: Pair<Int, Int>) =
        dao.upgradeVideo(video.id, video.filePath, file.absolutePath, file.length(), resolution.first, resolution.second) == 1

    fun observeAll(): Flow<List<Video>> = dao.observeAll()

    fun observeAllBookmarks(): Flow<List<Bookmark>> = bookmarkDao.observeAll()

    fun observeBookmarks(videoId: Long): Flow<List<Bookmark>> =
        bookmarkDao.observeByVideoId(videoId)

    suspend fun countBookmarks(videoId: Long): Int = bookmarkDao.countByVideoId(videoId)

    suspend fun findStartBookmark(videoId: Long): Bookmark? =
        bookmarkDao.findByVideoIdAndLabel(videoId, Bookmark.START_LABEL)

    suspend fun findEndBookmark(videoId: Long): Bookmark? =
        bookmarkDao.findByVideoIdAndLabel(videoId, Bookmark.END_LABEL)

    suspend fun addBookmark(bookmark: Bookmark): Long = bookmarkDao.insert(bookmark)

    /**
     * Saves description timestamp lines as bookmarks for a video that has
     * none yet. A retry of a video that already has bookmarks does nothing,
     * so hand-edited markers are kept. Returns how many rows were inserted.
     */
    suspend fun addBookmarksFromDescription(
        videoId: Long,
        description: String?,
        durationSec: Long,
    ): Int {
        val text = description?.trim().orEmpty()
        if (text.isEmpty() || videoId == 0L) return 0
        if (bookmarkDao.countByVideoId(videoId) > 0) return 0
        val maxDurationMs = if (durationSec > 0L) durationSec * 1000L else Long.MAX_VALUE
        val parsed = parseDescriptionBookmarks(text, maxDurationMs)
        if (parsed.isEmpty()) return 0
        val now = System.currentTimeMillis()
        bookmarkDao.insertAll(
            parsed.mapIndexed { index, mark ->
                Bookmark(
                    videoId = videoId,
                    positionMs = mark.positionMs,
                    label = mark.label,
                    createdAt = now + index,
                )
            },
        )
        return parsed.size
    }

    suspend fun updateBookmark(bookmark: Bookmark) = bookmarkDao.update(bookmark)

    suspend fun deleteBookmark(id: Long) = bookmarkDao.deleteById(id)

    suspend fun getById(id: Long): Video? = dao.getById(id)

    suspend fun findBySourceUrl(url: String): Video? = dao.findBySourceUrl(url)

    suspend fun insert(video: Video): Long = dao.upsert(video)

    suspend fun update(video: Video) = dao.update(video)

    suspend fun countScannableVideosNeedingResolutionProbe(): Int =
        VideoResolutionBackfill.scannableVideos(dao.listVideosNeedingResolutionProbe()).size

    /**
     * Fills in [Video.durationSec] when it is still zero — e.g. legacy rows or
     * downloads where yt-dlp did not report a duration. [durationSecHint] is
     * used when the player has already measured the track (seconds).
     */
    suspend fun backfillDurationIfMissing(videoId: Long, durationSecHint: Long = 0L): Boolean {
        val video = dao.getById(videoId) ?: return false
        if (video.durationSec > 0L) return false
        if (video.filePath.isBlank()) return false
        val durationSec = durationSecHint.takeIf { it > 0L }
            ?: MediaProbe.durationSeconds(video.filePath)
        if (durationSec <= 0L) return false
        dao.update(video.copy(durationSec = durationSec))
        return true
    }

    suspend fun backfillVideoResolutions(): Int {
        val pending = dao.listVideosNeedingResolutionProbe()
        var updated = 0
        for (video in VideoResolutionBackfill.scannableVideos(pending)) {
            val patched = VideoResolutionBackfill.backfillVideo(video) ?: continue
            dao.update(patched)
            updated++
        }
        return updated
    }

    /** Lightweight position-only update — avoids rewriting the whole row on every tick. */
    suspend fun setLastPosition(id: Long, positionMs: Long) =
        dao.setLastPosition(id, positionMs.coerceAtLeast(0L))

    /** Direct setter for the manual sort key; used by the up/down arrows. */
    suspend fun setManualOrder(id: Long, manualOrder: Long) =
        dao.setManualOrder(id, manualOrder)

    suspend fun setTransposeSemitones(id: Long, semitones: Int) =
        dao.setTransposeSemitones(
            id,
            semitones.coerceIn(PlaybackPitch.MIN_SEMITONES, PlaybackPitch.MAX_SEMITONES),
        )

    /** Moves the video into or out of `NoTube/private/` on disk. */
    suspend fun setPrivate(id: Long, makePrivate: Boolean) {
        val video = dao.getById(id) ?: return
        val currentlyPrivate = MoviesDir.isPrivatePath(rootPath, video.filePath)
        if (currentlyPrivate == makePrivate) return
        if (video.filePath.isBlank()) return
        val targetDir = if (makePrivate) {
            MoviesDir.privateDir(context)
        } else {
            MoviesDir.root(context)
        }
        moveToDirectory(video, targetDir).getOrThrow()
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
        if (newTitle != video.title) {
            val cleanedTitle = newTitle.trim()
            require(cleanedTitle.isNotEmpty()) { "Title cannot be empty" }
            updated = updated.copy(title = cleanedTitle)
        }

        val currentFile = File(video.filePath)
        val currentBase = currentFile.nameWithoutExtension
        if (newBaseName.isBlank() || newBaseName == currentBase || newBaseName.trim() == currentBase) {
            if (updated != video) dao.update(updated)
            return@runCatching updated
        }

        val thumbFile = video.thumbnailPath?.let(::File)
        val ext = currentFile.extension
        val cleanedBase = fitMediaFileBaseName(
            sanitizeFileBaseName(newBaseName),
            ext,
            thumbFile?.extension.orEmpty(),
            "jpg",
        )
        require(cleanedBase.isNotEmpty()) { "Filename cannot be empty" }
        if (cleanedBase != currentBase) {
            require(currentFile.exists()) { "Video file is missing on disk" }
            val dir = currentFile.parentFile
                ?: throw IllegalStateException("Video file has no parent directory")
            val targetFile = File(dir, if (ext.isEmpty()) cleanedBase else "$cleanedBase.$ext")
            require(!targetFile.exists()) { "A file named ${targetFile.name} already exists" }
            check(currentFile.renameTo(targetFile)) { "Could not rename video file" }

            var newThumbPath: String? = video.thumbnailPath
            if (thumbFile != null && thumbFile.exists()) {
                val thumbExt = thumbFile.extension
                val thumbName = if (thumbExt.isEmpty()) cleanedBase else "$cleanedBase.$thumbExt"
                val targetThumb = File(dir, thumbName)
                if (!targetThumb.exists() && thumbFile.renameTo(targetThumb)) {
                    newThumbPath = targetThumb.absolutePath
                }
            }

            updated = updated.copy(
                filePath = targetFile.absolutePath,
                thumbnailPath = newThumbPath,
                sizeBytes = targetFile.length().coerceAtLeast(0L),
            )
        }

        try {
            if (updated != video) dao.update(updated)
        } catch (error: Exception) {
            if (updated.filePath != video.filePath) File(updated.filePath).renameTo(currentFile)
            if (thumbFile != null && updated.thumbnailPath != video.thumbnailPath) {
                updated.thumbnailPath?.let { File(it).renameTo(thumbFile) }
            }
            throw error
        }
        updated
    }

    /**
     * Replaces the on-disk thumbnail for [video] with [frame] (JPEG next to
     * the media file, matching yt-dlp's `{base}.jpg` layout) and updates
     * the Room row.
     */
    suspend fun updateThumbnail(video: Video, frame: Bitmap): Result<Video> = runCatching {
        val mediaFile = File(video.filePath)
        require(mediaFile.exists()) { "Video file is missing on disk" }
        val dir = mediaFile.parentFile
            ?: throw IllegalStateException("Video file has no parent directory")
        val thumbFile = File(dir, "${mediaFile.nameWithoutExtension}.jpg")

        FileOutputStream(thumbFile).use { out ->
            check(frame.compress(Bitmap.CompressFormat.JPEG, 90, out)) {
                "Could not write thumbnail image"
            }
        }

        val oldPath = video.thumbnailPath
        if (!oldPath.isNullOrBlank() && oldPath != thumbFile.absolutePath) {
            runCatching { File(oldPath).delete() }
        }

        val updated = video.copy(thumbnailPath = thumbFile.absolutePath)
        dao.update(updated)
        updated
    }

    /**
     * Moves the media + thumbnail into [targetDir] (must be the NoTube root
     * or an immediate subdirectory). Updates [Video.filePath] in Room.
     * Never deletes source files — only renames on disk, and rolls back the
     * media rename if the database update fails.
     */
    suspend fun moveToDirectory(video: Video, targetDir: File): Result<Video> = runCatching {
        val file = File(video.filePath)
        require(file.exists()) { "Video file is missing on disk" }
        val currentDir = file.parentFile
            ?: throw IllegalStateException("Video file has no parent directory")
        if (currentDir.absolutePath == targetDir.absolutePath) return@runCatching video

        val targetFile = File(targetDir, file.name)
        require(!targetFile.exists()) { "A file named ${targetFile.name} already exists in that folder" }
        check(file.renameTo(targetFile)) { "Could not move video file" }

        var newThumbPath: String? = video.thumbnailPath
        var movedThumb: File? = null
        video.thumbnailPath?.let { thumbPath ->
            val thumbFile = File(thumbPath)
            if (thumbFile.exists()) {
                val targetThumb = File(targetDir, thumbFile.name)
                if (thumbFile.renameTo(targetThumb)) {
                    newThumbPath = targetThumb.absolutePath
                    movedThumb = targetThumb
                }
            }
        }

        val updated = video.copy(
            filePath = targetFile.absolutePath,
            thumbnailPath = newThumbPath,
            sizeBytes = targetFile.length().coerceAtLeast(0L),
        )
        try {
            dao.update(updated)
        } catch (e: Exception) {
            targetFile.renameTo(file)
            movedThumb?.renameTo(File(video.thumbnailPath.orEmpty()))
            throw e
        }
        updated
    }

    /** Removes the database row AND deletes the underlying media files from disk. */
    suspend fun deleteWithFiles(video: Video) {
        if (!video.playOnly && video.filePath.isNotBlank()) {
            runCatching { File(video.filePath).delete() }
        }
        if (!video.playOnly) video.thumbnailPath?.let { runCatching { File(it).delete() } }
        dao.deleteById(video.id)
    }

    suspend fun planTitleCleanup(): List<TitleCleanup.Change> =
        TitleCleanup.planChanges(dao.listAll(), rootPath)

    suspend fun applyTitleCleanup(change: TitleCleanup.Change): Result<Unit> = runCatching {
        val video = dao.getById(change.videoId)
        check(
            video != null && video.downloadStatus == DownloadStatus.COMPLETE &&
                video.title == change.oldTitle && video.filePath == change.oldFilePath,
        ) { "This item changed since the review started. Scan again to see the latest version." }

        val file = File(video.filePath)
        check(file.isFile) { "Video file is missing on disk" }
        val thumbnail = video.thumbnailPath?.let(::File)
        val conflict = file.parentFile?.listFiles()?.any { sibling ->
            sibling != file && sibling != thumbnail &&
                sibling.name.substringBefore('.').equals(change.newBaseName, ignoreCase = true)
        } == true
        check(!conflict) { "The proposed filename is now in use. Scan again to choose an available name." }

        renameVideo(video, change.newTitle, change.newBaseName).getOrThrow()
    }

    /**
     * Import selected files from Downloads (moved) or WhatsApp statuses (copied).
     */
    suspend fun importFromDownloads(
        candidates: List<LocalMediaImport.Candidate>,
        saveTarget: DownloadSaveTarget,
    ): LocalMediaImport.ImportResult {
        val outDir = saveTarget.outputDir(context)
        outDir.mkdirs()
        if (saveTarget == DownloadSaveTarget.Unlisted) {
            MoviesDir.ensurePrivateDirReady(context)
        }
        var imported = 0
        var skipped = 0
        val failures = mutableListOf<String>()
        val knownPaths = dao.listAll().mapNotNullTo(HashSet()) { it.filePath.takeIf(String::isNotBlank) }

        for (candidate in candidates) {
            val source = candidate.file
            if (LocalMediaImport.candidateFromFile(source) == null) {
                skipped++
                continue
            }
            if (source.absolutePath in knownPaths) {
                skipped++
                continue
            }
            runCatching {
                if (candidate.copyOnly) {
                    val copied = LocalMediaImport.copyFileToDirectory(source, outDir)
                    insertImportedFile(
                        copied,
                        outDir,
                        candidate.displayName,
                        candidate.isAudio,
                        moveFromSource = false,
                    )
                } else {
                    insertImportedFile(
                        source,
                        outDir,
                        candidate.displayName,
                        candidate.isAudio,
                        moveFromSource = true,
                    )
                }
            }.fold(
                onSuccess = {
                    imported++
                    knownPaths.add(it.filePath)
                },
                onFailure = { err ->
                    failures.add("${candidate.displayName}: ${err.message ?: "import failed"}")
                },
            )
        }
        return LocalMediaImport.ImportResult(imported, skipped, failures)
    }

    /**
     * Copy a shared content [uri] into [saveTarget] and insert a library row.
     */
    suspend fun importSharedUri(
        uri: android.net.Uri,
        displayName: String,
        mimeType: String?,
        saveTarget: DownloadSaveTarget,
    ): Video {
        val outDir = saveTarget.outputDir(context)
        outDir.mkdirs()
        if (saveTarget == DownloadSaveTarget.Unlisted) {
            MoviesDir.ensurePrivateDirReady(context)
        }
        val ext = LocalMediaImport.extensionForName(displayName, mimeType)
            ?: throw IllegalArgumentException("Unsupported shared file type")
        require(LocalMediaImport.isSupportedExtension(ext)) { "Unsupported shared file type" }
        val baseName = displayName.substringBeforeLast('.').ifBlank { displayName }
        val sanitizedBase = sanitizeFileBaseName(baseName)
        require(sanitizedBase.isNotEmpty()) { "Invalid filename" }
        var targetName = "$sanitizedBase.$ext"
        var suffix = 1
        while (File(outDir, targetName).exists()) {
            targetName = "${sanitizedBase}_$suffix.$ext"
            suffix++
        }
        val dest = LocalMediaImport.copyUriToDirectory(context, uri, outDir, targetName)
        val isAudio = ext in MoviesDir.AUDIO_EXTS
        return insertImportedFile(dest, outDir, dest.nameWithoutExtension, isAudio, moveFromSource = false)
    }

    private suspend fun insertImportedFile(
        mediaFile: File,
        targetDir: File,
        title: String,
        isAudio: Boolean,
        moveFromSource: Boolean,
    ): Video {
        require(mediaFile.exists() && mediaFile.length() > 0L) { "Media file is missing or empty" }
        val sourceDir = mediaFile.parentFile
        val destFile = if (moveFromSource && sourceDir?.absolutePath != targetDir.absolutePath) {
            val target = File(targetDir, mediaFile.name)
            require(!target.exists()) { "A file named ${mediaFile.name} already exists in that folder" }
            check(mediaFile.renameTo(target)) { "Could not move file into library" }
            target
        } else {
            mediaFile
        }

        val baseName = destFile.nameWithoutExtension
        val thumb = MoviesDir.THUMB_EXTS
            .map { File(targetDir, "$baseName.$it") }
            .firstOrNull { it.exists() }

        val durationSec = MediaProbe.durationSeconds(destFile.absolutePath)
        val resolution = if (isAudio) null else MediaProbe.videoResolution(destFile.absolutePath)
        val video = Video(
            sourceUrl = "",
            title = title,
            uploader = null,
            durationSec = durationSec,
            filePath = destFile.absolutePath,
            thumbnailPath = thumb?.absolutePath,
            sizeBytes = destFile.length(),
            createdAt = System.currentTimeMillis(),
            status = DownloadStatus.COMPLETE.name,
            errorMessage = null,
            logs = null,
            isAudioOnly = isAudio,
            videoWidthPx = resolution?.first ?: 0,
            videoHeightPx = resolution?.second ?: 0,
        )
        val id = dao.upsert(video)
        return video.copy(id = id)
    }

    companion object {
        private val INVALID_FILENAME_CHARS = Regex("""[/\\:*?"<>|\p{Cc}]""")

        fun sanitizeFileBaseName(raw: String): String =
            raw.replace(INVALID_FILENAME_CHARS, "_").trim()
    }
}
