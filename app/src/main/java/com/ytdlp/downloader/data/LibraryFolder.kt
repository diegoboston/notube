package com.ytdlp.downloader.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.File

/**
 * Metadata for a library folder row. User folders are subdirectories under
 * `Movies/NoTube/`; the NoTube root itself also has a row (pinned first in
 * the history list) for collapse state and accent color.
 */
@Entity(tableName = "library_folders")
data class LibraryFolder(
    /** Absolute path to the folder on disk (primary key). */
    @PrimaryKey val path: String,
    val manualOrder: Long,
    val isCollapsed: Boolean = false,
    /** When open, force nested videos to title-only rows without changing per-video state. */
    val isCompact: Boolean = false,
    /** ARGB accent for the folder card and nested video indent strip; null = default. */
    val accentColorArgb: Int? = null,
) {
    val displayName: String get() = File(path).name
}
