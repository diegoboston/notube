package com.ytdlp.downloader.data

import kotlinx.serialization.Serializable

/**
 * On-disk JSON snapshot of everything we want to survive an app reinstall.
 * Lives next to the videos in `/storage/emulated/0/Movies/NoTube/.notube_state.json`,
 * which the OS keeps in place when the app's data directory gets wiped.
 *
 * Bump [version] whenever the schema changes in a backward-incompatible way;
 * the loader will refuse manifests it can't understand.
 */
@Serializable
data class StateManifest(
    val version: Int = CURRENT_VERSION,
    val savedAt: Long,
    val cacheSizeBytes: Long,
    val videos: List<ManifestVideo>,
    val folders: List<ManifestFolder> = emptyList(),
) {
    companion object {
        const val CURRENT_VERSION: Int = 2
        const val FILE_NAME: String = ".notube_state.json"
    }
}

@Serializable
data class ManifestFolder(
    val path: String,
    val manualOrder: Long,
    val isCollapsed: Boolean = false,
    val isCompact: Boolean = false,
    val accentColorArgb: Int? = null,
)

@Serializable
data class ManifestVideo(
    val sourceUrl: String,
    val title: String,
    val uploader: String? = null,
    val durationSec: Long,
    val filePath: String,
    val thumbnailPath: String? = null,
    val sizeBytes: Long,
    val createdAt: Long,
    val status: String,
    val errorMessage: String? = null,
    // Both new fields are optional so manifests written by older builds
    // still parse cleanly. Restore falls back to (0, createdAt) when they
    // are missing.
    val lastPositionMs: Long = 0L,
    val manualOrder: Long? = null,
    /**
     * Carried so the player UI knows to draw the thumbnail rather than an
     * empty video pane after a manifest restore. Default false keeps old
     * manifests parseable as plain videos.
     */
    val isAudioOnly: Boolean = false,
    /** Legacy field — on restore, files are moved into `NoTube/private/`. */
    val isPrivate: Boolean = false,
    val isCollapsed: Boolean = false,
    /** Half-step transpose saved with the song; older manifests default to 0. */
    val transposeSemitones: Int = 0,
    /** Quality profile chosen at download time; older manifests default to BEST. */
    val downloadQuality: String = VideoQuality.BEST.name,
    val videoWidthPx: Int = 0,
    val videoHeightPx: Int = 0,
)
