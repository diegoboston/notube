package com.ytdlp.downloader.data

import kotlin.math.roundToLong
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Minimal slice of yt-dlp's `--dump-single-json` output for a single video.
 * [VideoInfo] from youtubedl-android omits [chapters] and we need both
 * chapters and description from the same probe.
 */
@Serializable
data class VideoMetadataProbe(
    val id: String? = null,
    val title: String? = null,
    @SerialName("fulltitle") val fullTitle: String? = null,
    val duration: Double? = null,
    val uploader: String? = null,
    val description: String? = null,
    val chapters: List<ChapterProbe>? = null,
)

@Serializable
data class ChapterProbe(
    @SerialName("start_time") val startTimeSec: Double = 0.0,
    val title: String = "",
    @SerialName("end_time") val endTimeSec: Double? = null,
)

fun VideoMetadataProbe.resolvedTitle(): String =
    (title ?: fullTitle ?: "video").trim()

fun VideoMetadataProbe.resolvedDurationSec(): Long =
    duration?.roundToLong()?.coerceAtLeast(0L) ?: 0L

fun VideoMetadataProbe.resolvedDescription(): String? =
    description?.trim()?.takeIf { it.isNotEmpty() }

fun VideoMetadataProbe.resolvedChaptersJson(): String? {
    val stored = chapters.orEmpty()
        .mapNotNull { chapter ->
            val label = chapter.title.trim()
            if (label.isEmpty()) return@mapNotNull null
            StoredChapter(
                startMs = (chapter.startTimeSec * 1000.0).roundToLong().coerceAtLeast(0L),
                title = label,
            )
        }
        .sortedBy { it.startMs }
    if (stored.isEmpty()) return null
    return VideoChapters.encode(stored)
}
