package com.ytdlp.downloader.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryFolderDao {

    @Query("SELECT * FROM library_folders ORDER BY manualOrder DESC, path ASC")
    fun observeAll(): Flow<List<LibraryFolder>>

    @Query("SELECT * FROM library_folders WHERE path = :path LIMIT 1")
    suspend fun getByPath(path: String): LibraryFolder?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: LibraryFolder)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(folder: LibraryFolder)

    @Query("UPDATE library_folders SET accentColorArgb = :color WHERE path = :path")
    suspend fun setAccentColor(path: String, color: Int?)

    @Update
    suspend fun update(folder: LibraryFolder)

    @Query("DELETE FROM library_folders WHERE path = :path")
    suspend fun deleteByPath(path: String)

    @Query("UPDATE library_folders SET manualOrder = :manualOrder WHERE path = :path")
    suspend fun setManualOrder(path: String, manualOrder: Long)

    @Query("UPDATE library_folders SET isCollapsed = :isCollapsed WHERE path = :path")
    suspend fun setCollapsed(path: String, isCollapsed: Boolean)
}
