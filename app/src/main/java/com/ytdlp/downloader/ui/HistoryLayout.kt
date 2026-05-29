package com.ytdlp.downloader.ui

import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video

/** Stable LazyColumn key for a folder header row. */
fun folderRowKey(path: String): String = "f:$path"

/** Stable LazyColumn key for a video row. */
fun videoRowKey(id: Long): String = "v:$id"

fun parseRowKey(key: String): Pair<String, String?> = when {
    key.startsWith("f:") -> "folder" to key.removePrefix("f:")
    key.startsWith("v:") -> "video" to key.removePrefix("v:")
    else -> "unknown" to null
}

/** Virtual "Root" section — unfiled videos under [MoviesDir.root]. */
fun isRootFolder(path: String, rootPath: String): Boolean = path == rootPath

data class HistoryLayoutResult(
    val topLevelKeys: List<String>,
    val folderVideoIds: Map<String, List<Long>>,
    val videoFolderPath: Map<Long, String?>,
)

/**
 * Interprets the flat list after a drag so we can persist order and file
 * moves. The Root header ([rootPath]) resets the current folder to unfiled;
 * `null` in [HistoryLayoutResult.videoFolderPath] means the video lives at
 * the NoTube root.
 */
fun parseHistoryLayout(
    keys: List<String>,
    rootPath: String,
): HistoryLayoutResult {
    var currentFolder: String? = null
    val topLevel = mutableListOf<String>()
    val folderVideos = mutableMapOf<String, MutableList<Long>>()
    val videoParents = mutableMapOf<Long, String?>()

    for (key in keys) {
        val (kind, payload) = parseRowKey(key)
        when (kind) {
            "folder" -> {
                currentFolder = if (payload != null && isRootFolder(payload, rootPath)) {
                    null
                } else {
                    payload
                }
                if (!isRootFolder(payload.orEmpty(), rootPath)) {
                    topLevel.add(key)
                }
            }
            "video" -> {
                val id = payload?.toLongOrNull() ?: continue
                videoParents[id] = currentFolder
                if (currentFolder != null) {
                    folderVideos.getOrPut(currentFolder) { mutableListOf() }.add(id)
                } else {
                    topLevel.add(key)
                }
            }
        }
    }
    return HistoryLayoutResult(
        topLevelKeys = topLevel,
        folderVideoIds = folderVideos,
        videoFolderPath = videoParents,
    )
}

/**
 * Builds the visible history list: Root (unfiled videos) first, then user
 * folders in [manualOrder], with folder contents listed under expanded headers.
 */
fun buildHistoryRowKeys(
    videos: List<Video>,
    folders: List<LibraryFolder>,
    rootPath: String,
    rootCollapsed: Boolean = false,
): List<String> {
    val folderByPath = folders.associateBy { it.path }
    val rootVideos = videos.filter { MoviesDir.isInRoot(rootPath, it.filePath) }
    val byFolder = videos
        .filter { !MoviesDir.isInRoot(rootPath, it.filePath) }
        .groupBy { MoviesDir.folderScopePath(rootPath, it.filePath) }

    val videoSort = compareByDescending<Video> { it.manualOrder }.thenByDescending { it.id }

    val keys = mutableListOf<String>()

    keys.add(folderRowKey(rootPath))
    if (!rootCollapsed) {
        rootVideos.sortedWith(videoSort).forEach { keys.add(videoRowKey(it.id)) }
    }

    val sortedFolders = folders.sortedWith(
        compareByDescending<LibraryFolder> { it.manualOrder }.thenByDescending { it.path },
    )
    for (f in sortedFolders) {
        keys.add(folderRowKey(f.path))
        if (!f.isCollapsed) {
            byFolder[f.path].orEmpty().sortedWith(videoSort).forEach { keys.add(videoRowKey(it.id)) }
        }
    }

    // Orphan folder rows (on disk but not in topLevel because missing from DB)
    for ((path, children) in byFolder) {
        if (path in folderByPath) continue
        keys.add(folderRowKey(path))
        children.sortedWith(videoSort).forEach { keys.add(videoRowKey(it.id)) }
    }
    return keys
}

/**
 * Indices in [keys] that participate in top-level folder reordering. The Root
 * header is pinned first and excluded; nested videos are never top-level.
 */
fun topLevelIndices(keys: List<String>, rootPath: String): List<Int> =
    keys.mapIndexedNotNull { index, key ->
        val (kind, payload) = parseRowKey(key)
        when {
            kind == "folder" && payload != null && !isRootFolder(payload, rootPath) -> index
            else -> null
        }
    }