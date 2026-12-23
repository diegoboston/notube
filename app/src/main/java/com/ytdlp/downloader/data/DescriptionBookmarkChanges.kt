package com.ytdlp.downloader.data

import com.ytdlp.downloader.util.DescriptionBookmark
import com.ytdlp.downloader.util.parseDescriptionBookmarks

internal data class DescriptionBookmarkChanges(
    val remove: List<Bookmark>,
    val add: List<DescriptionBookmark>,
)

internal fun descriptionBookmarkChanges(
    previous: String,
    refreshed: String,
    durationSec: Long,
    existing: List<Bookmark>,
): DescriptionBookmarkChanges {
    val limit = if (durationSec > 0) durationSec * 1000 else Long.MAX_VALUE
    val old = parseDescriptionBookmarks(previous, limit).toMutableList()
    val updated = parseDescriptionBookmarks(refreshed, limit).distinct()
    // Older imports have no origin flag. Only retire exact matches from the old text.
    val occupied = mutableSetOf<Long>()
    val remove = existing.filter { bookmark ->
        if (bookmark.isStartMarker() || bookmark.isEndMarker()) return@filter false
        val mark = DescriptionBookmark(bookmark.positionMs, bookmark.label)
        val obsolete = old.remove(mark) && mark !in updated
        if (!obsolete) occupied.add(bookmark.positionMs)
        obsolete
    }
    return DescriptionBookmarkChanges(remove, updated.filter { it.positionMs !in occupied })
}
