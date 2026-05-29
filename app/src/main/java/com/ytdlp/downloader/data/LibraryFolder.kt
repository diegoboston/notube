package com.ytdlp.downloader.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.File

/**
 * Metadata for a subdirectory under `Movies/NoTube/`. The directory itself
 * is the source of truth; this row tracks UI order and collapse state.
 */
@Entity(tableName = "library_folders")
data class LibraryFolder(
    /** Absolute path to the folder on disk (primary key). */
    @PrimaryKey val path: String,
    val manualOrder: Long,
    val isCollapsed: Boolean = false,
    /** ARGB accent for the folder card and nested video indent strip; null = default. */
    val accentColorArgb: Int? = null,
) {
    val displayName: String get() = File(path).name
}
