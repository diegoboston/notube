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
