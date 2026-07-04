package com.ytdlp.downloader.data

import android.content.Context
import android.os.Environment
import android.os.StatFs
import java.io.File

/** One wedge of the settings storage pie chart. */
data class StorageSlice(
    val label: String,
    val bytes: Long,
    /** ARGB accent from the folder row, or [StorageBreakdown.UNLISTED_COLOR_ARGB] for unlisted. */
    val colorArgb: Int?,
)

object StorageBreakdown {
    /** Gray used for the unlisted slice (matches a palette swatch in [com.ytdlp.downloader.ui.FolderAccentColors]). */
    const val UNLISTED_COLOR_ARGB: Int = 0xFF90A4AE.toInt()

    fun slicesFromScope(
        scopeBytes: Map<String, Long>,
        folders: List<LibraryFolder>,
        rootPath: String,
        mainLabel: String,
        unlistedLabel: String,
    ): List<StorageSlice> {
        if (scopeBytes.values.sum() <= 0L) return emptyList()
        val folderByPath = folders.associateBy { it.path }
        val privatePath = MoviesDir.privateDirPath(rootPath)
        val result = mutableListOf<StorageSlice>()

        scopeBytes[rootPath]?.takeIf { it > 0L }?.let { bytes ->
            result.add(
                StorageSlice(mainLabel, bytes, folderByPath[rootPath]?.accentColorArgb),
            )
        }

        folders.filter {
            MoviesDir.isPublicLibraryFolder(rootPath, it.path) && it.path != rootPath
        }
            .sortedBy { it.manualOrder }
            .forEach { folder ->
                scopeBytes[folder.path]?.takeIf { it > 0L }?.let { bytes ->
                    result.add(StorageSlice(folder.displayName, bytes, folder.accentColorArgb))
                }
            }

        val knownPaths = folders.map { it.path }.toSet() + rootPath + privatePath
        scopeBytes.keys
            .filter {
                it != rootPath &&
                    it != privatePath &&
                    it != MoviesDir.SCOPE_UNLISTED &&
                    MoviesDir.isPublicLibraryFolder(rootPath, it) &&
                    it !in knownPaths
            }
            .sortedBy { File(it).name }
            .forEach { path ->
                scopeBytes[path]?.takeIf { it > 0L }?.let { bytes ->
                    result.add(StorageSlice(File(path).name, bytes, null))
                }
            }

        scopeBytes[privatePath]?.takeIf { it > 0L }?.let { bytes ->
            result.add(StorageSlice(unlistedLabel, bytes, UNLISTED_COLOR_ARGB))
        }

        folders.filter { MoviesDir.isDirectChildOf(privatePath, it.path) }
            .sortedBy { it.manualOrder }
            .forEach { folder ->
                scopeBytes[folder.path]?.takeIf { it > 0L }?.let { bytes ->
                    result.add(StorageSlice(folder.displayName, bytes, folder.accentColorArgb))
                }
            }

        scopeBytes.keys
            .filter {
                it != privatePath &&
                    it != MoviesDir.SCOPE_UNLISTED &&
                    MoviesDir.isDirectChildOf(privatePath, it) &&
                    it !in knownPaths
            }
            .sortedBy { File(it).name }
            .forEach { path ->
                scopeBytes[path]?.takeIf { it > 0L }?.let { bytes ->
                    result.add(StorageSlice(File(path).name, bytes, null))
                }
            }

        scopeBytes[MoviesDir.SCOPE_UNLISTED]?.takeIf { it > 0L }?.let { bytes ->
            result.add(StorageSlice(unlistedLabel, bytes, UNLISTED_COLOR_ARGB))
        }

        return result
    }
}

object StorageStats {

    /**
     * Free bytes on the volume that holds the public Movies/ directory
     * (which is where downloads are stored). Falls back to the app-scoped
     * external files dir if the public path can't be statted.
     */
    fun freeBytesForDownloads(ctx: Context): Long {
        val candidates = listOfNotNull(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
            ctx.getExternalFilesDir(Environment.DIRECTORY_MOVIES),
            ctx.filesDir,
        )
        for (dir in candidates) {
            val bytes = runCatching { freeBytesOf(dir) }.getOrNull()
            if (bytes != null && bytes > 0) return bytes
        }
        return 0L
    }

    private fun freeBytesOf(dir: File): Long {
        if (!dir.exists()) dir.mkdirs()
        val stat = StatFs(dir.path)
        return stat.blockSizeLong * stat.availableBlocksLong
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return "%.1f %s".format(value, units[unit])
    }
}
