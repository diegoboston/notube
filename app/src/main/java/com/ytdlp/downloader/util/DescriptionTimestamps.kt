package com.ytdlp.downloader.util

sealed class DescriptionSegment {
    data class Text(val value: String) : DescriptionSegment()
    data class Timestamp(val label: String, val positionMs: Long) : DescriptionSegment()
}

/**
 * Splits [description] into plain text and clickable timestamp spans.
 * Recognises `M:SS` and `H:MM:SS` patterns when minutes/seconds are valid.
 */
fun parseDescriptionWithTimestamps(
    description: String,
    maxDurationMs: Long = Long.MAX_VALUE,
): List<DescriptionSegment> {
    if (description.isEmpty()) return emptyList()

    val segments = mutableListOf<DescriptionSegment>()
    var cursor = 0
    TIMESTAMP_REGEX.findAll(description).forEach { match ->
        val start = match.range.first
        if (start > cursor) {
            segments += DescriptionSegment.Text(description.substring(cursor, start))
        }
        val label = match.value
        val positionMs = parseTimestampLabel(label)
        if (positionMs != null && positionMs <= maxDurationMs) {
            segments += DescriptionSegment.Timestamp(label, positionMs)
        } else {
            segments += DescriptionSegment.Text(label)
        }
        cursor = match.range.last + 1
    }
    if (cursor < description.length) {
        segments += DescriptionSegment.Text(description.substring(cursor))
    }
    return segments
}

data class DescriptionBookmark(
    val positionMs: Long,
    val label: String,
)

/**
 * One bookmark per description line that contains a timestamp.
 *
 * The position is the first valid timestamp on the line. A later timestamp
 * on the same line (a range end) is ignored. The label is the text before
 * that first timestamp, with a trailing separator such as ` - ` removed.
 * When the line starts with the timestamp, the label is the text after it
 * and before the next timestamp.
 *
 * Timestamps past [maxDurationMs] are skipped. Lines that yield an empty
 * label are skipped.
 */
fun parseDescriptionBookmarks(
    description: String,
    maxDurationMs: Long = Long.MAX_VALUE,
): List<DescriptionBookmark> {
    if (description.isBlank()) return emptyList()
    val bookmarks = mutableListOf<DescriptionBookmark>()
    for (line in description.lineSequence()) {
        val bookmark = parseDescriptionBookmarkLine(line, maxDurationMs) ?: continue
        bookmarks += bookmark
    }
    return bookmarks
}

internal fun parseDescriptionBookmarkLine(
    line: String,
    maxDurationMs: Long = Long.MAX_VALUE,
): DescriptionBookmark? {
    val matches = TIMESTAMP_REGEX.findAll(line).toList()
    if (matches.isEmpty()) return null
    val first = matches.first()
    val positionMs = parseTimestampLabel(first.value) ?: return null
    if (positionMs > maxDurationMs) return null

    val before = cleanBookmarkLabel(line.substring(0, first.range.first))
    val label = if (before.isNotEmpty()) {
        before
    } else {
        val afterStart = first.range.last + 1
        val afterEnd = matches.getOrNull(1)?.range?.first ?: line.length
        cleanBookmarkLabel(line.substring(afterStart, afterEnd))
    }
    if (label.isEmpty()) return null
    return DescriptionBookmark(positionMs, label)
}

private val EDGE_SEPARATORS = Regex("""^[\s\-–—|/:()\[\]]+|[\s\-–—|/:()\[\]]+$""")

private fun cleanBookmarkLabel(raw: String): String =
    raw.replace(EDGE_SEPARATORS, "").trim()

private val TIMESTAMP_REGEX = Regex("""(?<![\d:])(\d{1,2}):(\d{2})(?::(\d{2}))?(?![\d:])""")

internal fun parseTimestampLabel(label: String): Long? {
    val match = TIMESTAMP_REGEX.matchEntire(label.trim()) ?: return null
    val first = match.groupValues[1].toIntOrNull() ?: return null
    val second = match.groupValues[2].toIntOrNull() ?: return null
    val third = match.groupValues.getOrNull(3)?.takeIf { it.isNotEmpty() }?.toIntOrNull()

    val totalSec = if (third != null) {
        if (second !in 0..59 || third !in 0..59) return null
        first * 3600L + second * 60L + third
    } else {
        if (second !in 0..59) return null
        first * 60L + second
    }
    return totalSec.coerceAtLeast(0L) * 1000L
}
