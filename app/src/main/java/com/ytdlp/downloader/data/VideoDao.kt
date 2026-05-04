package com.ytdlp.downloader.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {

    @Query("SELECT * FROM videos ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<Video>>

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): Video?

    @Query("SELECT * FROM videos WHERE sourceUrl = :url LIMIT 1")
    suspend fun findBySourceUrl(url: String): Video?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(video: Video): Long

    @Query("DELETE FROM videos WHERE id = :id")
    suspend fun deleteById(id: Long)
}
