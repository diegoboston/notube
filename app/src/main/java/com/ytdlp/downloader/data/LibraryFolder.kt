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
    /** Absolute directory path or the stable Play-only key (primary key). */
    @PrimaryKey val path: String,
    val manualOrder: Long,
    /** When true, songs under this folder are hidden in the history list; tap the chevron to show them. */
    val isCollapsed: Boolean = false,
    /** ARGB accent for the folder card and nested video indent strip; null = default. */
    val accentColorArgb: Int? = null,
) {
    val displayName: String get() = if (path == MoviesDir.STREAM_FOLDER) "play-only" else File(path).name

    companion object {
        fun available(path: String) = path == MoviesDir.STREAM_FOLDER || File(path).isDirectory
    }
}
