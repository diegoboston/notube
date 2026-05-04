package com.ytdlp.downloader.data

import android.content.Context
import android.os.Environment
import android.os.StatFs
import java.io.File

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
