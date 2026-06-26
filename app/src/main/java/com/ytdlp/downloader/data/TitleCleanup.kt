package com.ytdlp.downloader.data

import java.io.File

/**
 * Strips a library folder name from video titles when the folder name is a
 * case-insensitive prefix of the title (e.g. folder "Sophia the first" and
 * title "Sophia the first - Song name" → "Song name").
 */
object TitleCleanup {

    data class Change(
        val videoId: Long,
        val folderName: String,
        val oldTitle: String,
        val newTitle: String,
        /** True when the target filename already exists or another planned rename collides. */
        val hasConflict: Boolean = false,
    )

    data class ApplyResult(
        val applied: Int,
        val skipped: Int,
        val failures: List<String>,
    )

    private val LEADING_SEPARATORS = Regex("""^[\s\-–—:]+""")

    /**
     * Returns a cleaned title when [folderName] is a prefix of [title], or
     * null when no change is needed.
     */
    fun stripFolderPrefix(title: String, folderName: String): String? {
        val folder = folderName.trim()
        if (folder.isEmpty()) return null
        val source = title.trim()
        if (source.isEmpty()) return null
        if (!source.startsWith(folder, ignoreCase = true)) return null

        val remainder = source.substring(folder.length)
            .replaceFirst(LEADING_SEPARATORS, "")
            .trim()
        if (remainder.isEmpty() || remainder == source) return null
        return remainder
    }

    fun planChanges(videos: List<Video>, rootPath: String): List<Change> {
        val changes = mutableListOf<Change>()

        for (video in videos) {
            if (video.filePath.isBlank()) continue
            if (video.downloadStatus != DownloadStatus.COMPLETE) continue
            if (MoviesDir.isPrivatePath(rootPath, video.filePath)) continue

            val parent = File(video.filePath).parentFile ?: continue
            if (parent.absolutePath == rootPath) continue

            val folderName = parent.name
            val newTitle = stripFolderPrefix(video.title, folderName) ?: continue
            val newBase = VideoRepository.sanitizeFileBaseName(newTitle)
            if (newBase.isEmpty()) continue

            val currentFile = File(video.filePath)
            val ext = currentFile.extension
            val targetName = "$newBase.$ext"
            val targetExists = currentFile.parentFile?.let { parent ->
                File(parent, targetName).exists() && targetName != currentFile.name
            } == true

            changes.add(
                Change(
                    videoId = video.id,
                    folderName = folderName,
                    oldTitle = video.title,
                    newTitle = newTitle,
                    hasConflict = targetExists,
                ),
            )
        }

        markDuplicateTargetConflicts(changes)

        return changes.sortedWith(
            compareBy(String.CASE_INSENSITIVE_ORDER, Change::folderName)
                .thenBy(String.CASE_INSENSITIVE_ORDER, Change::oldTitle),
        )
    }

    private fun markDuplicateTargetConflicts(changes: MutableList<Change>) {
        val byFolderAndTitle = changes.groupBy {
            "${it.folderName.lowercase()}|${it.newTitle.lowercase()}"
        }
        for ((_, group) in byFolderAndTitle) {
            if (group.size <= 1) continue
            for (i in changes.indices) {
                val c = changes[i]
                if (group.any { it.videoId == c.videoId }) {
                    changes[i] = c.copy(hasConflict = true)
                }
            }
        }
    }
}
