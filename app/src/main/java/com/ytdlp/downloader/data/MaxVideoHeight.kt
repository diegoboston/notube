package com.ytdlp.downloader.data

/** Caps the video stream when users pick [VideoQuality.BEST] (shortest side). */
object MaxVideoHeight {
    const val UNLIMITED: Int = 0
    const val DEFAULT: Int = 1080

    val CHOICES: List<Int> = listOf(720, 1080, 1440, 2160, UNLIMITED)

    fun coerce(value: Int): Int = when (value) {
        720, 1080, 1440, 2160, UNLIMITED -> value
        else -> DEFAULT
    }

    /** Shortest encoded side — matches yt-dlp `res` and [VideoQuality.ytDlpFormatSort]. */
    fun shortestSidePx(widthPx: Int, heightPx: Int): Int = minOf(widthPx, heightPx)

    fun resolutionKnown(widthPx: Int, heightPx: Int): Boolean =
        widthPx > 0 && heightPx > 0

    fun exceedsLimit(widthPx: Int, heightPx: Int, limitPx: Int): Boolean =
        limitPx > 0 &&
            resolutionKnown(widthPx, heightPx) &&
            shortestSidePx(widthPx, heightPx) > limitPx
}
