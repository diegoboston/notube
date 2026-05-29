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

data class HistoryLayoutResult(
    val topLevelKeys: List<String>,
    val folderVideoIds: Map<String, List<Long>>,
    val videoFolderPath: Map<Long, String?>,
)

/**
 * Interprets the flat list after a drag so we can persist order and file
 * moves. `null` folder path means the video lives at the NoTube root.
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
                currentFolder = payload
                topLevel.add(key)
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
 * Builds the visible history list: top-level folders and root videos in
 * [manualOrder], with folder contents listed under expanded headers.
 */
fun buildHistoryRowKeys(
    videos: List<Video>,
    folders: List<LibraryFolder>,
    rootPath: String,
): List<String> {
    val folderByPath = folders.associateBy { it.path }
    val rootVideos = videos.filter { MoviesDir.isInRoot(rootPath, it.filePath) }
    val byFolder = videos
        .filter { !MoviesDir.isInRoot(rootPath, it.filePath) }
        .groupBy { MoviesDir.folderScopePath(rootPath, it.filePath) }

    data class Top(val order: Long, val folder: LibraryFolder?, val video: Video?)

    val topLevel = buildList {
        folders.forEach { add(Top(it.manualOrder, folder = it, video = null)) }
        rootVideos.forEach { add(Top(it.manualOrder, folder = null, video = it)) }
    }.sortedWith(
        compareByDescending<Top> { it.order }
            .thenByDescending { it.folder?.path ?: it.video?.id.toString() },
    )

    val keys = mutableListOf<String>()
    for (item in topLevel) {
        when {
            item.folder != null -> {
                val f = item.folder
                keys.add(folderRowKey(f.path))
                if (!f.isCollapsed) {
                    val children = byFolder[f.path].orEmpty()
                        .sortedWith(
                            compareByDescending<Video> { it.manualOrder }
                                .thenByDescending { it.id },
                        )
                    children.forEach { keys.add(videoRowKey(it.id)) }
                }
            }
            item.video != null -> keys.add(videoRowKey(item.video.id))
        }
    }
    // Orphan folder rows (on disk but not in topLevel because missing from DB)
    for ((path, children) in byFolder) {
        if (path in folderByPath) continue
        keys.add(folderRowKey(path))
        children.sortedWith(
            compareByDescending<Video> { it.manualOrder }.thenByDescending { it.id },
        ).forEach { keys.add(videoRowKey(it.id)) }
    }
    return keys
}

/** Indices in [keys] that participate in top-level reordering (folder headers + root videos). */
fun topLevelIndices(keys: List<String>): List<Int> =
    keys.mapIndexedNotNull { index, key ->
        val (kind, _) = parseRowKey(key)
        if (kind == "folder") index else if (kind == "video" && isRootVideoRow(keys, index)) index else null
    }

private fun isRootVideoRow(keys: List<String>, index: Int): Boolean {
    var lastFolder: String? = null
    for (i in 0..index) {
        val (kind, payload) = parseRowKey(keys[i])
        when (kind) {
            "folder" -> lastFolder = payload
            "video" -> if (i == index) return lastFolder == null
        }
    }
    return true
}
