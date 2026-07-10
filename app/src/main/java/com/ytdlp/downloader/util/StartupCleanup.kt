package com.ytdlp.downloader.util

import android.content.Context
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.StateManifest
import com.ytdlp.downloader.data.StorageStats
import java.io.File

/** Bytes reclaimed at startup, broken down by category. */
data class StartupCleanupResult(
    val updateApkBytes: Long = 0L,
    val ytDlpTempBytes: Long = 0L,
    val partialDownloadBytes: Long = 0L,
) {
    val totalBytes: Long get() = updateApkBytes + ytDlpTempBytes + partialDownloadBytes
    val anythingDeleted: Boolean get() = totalBytes > 0L
}

/**
 * Deletes stale app-private cruft on cold start: leftover update APKs,
 * interrupted yt-dlp binary downloads, and partial media fragments under
 * Movies/NoTube.
 */
object StartupCleanup {

    private val PARTIAL_EXTENSIONS = setOf("part", "ytdl", "temp", "frag")
    private val FRAGMENT_SUFFIX = Regex("""\.f\d+\.[a-z0-9]+$""", RegexOption.IGNORE_CASE)

    fun run(context: Context): StartupCleanupResult {
        val updateApkBytes = AppUpdate.clearStaleUpdateCache(context)
        val ytDlpTempBytes = deleteYtDlpTemps(context.cacheDir)
        val partialDownloadBytes = deletePartialDownloads(MoviesDir.root(context))
        return StartupCleanupResult(
            updateApkBytes = updateApkBytes,
            ytDlpTempBytes = ytDlpTempBytes,
            partialDownloadBytes = partialDownloadBytes,
        )
    }

    fun formatToast(context: Context, result: StartupCleanupResult): String {
        val total = StorageStats.formatBytes(result.totalBytes)
        val apk = StorageStats.formatBytes(result.updateApkBytes)
        val ytdlp = StorageStats.formatBytes(result.ytDlpTempBytes)
        val partial = StorageStats.formatBytes(result.partialDownloadBytes)
        return context.getString(
            com.ytdlp.downloader.R.string.toast_startup_cleanup,
            total,
            apk,
            ytdlp,
            partial,
        )
    }

    private fun deleteYtDlpTemps(cacheDir: File): Long {
        if (!cacheDir.isDirectory) return 0L
        var reclaimed = 0L
        cacheDir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            val name = file.name
            if (name == "yt-dlp" || name.startsWith("yt-dlp")) {
                reclaimed += deleteFile(file)
            }
        }
        return reclaimed
    }

    private fun deletePartialDownloads(root: File): Long {
        if (!root.exists() || !root.isDirectory) return 0L
        var reclaimed = 0L

        val manifestTmp = File(root, StateManifest.FILE_NAME + ".tmp")
        reclaimed += deleteFile(manifestTmp)

        root.walkTopDown().maxDepth(3).forEach { file ->
            if (!file.isFile) return@forEach
            if (!shouldDeletePartial(file)) return@forEach
            reclaimed += deleteFile(file)
        }
        return reclaimed
    }

    internal fun shouldDeletePartial(file: File): Boolean {
        val name = file.name
        if (name.startsWith('.')) return false
        val ext = file.extension.lowercase()
        if (ext in PARTIAL_EXTENSIONS) return true
        if (FRAGMENT_SUFFIX.containsMatchIn(name)) {
            val base = name.substringBefore(".f")
            val parent = file.parentFile ?: return true
            val hasFinal = MoviesDir.VIDEO_EXTS.any { finalExt ->
                File(parent, "$base.$finalExt").exists()
            } || MoviesDir.AUDIO_EXTS.any { finalExt ->
                File(parent, "$base.$finalExt").exists()
            }
            return !hasFinal
        }
        return false
    }

    private fun deleteFile(file: File): Long {
        if (!file.exists()) return 0L
        val bytes = file.length().coerceAtLeast(0L)
        return if (file.delete()) bytes else 0L
    }
}
