package com.ytdlp.downloader.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "notube_settings"
)

/**
 * Video quality preference. Audio is *always* taken from the best available
 * audio-only stream — yt-dlp's `bestvideo+bestaudio` selector downloads the
 * two streams independently and ffmpeg merges them, so picking a low-res
 * video doesn't degrade what you hear when listening with the screen off.
 *
 * [AUDIO_ONLY] is the odd one out: it skips the video stream entirely and
 * downloads only the audio (plus the thumbnail), producing a small `.m4a`
 * file. The player UI treats those rows specially and shows the thumbnail
 * in place of the video pane.
 */
enum class VideoQuality {
    /** Highest video resolution available. Old default behaviour. */
    BEST,

    /** Smallest available video stream (~144p on YouTube). Audio still best.
     *  Roughly an order of magnitude smaller files than BEST. */
    LOWEST,

    /** Audio + thumbnail only. Smallest possible footprint. */
    AUDIO_ONLY;

    /**
     * yt-dlp `-f` selector. The `+bestaudio` half is identical between the
     * two video profiles — that's the "always best audio" guarantee.
     *
     * Each branch falls back from format-constrained to unconstrained, then
     * to the best/worst combined stream, so it works on sites that don't
     * serve separate streams (Twitter, IG, …).
     */
    val ytDlpFormatSelector: String
        get() = when (this) {
            BEST -> "bestvideo[ext=mp4]+bestaudio[ext=m4a]/" +
                "bestvideo+bestaudio/best[ext=mp4]/best"
            LOWEST -> "worstvideo[ext=mp4]+bestaudio[ext=m4a]/" +
                "worstvideo+bestaudio/worst[ext=mp4]/worst"
            AUDIO_ONLY -> "bestaudio[ext=m4a]/bestaudio/best"
        }

    /** True when this profile downloads no video stream at all. */
    val isAudioOnly: Boolean get() = this == AUDIO_ONLY

    companion object {
        fun fromName(name: String?): VideoQuality =
            runCatching { valueOf(name ?: "") }.getOrDefault(BEST)
    }
}

/** User-tunable settings persisted via DataStore. */
class SettingsRepository(private val context: Context) {

    private val ds = context.settingsDataStore

    /** Configured "cache" limit. We treat it as a soft warning threshold —
     *  videos are never auto-deleted; we just badge the UI when the running
     *  total of downloaded bytes exceeds it.
     *
     *  Read path clamps to [MIN_CACHE_BYTES]..[MAX_CACHE_BYTES] so a value
     *  written by an older build (which used a wider range) still falls
     *  inside the slider on the current build. */
    val cacheSizeBytes: Flow<Long> = ds.data.map { prefs ->
        (prefs[KEY_CACHE_SIZE_BYTES] ?: DEFAULT_CACHE_SIZE_BYTES)
            .coerceIn(MIN_CACHE_BYTES, MAX_CACHE_BYTES)
    }

    /** Preferred video stream quality. Audio is always best. */
    val videoQuality: Flow<VideoQuality> = ds.data.map { prefs ->
        VideoQuality.fromName(prefs[KEY_VIDEO_QUALITY])
    }

    suspend fun setCacheSizeBytes(value: Long) {
        ds.edit { it[KEY_CACHE_SIZE_BYTES] = value.coerceIn(MIN_CACHE_BYTES, MAX_CACHE_BYTES) }
    }

    suspend fun setVideoQuality(value: VideoQuality) {
        ds.edit { it[KEY_VIDEO_QUALITY] = value.name }
    }

    companion object {
        private val KEY_CACHE_SIZE_BYTES = longPreferencesKey("cache_size_bytes")
        private val KEY_VIDEO_QUALITY = stringPreferencesKey("video_quality")

        const val MIN_CACHE_BYTES: Long = 100L * 1024 * 1024           // 100 MB
        const val MAX_CACHE_BYTES: Long = 20L * 1024 * 1024 * 1024     // 20 GB
        const val DEFAULT_CACHE_SIZE_BYTES: Long = 5L * 1024 * 1024 * 1024 // 5 GB
        val DEFAULT_VIDEO_QUALITY: VideoQuality = VideoQuality.BEST
    }
}
