package com.ytdlp.downloader.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = Video::class,
            parentColumns = ["id"],
            childColumns = ["videoId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("videoId")],
)
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val videoId: Long,
    /** Timeline position in milliseconds. */
    val positionMs: Long,
    val label: String,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun isStartMarker(): Boolean = label == START_LABEL

    fun isEndMarker(): Boolean = label == END_LABEL

    companion object {
        const val START_LABEL = "START"
        const val END_LABEL = "END"
    }
}
