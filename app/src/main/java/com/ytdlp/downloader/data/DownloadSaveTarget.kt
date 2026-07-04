package com.ytdlp.downloader.data

import android.content.Context
import java.io.File

/** Where a new download should land on disk and appear in the history list. */
sealed class DownloadSaveTarget {
    abstract fun toIntentExtra(rootPath: String): String?

    data object Main : DownloadSaveTarget() {
        override fun toIntentExtra(rootPath: String): String? = null
    }

    data class Folder(val path: String) : DownloadSaveTarget() {
        override fun toIntentExtra(rootPath: String): String = path
    }

    data object Unlisted : DownloadSaveTarget() {
        override fun toIntentExtra(rootPath: String): String = DEST_UNLISTED
    }

    fun outputDir(context: Context): File = when (this) {
        Main -> MoviesDir.root(context)
        Unlisted -> MoviesDir.privateDir(context)
        is Folder -> File(path).also { it.mkdirs() }
    }

    companion object {
        const val DEST_UNLISTED: String = "__unlisted__"

        fun fromIntentExtra(extra: String?, rootPath: String): DownloadSaveTarget = when {
            extra == null || extra == rootPath -> Main
            extra == DEST_UNLISTED -> Unlisted
            else -> Folder(extra)
        }

        fun fromVideo(context: Context, video: Video): DownloadSaveTarget {
            val rootPath = MoviesDir.root(context).absolutePath
            val privatePath = MoviesDir.privateDirPath(rootPath)
            return when {
                MoviesDir.isPrivatePath(rootPath, video.filePath) -> {
                    if (MoviesDir.isInRoot(privatePath, video.filePath)) Unlisted
                    else Folder(MoviesDir.folderScopePath(rootPath, video.filePath))
                }
                MoviesDir.isInRoot(rootPath, video.filePath) -> Main
                video.filePath.isBlank() -> Main
                else -> Folder(MoviesDir.folderScopePath(rootPath, video.filePath))
            }
        }
    }
}
