package com.ytdlp.downloader.ui

import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video
import kotlin.random.Random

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
 * When [flatList] is true (private view), returns a flat video list with no
 * folder headers.
 */
fun buildHistoryRowKeys(
    videos: List<Video>,
    folders: List<LibraryFolder>,
    rootPath: String,
    flatList: Boolean = false,
): List<String> {
    val videoSort = compareByDescending<Video> { it.manualOrder }.thenByDescending { it.id }
    if (flatList) {
        return videos.sortedWith(videoSort).map { videoRowKey(it.id) }
    }

    val folderByPath = folders.associateBy { it.path }
    val rootCollapsed = folderByPath[rootPath]?.isCollapsed ?: false
    val rootVideos = videos.filter { MoviesDir.isInRoot(rootPath, it.filePath) }
    val byFolder = videos
        .filter { !MoviesDir.isInRoot(rootPath, it.filePath) }
        .groupBy { MoviesDir.folderScopePath(rootPath, it.filePath) }

    val keys = mutableListOf<String>()

    keys.add(folderRowKey(rootPath))
    if (!rootCollapsed) {
        rootVideos.sortedWith(videoSort).forEach { keys.add(videoRowKey(it.id)) }
    }

    val sortedFolders = folders
        .filter { it.path != rootPath }
        .sortedWith(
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

/** Half-open range [start, end) covering a folder header and its nested videos. */
fun folderBlockRange(keys: List<String>, folderIndex: Int): IntRange {
    require(folderIndex in keys.indices) { "folderIndex out of bounds" }
    var end = folderIndex + 1
    while (end < keys.size && parseRowKey(keys[end]).first != "folder") {
        end++
    }
    return folderIndex until end
}

/** User folder paths in display order (Root excluded). */
fun folderOrderFromKeys(keys: List<String>, rootPath: String): List<String> =
    topLevelIndices(keys, rootPath).mapNotNull { idx -> parseRowKey(keys[idx]).second }

/**
 * True when a drag should move media on disk. Private videos are excluded —
 * privacy is toggled only via the lock control, not by reordering the flat
 * private list (where every row parses as unfiled root).
 */
fun shouldRelocateVideoForLayout(
    rootPath: String,
    videoFilePath: String,
    targetFolderPath: String?,
): Boolean {
    if (MoviesDir.isPrivatePath(rootPath, videoFilePath)) return false
    val currentScope = MoviesDir.folderScopePath(rootPath, videoFilePath)
    val targetScope = targetFolderPath ?: rootPath
    return currentScope != targetScope
}

/** Folder scope for a history row key, or null when the row has no folder scope. */
fun historyRowFolderScope(
    key: String,
    rootPath: String,
    videoFolderScope: (Long) -> String?,
): String? {
    val (kind, payload) = parseRowKey(key)
    return when (kind) {
        "folder" -> payload
        "video" -> payload?.toLongOrNull()?.let(videoFolderScope)
        else -> null
    }
}

/** True when [curKey] should sit flush under [prevKey] inside the same expanded folder block. */
fun historyRowContinuesFolderBlock(
    prevKey: String,
    curKey: String,
    rootPath: String,
    videoFolderScope: (Long) -> String?,
): Boolean {
    val scope = historyRowFolderScope(prevKey, rootPath, videoFolderScope) ?: return false
    if (scope != historyRowFolderScope(curKey, rootPath, videoFolderScope)) return false
    val (prevKind, _) = parseRowKey(prevKey)
    val (curKind, _) = parseRowKey(curKey)
    return (prevKind == "folder" && curKind == "video") ||
        (prevKind == "video" && curKind == "video")
}

/**
 * Reorders a folder block (header + nested videos) for drag-to-reorder. Returns
 * null when [fromFolderIdx] equals [toFolderIdx] or either index is not a folder.
 */
fun moveFolderBlock(keys: List<String>, fromFolderIdx: Int, toFolderIdx: Int): List<String>? {
    if (fromFolderIdx == toFolderIdx) return null
    if (parseRowKey(keys[fromFolderIdx]).first != "folder") return null
    val targetPath = parseRowKey(keys[toFolderIdx]).second ?: return null
    if (parseRowKey(keys[toFolderIdx]).first != "folder") return null

    val fromRange = folderBlockRange(keys, fromFolderIdx)
    val mutable = keys.toMutableList()
    val block = mutable.slice(fromRange)
    repeat(block.size) { mutable.removeAt(fromRange.first) }

    val newTargetIdx = mutable.indexOf(folderRowKey(targetPath))
    if (newTargetIdx < 0) return null

    val insertAt = if (fromFolderIdx < toFolderIdx) {
        folderBlockRange(mutable, newTargetIdx).last + 1
    } else {
        newTargetIdx
    }
    mutable.addAll(insertAt, block)
    return mutable
}

/**
 * Randomly reorders nested video rows under a folder header. Returns null when
 * [folderIndex] is not a folder or the block has fewer than two videos.
 */
fun shuffleFolderBlock(
    keys: List<String>,
    folderIndex: Int,
    random: Random = Random,
): List<String>? {
    if (folderIndex !in keys.indices) return null
    if (parseRowKey(keys[folderIndex]).first != "folder") return null
    val range = folderBlockRange(keys, folderIndex)
    val videoKeys = keys.slice(range.first + 1..range.last)
    if (videoKeys.size < 2) return null
    val shuffled = videoKeys.shuffled(random)
    val mutable = keys.toMutableList()
    repeat(range.count()) { mutable.removeAt(range.first) }
    mutable.addAll(range.first, listOf(keys[range.first]) + shuffled)
    return mutable
}