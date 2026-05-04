package com.ytdlp.downloader.data

import androidx.room.Entity
import androidx.room.PrimaryKey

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
)
