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
 * [listRootPath] is [rootPath] for the main library or [MoviesDir.privateDirPath]
 * for the private view.
 */
fun buildHistoryRowKeys(
    videos: List<Video>,
    folders: List<LibraryFolder>,
    rootPath: String,
    listRootPath: String = rootPath,
): List<String> {
    val videoSort = compareByDescending<Video> { it.manualOrder }.thenByDescending { it.id }
    val scopedFolders = folders.filter {
        it.path == MoviesDir.STREAM_FOLDER || it.path == listRootPath || MoviesDir.isDirectChildOf(listRootPath, it.path)
    }
    val folderByPath = scopedFolders.associateBy { it.path }
    val rootCollapsed = folderByPath[listRootPath]?.isCollapsed ?: false
    val rootVideos = videos.filter { MoviesDir.isInRoot(listRootPath, it.filePath) }
    val byFolder = videos
        .filter { !MoviesDir.isInRoot(listRootPath, it.filePath) }
        .groupBy { MoviesDir.folderScopePath(rootPath, it.filePath) }

    val keys = mutableListOf<String>()

    keys.add(folderRowKey(listRootPath))
    if (!rootCollapsed) {
        rootVideos.sortedWith(videoSort).forEach { keys.add(videoRowKey(it.id)) }
    }

    val sortedFolders = scopedFolders
        .filter { it.path != listRootPath }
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
        if (!MoviesDir.isDirectChildOf(listRootPath, path) && path != listRootPath) continue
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
 * True when a drag should move media on disk. Moves are limited to the same
 * library scope (public main vs private tree).
 */
fun shouldRelocateVideoForLayout(
    moviesRootPath: String,
    videoFilePath: String,
    targetFolderPath: String?,
    listRootPath: String,
): Boolean {
    val privatePath = MoviesDir.privateDirPath(moviesRootPath)
    val videoIsPrivate = MoviesDir.isPrivatePath(moviesRootPath, videoFilePath)
    val currentScope = if (MoviesDir.isInRoot(listRootPath, videoFilePath)) {
        listRootPath
    } else {
        MoviesDir.folderScopePath(moviesRootPath, videoFilePath)
    }
    val targetScope = targetFolderPath ?: listRootPath
    if (currentScope == targetScope) return false
    val targetIsPrivate = targetFolderPath?.let { MoviesDir.isPrivatePath(moviesRootPath, it) }
        ?: (listRootPath == privatePath)
    return videoIsPrivate == targetIsPrivate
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
 * Drops nested video keys under collapsed folder headers so the flat list
 * matches what [buildHistoryRowKeys] emits for the same collapse state.
 * Persist must still use the full pre-projection keys so moves into collapsed
 * folders are detected by [parseHistoryLayout].
 */
fun projectHistoryKeysHidingCollapsed(
    keys: List<String>,
    collapsedFolderPaths: Set<String>,
): List<String> {
    val result = mutableListOf<String>()
    var hideVideos = false
    for (key in keys) {
        val (kind, payload) = parseRowKey(key)
        when (kind) {
            "folder" -> {
                hideVideos = payload != null && payload in collapsedFolderPaths
                result.add(key)
            }
            "video" -> {
                if (!hideVideos) result.add(key)
            }
        }
    }
    return result
}

/**
 * True when Room's [upstream] has caught up to a drag persist, including the
 * case where [pending] still lists videos under collapsed headers that
 * [buildHistoryRowKeys] omits.
 */
fun historyLayoutPersistCaughtUp(
    pending: List<String>,
    upstream: List<String>,
    collapsedFolderPaths: Set<String>,
): Boolean {
    if (upstream == pending) return true
    return upstream == projectHistoryKeysHidingCollapsed(pending, collapsedFolderPaths)
}

/**
 * Merges [upstream] into [displayed] without clearing first. A full clear+add
 * on a LazyColumn backing list blanks every row for one frame.
 */
fun syncHistoryDisplayKeys(displayed: MutableList<String>, upstream: List<String>) {
    if (upstream.isEmpty()) return
    if (displayed.isEmpty()) {
        displayed.addAll(upstream)
        return
    }
    applyListReorder(displayed, upstream)
}

/**
 * Reorders [list] to match [newOrder] without clearing it first. A full
 * clear+add on a LazyColumn backing list blanks every row for one frame.
 */
fun applyListReorder(list: MutableList<String>, newOrder: List<String>) {
    if (list.toList() == newOrder) return
    val targetSet = newOrder.toSet()
    for (i in list.indices.reversed()) {
        if (list[i] !in targetSet) list.removeAt(i)
    }
    for (i in newOrder.indices) {
        val key = newOrder[i]
        val cur = list.indexOf(key)
        when {
            cur < 0 -> list.add(i, key)
            cur != i -> {
                list.removeAt(cur)
                list.add(i, key)
            }
        }
    }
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