package com.ytdlp.downloader.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    @Query("UPDATE videos SET title = :title WHERE id = :id AND status = 'DOWNLOADING'")
    suspend fun setDownloadingTitle(id: Long, title: String)


    @Query("UPDATE videos SET streamQuality = :quality WHERE id = :id AND streamQuality IS NOT NULL")
    suspend fun setStreamQuality(id: Long, quality: String)

    @Query("""UPDATE videos SET title = :title, uploader = :uploader, durationSec = :duration,
        description = :description, chaptersJson = :chapters, thumbnailPath = :thumbnail
        WHERE id = :id AND streamQuality IS NOT NULL AND title = sourceUrl""")
    suspend fun setStreamMetadata(id: Long, title: String, uploader: String?, duration: Long,
        description: String?, chapters: String?, thumbnail: String?): Int

    @Query("""UPDATE videos SET streamQuality = NULL, filePath = :path, sizeBytes = :bytes,
        thumbnailPath = :thumb, isAudioOnly = :audio, downloadQuality = :quality,
        videoWidthPx = :width, videoHeightPx = :height WHERE id = :id AND streamQuality IS NOT NULL""")
    suspend fun finishOffline(id: Long, path: String, bytes: Long, thumb: String?, audio: Boolean,
        quality: String, width: Int, height: Int): Int

    @Query("UPDATE videos SET description = :description WHERE id = :id AND sourceUrl = :url")
    suspend fun refreshDescription(id: Long, url: String, description: String): Int

    @Query("""
        UPDATE videos SET filePath = :path, sizeBytes = :size, isAudioOnly = 0,
            downloadQuality = 'BEST', videoWidthPx = :width, videoHeightPx = :height
        WHERE id = :id AND filePath = :previous AND status = 'COMPLETE'
    """)
    suspend fun upgradeVideo(id: Long, previous: String, path: String, size: Long, width: Int, height: Int): Int


    // Order by manualOrder (which the UI's up/down arrows mutate) first, then
    // fall back to createdAt for ties. id breaks any final ties so the order
    // is deterministic across restarts.
    @Query("SELECT * FROM videos ORDER BY manualOrder DESC, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<Video>>

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): Video?

    @Query("SELECT * FROM videos ORDER BY manualOrder DESC, createdAt DESC, id DESC")
    suspend fun listAll(): List<Video>

    @Query("SELECT * FROM videos WHERE sourceUrl = :url LIMIT 1")
    suspend fun findBySourceUrl(url: String): Video?

    @Query(
        """
        SELECT * FROM videos
        WHERE videoWidthPx = 0 AND videoHeightPx = 0
        AND streamQuality IS NULL AND isAudioOnly = 0 AND filePath != '' AND status = 'COMPLETE'
        """,
    )
    suspend fun listVideosNeedingResolutionProbe(): List<Video>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(video: Video): Long

    @Update
    suspend fun update(video: Video)

    @Query("DELETE FROM videos WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE videos SET lastPositionMs = :positionMs WHERE id = :id")
    suspend fun setLastPosition(id: Long, positionMs: Long)

    @Query("UPDATE videos SET manualOrder = :manualOrder WHERE id = :id")
    suspend fun setManualOrder(id: Long, manualOrder: Long)

    @Query("UPDATE videos SET transposeSemitones = :semitones WHERE id = :id")
    suspend fun setTransposeSemitones(id: Long, semitones: Int)
}
