package com.ytdlp.downloader.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream

/**
 * Scan the public Downloads folder and import local media into NoTube.
 */
object LocalMediaImport {

    @Volatile
    internal var downloadsDirOverride: File? = null

    data class Candidate(
        val file: File,
        val displayName: String,
        val isAudio: Boolean,
        val sizeBytes: Long,
        val lastModifiedMs: Long,
    )

    data class ImportResult(
        val imported: Int,
        val skipped: Int,
        val failures: List<String>,
    )

    private const val RECENT_WINDOW_MS = 3_600_000L

    fun downloadsDir(): File? =
        downloadsDirOverride
            ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                .takeIf { it.exists() && it.canRead() }

    /** Media files in Downloads modified within the last hour. */
    fun scanRecentDownloads(nowMs: Long = System.currentTimeMillis()): List<Candidate> {
        val dir = downloadsDir() ?: return emptyList()
        val cutoff = nowMs - RECENT_WINDOW_MS
        return dir.listFiles()
            .orEmpty()
            .asSequence()
            .filter { it.isFile && it.lastModified() >= cutoff }
            .mapNotNull { file -> candidateFromFile(file) }
            .sortedByDescending { it.lastModifiedMs }
            .toList()
    }

    fun candidateFromFile(file: File): Candidate? {
        if (!file.isFile || file.length() <= 0L) return null
        val ext = file.extension.lowercase()
        val isAudio = ext in MoviesDir.AUDIO_EXTS
        val isVideo = ext in MoviesDir.VIDEO_EXTS
        if (!isAudio && !isVideo) return null
        return Candidate(
            file = file,
            displayName = file.name,
            isAudio = isAudio,
            sizeBytes = file.length(),
            lastModifiedMs = file.lastModified(),
        )
    }

    fun resolveDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "file") {
            return uri.path?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "shared-media"
        }
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0 && cursor.moveToFirst()) {
                cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return uri.lastPathSegment?.substringAfterLast(':')?.takeIf { it.isNotBlank() }
            ?: "shared-media"
    }

    fun extensionForName(name: String, mimeType: String?): String? {
        val fromName = name.substringAfterLast('.', "").lowercase().takeIf { it.isNotBlank() }
        if (fromName != null && (fromName in MoviesDir.VIDEO_EXTS || fromName in MoviesDir.AUDIO_EXTS)) {
            return fromName
        }
        return when (mimeType?.substringBefore('/')) {
            "video" -> "mp4"
            "audio" -> "m4a"
            else -> null
        }
    }

    fun isSupportedExtension(ext: String): Boolean =
        ext.lowercase() in MoviesDir.VIDEO_EXTS || ext.lowercase() in MoviesDir.AUDIO_EXTS

    /**
     * Copy [uri] into [targetDir] under [targetName]. Returns the destination file.
     */
    fun copyUriToDirectory(
        context: Context,
        uri: Uri,
        targetDir: File,
        targetName: String,
    ): File {
        targetDir.mkdirs()
        val target = File(targetDir, targetName)
        require(!target.exists()) { "A file named $targetName already exists in that folder" }
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Could not read shared file")
        return target
    }
}
