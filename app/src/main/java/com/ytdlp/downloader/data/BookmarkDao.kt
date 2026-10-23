package com.ytdlp.downloader.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query(
        """
        SELECT * FROM bookmarks
        ORDER BY videoId ASC, positionMs ASC, createdAt ASC
        """,
    )
    fun observeAll(): Flow<List<Bookmark>>

    @Query(
        """
        SELECT * FROM bookmarks
        WHERE videoId = :videoId
        ORDER BY positionMs ASC, createdAt ASC
        """,
    )
    fun observeByVideoId(videoId: Long): Flow<List<Bookmark>>

    @Query("SELECT COUNT(*) FROM bookmarks WHERE videoId = :videoId")
    suspend fun countByVideoId(videoId: Long): Int

    @Query(
        """
        SELECT * FROM bookmarks
        WHERE videoId = :videoId AND label = :label
        LIMIT 1
        """,
    )
    suspend fun findByVideoIdAndLabel(videoId: Long, label: String): Bookmark?

    @Insert
    suspend fun insert(bookmark: Bookmark): Long

    @Insert
    suspend fun insertAll(bookmarks: List<Bookmark>)

    @Update
    suspend fun update(bookmark: Bookmark)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)
}
