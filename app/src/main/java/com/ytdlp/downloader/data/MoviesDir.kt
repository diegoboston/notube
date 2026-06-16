package com.ytdlp.downloader.data

import android.content.Context
import android.os.Environment
import java.io.File

/**
 * Canonical `Movies/NoTube/` root and helpers for folder layout on disk.
 * Subdirectories of the root are user-created library folders; media at
 * the root is "unfiled". The reserved [PRIVATE_DIR_NAME] subdirectory
 * holds private videos — privacy is determined by path, not a DB flag.
 */
object MoviesDir {

    const val PRIVATE_DIR_NAME: String = "private"

    private val INVALID_FOLDER_CHARS = Regex("""[/\\:*?"<>|]""")

    fun root(context: Context): File {
        val pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val publicDir = File(pub, "NoTube")
        if (publicDir.exists() || publicDir.mkdirs()) return publicDir
        val fallback = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "NoTube")
        fallback.mkdirs()
        return fallback
    }

    const val NO_MEDIA_FILE_NAME: String = ".nomedia"

    fun privateDir(context: Context): File {
        val dir = File(root(context), PRIVATE_DIR_NAME)
        dir.mkdirs()
        return dir
    }

    /**
     * Creates an empty [.nomedia] marker so Android's media scanner skips
     * [dir]. No-op when the file already exists.
     */
    fun ensureNoMediaMarker(dir: File) {
        if (!dir.isDirectory && !dir.mkdirs()) return
        val marker = File(dir, NO_MEDIA_FILE_NAME)
        if (!marker.exists()) {
            runCatching { marker.createNewFile() }
        }
    }

    /** Ensures the unlisted library folder exists and is hidden from gallery apps. */
    fun ensurePrivateDirReady(context: Context) {
        ensureNoMediaMarker(privateDir(context))
    }

    fun privateDirPath(context: Context): String = privateDir(context).absolutePath

    fun privateDirPath(rootPath: String): String =
        File(rootPath, PRIVATE_DIR_NAME).absolutePath

    fun sanitizeFolderName(raw: String): String =
        raw.replace(INVALID_FOLDER_CHARS, "_").trim()

    fun isReservedSubdir(name: String): Boolean = name == PRIVATE_DIR_NAME

    /** True when [filePath] is empty (in-flight download) or sits directly under [rootPath]. */
    fun isInRoot(rootPath: String, filePath: String): Boolean {
        if (filePath.isBlank()) return true
        val parent = File(filePath).parentFile?.absolutePath ?: return false
        return parent == rootPath
    }

    /** True when [filePath] lives anywhere under `NoTube/private/`. */
    fun isPrivatePath(rootPath: String, filePath: String): Boolean {
        if (filePath.isBlank()) return false
        val privatePath = privateDirPath(rootPath)
        val normalized = File(filePath).absolutePath
        return normalized == privatePath ||
            normalized.startsWith("$privatePath${File.separator}")
    }

    /**
     * Sentinel path for in-flight downloads — not a real media file on disk.
     * Parent directory is the target folder so [folderScopePath] buckets the
     * history card under the correct header before the file exists.
     */
    fun inFlightDownloadPath(parentDir: File, id: Long): String =
        File(parentDir, ".downloading-$id").absolutePath

    fun pendingDownloadPath(context: Context, id: Long): String =
        inFlightDownloadPath(privateDir(context), id)

    /**
     * Playback / queue scope key: [rootPath] for unfiled media, otherwise the
     * absolute path of the containing subdirectory.
     */
    fun folderScopePath(rootPath: String, filePath: String): String {
        if (filePath.isBlank()) return rootPath
        val parent = File(filePath).parentFile?.absolutePath ?: return rootPath
        return if (parent == rootPath) rootPath else parent
    }

    fun isUnderRoot(rootPath: String, dirPath: String): Boolean {
        val root = File(rootPath)
        val dir = File(dirPath)
        return dir.absolutePath == rootPath ||
            dir.parentFile?.absolutePath == rootPath
    }

    /** Scope key for [bytesByScope] when media lives under [PRIVATE_DIR_NAME]. */
    const val SCOPE_UNLISTED: String = "__unlisted__"

    /**
     * Media bytes on disk grouped by library scope: [rootPath] for unfiled
     * main-list videos, each user subfolder path, and [SCOPE_UNLISTED].
     */
    fun bytesByScope(rootPath: String): Map<String, Long> {
        val root = File(rootPath)
        if (!root.exists()) return emptyMap()
        val result = mutableMapOf<String, Long>()
        root.walkTopDown()
            .maxDepth(2)
            .forEach { f ->
                if (!f.isFile) return@forEach
                val ext = f.extension.lowercase()
                if (ext !in VIDEO_EXTS && ext !in AUDIO_EXTS) return@forEach
                val bytes = f.length().coerceAtLeast(0L)
                if (bytes <= 0L) return@forEach
                val scope = when {
                    isPrivatePath(rootPath, f.absolutePath) -> SCOPE_UNLISTED
                    f.parentFile?.absolutePath == rootPath -> rootPath
                    else -> f.parentFile?.absolutePath ?: rootPath
                }
                result[scope] = (result[scope] ?: 0L) + bytes
            }
        return result
    }

    /** Sum bytes of all media files under [root], recursively. */
    fun totalMediaBytes(root: File): Long {
        if (!root.exists()) return 0L
        var total = 0L
        root.walkTopDown()
            .maxDepth(2)
            .forEach { f ->
                if (!f.isFile) return@forEach
                val ext = f.extension.lowercase()
                if (ext in VIDEO_EXTS || ext in AUDIO_EXTS) {
                    total += f.length().coerceAtLeast(0L)
                }
            }
        return total
    }

    val VIDEO_EXTS = setOf("mp4", "mkv", "webm", "mov", "m4v", "3gp")
    val AUDIO_EXTS = setOf("m4a", "mp3", "opus", "ogg", "aac")
    val THUMB_EXTS = listOf("jpg", "jpeg", "png", "webp")
}
