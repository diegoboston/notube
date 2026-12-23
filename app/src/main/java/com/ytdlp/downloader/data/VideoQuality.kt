package com.ytdlp.downloader.data

/**
 * Per-download quality profile. Audio is *always* taken from the best
 * available audio-only stream — yt-dlp's `bestvideo+bestaudio` selector
 * downloads the two streams independently and ffmpeg merges them, so
 * picking a low-res video doesn't degrade what you hear when listening
 * with the screen off.
 *
 * [AUDIO_ONLY] skips the video stream entirely and downloads only the
 * audio (plus the thumbnail), producing a small `.m4a` file.
 */
enum class VideoQuality {
    /** Highest video resolution available. */
    BEST,

    /** Smallest available video stream (~144p on YouTube). Audio still best. */
    LOWEST,

    /** Audio + thumbnail only. Smallest possible footprint. */
    AUDIO_ONLY;

    /**
     * yt-dlp `-f` selector. The `+bestaudio` half is identical between the
     * two video profiles — that's the "always best audio" guarantee.
     *
     * Resolution caps for [BEST] are applied separately via [ytDlpFormatSort].
     */
    fun ytDlpFormatSelector(): String = when (this) {
        BEST -> "bestvideo[ext=mp4]+bestaudio[ext=m4a]/" +
            "bestvideo+bestaudio/best[ext=mp4]/best"
        LOWEST -> "worstvideo[ext=mp4]+bestaudio[ext=m4a]/" +
            "worstvideo+bestaudio/worst[ext=mp4]/worst"
        AUDIO_ONLY -> "bestaudio[ext=m4a]/bestaudio/best"
    }

    /**
     * yt-dlp `-S` sort when [maxVideoHeightPx] caps [BEST]. Uses `res` (the
     * *shortest* side) so 1080p landscape and 1080×1920 portrait both count
     * as 1080p. Returns null when uncapped or not [BEST].
     */
    fun ytDlpFormatSort(maxVideoHeightPx: Int = MaxVideoHeight.UNLIMITED): String? =
        if (this == BEST && maxVideoHeightPx > 0) "res:$maxVideoHeightPx" else null

    val isAudioOnly: Boolean get() = this == AUDIO_ONLY

    companion object {
        fun isHdUpgrade(previousWidth: Int, previousHeight: Int, width: Int, height: Int): Boolean {
            val shortest = minOf(width, height)
            return shortest >= 720 && shortest > minOf(previousWidth, previousHeight)
        }

        fun fromName(name: String?): VideoQuality =
            runCatching { valueOf(name ?: "") }.getOrDefault(BEST)
    }
}
