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
}
