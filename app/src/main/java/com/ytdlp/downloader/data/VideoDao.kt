package com.ytdlp.downloader.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {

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
        AND isAudioOnly = 0 AND filePath != '' AND status = 'COMPLETE'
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
