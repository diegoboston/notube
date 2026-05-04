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
) {
    val downloadStatus: DownloadStatus get() = DownloadStatus.fromName(status)
}
