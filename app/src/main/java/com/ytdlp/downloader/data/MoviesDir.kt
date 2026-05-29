package com.ytdlp.downloader.data

import android.content.Context
import android.os.Environment
import java.io.File

/**
 * Canonical `Movies/NoTube/` root and helpers for folder layout on disk.
 * Subdirectories of the root are user-created library folders; media at
 * the root is "unfiled".
 */
object MoviesDir {

    private val INVALID_FOLDER_CHARS = Regex("""[/\\:*?"<>|]""")

    fun root(context: Context): File {
        val pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val publicDir = File(pub, "NoTube")
        if (publicDir.exists() || publicDir.mkdirs()) return publicDir
        val fallback = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "NoTube")
        fallback.mkdirs()
        return fallback
    }

    fun sanitizeFolderName(raw: String): String =
        raw.replace(INVALID_FOLDER_CHARS, "_").trim()

    /** True when [filePath] sits directly under [rootPath]. */
    fun isInRoot(rootPath: String, filePath: String): Boolean {
        val parent = File(filePath).parentFile?.absolutePath ?: return false
        return parent == rootPath
    }

    /**
     * Playback / queue scope key: [rootPath] for unfiled media, otherwise the
     * absolute path of the containing subdirectory.
     */
    fun folderScopePath(rootPath: String, filePath: String): String {
        val parent = File(filePath).parentFile?.absolutePath ?: return rootPath
        return if (parent == rootPath) rootPath else parent
    }

    fun isUnderRoot(rootPath: String, dirPath: String): Boolean {
        val root = File(rootPath)
        val dir = File(dirPath)
        return dir.absolutePath == rootPath ||
            dir.parentFile?.absolutePath == rootPath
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
