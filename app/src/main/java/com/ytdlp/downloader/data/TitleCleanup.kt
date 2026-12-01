package com.ytdlp.downloader.data

import java.io.File

/** Plans title cleanup and makes media filenames match the resulting titles. */
object TitleCleanup {

    data class Change(
        val videoId: Long,
        val folderPath: String,
        val oldTitle: String,
        val newTitle: String,
        val oldFilePath: String,
        val newBaseName: String,
    ) {
        val oldFilename: String get() = File(oldFilePath).name
        val newFilename: String
            get() = newBaseName + oldFilename.removePrefix(File(oldFilePath).nameWithoutExtension)
    }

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

        val suffix = source.substring(folder.length)
        val separator = LEADING_SEPARATORS.find(suffix) ?: return null
        return suffix.drop(separator.value.length).trim().ifEmpty { null }
    }

    fun planChanges(videos: List<Video>, rootPath: String): List<Change> {
        val root = File(rootPath).absoluteFile.normalize()
        val videosByFolder = videos.asSequence()
            .filter { it.downloadStatus == DownloadStatus.COMPLETE && it.filePath.isNotBlank() }
            .groupBy { File(it.filePath).absoluteFile.normalize().parentFile }
        val changes = mutableListOf<Change>()

        for ((folder, entries) in videosByFolder) {
            if (folder == null || !folder.startsWith(root)) continue
            val availableEntries = entries.filter { File(it.filePath).isFile }
            if (availableEntries.isEmpty()) continue
            val folderPath = folder.relativeTo(root).invariantSeparatorsPath
            val existingNames = (folder.list().orEmpty().toSet() + availableEntries.map { File(it.filePath).name })
                .groupBy { it.substringBefore('.').lowercase() }
            val proposedBases = mutableSetOf<String>()
            for (video in availableEntries.sortedBy { it.id }) {
                val file = File(video.filePath)
                val thumbnailName = video.thumbnailPath?.let(::File)
                    ?.takeIf { it.absoluteFile.normalize().parentFile == folder }?.name
                val newTitle = if (folder == root) video.title else {
                    stripFolderPrefix(video.title, folder.name) ?: video.title
                }
                val newBase = downloadFileBaseName(newTitle) { candidate ->
                    candidate in proposedBases || existingNames[candidate].orEmpty().any { name ->
                        name != file.name && name != thumbnailName
                    }
                }
                if (newTitle == video.title && newBase == file.nameWithoutExtension) continue
                proposedBases.add(newBase.lowercase())
                changes.add(Change(video.id, folderPath, video.title, newTitle, video.filePath, newBase))
            }
        }

        return changes.sortedWith(
            compareBy(String.CASE_INSENSITIVE_ORDER, Change::folderPath)
                .thenBy(String.CASE_INSENSITIVE_ORDER, Change::oldTitle)
                .thenBy(Change::videoId),
        )
    }
}
