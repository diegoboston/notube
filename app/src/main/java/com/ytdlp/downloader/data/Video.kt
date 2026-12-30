package com.ytdlp.downloader.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DownloadStatus {
    DOWNLOADING,
    COMPLETE,
    FAILED;

    companion object {
        fun fromName(name: String?): DownloadStatus = runCatching {
            valueOf(name ?: COMPLETE.name)
        }.getOrDefault(COMPLETE)
    }
}

@Entity(tableName = "videos")
data class Video(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceUrl: String,
    val title: String,
    val uploader: String?,
    val durationSec: Long,
    val filePath: String,
    val thumbnailPath: String?,
    val sizeBytes: Long,
    val createdAt: Long,
    /** Stored as the [DownloadStatus] name. */
    val status: String = DownloadStatus.COMPLETE.name,
    /** Last error message, if any. */
    val errorMessage: String? = null,
    /** Raw yt-dlp stdout + stderr captured during the download. */
    val logs: String? = null,
    /** Last playback position in ms; used to resume + render the watched-progress bar. */
    val lastPositionMs: Long = 0L,
    /**
     * Sort key for the history list. Defaults to [createdAt] so the natural
     * order is "newest first"; the up/down arrows in the UI mutate this
     * value to let users hand-rank rows without losing the original
     * timestamps.
     */
    val manualOrder: Long = createdAt,
    /**
     * True when only the audio stream was downloaded (the user picked the
     * AUDIO_ONLY quality profile). Drives the player UI to show the
     * thumbnail instead of an empty video surface.
     *
     * Defaults to false so existing rows produced by older builds stay
     * classified as videos — which is correct, since they all have an
     * actual video track on disk.
     */
    val isAudioOnly: Boolean = false,
    /** Whether the history card body is collapsed to a single title line. */
    val isCollapsed: Boolean = false,
    /**
     * Playback transpose in semitones (half-steps), persisted per song.
     * 0 is concert pitch; +1 raises one half-step, −1 lowers one.
     */
    val transposeSemitones: Int = 0,
    /** Stored as [VideoQuality.name]; the profile chosen at download time. */
    val downloadQuality: String = VideoQuality.BEST.name,
    /** Encoded video width in pixels; 0 when unknown or audio-only. */
    val videoWidthPx: Int = 0,
    /** Encoded video height in pixels; 0 when unknown or audio-only. */
    val videoHeightPx: Int = 0,
    /** Full video description from yt-dlp metadata; null for pre-feature rows. */
    val description: String? = null,
    /** JSON array of [StoredChapter] from yt-dlp metadata; null when absent. */
    val chaptersJson: String? = null,
    /** Null for a local download. Stream preferences survive background playback. */
    val streamQuality: String? = null,
) {
    val playOnly: Boolean get() = streamQuality != null
    val downloadStatus: DownloadStatus get() = DownloadStatus.fromName(status)

    val qualityProfile: VideoQuality get() = VideoQuality.fromName(downloadQuality)

    /** List and player chrome; audio-only rows are prefixed with ♪. */
    val displayTitle: String
        get() = if (isAudioOnly) "$AUDIO_ONLY_TITLE_PREFIX$title" else title

    /**
     * Title for media-session surfaces (notification, lock screen, BT, Auto).
     * Private videos show [privateLabel] instead of the real title.
     */
    fun sessionTitle(moviesRootPath: String, privateLabel: String): String =
        if (MoviesDir.isPrivatePath(moviesRootPath, filePath)) privateLabel else displayTitle

    companion object {
        const val AUDIO_ONLY_TITLE_PREFIX: String = "♪ "
    }
}
