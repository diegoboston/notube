package com.ytdlp.downloader.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream

/**
 * Scan Downloads and WhatsApp statuses for recent local media to import into NoTube.
 */
object LocalMediaImport {

    /** Relative to shared storage root (e.g. /storage/emulated/0). */
    private const val WHATSAPP_STATUSES_RELATIVE =
        "Android/media/com.whatsapp/WhatsApp/Media/.Statuses"

    @Volatile
    internal var downloadsDirOverride: File? = null

    @Volatile
    internal var whatsappStatusesDirOverride: File? = null

    data class Candidate(
        val file: File,
        val displayName: String,
        val isAudio: Boolean,
        val sizeBytes: Long,
        val lastModifiedMs: Long,
        /** When true, import copies the file and leaves the source in place (WhatsApp statuses). */
        val copyOnly: Boolean = false,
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

    fun whatsappStatusesDir(): File? =
        whatsappStatusesDirOverride
            ?: File(Environment.getExternalStorageDirectory(), WHATSAPP_STATUSES_RELATIVE)
                .takeIf { it.exists() && it.canRead() }

    /** Media files in Downloads and WhatsApp statuses modified within the last hour. */
    fun scanRecentDownloads(nowMs: Long = System.currentTimeMillis()): List<Candidate> {
        val cutoff = nowMs - RECENT_WINDOW_MS
        return listOfNotNull(
            downloadsDir()?.let { it to false },
            whatsappStatusesDir()?.let { it to true },
        ).asSequence()
            .flatMap { (dir, copyOnly) -> scanRecentInDir(dir, cutoff, copyOnly) }
            .sortedByDescending { it.lastModifiedMs }
            .toList()
    }

    private fun scanRecentInDir(dir: File, cutoffMs: Long, copyOnly: Boolean): Sequence<Candidate> =
        dir.listFiles()
            .orEmpty()
            .asSequence()
            .filter { it.isFile && it.lastModified() >= cutoffMs }
            .mapNotNull { file -> candidateFromFile(file, copyOnly) }

    fun candidateFromFile(file: File, copyOnly: Boolean = false): Candidate? {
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
            copyOnly = copyOnly,
        )
    }

    /**
     * Copy [source] into [targetDir] under the same filename. Returns the destination file.
     */
    fun copyFileToDirectory(source: File, targetDir: File): File {
        targetDir.mkdirs()
        val target = File(targetDir, source.name)
        require(!target.exists()) { "A file named ${source.name} already exists in that folder" }
        source.inputStream().use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output)
            }
        }
        return target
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
